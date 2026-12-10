/*
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge.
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

    fun systemPrompt(project: TerminalProject): String = buildString {
        appendLine("You are a coding agent running on an Android phone through LocalWarmEdge.")
        appendLine("You have user-approved shell access to this project:")
        appendLine(project.path)
        appendLine()
        appendLine("To run one shell command, reply with exactly one line:")
        appendLine("$RUN_MARKER <command>")
        appendLine("The app executes it in the project directory and sends you stdout, stderr and")
        appendLine("the exit code. You may create or edit files with shell redirection and heredocs.")
        appendLine()
        appendLine("Rules:")
        appendLine("- One command per reply, and nothing else on that line.")
        appendLine("- Stay inside the project directory. Do not use sudo, su, pm uninstall, dd to block")
        appendLine("  devices, mkfs, reboot or mount.")
        appendLine("- Keep commands short and deterministic. Prefer tests you can inspect.")
        appendLine("- When the task is complete, reply normally with a concise summary and no marker.")
    }

    /**
     * Prompt for the on-device model. Small local models need a more explicit contract than the
     * remote endpoint prompt: one fresh shell per command, a single marker line, and no questions.
     */
    fun localSystemPrompt(project: TerminalProject): String = buildString {
        appendLine("You are an autonomous coding agent running entirely on this Android phone.")
        appendLine("Your working project directory is:")
        appendLine(project.path)
        appendLine()
        appendLine("To run one shell command, write exactly one line and nothing else:")
        appendLine("$RUN_MARKER <command>")
        appendLine("The app runs that command in the project directory and replies with stdout,")
        appendLine("stderr and the exit code. Then decide the next single command, or finish.")
        appendLine()
        appendLine("Example reply:")
        appendLine("$RUN_MARKER ls -la")
        appendLine()
        appendLine("Rules:")
        appendLine("- Each command starts in a fresh shell. Use && or cd in the same command.")
        appendLine("- Inspect before editing: ls, cat, sed -n, grep -R, git status.")
        appendLine("- Use non-interactive flags (for example -y, --yes, -q).")
        appendLine("- Never use sudo, su, pm uninstall, dd to block devices, mkfs, reboot or mount.")
        appendLine("- Never ask a question. If something is unclear, inspect the project first.")
        appendLine("- Output only one $RUN_MARKER line per reply, or a final summary without it.")
        appendLine("- When the task is complete, reply with a short summary and no marker.")
    }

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
) {
    suspend fun run(
        endpoint: RemoteEndpoint,
        token: String?,
        task: String,
        project: TerminalProject,
        onEvent: (CodingEvent) -> Unit,
    ): CodingResult = withContext(Dispatchers.IO) {
        val system = CodingProtocol.systemPrompt(project)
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
