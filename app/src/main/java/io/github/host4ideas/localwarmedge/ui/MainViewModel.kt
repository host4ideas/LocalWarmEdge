/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Attribution notices: see NOTICE.
 */
package io.github.host4ideas.localwarmedge.ui

import android.annotation.SuppressLint
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.core.AgentLimits
import io.github.host4ideas.localwarmedge.core.CatalogModel
import io.github.host4ideas.localwarmedge.core.ChatImageStore
import io.github.host4ideas.localwarmedge.core.CodeHarness
import io.github.host4ideas.localwarmedge.core.CodingAgent
import io.github.host4ideas.localwarmedge.core.CodingEvent
import io.github.host4ideas.localwarmedge.core.CodingResult
import io.github.host4ideas.localwarmedge.core.DeviceAction
import io.github.host4ideas.localwarmedge.core.DeviceActionParser
import io.github.host4ideas.localwarmedge.core.ExtensionsStore
import io.github.host4ideas.localwarmedge.core.GalleryImport
import io.github.host4ideas.localwarmedge.core.HttpFetch
import io.github.host4ideas.localwarmedge.core.HuggingFaceUrl
import io.github.host4ideas.localwarmedge.core.LocalCodingAgent
import io.github.host4ideas.localwarmedge.core.ModelDownloadScheduler
import io.github.host4ideas.localwarmedge.core.ModelDownloadWorker
import io.github.host4ideas.localwarmedge.core.ModelStorage
import io.github.host4ideas.localwarmedge.core.McpServer
import io.github.host4ideas.localwarmedge.core.McpTool
import io.github.host4ideas.localwarmedge.core.RemoteEndpoint
import io.github.host4ideas.localwarmedge.core.ShizukuState
import io.github.host4ideas.localwarmedge.core.Skill
import io.github.host4ideas.localwarmedge.core.SkillParser
import io.github.host4ideas.localwarmedge.core.TerminalMode
import io.github.host4ideas.localwarmedge.core.TerminalProject
import io.github.host4ideas.localwarmedge.core.TerminalProjectResolver
import io.github.host4ideas.localwarmedge.core.TermuxBridge
import io.github.host4ideas.localwarmedge.core.WarmTtl
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.rag.DocumentIndexScheduler
import io.github.host4ideas.localwarmedge.rag.DocumentIndexWorker
import io.github.host4ideas.localwarmedge.service.WarmEvent
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.service.WarmPolicy
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.widget.WidgetSelection
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater
import io.github.host4ideas.localwarmedge.widget.preferredStartingChat
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class StreamingUi(
    val requestId: String,
    val profileId: Long,
    val text: String = "",
    val thinking: String? = null,
    val started: Boolean = false,
    val sourceCount: Int = 0,
    val status: String? = null,
)

data class IndexUi(
    val running: Boolean = false,
    val text: String? = null,
    val summary: String? = null,
)

private data class SkillExpansion(
    val prompt: String,
    val context: String?,
    val deviceActions: Boolean = false,
)

private const val DEVICE_ACTIONS_SKILL = "device-actions"

// Fallback working directory for the rish test when no project folder is selected. Termux's home
// path is fixed by Termux's own package, not by LocalWarmEdge.
@SuppressLint("SdCardPath")
private const val TERMUX_HOME = "/data/data/com.termux/files/home"

data class DownloadUi(
    val running: Boolean = false,
    val progress: Int = -1,
    val message: String? = null,
    val error: String? = null,
)

class MainViewModel(private val app: LocalWarmEdgeApp) : ViewModel() {
    private val container = app.container
    private val client = container.warmClient
    private val settings = container.settings
    private val imageStore = ChatImageStore(app)

    val profiles: StateFlow<List<PreloadedChat>> = container.preloadedChatRepository.chats
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeProfile: StateFlow<PreloadedChat?> =
        combine(profiles, settings.activeProfileId) { list, id ->
            list.firstOrNull { it.id == id } ?: preferredStartingChat(list)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessage>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else container.chatRepository.messages(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val warm: StateFlow<WarmSnapshot> = client.state

    val warmTtl: StateFlow<WarmTtl> = settings.warmTtl
    val prewarmOnUnlock: StateFlow<Boolean> = settings.prewarmOnUnlock
    val prewarmOnBoot: StateFlow<Boolean> = settings.prewarmOnBoot
    val warmOnEnter: StateFlow<Boolean> = settings.warmOnEnter
    val unloadOnChatClose: StateFlow<Boolean> = settings.unloadOnChatClose
    val warmOnInput: StateFlow<Boolean> = settings.warmOnInput
    val shareChatHistory: StateFlow<Boolean> = settings.shareChatHistory
    val allowSubagents: StateFlow<Boolean> = settings.allowSubagents
    val allowHandoff: StateFlow<Boolean> = settings.allowHandoff
    val autoSubagents: StateFlow<Boolean> = settings.autoSubagents
    val autoHandoff: StateFlow<Boolean> = settings.autoHandoff
    val secondaryModelPath: StateFlow<String?> = settings.secondaryModelPath
    val remoteEnabled: StateFlow<Boolean> = settings.remoteEnabled
    val terminalMode: StateFlow<TerminalMode> = settings.terminalMode
    val terminalProjectUri: StateFlow<String?> = settings.terminalProjectUri
    val terminalProjectPath: StateFlow<String?> = settings.terminalProjectPath

    private val _termuxAvailable = MutableStateFlow(container.termuxBridge.isAvailable())
    val termuxAvailable: StateFlow<Boolean> = _termuxAvailable.asStateFlow()

    private val _termuxPermissionGranted =
        MutableStateFlow(container.termuxBridge.hasRunPermission())
    val termuxPermissionGranted: StateFlow<Boolean> = _termuxPermissionGranted.asStateFlow()

    private val _termuxSupportsRunCommand =
        MutableStateFlow(container.termuxBridge.supportsRunCommand())
    val termuxSupportsRunCommand: StateFlow<Boolean> = _termuxSupportsRunCommand.asStateFlow()

    private val _shizukuInstalled = MutableStateFlow(container.shizukuBridge.isInstalled())
    val shizukuInstalled: StateFlow<Boolean> = _shizukuInstalled.asStateFlow()

    private val _shizukuState = MutableStateFlow(container.shizukuBridge.state())
    val shizukuState: StateFlow<ShizukuState> = _shizukuState.asStateFlow()

    private val _shizukuTestMessage = MutableStateFlow<String?>(null)
    val shizukuTestMessage: StateFlow<String?> = _shizukuTestMessage.asStateFlow()

    private val _pendingCodingTask = MutableStateFlow<String?>(null)
    val pendingCodingTask: StateFlow<String?> = _pendingCodingTask.asStateFlow()

    private val _terminalMessage = MutableStateFlow<String?>(null)
    val terminalMessage: StateFlow<String?> = _terminalMessage.asStateFlow()

    private var codingJob: Job? = null

    private val _skills = MutableStateFlow(container.extensions.skills())
    val skills: StateFlow<List<Skill>> = _skills.asStateFlow()

    private val _mcpServers = MutableStateFlow(container.extensions.mcpServers())
    val mcpServers: StateFlow<List<McpServer>> = _mcpServers.asStateFlow()

    private val _remoteEndpoint = MutableStateFlow(container.extensions.remoteEndpoint())
    val remoteEndpoint: StateFlow<RemoteEndpoint?> = _remoteEndpoint.asStateFlow()

    private val _extensionBusy = MutableStateFlow<String?>(null)
    val extensionBusy: StateFlow<String?> = _extensionBusy.asStateFlow()

    private val _webServerUrl = MutableStateFlow<String?>(null)
    val webServerUrl: StateFlow<String?> = _webServerUrl.asStateFlow()

    private val _webServerRunning = MutableStateFlow(false)
    val webServerRunning: StateFlow<Boolean> = _webServerRunning.asStateFlow()

    private val _pendingDeviceAction = MutableStateFlow<DeviceAction?>(null)
    val pendingDeviceAction: StateFlow<DeviceAction?> = _pendingDeviceAction.asStateFlow()

    private var remoteJob: Job? = null
    val activeModelPath: StateFlow<String?> = settings.activeModelPath
    val documentFolderUri: StateFlow<String?> = settings.documentFolderUri

    private val _models = MutableStateFlow<List<LocalModelUi>>(emptyList())
    val models: StateFlow<List<LocalModelUi>> = _models.asStateFlow()

    private val _streaming = MutableStateFlow<StreamingUi?>(null)
    val streaming: StateFlow<StreamingUi?> = _streaming.asStateFlow()

    private val _pendingImagePath = MutableStateFlow<String?>(null)
    val pendingImagePath: StateFlow<String?> = _pendingImagePath.asStateFlow()

    private val _importingModel = MutableStateFlow(false)
    val importingModel: StateFlow<Boolean> = _importingModel.asStateFlow()

    private val _importProgress = MutableStateFlow<Float?>(null)
    val importProgress: StateFlow<Float?> = _importProgress.asStateFlow()

    private val _galleryInstalled = MutableStateFlow(false)
    val galleryInstalled: StateFlow<Boolean> = _galleryInstalled.asStateFlow()

    private val _galleryScanning = MutableStateFlow(false)
    val galleryScanning: StateFlow<Boolean> = _galleryScanning.asStateFlow()

    private val _galleryModels = MutableStateFlow<List<GalleryModelUi>>(emptyList())
    val galleryModels: StateFlow<List<GalleryModelUi>> = _galleryModels.asStateFlow()

    private val _hasToken = MutableStateFlow(false)
    val hasToken: StateFlow<Boolean> = _hasToken.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    val chunkCount: StateFlow<Int> = container.documentRepository.chunkCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val workManager = WorkManager.getInstance(app)

    val indexUi: StateFlow<IndexUi> =
        workManager.getWorkInfosForUniqueWorkFlow(DocumentIndexScheduler.MANUAL_WORK_NAME)
            .map { infos -> infos.firstOrNull().toIndexUi() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IndexUi())

    private val _dismissedDownloadError = MutableStateFlow<String?>(null)

    val downloadUi: StateFlow<DownloadUi> =
        combine(
            workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadScheduler.WORK_NAME),
            _dismissedDownloadError,
        ) { infos, dismissed ->
            val ui = infos.firstOrNull().toDownloadUi()
            if (ui.error != null && ui.error == dismissed) ui.copy(error = null) else ui
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadUi())

    data class LocalModelUi(
        val path: String,
        val name: String,
        val sizeLabel: String,
        val sizeBytes: Long,
    )

    data class GalleryModelUi(
        val path: String,
        val name: String,
        val sizeLabel: String,
        val sizeBytes: Long,
    )

    init {
        refreshModels()
        container.shizukuBridge.onStateChanged = { refreshShizuku() }
        refreshShizuku()
        viewModelScope.launch(Dispatchers.IO) {
            _hasToken.value = container.secureTokenStore.hasToken()
        }
        viewModelScope.launch { observeWarmEvents() }
        viewModelScope.launch {
            var lastSucceeded: String? = null
            workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadScheduler.WORK_NAME)
                .collect { infos ->
                    val info = infos.firstOrNull() ?: return@collect
                    if (info.state == WorkInfo.State.SUCCEEDED) {
                        val path = info.outputData.getString(ModelDownloadWorker.KEY_PATH)
                        val name = info.outputData.getString(ModelDownloadWorker.KEY_NAME)
                        if (path != null && path != lastSucceeded) {
                            lastSucceeded = path
                            refreshModels()
                            if (settings.activeModelPathValue() == null) {
                                settings.setActiveModelPath(path)
                            }
                            _uiMessages.tryEmit("${name ?: "Model"} downloaded and ready to select.")
                        }
                    }
                }
        }
    }

