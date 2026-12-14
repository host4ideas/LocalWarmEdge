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

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
 * project folder. Termux returns stdout, stderr, the exit code and any internal error through a
 * PendingIntent, so failures such as `allow-external-apps=false` surface immediately instead of
 * waiting for a result-file timeout.
 *
 * Setup (also shown in Tools -> Coding terminal):
 * 1. Install the latest Termux release from GitHub or F-Droid (not the Play Store build).
 * 2. Android Settings -> Apps -> Termux -> menu -> Allow restricted settings.
 * 3. Android Settings -> Apps -> LocalWarmEdge -> App permissions -> Additional permissions ->
 *    "Run commands in Termux environment" -> Allow (or use the in-app Grant permission button).
 * 4. Paste [termuxSetupCommand] into Termux once: it sets `allow-external-apps=true` in
 *    ~/.termux/termux.properties, runs `termux-reload-settings` and `termux-setup-storage`.
 */
class TermuxBridge(context: Context) : TerminalRunner {
    private val appContext = context.applicationContext

    override fun isAvailable(): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Whether the user granted the Termux "Run commands" permission to this app. */
    fun hasRunPermission(): Boolean = runCatching {
        appContext.checkSelfPermission(RUN_PERMISSION) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * Whether the installed Termux build actually exposes the RUN_COMMAND API. The old Play Store
     * build does not declare the permission or service, so Android cannot show or grant it.
     */
    fun supportsRunCommand(): Boolean {
        if (!isAvailable()) return false
        val permissionDefined = runCatching {
            appContext.packageManager.getPermissionInfo(RUN_PERMISSION, 0).packageName ==
                TERMUX_PACKAGE
        }.getOrDefault(false)
        if (permissionDefined) return true
        return runCatching {
            val intent = Intent(ACTION_RUN_COMMAND)
                .setClassName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE)
            appContext.packageManager.queryIntentServices(intent, 0).isNotEmpty()
        }.getOrDefault(false)
    }

    /** Command for granting the Termux RUN_COMMAND permission via ADB or Shizuku (`rish`). */
    fun grantCommand(): String = "pm grant ${appContext.packageName} $RUN_PERMISSION"

    /**
     * One command to paste into Termux once: enables external apps (replacing any existing value),
     * reloads Termux settings and requests shared-storage access for SAF project folders.
     */
    fun termuxSetupCommand(): String =
        "mkdir -p ~/.termux && " +
            "sed -i '/^allow-external-apps[[:space:]]*=/d' ~/.termux/termux.properties 2>/dev/null; " +
            "echo 'allow-external-apps=true' >> ~/.termux/termux.properties && " +
            "termux-reload-settings && termux-setup-storage"

    override fun openTerminal(): Boolean = runCatching {
        val intent = appContext.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    /** Opens LocalWarmEdge's app-details page, where Android lists additional permissions. */
    fun openAppSettings(): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData("package:${appContext.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    /** Opens the F-Droid page for the maintained Termux build with RUN_COMMAND support. */
    fun openInstallPage(): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, TERMUX_INSTALL_URL.toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
        if (!supportsRunCommand()) {
            return@withContext TerminalRunResult(error = UNSUPPORTED_BUILD_ERROR)
        }
        if (!hasRunPermission()) {
            return@withContext TerminalRunResult(error = PERMISSION_ERROR)
        }
        TerminalSafety.blockReason(command)?.let { reason ->
            return@withContext TerminalRunResult(error = reason)
        }

        val route = TermuxResultRegistry.register()
        val resultIntent = Intent(appContext, TermuxResultReceiver::class.java)
            .putExtra(TermuxResultReceiver.EXTRA_REQUEST_CODE, route.requestCode)
            .putExtra(TermuxResultReceiver.EXTRA_TOKEN, route.token)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            route.requestCode,
            resultIntent,
            PendingIntent.FLAG_ONE_SHOT or mutableFlag(),
        )

        val intent = Intent(ACTION_RUN_COMMAND).apply {
            setClassName(TERMUX_PACKAGE, TERMUX_RUN_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", command))
            putExtra(EXTRA_WORKDIR, project.path)
            putExtra(EXTRA_BACKGROUND, true)
            putExtra(EXTRA_PENDING_INTENT, pendingIntent)
            putExtra(EXTRA_COMMAND_LABEL, "LocalWarmEdge command")
            putExtra(
                EXTRA_COMMAND_DESCRIPTION,
                "Runs a coding-agent command in the selected project folder.",
            )
        }
        val started = try {
            appContext.startService(intent) != null
        } catch (error: SecurityException) {
            TermuxResultRegistry.forget(route.requestCode)
            pendingIntent.cancel()
            return@withContext TerminalRunResult(error = PERMISSION_ERROR)
        } catch (error: IllegalStateException) {
            TermuxResultRegistry.forget(route.requestCode)
            pendingIntent.cancel()
            return@withContext TerminalRunResult(error = startFailure(error.message))
        } catch (error: Exception) {
            TermuxResultRegistry.forget(route.requestCode)
            pendingIntent.cancel()
            return@withContext TerminalRunResult(error = startFailure(error.message))
        }
        if (!started) {
            TermuxResultRegistry.forget(route.requestCode)
            pendingIntent.cancel()
            return@withContext TerminalRunResult(
                error = "Termux did not accept the command. Open Termux once and try again.",
            )
        }

        try {
            val result = withTimeoutOrNull(timeoutMs) { route.result.await() }
            if (result != null) {
                return@withContext result
            }
            TerminalRunResult(
                timedOut = true,
                error = "Termux did not return a result within ${timeoutMs / 1_000} s. " +
                    "Open Termux once, set allow-external-apps=true in " +
                    "~/.termux/termux.properties, allow Termux storage access, then try again.",
            )
        } finally {
            TermuxResultRegistry.forget(route.requestCode)
            pendingIntent.cancel()
        }
    }

    private fun mutableFlag(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

    private fun startFailure(detail: String?): String {
        val background = detail?.contains("background", ignoreCase = true) == true
        return if (background) {
            "Android blocked Termux while LocalWarmEdge was in the background. Keep the app open " +
                "and try again."
        } else {
            "Could not start Termux. Open Termux once, enable allow-external-apps and grant " +
                "LocalWarmEdge the Run commands permission.${detail?.let { " ($it)" }.orEmpty()}"
        }
    }

    companion object {
        const val TERMUX_PACKAGE = "com.termux"
        const val TERMUX_RUN_SERVICE = "com.termux.app.RunCommandService"
        const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
        const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"
        const val RUN_PERMISSION = "com.termux.permission.RUN_COMMAND"
        const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
        const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
        const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        const val EXTRA_PENDING_INTENT = "com.termux.RUN_COMMAND_PENDING_INTENT"
        const val EXTRA_COMMAND_LABEL = "com.termux.RUN_COMMAND_LABEL"
        const val EXTRA_COMMAND_DESCRIPTION = "com.termux.RUN_COMMAND_DESCRIPTION"

        const val PERMISSION_ERROR =
            "LocalWarmEdge does not have the \"Run commands in Termux environment\" permission. " +
                "Grant it from Tools → Coding terminal (Grant permission or App settings → " +
                "Permissions → Additional permissions)."
        const val UNSUPPORTED_BUILD_ERROR =
            "The installed Termux build does not support RUN_COMMAND. The Play Store build is " +
                "outdated; install Termux from F-Droid or GitHub, open it once, then try again."
        const val TERMUX_INSTALL_URL = "https://f-droid.org/packages/com.termux/"
    }
}
