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

/**
 * Model-driven orchestration without native tool-call support.
 *
 * The warm model is given two optional control markers. If it starts a reply with one, the app
 * executes the corresponding local action, feeds the result back into the same conversation, and
 * lets the model produce the user-facing answer. The markers are deliberately simple so small
 * instruct models can follow them, and are never shown in the transcript.
 */
sealed interface OrchestrationCommand {
    data class Parallel(val tasks: List<String>) : OrchestrationCommand

    data class Handoff(val prompt: String) : OrchestrationCommand
}

object OrchestrationProtocol {
    const val PARALLEL_MARKER = "[[LWE_PARALLEL]]"
    const val HANDOFF_MARKER = "[[LWE_HANDOFF]]"
    const val MAX_TASKS = 2

    private const val MAX_TASK_CHARS = 700
    private const val MAX_HANDOFF_CHARS = 4_000
    private const val MAX_RESULT_CHARS = 6_000
    private const val MAX_COMMAND_CHARS = 2_500
    private val ROLE_PREFIXES = listOf("assistant", "model", "ai", "bot", "answer")

    fun systemInstructions(autoSubagents: Boolean, autoHandoff: Boolean): String? {
        if (!autoSubagents && !autoHandoff) return null
        return buildString {
            appendLine("AUTOMATIC LOCAL TOOLS")
            appendLine(
                "The user enabled automatic model orchestration. You may ask the app to run " +
                    "another local model before you answer, but only when it materially improves " +
                    "the result.",
            )
            appendLine("Use at most one tool per turn. Emit the tool line alone at the very start")
            appendLine("of your reply, with no code fences and no explanation before it.")
            if (autoSubagents) {
                appendLine(
                    "- Independent parallel work: $PARALLEL_MARKER first task || second task",
                )
            }
            if (autoHandoff) {
                appendLine(
                    "- Secondary model or device action: $HANDOFF_MARKER a self-contained prompt",
                )
            }
            appendLine("Rules:")
            if (autoSubagents) {
                appendLine(
                    "- Use parallel only for two independent subtasks that can be answered " +
                        "separately. Never use it for one simple question.",
                )
                appendLine(
                    "Example: for \"list two cat facts and two dog facts in parallel\" reply " +
                        "exactly: $PARALLEL_MARKER list two cat facts || list two dog facts",
                )
            }
            if (autoHandoff) {
                appendLine(
                    "- Use handoff for device actions: open an app, open a URL, open or change " +
                        "system settings, share text, or any request the model cannot perform " +
                        "itself. Do not claim you performed a device action; hand it off.",
                )
                appendLine(
                    "Example: for \"open the settings app\" reply exactly: " +
                        "$HANDOFF_MARKER Open the Android settings app.",
                )
                appendLine(
                    "- Also use handoff when the user explicitly asks for the secondary model. " +
                        "Keep the handoff prompt self-contained.",
                )
            }
            append("If no tool is needed, answer normally. After a tool result, answer normally. ")
            append("Never mention the tool markers.")
        }
    }

    fun parse(
        text: String,
        allowParallel: Boolean,
        allowHandoff: Boolean,
    ): OrchestrationCommand? {
        val body = normalizedBody(text)
        if (body.isEmpty()) return null
        if (allowParallel && body.startsWith(PARALLEL_MARKER, ignoreCase = true)) {
            val payload = body.substring(PARALLEL_MARKER.length)
                .lineSequence()
                .firstOrNull()
                .orEmpty()
                .trim()
            val tasks = payload.split("||")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(MAX_TASKS)
                .map { it.take(MAX_TASK_CHARS) }
            return if (tasks.size >= 2) OrchestrationCommand.Parallel(tasks) else null
        }
        if (allowHandoff && body.startsWith(HANDOFF_MARKER, ignoreCase = true)) {
            val prompt = body.substring(HANDOFF_MARKER.length)
                .lineSequence()
                .firstOrNull()
                .orEmpty()
                .trim()
                .take(MAX_HANDOFF_CHARS)
            return prompt.takeIf { it.isNotEmpty() }?.let(OrchestrationCommand::Handoff)
        }
        return null
    }

