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
    const val SHIZUKU_MARKER = "[[SHIZUKU]]"
    const val MAX_STEPS = 6
    const val SHIZUKU_UNAVAILABLE_MESSAGE =
        "Shizuku is not authorized for LocalWarmEdge. Open Tools -> Coding terminal -> " +
            "Shizuku (optional), tap Grant Shizuku access and approve LocalWarmEdge in Shizuku " +
            "(Shizuku must be running), or use Termux with rish setup instead."

    /**
     * Full harness prompt for remote endpoints. The protocol, Termux environment, server
     * guidance and optional Shizuku escalation all come from [CodeHarness].
     */
    fun systemPrompt(
        project: TerminalProject,
        shizukuInstalled: Boolean = false,
        shizukuAuthorized: Boolean = false,
    ): String = CodeHarness.systemPrompt(
        CodeHarnessContext(
            project = project,
            localModel = false,
            shizukuInstalled = shizukuInstalled,
            shizukuAuthorized = shizukuAuthorized,
        ),
    )

    /**
     * Compact prompt for the on-device model. Small local models need the protocol first and a
     * shorter environment contract than remote endpoints; [CodeHarness] keeps both in sync.
     */
    fun localSystemPrompt(
        project: TerminalProject,
        shizukuInstalled: Boolean = false,
        shizukuAuthorized: Boolean = false,
    ): String = CodeHarness.systemPrompt(
        CodeHarnessContext(
            project = project,
            localModel = true,
            shizukuInstalled = shizukuInstalled,
            shizukuAuthorized = shizukuAuthorized,
        ),
    )

    fun localTaskMessage(task: String, project: TerminalProject): String = buildString {
        appendLine("Task: ${task.trim()}")
        appendLine("Project directory: ${project.path}")
        appendLine()
        append(
            "Start by inspecting the project. Reply with one $RUN_MARKER command (or " +
                "$SHIZUKU_MARKER for an authorized Shizuku command) or a final summary.",
        )
    }

    fun parseCommand(text: String): String? = parseMarkedCommand(text, RUN_MARKER)

    fun parseShizukuCommand(text: String): String? = parseMarkedCommand(text, SHIZUKU_MARKER)

    /**
     * If [command] is an `adb shell ...` invocation (for example a model writing `adb shell pm ...`
     * when the user says "use adb"), returns the Android shell command without the wrapper.
     */
    fun stripAdbShellWrapper(command: String): String? {
        val match = ADB_SHELL_REGEX.matchEntire(command.trim()) ?: return null
        return match.groupValues[1]
            .trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    /** One-time nudge when the model describes or prints code instead of executing a command. */
    fun noCommandReminder(shizukuAuthorized: Boolean = false): String = buildString {
        append("You did not start a command yet. Do not just print a script or say you cannot ")
        append("execute commands: reply with $RUN_MARKER <command> (Termux bash). ")
        append("To create a script use a heredoc, for example $RUN_MARKER cat > hello.sh <<'EOF' ")
        append("followed by the script lines and EOF. ")
        if (shizukuAuthorized) {
            append("For adb or Android system commands (pm, am, settings, cmd, appops) reply with ")
            append("$SHIZUKU_MARKER <command> WITHOUT 'adb shell'. ")
        }
        append("Start by inspecting the project, for example $RUN_MARKER ls -la.")
    }

    private val ADB_SHELL_REGEX = Regex(
        "^adb(?:\\s+(?:-s\\s+\\S+|-d|-e|-t))?\\s+shell\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val HEREDOC_REGEX = Regex("<<-?\\s*(['\"]?)([A-Za-z_][A-Za-z0-9_]*)\\1")

    private fun parseMarkedCommand(text: String, marker: String): String? {
        val rawLines = text.lines()
        val markerIndex = rawLines.indexOfFirst { isMarkerLine(it, marker) }
        if (markerIndex < 0) return null
        val markerLine = normalizeMarkerLine(rawLines[markerIndex])
        val inline = cleanInline(markerLine.substring(marker.length).trim())
        if (inline.isNotEmpty()) {
            val heredoc = HEREDOC_REGEX.find(inline)?.groupValues?.get(2)
            if (heredoc != null) {
                return (inline + "\n" + collectHeredoc(rawLines, markerIndex + 1, heredoc)).trim()
            }
            return inline
        }
        var next = markerIndex + 1
        while (next < rawLines.size && rawLines[next].isBlank()) next++
        if (next >= rawLines.size) return null
        val fence = fenceFor(rawLines[next].trim())
        if (fence != null) {
            val end = (next + 1 until rawLines.size).firstOrNull {
                rawLines[it].trim().startsWith(fence)
            } ?: rawLines.size
            return rawLines.subList(next + 1, end).joinToString("\n").trim()
                .takeIf { it.isNotEmpty() }
        }
        val first = cleanInline(normalizeCommandLine(rawLines[next]))
        if (first.isEmpty()) return null
        val heredoc = HEREDOC_REGEX.find(first)?.groupValues?.get(2)
        if (heredoc != null) {
            return (first + "\n" + collectHeredoc(rawLines, next + 1, heredoc)).trim()
        }
        return first
    }

    private fun isMarkerLine(rawLine: String, marker: String): Boolean {
        val trimmed = rawLine.trim()
        if (fenceFor(trimmed) != null) return false
        return normalizeMarkerLine(rawLine).startsWith(marker, ignoreCase = true)
    }

    private fun normalizeMarkerLine(rawLine: String): String =
        rawLine.trim().trimStart('-', '*', '>').trim()

    private fun normalizeCommandLine(rawLine: String): String =
        rawLine.trim().trimStart('-', '*', '>').trim()

    private fun cleanInline(raw: String): String =
        raw.trim()
            .removePrefix("**")
            .trim()
            .removeSurrounding("`")
            .trim()

    private fun fenceFor(trimmed: String): String? = when {
        trimmed.startsWith("```") -> "```"
        trimmed.startsWith("~~~") -> "~~~"
        else -> null
    }

    private fun collectHeredoc(rawLines: List<String>, start: Int, delimiter: String): String {
        val body = mutableListOf<String>()
        for (i in start until rawLines.size) {
            val line = rawLines[i]
            val trimmed = line.trim()
            if (trimmed == delimiter) {
                body += delimiter
                return body.joinToString("\n")
            }
            if (fenceFor(trimmed) != null) break
            body += line
        }
        body += delimiter
        return body.joinToString("\n")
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
    private val shizukuAuthorized: Boolean = false,
    private val privileged: PrivilegedRunner? = null,
) {
    suspend fun run(
        endpoint: RemoteEndpoint,
        token: String?,
        task: String,
        project: TerminalProject,
        onEvent: (CodingEvent) -> Unit,
    ): CodingResult = withContext(Dispatchers.IO) {
        val system = CodingProtocol.systemPrompt(project, shizukuInstalled, shizukuAuthorized)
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
            var reply = remote.complete(endpoint, token, system, turns)
            var runCommand = CodingProtocol.parseCommand(reply)
            var shizukuCommand = CodingProtocol.parseShizukuCommand(reply)
            if (runCommand == null && shizukuCommand == null && steps.isEmpty()) {
                turns += RemoteTurn(role = "assistant", content = reply)
                turns += RemoteTurn(
                    role = "user",
                    content = CodingProtocol.noCommandReminder(shizukuAuthorized),
                )
                reply = remote.complete(endpoint, token, system, turns)
                runCommand = CodingProtocol.parseCommand(reply)
                shizukuCommand = CodingProtocol.parseShizukuCommand(reply)
            }
            if (runCommand == null && shizukuCommand == null) {
                return@withContext CodingResult(
                    finalText = reply.trim().ifBlank { "The agent finished." },
                    steps = steps,
                )
            }
            var useShizuku = runCommand == null
            var rawCommand = runCommand ?: shizukuCommand!!
            if (useShizuku) {
                rawCommand = CodingProtocol.stripAdbShellWrapper(rawCommand) ?: rawCommand
            } else {
                val adbCommand = CodingProtocol.stripAdbShellWrapper(rawCommand)
                if (adbCommand != null) {
                    rawCommand = adbCommand
                    useShizuku = true
                }
            }
            val displayCommand = if (useShizuku) "shizuku: $rawCommand" else rawCommand
            onEvent(CodingEvent.Command(displayCommand))
            val result = if (useShizuku) {
                val runner = privileged
                if (!shizukuAuthorized || runner == null || !runner.isAvailable()) {
                    TerminalRunResult(error = CodingProtocol.SHIZUKU_UNAVAILABLE_MESSAGE)
                } else {
                    runner.run(rawCommand, workDir = "/")
                }
            } else {
                terminal.run(project, rawCommand)
            }
            onEvent(
                CodingEvent.Output(
                    exitCode = result.exitCode,
                    output = result.output.take(1_500),
                    error = result.error,
                ),
            )
            steps += CodingStep(
                command = displayCommand,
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
