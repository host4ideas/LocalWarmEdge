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
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeHarnessTest {
    private val project = TerminalProject(
        treeUri = "content://tree",
        path = "/storage/emulated/0/Documents/App",
        displayName = "App",
    )

    @Test
    fun remotePromptTeachesTermuxProtocolAndEnvironment() {
        val prompt = CodeHarness.systemPrompt(CodeHarnessContext(project))
        assertTrue(prompt.contains(CodingProtocol.RUN_MARKER))
        assertTrue(prompt.contains(project.path))
        assertTrue(prompt.contains("fresh shell"))
        assertTrue(prompt.contains("pkg install -y"))
        assertTrue(prompt.contains("Termux"))
        assertTrue(prompt.contains("nohup"))
        assertTrue(prompt.contains("LAN preview server"))
        assertTrue(prompt.contains("Never install or start Shizuku"))
    }

    @Test
    fun promptSuggestsShizukuWithLinkAndCapabilities() {
        val prompt = CodeHarness.systemPrompt(CodeHarnessContext(project))
        assertTrue(prompt.contains(CodeHarness.SHIZUKU_URL))
        assertTrue(prompt.contains("rish -c"))
        assertTrue(prompt.contains("Install APKs"))
        assertTrue(prompt.contains("pm grant"))
        assertTrue(prompt.contains("not root"))
        assertTrue(prompt.contains("Shizuku is not detected on this device."))
    }

    @Test
    fun promptReportsDetectedShizukuAndRishCheck() {
        val prompt = CodeHarness.systemPrompt(
            CodeHarnessContext(project, shizukuInstalled = true),
        )
        assertTrue(prompt.contains("Shizuku is detected on this device."))
        assertTrue(prompt.contains("command -v rish"))
        assertFalse(prompt.contains("Shizuku is not detected on this device."))

        val local = CodeHarness.systemPrompt(
            CodeHarnessContext(project, localModel = true, shizukuInstalled = true),
        )
        assertTrue(local.contains("Shizuku is detected on this device."))
        assertTrue(local.contains("command -v rish"))
        assertTrue(local.contains(CodeHarness.SHIZUKU_URL))
        assertFalse(local.contains("Shizuku is not detected on this device."))
    }

    @Test
    fun localPromptIsCompactButKeepsEssentials() {
        val local = CodeHarness.systemPrompt(CodeHarnessContext(project, localModel = true))
        val remote = CodeHarness.systemPrompt(CodeHarnessContext(project))
        assertTrue(local.contains(CodingProtocol.RUN_MARKER))
        assertTrue(local.contains(project.path))
        assertTrue(local.contains("fresh shell"))
        assertTrue(local.contains("pkg install -y"))
        assertTrue(local.contains(CodeHarness.SHIZUKU_URL))
        assertTrue(local.contains("Shizuku is not detected on this device."))
        assertTrue(local.length < remote.length)
    }

    @Test
    fun capabilityCatalogListsTermuxLanAndOptionalShizuku() {
        assertEquals(
            listOf("termux-shell", "lan-preview", "shizuku"),
            CodeHarness.capabilities().map { it.id },
        )
        assertTrue(CodeHarness.capabilities().first { it.id == "shizuku" }.requiresUserSetup)
        assertTrue(
            CodeHarness.capabilities(shizukuInstalled = true).last().detail.contains("Detected"),
        )
        assertTrue(CodeHarness.shizukuCapabilities().any { it.contains("pm install") })
        assertTrue(CodeHarness.shizukuCapabilities().any { it.contains("rish -c") })
        assertFalse(CodeHarness.shizukuCapabilities().any { it.contains("pm uninstall") })
        assertTrue(CodeHarness.shizukuLimits().contains("not root"))
    }

    @Test
    fun starterTasksIncludeSmallBashScriptsAndAndroidProjects() {
        val tasks = CodeHarness.starterTasks
        assertTrue(tasks.size >= 5)
        assertEquals(tasks.size, tasks.map { it.id }.distinct().size)
        val bashTasks = tasks.filter { it.id.startsWith("bash-") }
        assertTrue(bashTasks.size >= 2)
        bashTasks.forEach { task ->
            assertTrue(task.prompt.contains(".sh"))
            assertTrue(task.prompt.contains("bash -n"))
            assertTrue(task.prompt.contains("chmod +x"))
        }
        assertTrue(tasks.any { it.id == "static-site" && it.prompt.contains("index.html") })
        assertTrue(tasks.any { it.id == "python-todo" && it.prompt.contains("py_compile") })
        assertTrue(
            tasks.any { it.id == "local-web-server" && it.prompt.contains("nohup") },
        )
        tasks.forEach { task ->
            assertTrue(task.title.isNotBlank())
            assertTrue(task.prompt.length <= 400)
        }
    }

    @Test
    fun codingProtocolDelegatesToHarness() {
        assertEquals(
            CodeHarness.systemPrompt(CodeHarnessContext(project)),
            CodingProtocol.systemPrompt(project),
        )
        assertEquals(
            CodeHarness.systemPrompt(CodeHarnessContext(project, localModel = true)),
            CodingProtocol.localSystemPrompt(project),
        )
    }
}
