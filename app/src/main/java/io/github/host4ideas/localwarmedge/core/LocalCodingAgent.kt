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
package io.github.host4ideas.localwarmedge.core

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Runs the `/code` agent loop entirely on the selected on-device model. The engine is loaded once
 * per task and the same conversation carries the task, every command result and the final summary.
 *
 * The agent prefers no remote endpoint. Callers should unload any warm chat engine first so a
 * single model fits in RAM.
 */
class LocalCodingAgent(
    context: Context,
    private val terminal: TerminalRunner,
    private val shizukuInstalled: Boolean = false,
) {
    private val appContext = context.applicationContext

    suspend fun run(
        modelPath: String,
        backend: InferenceBackend,
        task: String,
        project: TerminalProject,
        onEvent: (CodingEvent) -> Unit,
    ): CodingResult = withContext(Dispatchers.IO) {
        val modelFile = File(modelPath)
        require(modelFile.isFile && modelFile.canRead()) { "The selected model file is missing." }
        require(task.isNotBlank()) { "The coding task is empty." }
        val cache = File(appContext.cacheDir, "coding-${UUID.randomUUID()}")
        cache.mkdirs()
        var engine: Engine? = null
        try {
            onEvent(CodingEvent.Notice("Loading ${modelFile.name} for local coding…"))
            val config = EngineConfig(
                modelPath = modelFile.absolutePath,
                backend = when (backend) {
                    InferenceBackend.GPU -> Backend.GPU()
                    InferenceBackend.CPU -> Backend.CPU(
                        threadCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
                    )
                },
                cacheDir = cache.absolutePath,
            )
            val newEngine = Engine(config)
            engine = newEngine
            newEngine.initialize()
            onEvent(CodingEvent.Notice("Model ready. Planning the first command…"))
            newEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(
                        CodingProtocol.localSystemPrompt(project, shizukuInstalled),
                    ),
                    prefillPrefaceOnInit = false,
                    maxOutputToken = MAX_OUTPUT_TOKENS,
                ),
            ).use { conversation ->
                // A blocking native generation cannot observe coroutine cancellation by itself;
                // cancel the native process as soon as the /code job is cancelled.
                currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                    if (cause is CancellationException) {
                        runCatching { conversation.cancelProcess() }
                    }
                }
                val steps = mutableListOf<CodingStep>()
                var prompt = CodingProtocol.localTaskMessage(task, project)
                repeat(CodingProtocol.MAX_STEPS) { round ->
                    currentCoroutineContext().ensureActive()
                    var reply = ask(conversation, prompt)
                    var command = CodingProtocol.parseCommand(reply)
                    if (command == null && round == 0) {
                        // Small models sometimes answer instead of acting; ask once for a command.
                        reply = ask(
                            conversation,
                            "You have not inspected the project yet. Reply with exactly one " +
                                "line: ${CodingProtocol.RUN_MARKER} <command>, for example " +
                                "${CodingProtocol.RUN_MARKER} ls -la",
                        )
                        command = CodingProtocol.parseCommand(reply)
                    }
                    if (command == null) {
                        return@withContext CodingResult(
                            finalText = reply.ifBlank { "The local model returned no text." },
                            steps = steps,
                        )
                    }
                    onEvent(CodingEvent.Command(command))
                    val result = terminal.run(project, command)
                    onEvent(
                        CodingEvent.Output(
                            exitCode = result.exitCode,
                            output = result.output.take(1_500),
                            error = result.error,
                        ),
                    )
                    steps += CodingStep(
                        command = command,
                        exitCode = result.exitCode,
                        output = result.output.take(4_000),
                        error = result.error,
                    )
                    prompt = buildString {
                        appendLine(
                            CodingProtocol.resultMessage(
                                result.copy(output = result.output.take(LOCAL_OUTPUT_CHARS)),
                            ),
                        )
                        appendLine()
                        if (round == CodingProtocol.MAX_STEPS - 1) {
                            append(
                                "Do not run another command. Summarize what was done and " +
                                    "what remains.",
                            )
                        } else {
                            append("Continue with the next single command or a final summary.")
                        }
                    }
                }
                val final = ask(
                    conversation,
                    "Do not run another command. Summarize what was done and what remains.",
                )
                CodingResult(
                    finalText = final.ifBlank { "The local model stopped at the command limit." },
                    steps = steps,
                )
            }
        } finally {
            runCatching { engine?.close() }
            cache.deleteRecursively()
        }
    }

    private fun ask(conversation: Conversation, prompt: String): String {
        val message = conversation.sendMessage(prompt)
        return message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString(separator = "") { it.text }
            .trim()
    }

    private companion object {
        const val MAX_OUTPUT_TOKENS = 512
        const val LOCAL_OUTPUT_CHARS = 4_000
    }
}
