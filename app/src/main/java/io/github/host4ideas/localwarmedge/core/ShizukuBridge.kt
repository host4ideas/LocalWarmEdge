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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.core.net.toUri
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku
import rikka.sui.Sui

/** Optional runner for privileged Android commands (implemented by [ShizukuBridge]). */
interface PrivilegedRunner {
    fun isAvailable(): Boolean
    suspend fun run(
        command: String,
        workDir: String? = null,
        timeoutSeconds: Int = 90,
    ): TerminalRunResult
}

enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    NOT_AUTHORIZED,
    AUTHORIZED,
}

/**
 * Direct Shizuku integration modeled on Canta: LocalWarmEdge declares Shizuku's provider, asks the
 * user to authorize it inside Shizuku (so it appears in Shizuku's authorized apps), and runs ADB-level
 * shell commands through a Shizuku UserService as shell UID 2000 (or root if Shizuku was started
 * with root). No Termux `rish` setup is needed for this path; `rish` remains available as an
 * optional Termux-only fallback.
 */
class ShizukuBridge(context: Context) : PrivilegedRunner {
    private val appContext = context.applicationContext
    private val suiActive: Boolean = runCatching { Sui.init(appContext.packageName) }.getOrDefault(false)
    private val bindMutex = Mutex()

    @Volatile
    private var shellService: IShizukuShellService? = null

    @Volatile
    private var connection: ServiceConnection? = null

    /** Called when Shizuku's binder arrives or dies; lets the UI refresh its state chip. */
    @Volatile
    var onStateChanged: (() -> Unit)? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        shellService = null
        onStateChanged?.invoke()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        connection = null
        onStateChanged?.invoke()
    }

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuShellService::class.java.name),
        )
            .daemon(false)
            .processNameSuffix("shizuku")
            .tag("localwarmedge-shizuku-shell")
            .debuggable(false)
            .version(SERVICE_VERSION)
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
        }
    }

    fun isInstalled(): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(CodeHarness.SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun state(): ShizukuState {
        if (!isInstalled()) return ShizukuState.NOT_INSTALLED
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!alive) return ShizukuState.NOT_RUNNING
        if (suiActive) return ShizukuState.AUTHORIZED
        val granted = runCatching {
            !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuState.AUTHORIZED else ShizukuState.NOT_AUTHORIZED
    }

    override fun isAvailable(): Boolean = state() == ShizukuState.AUTHORIZED

    /**
     * Requests LocalWarmEdge's access in Shizuku. The result arrives through Shizuku's permission
     * listener. Call from the main thread.
     */
    fun requestPermission(onResult: (Boolean) -> Unit) {
        val current = state()
        if (current == ShizukuState.AUTHORIZED) {
            onResult(true)
            return
        }
        if (current != ShizukuState.NOT_AUTHORIZED) {
            onResult(false)
            return
        }
        if (runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)) {
            onResult(false)
            return
        }
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != PERMISSION_REQUEST_CODE) return
                runCatching { Shizuku.removeRequestPermissionResultListener(this) }
                shellService = null
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        runCatching { Shizuku.requestPermission(PERMISSION_REQUEST_CODE) }.onFailure {
            runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
            onResult(false)
        }
    }

    override suspend fun run(
        command: String,
        workDir: String?,
        timeoutSeconds: Int,
    ): TerminalRunResult {
        TerminalSafety.blockReason(command)?.let { reason ->
            return TerminalRunResult(error = reason)
        }
        return when (state()) {
            ShizukuState.NOT_INSTALLED -> TerminalRunResult(
                error = "Shizuku is not installed. Install it from ${CodeHarness.SHIZUKU_URL} and start it.",
            )
            ShizukuState.NOT_RUNNING -> TerminalRunResult(
                error = "Shizuku is not running. Open Shizuku and start its service first.",
            )
            ShizukuState.NOT_AUTHORIZED -> TerminalRunResult(
                error = "LocalWarmEdge is not authorized in Shizuku. Tap Grant Shizuku access in " +
                    "Tools -> Shizuku, approve it in Shizuku, then retry.",
            )
            ShizukuState.AUTHORIZED -> withContext(Dispatchers.IO) {
                try {
                    val service = obtainService()
                    parseResult(service.runCommand(command, workDir, timeoutSeconds))
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    TerminalRunResult(
                        error = "Shizuku command failed: " +
                            (error.message ?: error.javaClass.simpleName),
                    )
                }
            }
        }
    }

    private suspend fun obtainService(): IShizukuShellService {
        shellService?.let { service ->
            if (runCatching { service.asBinder().pingBinder() }.getOrDefault(false)) return service
        }
        return bindMutex.withLock {
            shellService?.let { service ->
                if (runCatching { service.asBinder().pingBinder() }.getOrDefault(false)) {
                    return@withLock service
                }
            }
            val deferred = CompletableDeferred<IShizukuShellService>()
            val serviceConnection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                    val service = if (binder != null && binder.pingBinder()) {
                        IShizukuShellService.Stub.asInterface(binder)
                    } else {
                        null
                    }
                    if (service != null) {
                        shellService = service
                        if (!deferred.isCompleted) deferred.complete(service)
                    } else if (!deferred.isCompleted) {
                        deferred.completeExceptionally(
                            IllegalStateException("Invalid Shizuku user service binder."),
                        )
                    }
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    shellService = null
                }
            }
            connection = serviceConnection
            try {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
                withTimeoutOrNull(BIND_TIMEOUT_MS) { deferred.await() }
                    ?: throw IllegalStateException(
                        "Timed out binding the Shizuku user service. Make sure Shizuku is " +
                            "running and LocalWarmEdge is authorized.",
                    )
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                runCatching {
                    Shizuku.unbindUserService(userServiceArgs, serviceConnection, false)
                }
                connection = null
                throw error
            }
        }
    }

    private fun parseResult(raw: String): TerminalRunResult {
        val json = runCatching { JSONObject(raw) }.getOrNull()
            ?: return TerminalRunResult(
                error = "Shizuku returned an invalid response: ${raw.take(200)}",
            )
        val exitCode = if (json.isNull("exitCode")) null else json.optInt("exitCode")
        val output = json.optString("output")
        val timedOut = json.optBoolean("timedOut")
        val error = if (json.isNull("error")) {
            null
        } else {
            json.optString("error").takeIf { it.isNotBlank() }
        }
        return TerminalRunResult(
            exitCode = exitCode,
            output = output,
            timedOut = timedOut,
            error = error,
        )
    }

    fun openApp(): Boolean = runCatching {
        val intent = appContext.packageManager
            .getLaunchIntentForPackage(CodeHarness.SHIZUKU_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openWebsite(): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, CodeHarness.SHIZUKU_URL.toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    /** Opens the Shizuku app when installed, otherwise its official website. */
    fun open(): Boolean = if (isInstalled() && openApp()) true else openWebsite()

    private companion object {
        const val PERMISSION_REQUEST_CODE = 0x5348
        const val SERVICE_VERSION = 1
        const val BIND_TIMEOUT_MS = 10_000L
    }
}