    /** Called when the app enters the foreground. Warms only when the user asked for it. */
    fun onAppEntered() {
        refreshModels()
        refreshTermux()
        autoWarmIfAllowed()
    }

    /** Called when the Chat tab becomes visible again. */
    fun onChatSurfaceOpened() {
        autoWarmIfAllowed()
    }

    /** First non-blank input in the chat surface. */
    fun onChatInput() {
        if (codingJob?.isActive == true) return
        if (!settings.warmOnInputValue()) return
        val profile = activeProfile.value ?: return
        val path = profile.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        val hasModel = container.modelStorage.findModel(path) != null
        if (!WarmPolicy.shouldWarmOnInput(true, warm.value.phase, hasModel)) return
        settings.setManualCold(false)
        client.prewarm(profile.id)
    }

    /** Called when the Chat tab leaves composition or the QuickOverlay is dismissed. */
    fun onChatSurfaceClosed(isChangingConfigurations: Boolean = false) {
        val shouldUnload = WarmPolicy.shouldUnloadOnClose(
            enabled = settings.unloadOnChatCloseValue(),
            phase = warm.value.phase,
            streaming = _streaming.value != null,
            alwaysWarm = settings.warmTtlValue() == WarmTtl.ALWAYS,
            changingConfigurations = isChangingConfigurations,
        )
        if (shouldUnload) client.unload(manual = false)
    }

    private fun autoWarmIfAllowed() {
        if (codingJob?.isActive == true) return
        val allowed = WarmPolicy.shouldWarmOnEnter(
            enabled = settings.warmOnEnterValue(),
            phase = warm.value.phase,
            manualCold = settings.manualColdValue(),
        )
        if (!allowed) return
        viewModelScope.launch {
            val profile = withTimeoutOrNull(5_000) { activeProfile.filterNotNull().first() }
                ?: return@launch
            var path = profile.modelPath.takeIf { it.isNotBlank() }
                ?: settings.activeModelPathValue()
            if (path == null) {
                path = withContext(Dispatchers.IO) {
                    container.modelStorage.listModels().firstOrNull()?.file?.absolutePath
                }
                if (path != null && settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(path)
                }
            }
            if (container.modelStorage.findModel(path) == null) return@launch
            client.prewarm(profile.id)
        }
    }

    fun selectProfile(profileId: Long) {
        if (_streaming.value != null) {
            _uiMessages.tryEmit("Stop the current response before switching chats.")
            return
        }
        settings.setActiveProfileId(profileId)
        settings.setManualCold(false)
        WidgetSelection.setSelectedChatId(app, profileId)
        WidgetUpdater.updateAsync(app)
        if (!settings.warmOnEnterValue()) return
        viewModelScope.launch {
            val profile = container.preloadedChatRepository.get(profileId) ?: return@launch
            val path = profile.modelPath.takeIf { it.isNotBlank() }
                ?: settings.activeModelPathValue()
            if (container.modelStorage.findModel(path) != null) {
                client.prewarm(profileId)
            }
        }
    }

    fun send(text: String, useDocuments: Boolean = false) {
        val prompt = text.trim()
        val image = _pendingImagePath.value
        if (prompt.isEmpty() && image == null) return
        val profile = activeProfile.value ?: return
        if (_streaming.value != null) {
            _uiMessages.tryEmit("A response is already streaming.")
            return
        }

        if (prompt.startsWith("/") && handleSlashCommand(prompt, profile)) return

        val expansion = expandSkill(prompt)
        if (settings.remoteEnabledValue() && !expansion.deviceActions) {
            sendRemote(expansion.prompt, profile, expansion.context)
            return
        }

        val path = profile.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        if (container.modelStorage.findModel(path) == null) {
            _uiMessages.tryEmit("Import and select a .litertlm model first.")
            return
        }
        _pendingImagePath.value = null
        val requestId = client.ask(
            profileId = profile.id,
            prompt = expansion.prompt,
            useDocuments = useDocuments || profile.useDocumentContext,
            imagePath = image,
            contextPrefix = expansion.context,
            deviceActions = expansion.deviceActions,
        )
        _streaming.value = StreamingUi(requestId = requestId, profileId = profile.id)
    }

