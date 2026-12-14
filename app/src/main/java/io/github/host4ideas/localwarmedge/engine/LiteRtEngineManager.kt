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
package io.github.host4ideas.localwarmedge.engine

import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thread-safe owner of the single LiteRT-LM [Engine] and its pre-filled [Conversation].
 *
 * Hard invariants enforced here:
 * - Engine creation, initialization, conversation creation, generation, cancellation and close
 *   all execute on the exact same single-thread executor supplied by [AiWarmService].
 * - `close()` is guarded by an [AtomicBoolean] per native object, so repeated shutdown paths can
 *   never throw `IllegalStateException` or double-free native memory.
 * - The system prompt is prefilled into the KV cache (`prefillPrefaceOnInit = true`) so the first
 *   user token starts from a genuinely warm conversation.
 */
class LiteRtEngineManager(
    executor: ExecutorService,
    private val cacheRoot: File,
) {
    private val engineDispatcher = executor.asCoroutineDispatcher()
    private val mainExecutor = executor

    private val _status = MutableStateFlow(EngineStatus())
    val status: StateFlow<EngineStatus> = _status.asStateFlow()

    private var engine: Engine? = null
    private var engineCloseGuard: AtomicBoolean? = null
    private var conversation: Conversation? = null
    private var conversationCloseGuard: AtomicBoolean? = null
    private var loadedProfile: EngineProfile? = null
    private var loadedModelPath: String? = null
    private var loadedBackend: InferenceBackend? = null
    private var loadedVision: Boolean = false
    private val generating = AtomicBoolean(false)

    suspend fun prewarm(profile: EngineProfile): Result<Unit> = withContext(engineDispatcher) {
        try {
            prewarmOnExecutor(profile)
            Result.success(Unit)
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            Log.e(TAG, "Could not pre-warm the engine.", error)
            // A pre-warm tap must not tear down a conversation that is actively generating.
            if (!generating.get()) {
                closeAllOnExecutor()
                _status.value = EngineStatus(
                    phase = EnginePhase.ERROR,
                    profileId = profile.id,
                    profileTitle = profile.title,
                    modelName = File(profile.modelPath).name,
                    message = humanReadable(error),
                )
            }
            Result.failure(error)
        }
    }

    /**
     * Recreates only the conversation, preserving the loaded engine while re-evaluating the system
     * prompt into a fresh KV cache. Used by "New chat" so the next turn is still warm.
     */
    suspend fun resetConversation(): Result<Unit> = withContext(engineDispatcher) {
        if (generating.get()) {
            return@withContext Result.failure(
                IllegalStateException("Wait for the current response to finish or stop it first."),
            )
        }
        val profile = loadedProfile
            ?: return@withContext Result.failure(IllegalStateException("No warm conversation is loaded."))
        try {
            closeConversationOnExecutor()
            createConversationOnExecutor(profile)
            _status.value = statusFor(profile, EnginePhase.READY)
            Result.success(Unit)
        } catch (error: Throwable) {
            Log.e(TAG, "Could not reset the warm conversation.", error)
            closeAllOnExecutor()
            _status.value = EngineStatus(
                phase = EnginePhase.ERROR,
                profileId = profile.id,
                profileTitle = profile.title,
                modelName = File(profile.modelPath).name,
                message = humanReadable(error),
            )
            Result.failure(error)
        }
    }

    fun streamPrompt(prompt: String): Flow<EngineChunk> =
        streamContents(Contents.of(prompt))

    /** Convenience API for callers that only need text deltas. */
    fun streamText(prompt: String): Flow<String> =
        streamPrompt(prompt)
            .filterNot { it.isFinal }
            .map { it.text }
            .filter { it.isNotEmpty() }

    /**
     * Streams a multimodal [Contents] through the pre-warmed conversation. Collection and the
     * native call happen on the engine executor; cancellation posts `cancelProcess()` back onto
     * the same executor.
     */
    fun streamContents(contents: Contents): Flow<EngineChunk> = channelFlow {
        val nativeFinished = AtomicBoolean(false)
        val job = launch(engineDispatcher) {
            if (!generating.compareAndSet(false, true)) {
                close(IllegalStateException("Another response is already streaming."))
                return@launch
            }
            try {
                val activeConversation = conversation?.takeIf { it.isAlive }
                    ?: throw IllegalStateException("No warm conversation is loaded.")
                activeConversation.sendMessageAsync(contents).collect { message ->
                    val text = message.contents.contents
                        .filterIsInstance<Content.Text>()
                        .joinToString(separator = "") { it.text }
                    val thinking = message.channels.entries
                        .firstOrNull { it.key in THINKING_CHANNEL_NAMES }
                        ?.value
                        ?: message.channels.values.firstOrNull { it.isNotBlank() }
                    if (text.isNotEmpty() || !thinking.isNullOrEmpty()) {
                        send(EngineChunk(text = text, thinking = thinking))
                    }
                }
                nativeFinished.set(true)
                send(EngineChunk(text = "", thinking = null, isFinal = true))
                close()
            } catch (error: Throwable) {
                if (error is kotlinx.coroutines.CancellationException) {
                    nativeFinished.set(true)
                }
                close(error)
            } finally {
                generating.set(false)
            }
        }
        awaitClose {
            if (!nativeFinished.get()) {
                mainExecutor.execute {
                    runCatching { conversation?.cancelProcess() }
                }
            }
        }
    }

    suspend fun cancelGeneration() = withContext(engineDispatcher) {
        runCatching { conversation?.cancelProcess() }
        Unit
    }

    suspend fun unload() {
        withContext(engineDispatcher) {
            if (generating.get()) {
                runCatching { conversation?.cancelProcess() }
            }
            closeAllOnExecutor()
            _status.value = EngineStatus()
        }
    }

    suspend fun shutdown() {
        withContext(engineDispatcher) {
            runCatching { conversation?.cancelProcess() }
            closeAllOnExecutor()
        }
    }

    private fun prewarmOnExecutor(profile: EngineProfile) {
        if (generating.get()) {
            throw IllegalStateException("Cannot switch warm chats while a response is streaming.")
        }
        val modelFile = File(profile.modelPath)
        if (!modelFile.isFile || !modelFile.canRead() || modelFile.length() <= 0L) {
            throw IOException("Model file not found. Import it again in Models.")
        }

        val sameWarmSession = loadedProfile == profile &&
            loadedModelPath == modelFile.absolutePath &&
            loadedBackend == profile.backend &&
            loadedVision == profile.supportsVision &&
            engine?.isInitialized() == true &&
            conversation?.isAlive == true
        if (sameWarmSession) {
            _status.value = statusFor(profile, EnginePhase.READY)
            return
        }

        _status.value = statusFor(profile, EnginePhase.LOADING)

        val needsNewEngine = engine?.isInitialized() != true ||
            loadedModelPath != modelFile.absolutePath ||
            loadedBackend != profile.backend ||
            loadedVision != profile.supportsVision

        closeConversationOnExecutor()
        if (needsNewEngine) {
            closeEngineOnExecutor()
            val backend = when (profile.backend) {
                InferenceBackend.GPU -> Backend.GPU()
                InferenceBackend.CPU -> Backend.CPU(
                    threadCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 6),
                )
            }
            val config = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = backend,
                visionBackend = if (profile.supportsVision) Backend.GPU() else null,
                cacheDir = cacheRoot.apply { mkdirs() }.absolutePath,
            )
            val newEngine = Engine(config)
            try {
                newEngine.initialize()
            } catch (error: Throwable) {
                runCatching { newEngine.close() }
                throw error
            }
            engine = newEngine
            engineCloseGuard = AtomicBoolean(false)
            loadedModelPath = modelFile.absolutePath
            loadedBackend = profile.backend
            loadedVision = profile.supportsVision
        }

        createConversationOnExecutor(profile)
        _status.value = statusFor(profile, EnginePhase.READY)
    }

    private fun createConversationOnExecutor(profile: EngineProfile) {
        val activeEngine = engine?.takeIf { it.isInitialized() }
            ?: throw IllegalStateException("Engine is not initialized.")
        val thinking = if (profile.thinkingTokenBudget > 0) {
            ThinkingConfig(
                enableThinking = true,
                thinkingTokenBudget = profile.thinkingTokenBudget,
            )
        } else {
            ThinkingConfig(enableThinking = false)
        }
        val combinedSystemPrompt = listOfNotNull(
            profile.systemPrompt.takeIf { it.isNotBlank() },
            profile.sharedContext?.takeIf { it.isNotBlank() },
        ).joinToString("\n\n")
        val config = ConversationConfig(
            systemInstruction = combinedSystemPrompt
                .takeIf { it.isNotBlank() }
                ?.let { Contents.of(it) },
            prefillPrefaceOnInit = true,
            thinkingConfig = thinking,
        )
        val newConversation = activeEngine.createConversation(config)
        conversation = newConversation
        conversationCloseGuard = AtomicBoolean(false)
        loadedProfile = profile
    }

    private fun closeConversationOnExecutor() {
        val active = conversation ?: return
        conversation = null
        val guard = conversationCloseGuard
        conversationCloseGuard = null
        if (guard == null || guard.compareAndSet(false, true)) {
            runCatching { active.close() }
                .onFailure { Log.w(TAG, "Conversation close failed.", it) }
        }
    }

    private fun closeEngineOnExecutor() {
        val active = engine ?: return
        engine = null
        val guard = engineCloseGuard
        engineCloseGuard = null
        if (guard == null || guard.compareAndSet(false, true)) {
            runCatching { active.close() }
                .onFailure { Log.w(TAG, "Engine close failed.", it) }
        }
        loadedModelPath = null
        loadedBackend = null
        loadedVision = false
    }

    private fun closeAllOnExecutor() {
        closeConversationOnExecutor()
        closeEngineOnExecutor()
        loadedProfile = null
    }

    private fun statusFor(profile: EngineProfile, phase: EnginePhase): EngineStatus =
        EngineStatus(
            phase = phase,
            profileId = profile.id,
            profileTitle = profile.title,
            modelName = File(profile.modelPath).name,
            message = null,
        )

    private fun humanReadable(error: Throwable): String {
        val raw = error.message?.trim().orEmpty()
        return raw.ifBlank { "The model could not be loaded on this device." }
    }

    private companion object {
        const val TAG = "LiteRtEngineManager"
        val THINKING_CHANNEL_NAMES = setOf("thinking", "thought", "reasoning", "analysis")
    }
}