    fun isCommandStart(text: String): Boolean {
        val body = normalizedBody(text)
        return body.startsWith(PARALLEL_MARKER, ignoreCase = true) ||
            body.startsWith(HANDOFF_MARKER, ignoreCase = true)
    }

    /** True while the reply is only whitespace, a role label, or a partial marker. */
    fun isUndecided(text: String, markers: List<String> = markers()): Boolean {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty()) return true
        if (ROLE_PREFIXES.any { it.startsWith(trimmed, ignoreCase = true) }) return true
        val body = normalizedBody(text)
        if (body.isEmpty()) return true
        return markers.any { it.startsWith(body, ignoreCase = true) }
    }

    fun markers(): List<String> = listOf(PARALLEL_MARKER, HANDOFF_MARKER)

    fun normalizedBody(raw: String): String {
        var text = raw.trim()
        var changed = true
        while (changed && text.isNotEmpty()) {
            changed = false
            if (text.startsWith("```")) {
                text = text.substringAfter('\n', "").trim()
                changed = true
                continue
            }
            for (label in ROLE_PREFIXES) {
                if (!text.startsWith(label, ignoreCase = true)) continue
                val rest = text.substring(label.length)
                if (rest.isNotEmpty() && rest.first() != ':' && !rest.first().isWhitespace()) {
                    continue
                }
                text = rest.removePrefix(":").trim()
                changed = true
                break
            }
        }
        return text.removeSuffix("```").trimEnd()
    }

    fun maxCommandChars(): Int = MAX_COMMAND_CHARS

    fun resultPrompt(
        originalPrompt: String,
        command: OrchestrationCommand,
        result: String,
    ): String = buildString {
        appendLine("The app executed the local tool you requested.")
        appendLine()
        appendLine("Original user request:")
        appendLine(originalPrompt.take(MAX_HANDOFF_CHARS))
        appendLine()
        appendLine("Tool result:")
        appendLine(result.take(MAX_RESULT_CHARS))
        appendLine()
        appendLine("Tool use is complete. Do NOT emit a tool marker again. Answer normally now.")
        when (command) {
            is OrchestrationCommand.Parallel -> appendLine(
                "Use both branches in a single answer. Do not mention the tool markers.",
            )
            is OrchestrationCommand.Handoff -> appendLine(
                "Use the handoff result. If a device action is pending, tell the user it needs " +
                    "confirmation. Do not mention tool markers.",
            )
        }
    }

    fun parallelResult(runs: List<LocalModelRun>): String = buildString {
        runs.forEachIndexed { index, run ->
            appendLine("Branch ${index + 1}:")
            appendLine(run.text.trim())
            if (index != runs.lastIndex) appendLine()
        }
    }.trim()

}

/**
 * Withholds the start of a model reply until it is clear whether it is an orchestration command.
 * Normal replies are released immediately, so streaming is preserved.
 */
class CommandStreamFilter(
    private val markers: List<String> = listOf(
        OrchestrationProtocol.PARALLEL_MARKER,
        OrchestrationProtocol.HANDOFF_MARKER,
    ),
    private val maxCommandChars: Int = OrchestrationProtocol.maxCommandChars(),
) {
    private val buffer = StringBuilder()
    private var decided = false

    fun accept(chunk: String): String {
        if (decided) return chunk
        buffer.append(chunk)
        val text = buffer.toString()
        if (OrchestrationProtocol.isUndecided(text, markers)) return ""
        val normalized = OrchestrationProtocol.normalizedBody(text)
        val commandAtStart = markers.any { marker ->
            normalized.startsWith(marker, ignoreCase = true)
        }
        if (commandAtStart && buffer.length <= maxCommandChars) return ""
        decided = true
        return flush()
    }

    /** Releases anything still buffered when no valid command was parsed. */
    fun finish(): String {
        if (decided) return ""
        decided = true
        return flush()
    }

    private fun flush(): String {
        val value = buffer.toString()
        buffer.clear()
        return value
    }
}