    fun stopStreaming() {
        val current = _streaming.value ?: return
        if (current.requestId.startsWith("code-")) {
            codingJob?.cancel()
            codingJob = null
            _streaming.value = null
            return
        }
        if (current.requestId.startsWith("remote-")) {
            remoteJob?.cancel()
            remoteJob = null
            _streaming.value = null
            return
        }
        client.cancel(current.requestId)
    }

    private fun handleSlashCommand(prompt: String, profile: PreloadedChat): Boolean = when {
        prompt.startsWith("/parallel ") -> {
            submitParallel(prompt.removePrefix("/parallel ").trim(), profile)
            true
        }
        prompt.startsWith("/handoff ") -> {
            submitHandoff(prompt.removePrefix("/handoff ").trim(), profile)
            true
        }
        prompt.startsWith("/remote ") -> {
            sendRemote(prompt.removePrefix("/remote ").trim(), profile)
            true
        }
        prompt.startsWith("/mcp ") -> {
            submitMcp(prompt.removePrefix("/mcp ").trim(), profile)
            true
        }
        prompt.startsWith("/code ") -> {
            submitCodingTask(prompt.removePrefix("/code ").trim(), profile)
            true
        }
        else -> false
    }

    private fun expandSkill(prompt: String): SkillExpansion {
        if (!prompt.startsWith("/")) return SkillExpansion(prompt, null)
        if (prompt.startsWith("/skill ")) {
            val rest = prompt.removePrefix("/skill ").trim()
            val id = rest.substringBefore(' ').trim()
            val request = rest.substringAfter(' ', "").trim()
            val skill = skills.value.firstOrNull {
                it.id == id || it.name.equals(id, ignoreCase = true)
            }
            if (skill != null) {
                return SkillExpansion(
                    prompt = request.ifBlank { "Apply the ${skill.name} skill." },
                    context = skill.context(),
                    deviceActions = skill.id == DEVICE_ACTIONS_SKILL,
                )
            }
            return SkillExpansion(prompt, null)
        }
        val token = prompt.substringBefore(' ').removePrefix("/")
        if (!prompt.contains(' ')) return SkillExpansion(prompt, null)
        val skill = skills.value.firstOrNull {
            it.id == token || ExtensionsStore.slug(it.name) == token
        } ?: return SkillExpansion(prompt, null)
        val request = prompt.substringAfter(' ').trim()
        return SkillExpansion(
            prompt = request.ifBlank { "Apply the ${skill.name} skill." },
            context = skill.context(),
            deviceActions = skill.id == DEVICE_ACTIONS_SKILL,
        )
    }

    private fun Skill.context(): String = buildString {
        append(
            "Follow these user-installed skill instructions for this turn. Do not mention the " +
                "skill mechanics unless asked.\n\n",
        )
        append(instructions.trim())
        if (id == DEVICE_ACTIONS_SKILL) {
            val now = java.time.LocalDateTime.now()
            val formatter = java.time.format.DateTimeFormatter.ofPattern(
                "yyyy-MM-dd'T'HH:mm:ss",
            )
            append("\n\nCurrent date and time: ")
            append(now.format(formatter))
            append("\nDay of week is ")
            append(
                now.format(
                    java.time.format.DateTimeFormatter.ofPattern(
                        "EEEE",
                        java.util.Locale.US,
                    ),
                ),
            )
        }
    }

