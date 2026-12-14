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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalResultFormatTest {
    @Test
    fun successKeepsOutputAndExitCode() {
        val result = TerminalResultFormat.runResult(
            stdout = "hello\n",
            stderr = "",
            exitCode = 0,
            errCode = TerminalResultFormat.NO_TERMUX_ERROR,
            errMsg = null,
        )
        assertNull(result.error)
        assertEquals(0, result.exitCode)
        assertEquals("hello", result.output)
        assertTrue(result.isSuccess)
    }

    @Test
    fun combinesStdoutAndStderr() {
        val result = TerminalResultFormat.runResult(
            stdout = "out",
            stderr = "warn",
            exitCode = 2,
            errCode = TerminalResultFormat.NO_TERMUX_ERROR,
            errMsg = null,
        )
        assertNull(result.error)
        assertEquals("out\nwarn", result.output)
        assertFalse(result.isSuccess)
    }

    @Test
    fun termuxSetupErrorIsSurfaced() {
        val result = TerminalResultFormat.runResult(
            stdout = null,
            stderr = null,
            exitCode = null,
            errCode = 1,
            errMsg = "allow-external-apps property is not set to true",
        )
        val error = result.error
        assertEquals(TerminalResultFormat.ALLOW_EXTERNAL_APPS_HINT, error)
        assertTrue(error!!.contains("allow-external-apps=true"))
        assertFalse(result.isSuccess)
    }

    @Test
    fun mapsRunCommandReportToActionableHint() {
        val report = """
            Termux Plugin Execution Command Error (2) Error: RunCommandService requires
            `allow-external-apps` property to be set to `true` in `~/.termux/termux.properties` file.
            Report info: ... long stack trace ...
        """.trimIndent()
        val result = TerminalResultFormat.runResult(
            stdout = null,
            stderr = null,
            exitCode = null,
            errCode = TerminalResultFormat.RUN_COMMAND_FAILED_ERROR,
            errMsg = report,
        )
        val error = result.error
        assertEquals(TerminalResultFormat.ALLOW_EXTERNAL_APPS_HINT, error)
        assertTrue(error!!.contains("Copy Termux setup"))
        assertFalse(error.contains("Report info"))
        assertFalse(result.isSuccess)
    }

    @Test
    fun internalErrorWithoutMessageGetsFallback() {
        val result = TerminalResultFormat.runResult(
            stdout = null,
            stderr = null,
            exitCode = null,
            errCode = 1,
            errMsg = null,
        )
        assertEquals("Termux reported an internal error (code 1).", result.error)
    }
}
