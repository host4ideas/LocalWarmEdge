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
