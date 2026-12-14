/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE.
 *
 * LocalWarmEdge is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * LocalWarmEdge is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with LocalWarmEdge. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.host4ideas.localwarmedge.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.core.AgentLimits
import io.github.host4ideas.localwarmedge.core.CommandStreamFilter
import io.github.host4ideas.localwarmedge.core.DeviceAction
import io.github.host4ideas.localwarmedge.core.DeviceActionParser
import io.github.host4ideas.localwarmedge.core.LocalModelRun
import io.github.host4ideas.localwarmedge.core.OrchestrationCommand
import io.github.host4ideas.localwarmedge.core.OrchestrationProtocol
import io.github.host4ideas.localwarmedge.core.SharedChatContext
import io.github.host4ideas.localwarmedge.core.WarmTtl
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.engine.EnginePhase
import io.github.host4ideas.localwarmedge.engine.EngineProfile
import io.github.host4ideas.localwarmedge.engine.LiteRtEngineManager
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Single-owner warm inference daemon.
 *
 * The service owns the only [LiteRtEngineManager] and the only inference executor. UI and widgets
 * communicate through the local binder and a shared event stream. A silent foreground notification
 * keeps the process alive while a model is hot and exposes an instant "Unload RAM" action.
 */
class AiWarmService : Service() {
    private val engineExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "localwarmedge-inference").apply {
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val statusStore by lazy { WarmStatusStore(applicationContext) }

    private lateinit var app: LocalWarmEdgeApp
    private lateinit var manager: LiteRtEngineManager
    private lateinit var binder: WarmBinder

    private val _state = MutableStateFlow(WarmSnapshot())
    private val _events = MutableSharedFlow<WarmEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    private val boundClients = AtomicInteger(0)

    private var isForeground = false
    private var ttlJob: Job? = null
    private var requestJob: Job? = null
    private var activeRequestId: String? = null
    private var destroyed = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            handlePowerChanged()
        }
    }

    override fun onCreate() {
        super.onCreate()
        app = application as LocalWarmEdgeApp
        manager = LiteRtEngineManager(
            executor = engineExecutor,
            cacheRoot = File(cacheDir, "litertlm-kv"),
        )
        binder = WarmBinder()
        WarmNotification.ensureChannel(this)
        registerPowerReceiver()
        observeEngineStatus()
        publishState(WarmSnapshot())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_ENSURE_WARM -> {
                val profileId = intent.getLongExtra(EXTRA_PROFILE_ID, -1L)
                    .takeIf { it > 0L }
                ensureForeground(
                    WarmSnapshot(phase = WarmPhase.LOADING, profileId = profileId),
                )
                serviceScope.launch {
                    ensureWarmInternal(
                        profileId = profileId,
                        requestId = null,
                    )
                }
            }

            ACTION_UNLOAD -> {
                val manual = intent.getBooleanExtra(EXTRA_MANUAL_UNLOAD, false)
                if (manual) app.container.settings.setManualCold(true)
                serviceScope.launch { unloadInternal(stopWhenIdle = true) }
            }

            ACTION_CANCEL -> {
                val requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
                if (requestId != null) cancelRequest(requestId) else cancelActiveRequest()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder {
        boundClients.incrementAndGet()
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        boundClients.decrementAndGet()
        stopIfIdleAndUnbound()
        return false
    }

    override fun onDestroy() {
        destroyed = true
        ttlJob?.cancel()
        requestJob?.cancel()
        runCatching { unregisterReceiver(powerReceiver) }
        serviceScope.cancel()
        runBlocking {
            withTimeoutOrNull(5_000) {
                withContext(NonCancellable) { manager.shutdown() }
            }
        }
        engineExecutor.shutdown()
        statusStore.write(WarmSnapshot())
        WidgetUpdater.updateAsync(applicationContext)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun observeEngineStatus() {
        serviceScope.launch {
            manager.status.collect { status ->
                val snapshot = when (status.phase) {
                    EnginePhase.UNLOADED -> WarmSnapshot()
                    EnginePhase.LOADING -> WarmSnapshot(
                        phase = WarmPhase.LOADING,
                        profileId = status.profileId,
                        profileTitle = status.profileTitle,
                        modelName = status.modelName,
                    )
                    EnginePhase.READY -> WarmSnapshot(
                        phase = WarmPhase.READY,
                        profileId = status.profileId,
                        profileTitle = status.profileTitle,
                        modelName = status.modelName,
                    )
                    EnginePhase.ERROR -> WarmSnapshot(
                        phase = WarmPhase.ERROR,
                        profileId = status.profileId,
                        profileTitle = status.profileTitle,
                        modelName = status.modelName,
                        message = status.message,
                    )
                }
                publishState(snapshot)
                when (snapshot.phase) {
                    WarmPhase.READY -> scheduleTtl()
                    WarmPhase.LOADING -> ttlJob?.cancel()
                    WarmPhase.ERROR -> scheduleErrorCleanup()
                    WarmPhase.IDLE -> {
                        ttlJob?.cancel()
                        stopForegroundAndMaybeStop()
                    }
                }
            }
        }
    }

    private suspend fun ensureWarmInternal(
        profileId: Long?,
        requestId: String?,
    ): PreloadedChat? {
        val resolvedId = profileId
            ?: app.container.settings.activeProfileIdValue().takeIf { it > 0L }
            ?: app.container.preloadedChatRepository.first()?.id
        app.container.settings.setManualCold(false)
        if (resolvedId == null) {
            failEarly(requestId, "Create a chat profile first.")
            return null
        }

        val profile = app.container.preloadedChatRepository.get(resolvedId)
        if (profile == null) {
            failEarly(requestId, "That preloaded chat no longer exists.")
            return null
        }

        if (activeRequestId != null && requestId == null) {
            // A pre-warm tap must never tear down an in-flight generation.
            val sameProfile = _state.value.profileId == resolvedId
            if (sameProfile) return profile
            _events.tryEmit(
                WarmEvent.Failed("prewarm", "A response is still streaming. Stop it before switching chats."),
            )
            return null
        }

        val resolvedPath = profile.modelPath.takeIf { it.isNotBlank() }
            ?: app.container.settings.activeModelPathValue()
        val model = app.container.modelStorage.findModel(resolvedPath)
        if (model == null) {
            failEarly(
                requestId,
                "No model selected. Import a .litertlm file in Models, then choose it.",
            )
            return null
        }

        ensureForeground(
            WarmSnapshot(
                phase = WarmPhase.LOADING,
                profileId = profile.id,
                profileTitle = profile.title,
                modelName = model.displayName,
            ),
        )
        val sharedContext = sharedChatContext(profile.id)
        if (sharedContext != null) {
            Log.i(TAG, "Injecting ${sharedContext.length} chars of shared chat context.")
        }
        val engineProfile = EngineProfile(
            id = profile.id,
            title = profile.title,
            systemPrompt = profile.systemPrompt,
            sharedContext = sharedContext,
            modelPath = model.file.absolutePath,
            backend = profile.backend,
            thinkingTokenBudget = profile.thinkingTokenBudget,
            supportsVision = profile.supportsVision,
        )
        val result = manager.prewarm(engineProfile)
        if (result.isFailure) {
            val error = result.exceptionOrNull()
            failEarly(requestId, error?.message ?: "The model could not be loaded.")
            return null
        }
        return profile
    }

    /**
     * Optional cross-chat memory. The transcript is rebuilt whenever a conversation is created, so
     * a new chat starts with recent context from the user's other chats. It never leaves the
     * device and is injected into the prefilled system prompt, not into the visible chat history.
     */
    private suspend fun sharedChatContext(profileId: Long): String? {
        if (!app.container.settings.shareChatHistoryValue()) return null
        return runCatching {
            val messages = app.container.chatRepository.recentExcluding(profileId, 40)
            if (messages.isEmpty()) return@runCatching null
            val titles = app.container.preloadedChatRepository.getAll()
                .associate { it.id to it.title }
            SharedChatContext.build(messages, titles)
        }.getOrNull()
    }

    private fun startRequest(
        requestId: String,
        profileId: Long,
        prompt: String,
        useDocuments: Boolean,
        imagePath: String?,
        contextPrefix: String? = null,
        deviceActions: Boolean = false,
    ): Boolean {
        if (activeRequestId != null) {
            _events.tryEmit(
                WarmEvent.Failed(requestId, "Another response is still streaming."),
            )
            return false
        }
        if (prompt.isBlank() && imagePath.isNullOrBlank()) {
            _events.tryEmit(WarmEvent.Failed(requestId, "Type a question first."))
            return false
        }

        activeRequestId = requestId
        ensureForeground(
            WarmSnapshot(
                phase = if (_state.value.phase == WarmPhase.READY) WarmPhase.READY else WarmPhase.LOADING,
                profileId = profileId,
            ),
        )
        requestJob = serviceScope.launch {
            executeRequest(
                requestId,
                profileId,
                prompt,
                useDocuments,
                imagePath,
                contextPrefix,
                deviceActions,
            )
        }
        return true
    }

    private suspend fun executeRequest(
        requestId: String,
        profileId: Long,
        prompt: String,
        useDocuments: Boolean,
        requestedImagePath: String?,
        contextPrefix: String? = null,
        deviceActions: Boolean = false,
    ) {
        val fullText = StringBuilder()
        val thinkingText = StringBuilder()
        var profile: PreloadedChat? = null
        try {
            profile = app.container.preloadedChatRepository.get(profileId)
                ?: throw IllegalStateException("Chat profile not found.")
            val imagePath = validateImagePath(requestedImagePath)

            withContext(Dispatchers.IO) {
                app.container.chatRepository.addUserMessage(profileId, prompt, imagePath)
            }

            val warmProfile = ensureWarmInternal(profileId, requestId)
                ?: return
            profile = warmProfile

            val useRag = useDocuments || profile.useDocumentContext
            val folder = profile.boundFolderUri
                ?: app.container.settings.documentFolderUriValue()
            val snippets = if (useRag) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        app.container.documentIndexer.retrieve(prompt, limit = 5, folderUri = folder)
                    }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val rag = if (useRag) {
                app.container.documentIndexer.buildRagPrompt(prompt, snippets)
            } else {
                null
            }
            val promptForModel = if (contextPrefix.isNullOrBlank()) {
                rag?.text ?: prompt
            } else {
                buildString {
                    append(contextPrefix.trim())
                    append("\n\nUser request:\n")
                    append(rag?.text ?: prompt)
                }
            }
            val (autoParallelFlag, autoHandoffFlag) = automaticFlags()
            val autoParallel = autoParallelFlag && !deviceActions
            val autoHandoff = autoHandoffFlag && !deviceActions
            val orchestrationPrompt = OrchestrationProtocol.systemInstructions(
                autoParallel,
                autoHandoff,
            )
            val promptWithTools = if (orchestrationPrompt == null) {
                promptForModel
            } else {
                buildString {
                    append(orchestrationPrompt)
                    append("\n\nUser request:\n")
                    append(promptForModel)
                }
            }

            _events.emit(
                WarmEvent.Started(
                    requestId = requestId,
                    profileId = profileId,
                    prompt = prompt,
                    sourceCount = rag?.sourceCount ?: 0,
                ),
            )

            val contents = if (imagePath != null) {
                Contents.of(Content.ImageFile(imagePath), Content.Text(promptWithTools))
            } else {
                Contents.of(promptWithTools)
            }
            val outcome = runOrchestratedTurn(
                requestId = requestId,
                firstContents = contents,
                autoParallel = autoParallel,
                autoHandoff = autoHandoff,
                visibleText = fullText,
                thinkingText = thinkingText,
                suppressTokens = deviceActions,
            )

            val baseAnswer = fullText.toString().trim().ifBlank {
                "The model returned an empty response."
            }
            val parsedAction = if (deviceActions) {
                DeviceActionParser.parse(baseAnswer)
            } else {
                null
            }
            if (parsedAction != null) {
                _events.emit(
                    WarmEvent.DeviceActionProposed(
                        requestId = requestId,
                        type = parsedAction.type,
                        value = parsedAction.value,
                        label = parsedAction.label,
                        args = parsedAction.args,
                    ),
                )
            }
            val answer = when {
                parsedAction != null ->
                    "I prepared a device action: ${parsedAction.label}. " +
                        "Confirm it in the dialog."
                deviceActions && baseAnswer.trimStart().startsWith("{") ->
                    "I could not map that to a supported device action. Try rephrasing, or " +
                        "use /device-actions with a specific app, URL, contact, email, map, " +
                        "calendar or flashlight request."
                outcome.note != null && outcome.deviceAction == null ->
                    "$baseAnswer\n\n- ${outcome.note}"
                else -> baseAnswer
            }
            withContext(Dispatchers.IO) {
                app.container.chatRepository.addAssistantMessage(
                    profileId = profileId,
                    text = answer,
                    thinking = thinkingText.toString(),
                )
            }
            _events.emit(
                WarmEvent.Completed(
                    requestId = requestId,
                    text = answer,
                    thinking = thinkingText.toString().takeIf { it.isNotBlank() },
                ),
            )
            scheduleTtl()
        } catch (cancelled: CancellationException) {
            val partial = fullText.toString().trim()
            withContext(NonCancellable) {
                if (partial.isNotEmpty()) {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            app.container.chatRepository.addAssistantMessage(
                                profileId = profileId,
                                text = partial,
                                thinking = thinkingText.toString(),
                            )
                        }
                    }
                }
                _events.tryEmit(WarmEvent.Cancelled(requestId, partial))
            }
        } catch (error: Throwable) {
            Log.e(TAG, "Inference request failed.", error)
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "Inference failed. Check the model and backend."
            withContext(NonCancellable) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        app.container.chatRepository.addAssistantMessage(
                            profileId = profileId,
                            text = message,
                            isError = true,
                        )
                    }
                }
                _events.tryEmit(WarmEvent.Failed(requestId, message))
            }
        } finally {
            if (activeRequestId == requestId) activeRequestId = null
            if (profile != null && !destroyed && _state.value.phase == WarmPhase.READY) {
                scheduleTtl()
            }
        }
    }

    private fun automaticFlags(): Pair<Boolean, Boolean> {
        val secondaryReady = app.container.settings.secondaryModelPathValue()
            ?.let { app.container.modelStorage.findModel(it) } != null
        return if (secondaryReady) {
            app.container.settings.autoSubagentsValue() to
                app.container.settings.autoHandoffValue()
        } else {
            false to false
        }
    }

    private data class TurnOutcome(
        val note: String?,
        val deviceAction: DeviceAction?,
    )

    private data class CommandResult(
        val text: String,
        val note: String?,
        val deviceAction: DeviceAction?,
    )

    /**
     * Runs the warm model and, when automatic orchestration is enabled, follows one or two model
     * tool requests. Tool text is held back from the UI, the result is fed into the same
     * conversation, and the final model answer is streamed normally.
     */
    private suspend fun runOrchestratedTurn(
        requestId: String,
        firstContents: Contents,
        autoParallel: Boolean,
        autoHandoff: Boolean,
        visibleText: StringBuilder,
        thinkingText: StringBuilder,
        suppressTokens: Boolean = false,
    ): TurnOutcome {
        val raw = StringBuilder()
        val filter = if (autoParallel || autoHandoff) CommandStreamFilter() else null
        manager.streamContents(firstContents).collect { chunk ->
            if (chunk.isFinal) return@collect
            if (!chunk.thinking.isNullOrEmpty()) {
                thinkingText.append(chunk.thinking)
            }
            if (chunk.text.isNotEmpty()) {
                raw.append(chunk.text)
                val publish = filter?.accept(chunk.text) ?: chunk.text
                if (publish.isNotEmpty()) {
                    visibleText.append(publish)
                    if (!suppressTokens) {
                        _events.emit(
                            WarmEvent.Token(
                                requestId = requestId,
                                text = visibleText.toString(),
                                thinking = thinkingText.toString().takeIf { it.isNotEmpty() },
                            ),
                        )
                    }
                }
            } else if (!chunk.thinking.isNullOrEmpty() && visibleText.isNotEmpty()) {
                if (!suppressTokens) {
                    _events.emit(
                        WarmEvent.Token(
                            requestId = requestId,
                            text = visibleText.toString(),
                            thinking = thinkingText.toString(),
                        ),
                    )
                }
            }
        }

        val command = OrchestrationProtocol.parse(raw.toString(), autoParallel, autoHandoff)
        if (command == null) {
            val tail = if (OrchestrationProtocol.isCommandStart(raw.toString())) {
                ""
            } else {
                filter?.finish().orEmpty()
            }
            if (tail.isNotEmpty()) {
                visibleText.append(tail)
                if (!suppressTokens) {
                    _events.emit(
                        WarmEvent.Token(
                            requestId = requestId,
                            text = visibleText.toString(),
                            thinking = thinkingText.toString().takeIf { it.isNotEmpty() },
                        ),
                    )
                }
            }
            if (visibleText.isEmpty()) {
                visibleText.append(
                    if (OrchestrationProtocol.isCommandStart(raw.toString())) {
                        "The model produced an invalid automatic tool request. Try rephrasing, " +
                            "or use /parallel or /handoff directly."
                    } else {
                        "The model could not produce an answer. Please refine the request."
                    },
                )
            }
            return TurnOutcome(note = null, deviceAction = null)
        }

        // The app executes the model-selected tool and returns its output directly. Asking the same
        // 4k-context model to synthesize a second turn can overflow the window and adds latency, so
        // the branch/handoff output is the answer.
        val result = runCommand(requestId, command)
        if (result.deviceAction != null) {
            val action = result.deviceAction
            _events.emit(
                WarmEvent.DeviceActionProposed(
                    requestId = requestId,
                    type = action.type,
                    value = action.value,
                    label = action.label,
                    args = action.args,
                ),
            )
            visibleText.append(result.text.trim())
            visibleText.append(
                "\n\nProposed action: ${action.label}. Confirm it in the dialog.",
            )
            return TurnOutcome(note = result.note, deviceAction = action)
        }
        visibleText.append(result.text.trim())
        return TurnOutcome(note = result.note, deviceAction = null)
    }

    private suspend fun runCommand(
        requestId: String,
        command: OrchestrationCommand,
    ): CommandResult {
        val modelPath = app.container.settings.secondaryModelPathValue()
            ?: throw IllegalStateException("Select a secondary model in Tools first.")
        val model = app.container.modelStorage.findModel(modelPath)
            ?: throw IllegalStateException("The selected secondary model is missing.")

        return when (command) {
            is OrchestrationCommand.Parallel -> {
                _events.emit(
                    WarmEvent.Notice(
                        requestId,
                        "Running ${command.tasks.size} local subagents...",
                    ),
                )
                val runs = app.container.secondaryRunner.runParallel(
                    modelPath = model.file.absolutePath,
                    backend = InferenceBackend.CPU,
                    tasks = command.tasks,
                    maxConcurrency = AgentLimits.subagentConcurrency(this),
                    systemPrompt = SUBAGENT_SYSTEM_PROMPT,
                    timeoutMs = 180_000L,
                    maxOutputTokens = 384,
                )
                CommandResult(
                    text = OrchestrationProtocol.parallelResult(runs),
                    note = "Ran ${runs.size} subagent(s) on ${model.displayName}",
                    deviceAction = null,
                )
            }
            is OrchestrationCommand.Handoff -> {
                _events.emit(
                    WarmEvent.Notice(requestId, "Handing off to ${model.displayName}..."),
                )
                val run = app.container.secondaryRunner.run(
                    modelPath = model.file.absolutePath,
                    backend = InferenceBackend.CPU,
                    prompt = command.prompt,
                    systemPrompt = HANDOFF_SYSTEM_PROMPT,
                    timeoutMs = 120_000L,
                    maxOutputTokens = 96,
                )
                val action = DeviceActionParser.parse(run.text)
                if (action == null && DeviceActionParser.looksLikeDeviceAction(command.prompt)) {
                    CommandResult(
                        text = "The secondary model did not return a valid device action. " +
                            "Select a tool-capable model such as MobileActions-270M in Tools, " +
                            "then try again.",
                        note = "Handoff: ${model.displayName}",
                        deviceAction = null,
                    )
                } else {
                    CommandResult(
                        text = run.text,
                        note = "Handoff: ${model.displayName}",
                        deviceAction = action,
                    )
                }
            }
        }
    }


    private fun cancelActiveRequest() {
        requestJob?.cancel()
        serviceScope.launch { manager.cancelGeneration() }
    }

    private fun cancelRequest(requestId: String) {
        if (activeRequestId == requestId) cancelActiveRequest()
    }

    private suspend fun unloadInternal(stopWhenIdle: Boolean) {
        if (activeRequestId != null) {
            requestJob?.cancel()
            manager.cancelGeneration()
        }
        ttlJob?.cancel()
        manager.unload()
        publishState(WarmSnapshot())
        stopForegroundAndMaybeStop(stopWhenIdle)
    }

    private fun failEarly(requestId: String?, message: String) {
        _events.tryEmit(WarmEvent.Failed(requestId ?: "background", message))
        publishState(
            WarmSnapshot(
                phase = WarmPhase.ERROR,
                message = message,
                profileId = _state.value.profileId,
                profileTitle = _state.value.profileTitle,
            ),
        )
        scheduleErrorCleanup()
    }

    private fun publishState(snapshot: WarmSnapshot) {
        if (destroyed) return
        _state.value = snapshot
        statusStore.write(snapshot)
        if (isForeground) {
            runCatching {
                val manager = getSystemService(android.app.NotificationManager::class.java)
                manager.notify(
                    WarmNotification.NOTIFICATION_ID,
                    WarmNotification.build(this, snapshot, ttlLabel()),
                )
            }
        }
        WidgetUpdater.updateAsync(applicationContext)
    }

    private fun ensureForeground(snapshot: WarmSnapshot) {
        if (destroyed) return
        val notification = WarmNotification.build(this, snapshot, ttlLabel())
        val type = when {
            Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
        runCatching {
            ServiceCompat.startForeground(this, WarmNotification.NOTIFICATION_ID, notification, type)
            isForeground = true
        }.onFailure {
            Log.e(TAG, "Could not enter the foreground warm state.", it)
        }
    }

    private fun stopForegroundAndMaybeStop(stopWhenIdle: Boolean = true) {
        if (!isForeground) {
            stopIfIdleAndUnbound()
            return
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isForeground = false
        if (stopWhenIdle) stopIfIdleAndUnbound()
    }

    private fun stopIfIdleAndUnbound() {
        if (destroyed) return
        val idle = !isForeground && activeRequestId == null
        if (idle && boundClients.get() <= 0) {
            stopSelf()
        }
    }

    private fun scheduleTtl() {
        ttlJob?.cancel()
        val ttl = app.container.settings.warmTtlValue()
        if (ttl.alwaysWarm) return
        val charging = isCharging()
        if (ttl == WarmTtl.WHILE_CHARGING && charging) return
        val duration = ttl.durationMillis ?: DEFAULT_UNPLUGGED_TTL_MS
        ttlJob = serviceScope.launch {
            delay(duration)
            unloadInternal(stopWhenIdle = true)
        }
    }

    private fun scheduleErrorCleanup() {
        ttlJob?.cancel()
        ttlJob = serviceScope.launch {
            delay(ERROR_NOTIFICATION_TIMEOUT_MS)
            if (_state.value.phase == WarmPhase.ERROR) {
                unloadInternal(stopWhenIdle = true)
            }
        }
    }

    private fun ttlLabel(): String = when (app.container.settings.warmTtlValue()) {
        WarmTtl.FIVE_MINUTES -> "warm for 5 min"
        WarmTtl.FIFTEEN_MINUTES -> "warm for 15 min"
        WarmTtl.ONE_HOUR -> "warm for 1 hour"
        WarmTtl.WHILE_CHARGING -> if (isCharging()) "warm while charging" else "warm for 15 min"
        WarmTtl.ALWAYS -> "always warm — tap Unload to free RAM"
    }

    private fun isCharging(): Boolean {
        val battery = getSystemService(BatteryManager::class.java)
        return battery?.isCharging == true
    }

    private fun handlePowerChanged() {
        if (_state.value.phase == WarmPhase.READY) {
            scheduleTtl()
            publishState(_state.value.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    private fun registerPowerReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            this,
            powerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private fun validateImagePath(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val file = File(raw)
        if (!file.isFile) return null
        val root = File(filesDir, "chat_images").canonicalFile
        return if (file.canonicalPath.startsWith(root.path + File.separator)) file.absolutePath else null
    }

    inner class WarmBinder : android.os.Binder() {
        fun state(): StateFlow<WarmSnapshot> = _state.asStateFlow()

        fun events(): SharedFlow<WarmEvent> = _events.asSharedFlow()

        fun ensureWarm(profileId: Long) {
            ensureForeground(
                WarmSnapshot(phase = WarmPhase.LOADING, profileId = profileId),
            )
            serviceScope.launch {
                ensureWarmInternal(profileId, requestId = null)
            }
        }

        fun ask(
            requestId: String,
            profileId: Long,
            prompt: String,
            useDocuments: Boolean,
            imagePath: String?,
            contextPrefix: String? = null,
            deviceActions: Boolean = false,
        ): Boolean = startRequest(
            requestId,
            profileId,
            prompt,
            useDocuments,
            imagePath,
            contextPrefix,
            deviceActions,
        )

        fun cancel(requestId: String) = cancelRequest(requestId)

        fun unload(manual: Boolean = false) {
            if (manual) app.container.settings.setManualCold(true)
            serviceScope.launch { unloadInternal(stopWhenIdle = true) }
        }

        fun rescheduleWarmTtl() {
            if (_state.value.phase == WarmPhase.READY) scheduleTtl()
        }

        fun clearChat(profileId: Long) {
            serviceScope.launch {
                val running = requestJob
                if (running != null) {
                    running.cancelAndJoin()
                }
                manager.cancelGeneration()
                withContext(Dispatchers.IO) {
                    app.container.chatRepository.clear(profileId)
                }
                if (_state.value.profileId == profileId && _state.value.phase == WarmPhase.READY) {
                    delay(40)
                    manager.resetConversation()
                }
            }
        }
    }

    companion object {
        private const val TAG = "AiWarmService"
        private const val DEFAULT_UNPLUGGED_TTL_MS = 15 * 60_000L
        private const val ERROR_NOTIFICATION_TIMEOUT_MS = 2 * 60_000L

        private const val SUBAGENT_SYSTEM_PROMPT =
            "You are a focused subagent. Answer the assigned task concisely and completely. " +
                "Do not mention other branches or tool mechanics."

        private const val HANDOFF_SYSTEM_PROMPT =
            "If the request is a device action, reply with exactly one JSON object and nothing " +
                "else. Use action=open_app/open_url/open_settings/share_text and the package, url " +
                "or text field. Do not use markdown, explanations or repeated characters. " +
                "Otherwise answer normally and concisely."

        const val ACTION_ENSURE_WARM = "io.github.host4ideas.localwarmedge.action.ENSURE_WARM"
        const val ACTION_UNLOAD = "io.github.host4ideas.localwarmedge.action.UNLOAD"
        const val ACTION_CANCEL = "io.github.host4ideas.localwarmedge.action.CANCEL"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_REQUEST_ID = "request_id"
        const val EXTRA_MANUAL_UNLOAD = "manual_unload"

        /**
         * Best-effort background warm-up used by the optional unlock/boot toggles. Android 12+
         * may deny foreground-service starts from the background; callers handle that silently.
         */
        fun requestPrewarm(context: Context, profileId: Long? = null) {
            val intent = Intent(context, AiWarmService::class.java)
                .setAction(ACTION_ENSURE_WARM)
            if (profileId != null) {
                intent.putExtra(EXTRA_PROFILE_ID, profileId)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                Log.i(TAG, "Background pre-warm was deferred by the OS.", it)
            }
        }

        fun requestUnload(context: Context, manual: Boolean = false) {
            runCatching {
                context.startService(
                    Intent(context, AiWarmService::class.java)
                        .setAction(ACTION_UNLOAD)
                        .putExtra(EXTRA_MANUAL_UNLOAD, manual),
                )
            }.onFailure {
                Log.i(TAG, "Could not deliver unload action.", it)
            }
        }
    }
}
