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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface CodingEvent {
    data class Command(val command: String) : CodingEvent
    data class Output(val exitCode: Int?, val output: String, val error: String?) : CodingEvent
    data class Notice(val message: String) : CodingEvent
}

data class CodingStep(
    val command: String,
    val exitCode: Int?,
    val output: String,
    val error: String?,
)

data class CodingResult(
    val finalText: String,
    val steps: List<CodingStep>,
)

object CodingProtocol {
    const val RUN_MARKER = "[[RUN]]"
    const val MAX_STEPS = 6

    /**
     * Full harness prompt for remote endpoints. The protocol, Termux environment, server
     * guidance and optional Shizuku escalation all come from [CodeHarness].
     */
    fun systemPrompt(project: TerminalProject, shizukuInstalled: Boolean = false): String =
        CodeHarness.systemPrompt(
            CodeHarnessContext(
                project = project,
                localModel = false,
                shizukuInstalled = shizukuInstalled,
            ),
        )

    /**
     * Compact prompt for the on-device model. Small local models need the protocol first and a
     * shorter environment contract than remote endpoints; [CodeHarness] keeps both in sync.
     */
    fun localSystemPrompt(project: TerminalProject, shizukuInstalled: Boolean = false): String =
        CodeHarness.systemPrompt(
            CodeHarnessContext(
                project = project,
                localModel = true,
                shizukuInstalled = shizukuInstalled,
            ),
        )

    fun localTaskMessage(task: String, project: TerminalProject): String = buildString {
        appendLine("Task: ${task.trim()}")
        appendLine("Project directory: ${project.path}")
        appendLine()
        append("Start by inspecting the project. Reply with one $RUN_MARKER line or a final summary.")
    }

    fun parseCommand(text: String): String? {
        val lines = text.lines().map { it.trim().trimStart('-', '*', '>').trim() }
        val index = lines.indexOfFirst { it.startsWith(RUN_MARKER, ignoreCase = true) }
        if (index < 0) return null
        val inline = lines[index].substring(RUN_MARKER.length).trim()
        val command = inline.ifBlank {
            lines.drop(index + 1).firstOrNull { it.isNotBlank() }.orEmpty()
        }
        return command.trim()
            .removePrefix("**")
            .trim()
            .removeSurrounding("`")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    fun resultMessage(result: TerminalRunResult): String = buildString {
        if (result.error != null) {
            appendLine("Command error: ${result.error}")
        }
        appendLine("Exit code: ${result.exitCode ?: "unknown"}")
        appendLine("Output:")
        appendLine(result.output.take(20_000).ifBlank { "(no output)" })
    }.trim()
}

/**
 * Model → one shell command → Termux → result → model. This is deliberately a small bounded loop,
 * not an unrestricted shell bridge.
 */
class CodingAgent(
    private val remote: RemoteChatClient,
    private val terminal: TerminalRunner,
    private val shizukuInstalled: Boolean = false,
) {
    suspend fun run(
        endpoint: RemoteEndpoint,
        token: String?,
        task: String,
        project: TerminalProject,
        onEvent: (CodingEvent) -> Unit,
    ): CodingResult = withContext(Dispatchers.IO) {
        val system = CodingProtocol.systemPrompt(project, shizukuInstalled)
        val turns = mutableListOf(
            RemoteTurn(
                role = "user",
                content = buildString {
                    appendLine(task.trim())
                    appendLine()
                    append("Project directory: ${project.path}")
                },
            ),
        )
        val steps = mutableListOf<CodingStep>()
        repeat(CodingProtocol.MAX_STEPS) { round ->
            val reply = remote.complete(endpoint, token, system, turns)
            val command = CodingProtocol.parseCommand(reply)
            if (command == null) {
                return@withContext CodingResult(
                    finalText = reply.trim().ifBlank { "The agent finished." },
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
            turns += RemoteTurn(role = "assistant", content = reply)
            turns += RemoteTurn(
                role = "user",
                content = CodingProtocol.resultMessage(result) +
                    "\n\nContinue. If the task is complete, reply with a summary and no marker.",
            )
            if (round == CodingProtocol.MAX_STEPS - 1) {
                onEvent(CodingEvent.Notice("Command limit reached; requesting a final summary."))
            }
        }
        val final = remote.complete(
            endpoint = endpoint,
            token = token,
            systemPrompt = system,
            turns = turns + RemoteTurn(
                role = "user",
                content = "Do not run another command. Summarize what was done and what remains.",
            ),
        )
        CodingResult(
            finalText = final.trim().ifBlank { "The agent stopped at the command limit." },
            steps = steps,
        )
    }
}
