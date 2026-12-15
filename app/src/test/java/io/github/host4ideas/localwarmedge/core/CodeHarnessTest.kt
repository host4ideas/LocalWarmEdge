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
        assertTrue(prompt.contains("Use Shizuku in terminal apps"))
        assertTrue(prompt.contains("rish_shizuku.dex"))
        assertTrue(prompt.contains("uid=2000"))
    }

    @Test
    fun rishSetupCommandCopiesEditsPermissionsAndTests() {
        val command = CodeHarness.rishSetupCommand()
        assertTrue(command.startsWith("rm -f "))
        assertTrue(command.contains("\$HOME/storage/shared/Download/Shizuku/rish"))
        assertTrue(command.contains("\$HOME/storage/shared/Download/Shizuku/rish_shizuku.dex"))
        assertTrue(command.contains("rish_shizuku.dex"))
        assertTrue(command.contains("\$PREFIX/bin/"))
        assertTrue(command.contains("sed -i 's/PKG/com.termux/g'"))
        assertTrue(command.contains("MANAGER_APPLICATION_ID"))
        assertTrue(command.contains("chmod 700"))
        assertTrue(command.contains("chmod 400"))
        assertTrue(command.contains("rish -c 'id'"))
    }

    @Test
    fun promptOffersDirectShizukuMarkerOnlyWhenAuthorized() {
        val authorized = CodeHarness.systemPrompt(
            CodeHarnessContext(
                project,
                shizukuInstalled = true,
                shizukuAuthorized = true,
            ),
        )
        assertTrue(authorized.contains(CodingProtocol.SHIZUKU_MARKER))
        assertTrue(authorized.contains("AUTHORIZED for LocalWarmEdge"))
        assertTrue(authorized.contains("Shizuku OK") || authorized.contains("AUTHORIZED"))

        val unauthorized = CodeHarness.systemPrompt(
            CodeHarnessContext(project, shizukuInstalled = true),
        )
        assertTrue(unauthorized.contains("NOT authorized"))
        assertTrue(unauthorized.contains("Grant Shizuku access"))
        assertFalse(unauthorized.contains("Shizuku is installed, running and AUTHORIZED"))

        val localAuthorized = CodeHarness.systemPrompt(
            CodeHarnessContext(
                project,
                localModel = true,
                shizukuInstalled = true,
                shizukuAuthorized = true,
            ),
        )
        assertTrue(localAuthorized.contains(CodingProtocol.SHIZUKU_MARKER))
    }

    @Test
    fun parsesShizukuMarkerAndDirectVerdict() {
        assertEquals(
            "pm list packages | head",
            CodingProtocol.parseShizukuCommand("[[SHIZUKU]] pm list packages | head"),
        )
        assertNull(CodingProtocol.parseShizukuCommand("[[RUN]] ls"))
        assertEquals("ls", CodingProtocol.parseCommand("[[RUN]] ls"))
        val ok = CodeHarness.shizukuTestVerdict(
            TerminalRunResult(exitCode = 0, output = "uid=2000(shell) gid=2000(shell)"),
        )
        assertTrue(ok.startsWith("Shizuku OK:"))
        assertTrue(ok.contains("uid=2000"))
        val failed = CodeHarness.shizukuTestVerdict(
            TerminalRunResult(error = "Shizuku is not authorized"),
        )
        assertTrue(failed.contains("not authorized"))
    }

    @Test
    fun rishTimeoutVerdictMentionsBatteryOptimizationAndManagerPackage() {
        val verdict = CodeHarness.rishTestVerdict(
            TerminalRunResult(
                exitCode = 1,
                output = "Request timeout. If you are using stealth mode, MANAGER_APPLICATION_ID " +
                    "may not be correct. Please disable all battery optimization features.",
            ),
        )
        assertTrue(verdict.contains("battery optimization"))
        assertTrue(verdict.contains("MANAGER_APPLICATION_ID"))
        assertTrue(verdict.contains("stealth"))
    }

    @Test
    fun rishSetupStepsAndVerdictCoverSetupAndFailures() {
        val steps = CodeHarness.rishSetupSteps()
        assertTrue(steps.size >= 4)
        assertTrue(steps.any { it.contains("Use Shizuku in terminal apps") })
        assertTrue(steps.any { it.contains("Export files") })
        assertTrue(steps.any { it.contains("Download/Shizuku") })
        assertTrue(steps.any { it.contains("create a subfolder") })
        assertTrue(steps.any { it.contains("uid=2000") })
        assertTrue(CodeHarness.RISH_TEST_COMMAND.contains("LWE_RISH_MISSING"))
        assertTrue(CodeHarness.RISH_TEST_COMMAND.contains("rish -c 'id'"))

        val ok = CodeHarness.rishTestVerdict(
            TerminalRunResult(exitCode = 0, output = "uid=2000(shell) gid=2000(shell)"),
        )
        assertTrue(ok.startsWith("Shizuku rish OK:"))
        assertTrue(ok.contains("uid=2000"))

        val missing = CodeHarness.rishTestVerdict(
            TerminalRunResult(exitCode = 3, output = "LWE_RISH_MISSING"),
        )
        assertTrue(missing.contains("not installed"))
        assertTrue(missing.contains("Export files"))
        assertTrue(missing.contains("Download/Shizuku"))

        val placeholder = CodeHarness.rishTestVerdict(
            TerminalRunResult(
                exitCode = 1,
                output = "RISH_APPLICATION_ID is not set or invalid",
            ),
        )
        assertTrue(placeholder.contains("Shizuku rish failed"))
        assertTrue(placeholder.contains("PKG"))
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
    fun promptsTeachScriptHeredocAndAdbToShizukuMapping() {
        val authorized = CodeHarness.systemPrompt(
            CodeHarnessContext(
                project,
                shizukuInstalled = true,
                shizukuAuthorized = true,
            ),
        )
        assertTrue(authorized.contains("You CAN execute commands"))
        assertTrue(authorized.contains("<<'EOF'"))
        assertTrue(authorized.contains("never run `adb`"))
        assertTrue(authorized.contains("WITHOUT `adb` or `adb shell`"))
        assertTrue(authorized.contains("Download/Shizuku"))

        val local = CodeHarness.systemPrompt(
            CodeHarnessContext(
                project,
                localModel = true,
                shizukuInstalled = true,
                shizukuAuthorized = true,
            ),
        )
        assertTrue(local.contains("You CAN execute commands"))
        assertTrue(local.contains("<<'EOF'"))
        assertTrue(local.contains("no adb binary"))
        assertTrue(local.contains("without 'adb shell'"))
    }

    @Test
    fun adbShellWrapperStrippingAndNoCommandReminder() {
        assertEquals(
            "pm list packages",
            CodingProtocol.stripAdbShellWrapper("adb shell pm list packages"),
        )
        assertEquals(
            "id",
            CodingProtocol.stripAdbShellWrapper("adb -s SERIAL shell id"),
        )
        assertEquals(
            "pm grant com.example.app android.permission.CAMERA",
            CodingProtocol.stripAdbShellWrapper(
                "adb shell \"pm grant com.example.app android.permission.CAMERA\"",
            ),
        )
        assertNull(CodingProtocol.stripAdbShellWrapper("ls -la"))
        assertNull(CodingProtocol.stripAdbShellWrapper("rish -c 'id'"))

        val reminder = CodingProtocol.noCommandReminder(shizukuAuthorized = true)
        assertTrue(reminder.contains(CodingProtocol.RUN_MARKER))
        assertTrue(reminder.contains(CodingProtocol.SHIZUKU_MARKER))
        assertTrue(reminder.contains("EOF"))
        assertTrue(reminder.contains("cannot execute") || reminder.contains("you cannot"))
        val plain = CodingProtocol.noCommandReminder()
        assertTrue(plain.contains(CodingProtocol.RUN_MARKER))
        assertFalse(plain.contains(CodingProtocol.SHIZUKU_MARKER))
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
