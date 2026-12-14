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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalProjectTest {
    @Test
    fun mapsPrimaryTreeToSharedStoragePath() {
        assertEquals(
            java.io.File("root", "Documents/LocalWarmEdge").path,
            TerminalProjectResolver.pathForTreeDocId(
                "primary:Documents/LocalWarmEdge",
                "root",
            ),
        )
        assertNull(
            TerminalProjectResolver.pathForTreeDocId(
                "primary:Documents/../secret",
                "root",
            ),
        )
        assertNull(TerminalProjectResolver.pathForTreeDocId("secondary:Apps", "root"))
    }

    @Test
    fun blocksDangerousCommands() {
        assertNull(TerminalSafety.blockReason("pytest -q"))
        assertNull(TerminalSafety.blockReason("npm test"))
        assertNotNull(TerminalSafety.blockReason("sudo rm -rf /"))
        assertNotNull(TerminalSafety.blockReason("su"))
        assertNotNull(TerminalSafety.blockReason("pm uninstall ai.host4ideas.localwarmedge"))
        assertNotNull(TerminalSafety.blockReason("dd if=/dev/zero of=/dev/block/mmcblk0"))
        assertNotNull(TerminalSafety.blockReason("rm -rf /"))
    }

    @Test
    fun codingProtocolParsesOneCommand() {
        val prompt = CodingProtocol.systemPrompt(
            TerminalProject("content://tree", "/storage/emulated/0/Documents/App", "App"),
        )
        assertEquals(
            "pytest -q",
            CodingProtocol.parseCommand("intro\n[[RUN]] pytest -q\nthanks"),
        )
        assertNull(CodingProtocol.parseCommand("All done."))
        assertNull(CodingProtocol.parseCommand("[[RUN]]"))
        assertEquals(true, prompt.contains("[[RUN]]"))
        assertEquals(true, prompt.contains("/storage/emulated/0/Documents/App"))
    }

    @Test
    fun codingProtocolToleratesLocalModelFormatting() {
        assertEquals(
            "ls -la",
            CodingProtocol.parseCommand("- [[RUN]] `ls -la`"),
        )
        assertEquals(
            "pwd",
            CodingProtocol.parseCommand("[[RUN]]\n`pwd`"),
        )
        assertEquals(
            "git status",
            CodingProtocol.parseCommand("**[[RUN]]** git status"),
        )
    }

    @Test
    fun localCodingPromptRequiresOneMarkerAndFreshShells() {
        val prompt = CodingProtocol.localSystemPrompt(
            TerminalProject("content://tree", "/storage/emulated/0/Documents/App", "App"),
        )
        assertEquals(true, prompt.contains("[[RUN]]"))
        assertEquals(true, prompt.contains("fresh shell"))
        assertEquals(true, prompt.contains("/storage/emulated/0/Documents/App"))
    }
}
