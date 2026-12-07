/*
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge.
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

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class TerminalRunResult(
    val exitCode: Int? = null,
    val output: String = "",
    val timedOut: Boolean = false,
    val error: String? = null,
) {
    val isSuccess: Boolean get() = error == null && !timedOut && exitCode == 0
}

interface TerminalRunner {
    fun isAvailable(): Boolean
    fun openTerminal(): Boolean
    suspend fun run(
        project: TerminalProject,
        command: String,
        timeoutMs: Long = 180_000L,
    ): TerminalRunResult
}

/**
 * Bridges to Termux's RUN_COMMAND service. The model's command runs inside Termux, in the selected
 * project folder. Termux returns stdout, stderr and the exit code through a PendingIntent, so the
 * app never needs direct access to Termux's private data directory.
 *
 * Prerequisites in Termux:
 * - `allow-external-apps=true` in ~/.termux/termux.properties
 * - LocalWarmEdge is allowed to run commands in Termux
 */
class TermuxBridge(context: Context) : TerminalRunner {
    private val appContext = context.applicationContext

    override fun isAvailable(): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    }.getOrDefault(false)

    override fun openTerminal(): Boolean = runCatching {
        val intent = appContext.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    override suspend fun run(
        project: TerminalProject,
        command: String,
        timeoutMs: Long,
    ): TerminalRunResult = withContext(Dispatchers.IO) {
        if (!isAvailable()) {
            return@withContext TerminalRunResult(
                error = "Termux is not installed. Install it from F-Droid or GitHub first.",
            )
        }
        TerminalSafety.blockReason(command)?.let { reason ->
            return@withContext TerminalRunResult(error = reason)
        }
        val root = DocumentFile.fromTreeUri(appContext, Uri.parse(project.treeUri))
            ?: return@withContext TerminalRunResult(error = "The project folder is unavailable.")
        val logDir = root.findFile(LOG_DIR) ?: root.createDirectory(LOG_DIR)
            ?: return@withContext TerminalRunResult(error = "Could not create the log folder.")
        val token = UUID.randomUUID().toString().take(8)
        val suffix = "-$token"
        val resultDir = "${project.path}/$LOG_DIR"

        val intent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", command))
            putExtra(EXTRA_WORKDIR, project.path)
            putExtra(EXTRA_BACKGROUND, true)
            putExtra(EXTRA_RESULT_DIRECTORY, resultDir)
            putExtra(EXTRA_RESULT_SINGLE_FILE, false)
            putExtra(EXTRA_RESULT_FILES_SUFFIX, suffix)
            putExtra(EXTRA_COMMAND_LABEL, "LocalWarmEdge command")
            putExtra(
                EXTRA_COMMAND_DESCRIPTION,
                "Runs a coding-agent command in the selected project folder.",
            )
        }
        try {
            appContext.startService(intent)
        } catch (error: Exception) {
            return@withContext TerminalRunResult(
                error = "Could not start Termux. Open Termux once, enable allow-external-apps, " +
                    "and grant LocalWarmEdge the Run commands permission.",
            )
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val errFile = logDir.findFile("err$suffix")
            if (errFile != null && errFile.isFile) {
                val errCode = readText(errFile).trim().toIntOrNull() ?: 0
                val stdout = logDir.findFile("stdout$suffix")?.let(::readText).orEmpty()
                val stderr = logDir.findFile("stderr$suffix")?.let(::readText).orEmpty()
                val exitCode = logDir.findFile("exit_code$suffix")?.let(::readText)
                    ?.trim()
                    ?.toIntOrNull()
                val errmsg = logDir.findFile("errmsg$suffix")?.let(::readText)
                runCatching {
                    logDir.listFiles().forEach { file ->
                        if (file.name?.endsWith(suffix) == true) file.delete()
                    }
                }
                return@withContext TerminalRunResult(
                    exitCode = exitCode,
                    output = listOf(stdout, stderr)
                        .filter { it.isNotBlank() }
                        .joinToString("\n")
                        .trim()
                        .take(30_000),
                    error = errmsg?.trim()?.takeIf {
                        errCode != 0 || it.isNotBlank()
                    },
                )
            }
            delay(500)
        }
        TerminalRunResult(
            timedOut = true,
            error = "The command did not finish in time.",
        )
    }

    private fun readText(file: DocumentFile): String = runCatching {
        appContext.contentResolver.openInputStream(file.uri)?.use { stream ->
            stream.bufferedReader().use { it.readText() }
        }.orEmpty()
    }.getOrDefault("")

    private companion object {
        const val TERMUX_PACKAGE = "com.termux"
        const val TERMUX_RUN_SERVICE = "com.termux.app.RunCommandService"
        const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
        const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"
        const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        const val EXTRA_RESULT_DIRECTORY = "com.termux.RUN_COMMAND_RESULT_DIRECTORY"
        const val EXTRA_RESULT_SINGLE_FILE = "com.termux.RUN_COMMAND_RESULT_SINGLE_FILE"
        const val EXTRA_RESULT_FILES_SUFFIX = "com.termux.RUN_COMMAND_RESULT_FILES_SUFFIX"
        const val EXTRA_COMMAND_LABEL = "com.termux.RUN_COMMAND_LABEL"
        const val EXTRA_COMMAND_DESCRIPTION = "com.termux.RUN_COMMAND_DESCRIPTION"
        const val LOG_DIR = ".lwe"
    }
}
