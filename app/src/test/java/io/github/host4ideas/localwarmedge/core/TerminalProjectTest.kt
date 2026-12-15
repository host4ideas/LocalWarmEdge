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
    fun codingProtocolParsesHeredocAndFencedMultiLineCommands() {
        val heredoc = """
            [[RUN]] cat > hello.sh <<'EOF'
            #!/data/data/com.termux/files/usr/bin/bash
            echo "Hello"
            EOF
        """.trimIndent()
        assertEquals(
            "cat > hello.sh <<'EOF'\n#!/data/data/com.termux/files/usr/bin/bash\n" +
                "echo \"Hello\"\nEOF",
            CodingProtocol.parseCommand(heredoc),
        )

        val fencedAfterMarker = """
            [[RUN]]
            ```bash
            cat > hello.sh <<'EOF'
            #!/data/data/com.termux/files/usr/bin/bash
            echo "Hello"
            EOF
            ```
        """.trimIndent()
        assertEquals(
            "cat > hello.sh <<'EOF'\n#!/data/data/com.termux/files/usr/bin/bash\n" +
                "echo \"Hello\"\nEOF",
            CodingProtocol.parseCommand(fencedAfterMarker),
        )

        val markedInsideFence = """
            ```bash
            [[RUN]] cat > x.sh <<'EOF'
            echo hi
            EOF
            ```
        """.trimIndent()
        assertEquals("cat > x.sh <<'EOF'\necho hi\nEOF", CodingProtocol.parseCommand(markedInsideFence))

        assertEquals(
            "ls -la",
            CodingProtocol.parseCommand("```bash\n[[RUN]] ls -la\n```"),
        )
        assertEquals(
            "pm list packages",
            CodingProtocol.parseShizukuCommand("```\n[[SHIZUKU]] pm list packages\n```"),
        )
        assertEquals(
            "echo ok",
            CodingProtocol.parseCommand("[[RUN]] echo ok\n[[RUN]] ls\nthanks"),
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