    private fun submitParallel(raw: String, profile: PreloadedChat) {
        if (!settings.allowSubagentsValue()) {
            _uiMessages.tryEmit("Enable Allow subagents in Tools first.")
            return
        }
        val tasks = raw.split("||", "\n")
            .map { it.trim().removePrefix("-").trim() }
            .filter { it.isNotBlank() }
        if (tasks.size < 2) {
            _uiMessages.tryEmit("Use /parallel task one || task two.")
            return
        }
        val modelPath = settings.secondaryModelPathValue()
            ?: profile.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        val model = container.modelStorage.findModel(modelPath)
        if (model == null) {
            _uiMessages.tryEmit("Select a secondary model in Tools first.")
            return
        }
        val concurrency = AgentLimits.subagentConcurrency(app)
        _pendingImagePath.value = null
        val displayed = "/parallel " + tasks.joinToString(" || ")
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.chatRepository.addUserMessage(profile.id, displayed)
            }
            _uiMessages.tryEmit(
                "Running ${tasks.size} subagent task(s)" +
                    if (concurrency == 1) " one at a time due to RAM." else " in parallel.",
            )
            try {
                val runs = container.secondaryRunner.runParallel(
                    modelPath = model.file.absolutePath,
                    backend = InferenceBackend.CPU,
                    tasks = tasks,
                    maxConcurrency = concurrency,
                    systemPrompt = "You are a focused subagent. Answer the assigned task concisely.",
                    timeoutMs = 180_000L,
                    maxOutputTokens = 384,
                )
                val answer = buildString {
                    append("Parallel results (${runs.size} branches, ${model.displayName})\n")
                    runs.forEachIndexed { index, run ->
                        append("\n### Branch ${index + 1}\n")
                        append("${run.text.trim()}\n")
                    }
                }
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(profile.id, answer.trim())
                }
            } catch (error: Exception) {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "Parallel run failed: ${error.message ?: "unknown error"}",
                        isError = true,
                    )
                }
            }
        }
    }

    private fun submitHandoff(raw: String, profile: PreloadedChat) {
        if (!settings.allowHandoffValue()) {
            _uiMessages.tryEmit("Enable Model handoffs in Tools first.")
            return
        }
        val modelPath = settings.secondaryModelPathValue()
        val model = container.modelStorage.findModel(modelPath)
        if (model == null) {
            _uiMessages.tryEmit("Select a secondary model in Tools first.")
            return
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.chatRepository.addUserMessage(profile.id, "/handoff $raw")
            }
            _uiMessages.tryEmit("Handing off to ${model.displayName}.")
            try {
                val run = container.secondaryRunner.run(
                    modelPath = model.file.absolutePath,
                    backend = InferenceBackend.CPU,
                    prompt = raw,
                    systemPrompt = "If the request is a device action, reply with exactly one JSON " +
                        "object and nothing else using action=open_app/open_url/open_settings/" +
                        "share_text and the package, url or text field. Do not use markdown or " +
                        "repeated characters. Otherwise answer normally and concisely.",
                    timeoutMs = 120_000L,
                    maxOutputTokens = 96,
                )
                val action = DeviceActionParser.parse(run.text)
                if (action != null) _pendingDeviceAction.value = action
                val suffix = action?.let {
                    "\n\nProposed action: ${it.label}. Confirm it in the dialog."
                }.orEmpty()
                val answerText = if (
                    action == null && DeviceActionParser.looksLikeDeviceAction(raw)
                ) {
                    "The secondary model did not return a valid device action. Select a " +
                        "tool-capable model such as MobileActions-270M in Tools, then try again."
                } else {
                    run.text.trim()
                }
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "Handoff · ${run.modelName}\n$answerText$suffix",
                    )
                }
            } catch (error: Exception) {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "Model handoff failed: ${error.message ?: "unknown error"}",
                        isError = true,
                    )
                }
            }
        }
    }

    private fun submitMcp(raw: String, profile: PreloadedChat) {
        val parts = raw.split(Regex("\\s+"), limit = 3)
        if (parts.size < 2) {
            _uiMessages.tryEmit("Use /mcp server tool {\"key\":\"value\"}.")
            return
        }
        val serverKey = parts[0]
        val toolName = parts[1]
        val args = parts.getOrElse(2) { "{}" }
        val server = mcpServers.value.firstOrNull {
            it.id == serverKey || it.name.equals(serverKey, ignoreCase = true)
        }
        if (server == null) {
            _uiMessages.tryEmit("MCP server \"$serverKey\" is not installed.")
            return
        }
        if (server.tools.none { it.name == toolName }) {
            _uiMessages.tryEmit("Tool \"$toolName\" is not available on ${server.name}.")
            return
        }
        val token = container.secureTokenStore.getSecret("mcp_token_${server.id}")
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.chatRepository.addUserMessage(profile.id, "/mcp $raw")
            }
            try {
                val result = container.mcpClient.callTool(server, token, toolName, args)
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "MCP · ${server.name} / $toolName\n${result.take(12_000)}",
                    )
                }
            } catch (error: Exception) {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "MCP call failed: ${error.message ?: "unknown error"}",
                        isError = true,
                    )
                }
            }
        }
    }

    fun setTerminalMode(mode: TerminalMode) = settings.setTerminalMode(mode)

    fun setTerminalProject(uri: Uri) {
        val project = TerminalProjectResolver.fromTreeUri(app, uri)
        if (project == null) {
            _uiMessages.tryEmit(
                "Choose a folder on primary storage, for example Documents/LocalWarmEdge.",
            )
            return
        }
        settings.setTerminalProject(project.treeUri, project.path)
        _terminalMessage.value = null
        _uiMessages.tryEmit("Terminal project: ${project.path}")
    }

    fun clearTerminalProject() {
        settings.setTerminalProject(null, null)
        _terminalMessage.value = null
    }

    fun refreshTermux() {
        _termuxAvailable.value = container.termuxBridge.isAvailable()
        _termuxSupportsRunCommand.value = container.termuxBridge.supportsRunCommand()
        _termuxPermissionGranted.value = container.termuxBridge.hasRunPermission()
        refreshShizuku()
    }

    fun refreshShizuku() {
        val state = container.shizukuBridge.state()
        _shizukuState.value = state
        _shizukuInstalled.value = state != ShizukuState.NOT_INSTALLED
    }

    /**
     * Called after the system permission dialog. The Termux permission is a dangerous permission
     * declared by Termux, so it can be granted only by the user; a denial needs explicit steps.
     */
    fun onTermuxPermissionResult(granted: Boolean) {
        refreshTermux()
        when {
            granted && _termuxPermissionGranted.value -> {
                _terminalMessage.value = null
                _uiMessages.tryEmit("Termux permission granted. Tap Test to verify.")
            }
            !_termuxSupportsRunCommand.value ->
                _uiMessages.tryEmit(TermuxBridge.UNSUPPORTED_BUILD_ERROR)
            else -> _uiMessages.tryEmit(
                "Permission not granted. Use App settings → Permissions → Additional " +
                    "permissions, or grant it with ADB/Shizuku: " +
                    container.termuxBridge.grantCommand(),
            )
        }
    }

    fun openTermux() {
        if (!container.termuxBridge.openTerminal()) {
            _uiMessages.tryEmit("Termux is not installed. Install it from F-Droid or GitHub.")
        }
    }

    fun openTermuxAppSettings() {
        if (!container.termuxBridge.openAppSettings()) {
            _uiMessages.tryEmit(
                "Open Android Settings → Apps → LocalWarmEdge → Permissions → Additional permissions.",
            )
        }
    }

    fun openTermuxInstallPage() {
        if (!container.termuxBridge.openInstallPage()) {
            _uiMessages.tryEmit("Could not open a browser. Visit ${TermuxBridge.TERMUX_INSTALL_URL}")
        }
    }

    fun termuxGrantCommand(): String = container.termuxBridge.grantCommand()

    fun termuxSetupCommand(): String = container.termuxBridge.termuxSetupCommand()

    private fun termuxPermissionHint(): String =
        "LocalWarmEdge needs the \"Run commands in Termux environment\" permission. In Tools → " +
            "Coding terminal tap Grant permission or App settings → Permissions → Additional " +
            "permissions. If Android does not list it, make sure Termux is the F-Droid or GitHub " +
            "build (the Play build lacks RUN_COMMAND), or grant it via Shizuku/ADB: " +
            container.termuxBridge.grantCommand()

    fun openShizuku() {
        if (!container.shizukuBridge.open()) {
            _uiMessages.tryEmit("Could not open Shizuku. Visit ${CodeHarness.SHIZUKU_URL}")
        }
    }

    fun requestShizukuAccess() {
        refreshShizuku()
        when (container.shizukuBridge.state()) {
            ShizukuState.NOT_INSTALLED -> {
                _uiMessages.tryEmit(
                    "Shizuku is not installed. Install it from ${CodeHarness.SHIZUKU_URL} first.",
                )
                return
            }
            ShizukuState.NOT_RUNNING -> {
                _uiMessages.tryEmit(
                    "Shizuku is not running. Open Shizuku and start its service first.",
                )
                return
            }
            else -> Unit
        }
        container.shizukuBridge.requestPermission { granted ->
            refreshShizuku()
            val message = if (granted) {
                "Shizuku authorized for LocalWarmEdge. /code can now run [[SHIZUKU]] commands."
            } else {
                "Shizuku permission not granted. Approve LocalWarmEdge in Shizuku → Authorized " +
                    "apps (or Shizuku → App management), then retry."
            }
            _shizukuTestMessage.value = message
            _uiMessages.tryEmit(message)
        }
    }

    fun testShizukuDirect() {
        refreshShizuku()
        if (!container.shizukuBridge.isAvailable()) {
            val message = when (container.shizukuBridge.state()) {
                ShizukuState.NOT_INSTALLED ->
                    "Shizuku is not installed. Install it from ${CodeHarness.SHIZUKU_URL}."
                ShizukuState.NOT_RUNNING ->
                    "Shizuku is not running. Open Shizuku and start its service first."
                ShizukuState.NOT_AUTHORIZED ->
                    "Tap Grant Shizuku access and approve LocalWarmEdge in Shizuku first."
                ShizukuState.AUTHORIZED -> ""
            }
            _shizukuTestMessage.value = message
            _uiMessages.tryEmit(message)
            return
        }
        viewModelScope.launch {
            _shizukuTestMessage.value = "Testing Shizuku…"
            _uiMessages.tryEmit("Testing Shizuku…")
            val result = withContext(Dispatchers.IO) {
                container.shizukuBridge.run("id", workDir = "/")
            }
            val message = CodeHarness.shizukuTestVerdict(result)
            _shizukuTestMessage.value = message
            _uiMessages.tryEmit(message)
        }
    }

    fun shizukuSetupCommand(): String = CodeHarness.rishSetupCommand()

    fun testShizukuRish() {
        refreshTermux()
        val problem = when {
            !container.termuxBridge.isAvailable() ->
                "Termux is not installed. Configure Termux first."
            !container.termuxBridge.supportsRunCommand() -> TermuxBridge.UNSUPPORTED_BUILD_ERROR
            !container.termuxBridge.hasRunPermission() -> termuxPermissionHint()
            else -> null
        }
        if (problem != null) {
            val message = "Shizuku rish: $problem"
            _shizukuTestMessage.value = message
            _uiMessages.tryEmit(message)
            return
        }
        viewModelScope.launch {
            _shizukuTestMessage.value = "Testing Shizuku rish…"
            _uiMessages.tryEmit("Testing Shizuku rish…")
            val project = currentTerminalProject() ?: TerminalProject(
                treeUri = "",
                path = TERMUX_HOME,
                displayName = "Termux home",
            )
            val result = withContext(Dispatchers.IO) {
                container.termuxBridge.run(
                    project = project,
                    command = CodeHarness.RISH_TEST_COMMAND,
                    timeoutMs = 60_000L,
                )
            }
            val message = CodeHarness.rishTestVerdict(result)
            _shizukuTestMessage.value = message
            _uiMessages.tryEmit(message)
        }
    }

    fun testTerminal() {
        val project = currentTerminalProject()
        if (project == null) {
            _uiMessages.tryEmit("Choose a project folder first.")
            return
        }
        viewModelScope.launch {
            _terminalMessage.value = null
            _uiMessages.tryEmit("Testing Termux…")
            val result = withContext(Dispatchers.IO) {
                container.termuxBridge.run(
                    project = project,
                    command = "pwd && echo LWE_TERMUX_OK",
                    timeoutMs = 45_000L,
                )
            }
            refreshTermux()
            val message = when {
                result.error != null -> "Terminal: ${result.error}"
                result.exitCode == 0 -> "Terminal OK: ${result.output.take(160)}"
                else -> "Terminal exit ${result.exitCode}: ${result.output.take(160)}"
            }
            _terminalMessage.value = message
            _uiMessages.tryEmit(message)
        }
    }

    fun dismissCodingTask() {
        _pendingCodingTask.value = null
    }

    fun approveCodingTask() {
        val task = _pendingCodingTask.value ?: return
        val profile = activeProfile.value ?: return
        _pendingCodingTask.value = null
        startCodingAgent(task, profile)
    }

    private fun submitCodingTask(task: String, profile: PreloadedChat) {
        if (task.isBlank()) {
            codingFailure(profile, "Use /code followed by the coding task.")
            return
        }
        if (settings.terminalModeValue() == TerminalMode.OFF) {
            codingFailure(profile, "Enable the coding terminal in Tools first.")
            return
        }
        if (currentTerminalProject() == null) {
            codingFailure(profile, "Choose a project folder in Tools first.")
            return
        }
        if (!container.termuxBridge.isAvailable()) {
            codingFailure(profile, "Termux is not installed. Install it from F-Droid or GitHub.")
            return
        }
        if (!container.termuxBridge.supportsRunCommand()) {
            codingFailure(profile, TermuxBridge.UNSUPPORTED_BUILD_ERROR)
            return
        }
        if (!container.termuxBridge.hasRunPermission()) {
            codingFailure(profile, termuxPermissionHint())
            return
        }
        if (localCodingModel(profile) == null && _remoteEndpoint.value == null) {
            codingFailure(
                profile,
                "No model is available for /code. Import and select a .litertlm model, or add " +
                    "an OpenAI-compatible endpoint in Tools → Remote AI.",
            )
            return
        }
        when (settings.terminalModeValue()) {
            TerminalMode.OFF -> Unit
            TerminalMode.ASK -> _pendingCodingTask.value = task
            TerminalMode.AUTO -> startCodingAgent(task, profile)
        }
    }

    private fun startCodingAgent(task: String, profile: PreloadedChat) {
        val project = currentTerminalProject()
        if (project == null) {
            codingFailure(profile, "Choose a project folder in Tools first.")
            return
        }
        if (!container.termuxBridge.isAvailable()) {
            codingFailure(profile, "Termux is not installed. Install it from F-Droid or GitHub.")
            return
        }
        if (!container.termuxBridge.supportsRunCommand()) {
            codingFailure(profile, TermuxBridge.UNSUPPORTED_BUILD_ERROR)
            return
        }
        if (!container.termuxBridge.hasRunPermission()) {
            codingFailure(profile, termuxPermissionHint())
            return
        }
        val localModel = localCodingModel(profile)
        val endpoint = _remoteEndpoint.value
        if (localModel == null && endpoint == null) {
            codingFailure(profile, "Add a remote AI endpoint or select a local model first.")
            return
        }
        codingJob?.cancel()
        val requestId = "code-${System.nanoTime()}"
        _streaming.value = StreamingUi(
            requestId = requestId,
            profileId = profile.id,
            status = if (localModel != null) {
                "Preparing the on-device coding model…"
            } else {
                "Coding agent starting…"
            },
        )
        codingJob = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.chatRepository.addUserMessage(profile.id, "/code $task")
            }
            try {
                val result = if (localModel != null) {
                    runLocalCodingAgent(task, profile, project, localModel, requestId)
                } else {
                    runRemoteCodingAgent(task, endpoint!!, project, requestId)
                }
                val answer = buildString {
                    append(result.finalText.trim())
                    if (result.steps.isNotEmpty()) {
                        append("\n\n— Coding agent: ${result.steps.size} command(s) in ")
                        append(project.displayName)
                        result.steps.forEachIndexed { index, step ->
                            append("\n${index + 1}. `")
                            append(step.command.replace('`', '\'').take(100))
                            append("` → ")
                            append(step.exitCode?.toString() ?: "?")
                        }
                    }
                }
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(profile.id, answer)
                }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    withContext(Dispatchers.IO) {
                        container.chatRepository.addAssistantMessage(
                            profile.id,
                            "Coding agent stopped.",
                        )
                    }
                }
            } catch (error: Exception) {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "Coding agent failed: ${error.message ?: "unknown error"}",
                        isError = true,
                    )
                }
            } finally {
                _streaming.value = null
                codingJob = null
            }
        }
    }

    private suspend fun runLocalCodingAgent(
        task: String,
        profile: PreloadedChat,
        project: TerminalProject,
        model: File,
        requestId: String,
    ): CodingResult {
        // Two engines holding the same model would exhaust RAM on most phones.
        if (warm.value.phase == WarmPhase.READY || warm.value.phase == WarmPhase.LOADING) {
            updateCodingStatus(requestId, "Unloading the warm chat model…")
            client.unload(manual = false)
            val unloaded = withTimeoutOrNull(10_000) {
                warm.first { it.phase == WarmPhase.IDLE || it.phase == WarmPhase.ERROR }
            }
            check(unloaded != null) {
                "The warm chat model did not unload. Tap Unload in the chat, then retry /code."
            }
        }
        return LocalCodingAgent(
            context = app,
            terminal = container.termuxBridge,
            shizukuInstalled = container.shizukuBridge.isInstalled(),
            shizukuAuthorized = container.shizukuBridge.isAvailable(),
            privileged = container.shizukuBridge,
        ).run(
            modelPath = model.absolutePath,
            backend = profile.backend,
            task = task,
            project = project,
        ) { event ->
            updateCodingStatus(requestId, codingStatus(event))
        }
    }

    private suspend fun runRemoteCodingAgent(
        task: String,
        endpoint: RemoteEndpoint,
        project: TerminalProject,
        requestId: String,
    ): CodingResult {
        val agent = CodingAgent(
            remote = container.remoteClient,
            terminal = container.termuxBridge,
            shizukuInstalled = container.shizukuBridge.isInstalled(),
            shizukuAuthorized = container.shizukuBridge.isAvailable(),
            privileged = container.shizukuBridge,
        )
        return agent.run(
            endpoint = endpoint,
            token = container.secureTokenStore.getSecret("remote_token"),
            task = task,
            project = project,
        ) { event ->
            updateCodingStatus(requestId, codingStatus(event))
        }
    }

    private fun codingStatus(event: CodingEvent): String = when (event) {
        is CodingEvent.Command -> "Running: ${event.command.take(90)}"
        is CodingEvent.Output -> if (event.error != null) {
            "Command error: ${event.error.take(90)}"
        } else {
            "Command finished (exit ${event.exitCode ?: "?"})"
        }
        is CodingEvent.Notice -> event.message
    }

    private fun updateCodingStatus(requestId: String, status: String) {
        val current = _streaming.value ?: return
        if (current.requestId == requestId) {
            _streaming.value = current.copy(status = status)
        }
    }

    /** /code failures are written to the chat so they cannot disappear with a snackbar. */
    private fun codingFailure(profile: PreloadedChat, message: String) {
        _uiMessages.tryEmit(message)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                container.chatRepository.addAssistantMessage(profile.id, message, isError = true)
            }
        }
    }

    private fun localCodingModel(profile: PreloadedChat): File? {
        val path = profile.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        return container.modelStorage.findModel(path)?.file
    }

    private fun currentTerminalProject(): TerminalProject? {
        val uri = settings.terminalProjectUriValue() ?: return null
        val path = settings.terminalProjectPathValue() ?: return null
        return TerminalProject(
            treeUri = uri,
            path = path,
            displayName = path.substringAfterLast('/').ifBlank { "Project" },
        )
    }

    private fun sendRemote(prompt: String, profile: PreloadedChat, extraContext: String? = null) {
        val endpoint = _remoteEndpoint.value
        if (endpoint == null) {
            _uiMessages.tryEmit("Add a remote AI endpoint in Tools first.")
            return
        }
        val requestPrompt = prompt.trim()
        if (requestPrompt.isEmpty()) return
        _pendingImagePath.value = null
        remoteJob?.cancel()
        val requestId = "remote-${System.nanoTime()}"
        _streaming.value = StreamingUi(requestId = requestId, profileId = profile.id)
        val system = listOfNotNull(
            profile.systemPrompt.takeIf { it.isNotBlank() },
            extraContext?.takeIf { it.isNotBlank() },
        ).joinToString("\n\n")
        remoteJob = viewModelScope.launch {
            val builder = StringBuilder()
            try {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addUserMessage(profile.id, requestPrompt)
                }
                container.remoteClient.stream(
                    endpoint = endpoint,
                    token = container.secureTokenStore.getSecret("remote_token"),
                    prompt = requestPrompt,
                    systemPrompt = system.takeIf { it.isNotBlank() },
                ).collect { chunk ->
                    builder.append(chunk)
                    _streaming.value = StreamingUi(
                        requestId = requestId,
                        profileId = profile.id,
                        text = builder.toString(),
                        started = true,
                    )
                }
                val answer = builder.toString().trim().ifBlank { "The remote server returned an empty response." }
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(profile.id, answer)
                }
            } catch (cancelled: CancellationException) {
                val partial = builder.toString().trim()
                if (partial.isNotEmpty()) {
                    withContext(NonCancellable) {
                        withContext(Dispatchers.IO) {
                            container.chatRepository.addAssistantMessage(profile.id, partial)
                        }
                    }
                }
            } catch (error: Exception) {
                withContext(Dispatchers.IO) {
                    container.chatRepository.addAssistantMessage(
                        profile.id,
                        "Remote request failed: ${error.message ?: "unknown error"}",
                        isError = true,
                    )
                }
            } finally {
                _streaming.value = null
                remoteJob = null
            }
        }
    }

    fun installSkillFromUrl(rawUrl: String) {
        val url = rawUrl.trim()
        if (url.isBlank()) return
        viewModelScope.launch {
            _extensionBusy.value = "Installing skill…"
            try {
                val fetched = withContext(Dispatchers.IO) { HttpFetch.fetchText(url) }
                val installed = withContext(Dispatchers.IO) {
                    val registry = runCatching { SkillParser.parseRegistry(fetched) }
                        .getOrDefault(emptyList())
                    if (registry.isEmpty()) {
                        listOf(SkillParser.parse(fetched, url))
                    } else {
                        registry.take(20).mapNotNull { entry ->
                            runCatching {
                                val body = HttpFetch.fetchText(entry.url)
                                SkillParser.parse(body, entry.url, entry.id)
                            }.getOrNull()
                        }
                    }
                }
                installed.forEach(container.extensions::saveSkill)
                _skills.value = container.extensions.skills()
                _uiMessages.tryEmit("Installed ${installed.size} skill(s).")
            } catch (error: Exception) {
                _uiMessages.tryEmit("Skill install failed: ${error.message ?: "unknown error"}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun deleteSkill(id: String) {
        container.extensions.deleteSkill(id)
        _skills.value = container.extensions.skills()
        _uiMessages.tryEmit("Skill removed.")
    }

    fun addMcpServer(name: String, url: String, token: String) {
        val cleanName = name.trim().ifBlank { "MCP server" }
        val id = ExtensionsStore.slug(cleanName)
        viewModelScope.launch {
            _extensionBusy.value = "Connecting to $cleanName…"
            try {
                val server = McpServer(id = id, name = cleanName, url = url.trim())
                HttpFetch.validate(server.url, allowPrivateHttp = true)
                val tools = withContext(Dispatchers.IO) {
                    container.mcpClient.listTools(server, token)
                }
                container.extensions.saveMcpServer(server.copy(tools = tools))
                if (token.isNotBlank()) {
                    container.secureTokenStore.saveSecret("mcp_token_$id", token)
                }
                _mcpServers.value = container.extensions.mcpServers()
                _uiMessages.tryEmit("Added ${cleanName} with ${tools.size} tool(s).")
            } catch (error: Exception) {
                _uiMessages.tryEmit("MCP connection failed: ${error.message ?: "unknown error"}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun refreshMcpServer(id: String) {
        val server = mcpServers.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            _extensionBusy.value = "Refreshing ${server.name}…"
            try {
                val tools = withContext(Dispatchers.IO) {
                    container.mcpClient.listTools(
                        server,
                        container.secureTokenStore.getSecret("mcp_token_${server.id}"),
                    )
                }
                container.extensions.saveMcpServer(server.copy(tools = tools))
                _mcpServers.value = container.extensions.mcpServers()
                _uiMessages.tryEmit("${server.name}: ${tools.size} tool(s).")
            } catch (error: Exception) {
                _uiMessages.tryEmit("MCP refresh failed: ${error.message}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun deleteMcpServer(id: String) {
        container.extensions.deleteMcpServer(id)
        container.secureTokenStore.clearSecret("mcp_token_$id")
        _mcpServers.value = container.extensions.mcpServers()
        _uiMessages.tryEmit("MCP server removed.")
    }

    fun saveRemoteEndpoint(url: String, token: String, model: String) {
        viewModelScope.launch {
            _extensionBusy.value = "Saving remote endpoint…"
            try {
                val normalized = withContext(Dispatchers.IO) {
                    HttpFetch.validate(url, allowPrivateHttp = true).toString()
                }
                container.extensions.saveRemoteEndpoint(
                    RemoteEndpoint(
                        name = "Remote",
                        baseUrl = normalized,
                        model = model.trim(),
                    ),
                )
                if (token.isNotBlank()) {
                    container.secureTokenStore.saveSecret("remote_token", token)
                }
                _remoteEndpoint.value = container.extensions.remoteEndpoint()
                _uiMessages.tryEmit("Remote endpoint saved.")
            } catch (error: Exception) {
                _uiMessages.tryEmit("Remote endpoint rejected: ${error.message}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun clearRemoteEndpoint() {
        container.extensions.clearRemoteEndpoint()
        container.secureTokenStore.clearSecret("remote_token")
        _remoteEndpoint.value = null
        settings.setRemoteEnabled(false)
        _uiMessages.tryEmit("Remote endpoint removed.")
    }

    fun testRemoteEndpoint() {
        val endpoint = _remoteEndpoint.value ?: return
        viewModelScope.launch {
            _extensionBusy.value = "Testing ${endpoint.name}…"
            try {
                val text = withContext(Dispatchers.IO) {
                    val builder = StringBuilder()
                    container.remoteClient.stream(
                        endpoint,
                        container.secureTokenStore.getSecret("remote_token"),
                        "Reply with exactly: remote ok",
                    ).collect { builder.append(it) }
                    builder.toString().trim()
                }
                _uiMessages.tryEmit(
                    if (text.isNotBlank()) "Remote OK: ${text.take(120)}"
                    else "Remote returned no text.",
                )
            } catch (error: Exception) {
                _uiMessages.tryEmit("Remote test failed: ${error.message}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun setAllowSubagents(enabled: Boolean) = settings.setAllowSubagents(enabled)

    fun setAllowHandoff(enabled: Boolean) = settings.setAllowHandoff(enabled)

    fun setAutoSubagents(enabled: Boolean) = settings.setAutoSubagents(enabled)

    fun setAutoHandoff(enabled: Boolean) = settings.setAutoHandoff(enabled)

    fun setSecondaryModel(path: String?) = settings.setSecondaryModelPath(path)

    fun setRemoteEnabled(enabled: Boolean) = settings.setRemoteEnabled(enabled)

    fun startWebServer(port: Int, treeUri: Uri?) {
        viewModelScope.launch {
            _extensionBusy.value = "Starting web server…"
            try {
                val url = withContext(Dispatchers.IO) {
                    val site = if (treeUri == null) ensureSampleSite() else null
                    container.lanWebServer.start(port, treeUri, site)
                }
                _webServerUrl.value = url
                _webServerRunning.value = true
                _uiMessages.tryEmit("Serving at $url (same Wi-Fi only).")
            } catch (error: Exception) {
                _webServerRunning.value = false
                _webServerUrl.value = null
                _uiMessages.tryEmit("Web server failed: ${error.message}")
            } finally {
                _extensionBusy.value = null
            }
        }
    }

    fun stopWebServer() {
        container.lanWebServer.stop()
        _webServerRunning.value = false
        _webServerUrl.value = null
        _uiMessages.tryEmit("Web server stopped.")
    }

    private fun ensureSampleSite(): File {
        val directory = File(app.filesDir, "sites").apply { mkdirs() }
        val index = File(directory, "index.html")
        if (!index.exists()) {
            index.writeText(
                """
                <!doctype html>
                <html><head><meta name="viewport" content="width=device-width">
                <title>LocalWarmEdge preview</title>
                <style>
                body{font-family:system-ui;background:#10151d;color:#f8fafc;padding:32px;line-height:1.55}
                h1{color:#ff9a5c}code{background:#1b2431;padding:2px 6px;border-radius:6px}
                </style></head><body>
                <h1>It works.</h1>
                <p>This page is served from your phone over the local network by
                <b>LocalWarmEdge</b>.</p>
                <p>Replace <code>filesDir/sites/index.html</code> or choose another folder in
                Tools to share your own site.</p>
                </body></html>
                """.trimIndent(),
                Charsets.UTF_8,
            )
        }
        return directory
    }

    fun executePendingDeviceAction() {
        val action = _pendingDeviceAction.value ?: return
        val launched = DeviceActionParser.execute(app, action)
        _pendingDeviceAction.value = null
        _uiMessages.tryEmit(
            if (launched) "Action launched." else "This action could not be launched.",
        )
    }

    fun dismissPendingDeviceAction() {
        _pendingDeviceAction.value = null
    }

    fun clearChat() {
        val profile = activeProfile.value ?: return
        _streaming.value = null
        client.clearChat(profile.id)
    }

    fun warmToggle() {
        when (warm.value.phase) {
            WarmPhase.READY, WarmPhase.LOADING -> client.unload(manual = true)
            WarmPhase.IDLE, WarmPhase.ERROR -> {
                val profile = activeProfile.value ?: return
                val path = profile.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                if (container.modelStorage.findModel(path) == null) {
                    _uiMessages.tryEmit("Import and select a .litertlm model first.")
                    return
                }
                settings.setManualCold(false)
                client.prewarm(profile.id)
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) { imageStore.import(uri) }
                _pendingImagePath.value = path
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Could not attach the image.")
            }
        }
    }

    fun clearPendingImage() {
        _pendingImagePath.value = null
    }

    fun saveProfile(profile: PreloadedChat, onSaved: () -> Unit = {}) {
        if (profile.title.isBlank()) {
            _uiMessages.tryEmit("Give the preloaded chat a title.")
            return
        }
        viewModelScope.launch {
            val id = container.preloadedChatRepository.save(
                profile.copy(updatedAt = System.currentTimeMillis()),
            )
            if (settings.activeProfileIdValue() <= 0L) settings.setActiveProfileId(id)
            settings.setManualCold(false)
            WidgetUpdater.updateAll(app)
            if (profile.boundFolderUri != null) {
                DocumentIndexScheduler.indexNow(app, profile.boundFolderUri)
            }
            if (settings.warmOnEnterValue() && activeProfile.value?.id == id) {
                val path = profile.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                if (container.modelStorage.findModel(path) != null) client.prewarm(id)
            }
            onSaved()
            _uiMessages.tryEmit("Saved \"${profile.title}\".")
        }
    }

    fun togglePinned(profile: PreloadedChat) {
        viewModelScope.launch {
            val nextOrder = if (profile.isPinned) {
                profile.sortOrder
            } else {
                (profiles.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
            }
            container.preloadedChatRepository.save(
                profile.copy(isPinned = !profile.isPinned, sortOrder = nextOrder),
            )
            WidgetUpdater.updateAll(app)
        }
    }

    fun deleteProfile(profile: PreloadedChat) {
        viewModelScope.launch {
            if (activeProfile.value?.id == profile.id) {
                client.clearChat(profile.id)
            }
            container.chatRepository.clear(profile.id)
            container.preloadedChatRepository.delete(profile.id)
            val remaining = container.preloadedChatRepository.first()
            if (activeProfile.value?.id == profile.id && remaining != null) {
                settings.setActiveProfileId(remaining.id)
            }
            WidgetUpdater.updateAll(app)
            _uiMessages.tryEmit("Deleted \"${profile.title}\".")
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _importingModel.value = true
            _importProgress.value = null
            try {
                val imported = withContext(Dispatchers.IO) {
                    container.modelStorage.importFromUri(uri) { copied, total ->
                        if (total > 0L) {
                            _importProgress.value = copied.toFloat() / total.toFloat()
                        }
                    }
                }
                refreshModels()
                if (settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(imported.file.absolutePath)
                }
                _uiMessages.tryEmit("Imported ${imported.displayName}.")
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Model import failed.")
            } finally {
                _importingModel.value = false
                _importProgress.value = null
            }
        }
    }

    fun scanGalleryModels() {
        if (_galleryScanning.value) return
        _galleryScanning.value = true
        viewModelScope.launch {
            try {
                val installed = withContext(Dispatchers.IO) {
                    GalleryImport.isInstalled(app)
                }
                val found = withContext(Dispatchers.IO) {
                    runCatching { GalleryImport.scan() }.getOrDefault(emptyList())
                }
                _galleryInstalled.value = installed
                _galleryModels.value = found.map {
                    GalleryModelUi(
                        path = it.file.absolutePath,
                        name = it.displayName,
                        sizeLabel = ModelStorage.formatBytes(it.sizeBytes),
                        sizeBytes = it.sizeBytes,
                    )
                }
            } finally {
                _galleryScanning.value = false
            }
        }
    }

    fun importGalleryModel(model: GalleryModelUi) {
        viewModelScope.launch {
            _importingModel.value = true
            _importProgress.value = null
            try {
                val source = File(model.path)
                val imported = withContext(Dispatchers.IO) {
                    container.modelStorage.importFromFile(source) { copied, total ->
                        if (total > 0L) {
                            _importProgress.value = copied.toFloat() / total.toFloat()
                        }
                    }
                }
                refreshModels()
                if (settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(imported.file.absolutePath)
                }
                _galleryModels.value = _galleryModels.value.filterNot { it.path == model.path }
                _uiMessages.tryEmit("Imported ${imported.displayName} from Gallery.")
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Gallery model import failed.")
            } finally {
                _importingModel.value = false
                _importProgress.value = null
            }
        }
    }

    fun selectModel(model: LocalModelUi) {
        settings.setActiveModelPath(model.path)
        settings.setManualCold(false)
        val profile = activeProfile.value ?: return
        if (!settings.warmOnEnterValue()) return
        viewModelScope.launch {
            if (container.modelStorage.findModel(model.path) != null) {
                client.prewarm(profile.id)
            }
        }
    }

    fun deleteModel(model: LocalModelUi) {
        viewModelScope.launch {
            if (settings.activeModelPathValue() == model.path) {
                settings.setActiveModelPath(null)
                client.unload(manual = false)
            }
            val deleted = withContext(Dispatchers.IO) {
                container.modelStorage.deleteModel(model.path)
            }
            refreshModels()
            _uiMessages.tryEmit(
                if (deleted) "Deleted ${model.name}." else "Could not delete that model.",
            )
        }
    }

    fun setWarmTtl(ttl: WarmTtl) {
        settings.setWarmTtl(ttl)
        client.rescheduleWarmTtl()
    }

    fun setPrewarmOnUnlock(enabled: Boolean) = settings.setPrewarmOnUnlock(enabled)

    fun setPrewarmOnBoot(enabled: Boolean) = settings.setPrewarmOnBoot(enabled)

    fun setWarmOnEnter(enabled: Boolean) = settings.setWarmOnEnter(enabled)

    fun setUnloadOnChatClose(enabled: Boolean) = settings.setUnloadOnChatClose(enabled)

    fun setWarmOnInput(enabled: Boolean) = settings.setWarmOnInput(enabled)

    fun setShareChatHistory(enabled: Boolean) {
        settings.setShareChatHistory(enabled)
        settings.setManualCold(false)
        val profile = activeProfile.value
        if (settings.warmOnEnterValue() && profile != null) {
            viewModelScope.launch {
                val path = profile.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                if (container.modelStorage.findModel(path) != null) {
                    client.prewarm(profile.id)
                }
            }
        }
        _uiMessages.tryEmit(
            if (enabled) {
                "New conversations will include recent context from your other chats."
            } else {
                "Cross-chat context disabled."
            },
        )
    }

    fun setDocumentFolder(uri: Uri) {
        settings.setDocumentFolderUri(uri.toString())
        DocumentIndexScheduler.indexNow(app, uri.toString())
        _uiMessages.tryEmit("Folder saved. Indexing started.")
    }

    fun clearDocumentFolder() {
        settings.setDocumentFolderUri(null)
        _uiMessages.tryEmit("Global document folder removed. Chats keep their bound folders.")
    }

    fun indexNow() {
        DocumentIndexScheduler.indexNow(app)
        _uiMessages.tryEmit("Indexing local documents…")
    }

    fun saveHuggingFaceToken(token: String) {
        if (token.isBlank()) {
            _uiMessages.tryEmit("Paste a token first.")
            return
        }
        container.secureTokenStore.saveToken(token)
        val stored = container.secureTokenStore.hasToken()
        _hasToken.value = stored
        _uiMessages.tryEmit(
            if (stored) "Token stored in EncryptedSharedPreferences."
            else "This device could not create secure token storage.",
        )
    }

    fun clearHuggingFaceToken() {
        container.secureTokenStore.clearToken()
        _hasToken.value = false
        _uiMessages.tryEmit("Hugging Face token removed.")
    }

    fun showMessage(message: String) {
        if (message.isNotBlank()) _uiMessages.tryEmit(message)
    }

    fun startDownload(url: String) {
        val validated = try {
            HuggingFaceUrl.validate(url)
        } catch (error: IllegalArgumentException) {
            _uiMessages.tryEmit(error.message ?: "Invalid download URL.")
            return
        }
        _dismissedDownloadError.value = null
        ModelDownloadScheduler.start(app, validated)
        _uiMessages.tryEmit("Download started. Progress appears here and in the notification.")
    }

    fun dismissDownloadError() {
        _dismissedDownloadError.value = downloadUi.value.error
    }

    fun downloadCatalogModel(model: CatalogModel) {
        if (model.requiresToken && !_hasToken.value) {
            _uiMessages.tryEmit(
                "Add a Hugging Face token in Settings before downloading ${model.name}.",
            )
            return
        }
        _dismissedDownloadError.value = null
        ModelDownloadScheduler.start(app, model.downloadUrl, model.fileName)
        _uiMessages.tryEmit(
            "Downloading ${model.name}. Progress appears here and in the notification.",
        )
    }

    private suspend fun observeWarmEvents() {
        client.events.collect { event ->
            val current = _streaming.value
            when (event) {
                is WarmEvent.Started -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            started = true,
                            sourceCount = event.sourceCount,
                        )
                    }
                }
                is WarmEvent.Token -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            text = event.text,
                            thinking = event.thinking,
                            started = true,
                            status = null,
                        )
                    }
                }
                is WarmEvent.Notice -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(status = event.message)
                    }
                }
                is WarmEvent.DeviceActionProposed -> {
                    _pendingDeviceAction.value = DeviceAction(
                        type = event.type,
                        value = event.value,
                        label = event.label,
                        args = event.args,
                    )
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(status = "Device action ready")
                    }
                }
                is WarmEvent.Completed -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            text = event.text,
                            thinking = event.thinking,
                            started = true,
                            status = null,
                        )
                        finishStreamingAfterCommit(event.requestId)
                    }
                }
                is WarmEvent.Cancelled -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = null
                        _uiMessages.tryEmit("Generation stopped.")
                    }
                }
                is WarmEvent.Failed -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = null
                        _uiMessages.tryEmit(event.message)
                    }
                }
            }
        }
    }

    private fun finishStreamingAfterCommit(requestId: String) {
        viewModelScope.launch {
            delay(220)
            if (_streaming.value?.requestId == requestId) {
                _streaming.value = null
            }
        }
    }

    private fun refreshModels() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { container.modelStorage.listModels() }
            _models.value = list.map {
                LocalModelUi(
                    path = it.file.absolutePath,
                    name = it.displayName,
                    sizeLabel = ModelStorage.formatBytes(it.sizeBytes),
                    sizeBytes = it.sizeBytes,
                )
            }
            val active = settings.activeModelPathValue()
            if (active != null && list.none { it.file.absolutePath == active }) {
                settings.setActiveModelPath(null)
            }
            if (settings.activeModelPathValue() == null && list.isNotEmpty()) {
                settings.setActiveModelPath(list.first().file.absolutePath)
            }
        }
    }

    private fun WorkInfo?.toIndexUi(): IndexUi {
        if (this == null) return IndexUi()
        return when (state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> IndexUi(
                running = true,
                text = progress.getString(DocumentIndexWorker.KEY_PROGRESS_TEXT)
                    ?: "Preparing local index…",
            )
            WorkInfo.State.SUCCEEDED -> IndexUi(
                running = false,
                summary = outputData.getString(DocumentIndexWorker.KEY_SUMMARY),
            )
            WorkInfo.State.FAILED -> IndexUi(
                running = false,
                summary = outputData.getString(DocumentIndexWorker.KEY_SUMMARY)
                    ?: "Indexing failed.",
            )
            else -> IndexUi()
        }
    }

    private fun WorkInfo?.toDownloadUi(): DownloadUi {
        if (this == null) return DownloadUi()
        return when (state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> DownloadUi(
                running = true,
                progress = progress.getInt(ModelDownloadWorker.KEY_PROGRESS, -1),
                message = "Downloading .litertlm model…",
            )
            WorkInfo.State.SUCCEEDED -> DownloadUi(
                running = false,
                progress = 100,
                message = "Downloaded ${outputData.getString(ModelDownloadWorker.KEY_NAME) ?: "model"}.",
            )
            WorkInfo.State.FAILED -> DownloadUi(
                running = false,
                error = outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Download failed.",
            )
            else -> DownloadUi()
        }
    }

    class Factory(private val app: LocalWarmEdgeApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                "Unknown ViewModel: ${modelClass.name}"
            }
            return MainViewModel(app) as T
        }
    }
}
