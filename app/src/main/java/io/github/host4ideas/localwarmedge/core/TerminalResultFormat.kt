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
 * Pure mapping from the Termux RUN_COMMAND result bundle to [TerminalRunResult]. Keeping this
 * separate from the Android receiver makes the failure handling easy to unit test.
 */
object TerminalResultFormat {
    /** `Activity.RESULT_OK`; Termux sends this when no internal Termux error was raised. */
    const val NO_TERMUX_ERROR = -1

    /** Error code Termux RUN_COMMAND uses when a pre-execution check such as properties fails. */
    const val RUN_COMMAND_FAILED_ERROR = 2

    const val ALLOW_EXTERNAL_APPS_HINT =
        "Termux blocked the command: allow-external-apps is not enabled. Tap \"Copy Termux " +
            "setup\", paste the command into Termux (it sets allow-external-apps=true in " +
            "~/.termux/termux.properties and runs termux-reload-settings), then tap Test again."

    fun runResult(
        stdout: String?,
        stderr: String?,
        exitCode: Int?,
        errCode: Int,
        errMsg: String?,
    ): TerminalRunResult {
        val output = listOf(stdout.orEmpty(), stderr.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()
            .take(MAX_OUTPUT)
        return TerminalRunResult(
            exitCode = exitCode,
            output = output,
            error = friendlyError(errCode, errMsg),
        )
    }

    /**
     * Termux sends a long diagnostic report when RUN_COMMAND fails before execution. Keep the
     * common allow-external-apps failure actionable instead of dumping the whole report.
     */
    fun friendlyError(errCode: Int, errMsg: String?): String? {
        val raw = errMsg?.trim().orEmpty()
        if (
            raw.contains("allow-external-apps", ignoreCase = true) ||
            raw.contains("RunCommandService requires", ignoreCase = true)
        ) {
            return ALLOW_EXTERNAL_APPS_HINT
        }
        return when {
            raw.isNotEmpty() -> raw.take(MAX_ERROR)
            errCode != NO_TERMUX_ERROR ->
                "Termux reported an internal error (code $errCode)."
            else -> null
        }
    }

    private const val MAX_OUTPUT = 30_000
    private const val MAX_ERROR = 2_000
}
