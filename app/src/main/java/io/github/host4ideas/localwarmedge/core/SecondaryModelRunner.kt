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
package io.github.host4ideas.localwarmedge.core

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

data class LocalModelRun(
    val modelName: String,
    val text: String,
    val elapsedMs: Long,
)

/**
 * Runs a one-shot prompt on a model separate from the warm primary chat. Each run gets its own
 * engine, executor, cache directory and conversation; nothing shares native state with
 * [io.github.host4ideas.localwarmedge.service.AiWarmService].
 *
 * Parallel calls are opt-in and bounded by the caller. Loading two engines is memory-heavy, so the
 * UI defaults to two slots and the orchestrator can fall back to sequential execution.
 */
class SecondaryModelRunner(context: Context) {
    private val appContext = context.applicationContext

    suspend fun run(
        modelPath: String,
        backend: InferenceBackend,
        prompt: String,
        systemPrompt: String? = null,
        timeoutMs: Long = 120_000L,
        maxOutputTokens: Int? = null,
    ): LocalModelRun = withContext(Dispatchers.IO) {
        val modelFile = File(modelPath)
        require(modelFile.isFile && modelFile.canRead()) { "The selected model file is missing." }
        require(prompt.isNotBlank()) { "The prompt is empty." }
        val started = System.currentTimeMillis()
        val cache = File(appContext.cacheDir, "secondary-${UUID.randomUUID()}")
        cache.mkdirs()
        var engine: Engine? = null
        try {
            withTimeout(timeoutMs) {
                val engineConfig = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = when (backend) {
                        InferenceBackend.GPU -> Backend.GPU()
                        InferenceBackend.CPU -> Backend.CPU(
                            threadCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
                        )
                    },
                    cacheDir = cache.absolutePath,
                )
                val newEngine = Engine(engineConfig)
                engine = newEngine
                newEngine.initialize()
                newEngine.createConversation(
                    ConversationConfig(
                        systemInstruction = systemPrompt
                            ?.takeIf { it.isNotBlank() }
                            ?.let { Contents.of(it) },
                        prefillPrefaceOnInit = false,
                        maxOutputToken = maxOutputTokens,
                    ),
                ).use { conversation ->
                    val message = conversation.sendMessage(prompt)
                    val text = message.contents.contents
                        .filterIsInstance<Content.Text>()
                        .joinToString(separator = "") { it.text }
                        .trim()
                    LocalModelRun(
                        modelName = modelFile.name,
                        text = text.ifBlank { "The model returned an empty response." },
                        elapsedMs = System.currentTimeMillis() - started,
                    )
                }
            }
        } finally {
            runCatching { engine?.close() }
            cache.deleteRecursively()
        }
    }

    suspend fun runParallel(
        modelPath: String,
        backend: InferenceBackend,
        tasks: List<String>,
        maxConcurrency: Int = 2,
        systemPrompt: String? = null,
        timeoutMs: Long = 120_000L,
        maxOutputTokens: Int? = null,
    ): List<LocalModelRun> {
        val unique = tasks.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_TASKS)
        require(unique.isNotEmpty()) { "Give at least one task." }
        val limit = maxConcurrency.coerceIn(1, 3)
        return coroutineScope {
            unique.chunked(limit).flatMap { batch ->
                batch.map { task ->
                    async(Dispatchers.IO) {
                        run(
                            modelPath = modelPath,
                            backend = backend,
                            prompt = task,
                            systemPrompt = systemPrompt,
                            timeoutMs = timeoutMs,
                            maxOutputTokens = maxOutputTokens,
                        )
                    }
                }.awaitAll()
            }
        }
    }

    private companion object {
        const val MAX_TASKS = 4
    }
}
