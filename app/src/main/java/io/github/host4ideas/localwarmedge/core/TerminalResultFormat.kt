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
