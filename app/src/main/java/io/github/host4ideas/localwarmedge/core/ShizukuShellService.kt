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

import android.content.Context
import android.os.RemoteException
import androidx.annotation.Keep
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess
import org.json.JSONObject

/**
 * Shizuku UserService that executes shell commands as the ADB shell user (UID 2000) or root when
 * Shizuku was started with root. Shizuku instantiates this class by name in a separate process;
 * keep the class and constructors from R8/ProGuard.
 */
@Keep
class ShizukuShellService : IShizukuShellService.Stub {
    @Keep
    constructor() : super()

    @Keep
    constructor(context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    @Throws(RemoteException::class)
    override fun runCommand(command: String, workDir: String?, timeoutSeconds: Int): String {
        val timeout = timeoutSeconds.coerceIn(1, MAX_TIMEOUT_SECONDS)
        val builder = ProcessBuilder("/system/bin/sh", "-c", command)
        if (!workDir.isNullOrBlank()) {
            val directory = File(workDir)
            if (directory.isDirectory) builder.directory(directory)
        }
        builder.redirectErrorStream(true)
        val process = try {
            builder.start()
        } catch (error: Exception) {
            return JSONObject()
                .put("error", error.message ?: "Could not start the Shizuku shell.")
                .toString()
        }
        val output = StringBuilder()
        val reader = Thread {
            runCatching {
                process.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(4096)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        synchronized(output) {
                            val remaining = MAX_OUTPUT_CHARS - output.length
                            if (remaining > 0) output.append(buffer, 0, read.coerceAtMost(remaining))
                        }
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
        val finished = process.waitFor(timeout.toLong(), TimeUnit.SECONDS)
        val result = JSONObject()
        if (!finished) {
            process.destroyForcibly()
            reader.join(1_000L)
            result.put("exitCode", JSONObject.NULL)
            result.put("timedOut", true)
            result.put("output", synchronized(output) { output.toString() })
            result.put("error", "Shizuku command timed out after $timeout s.")
            return result.toString()
        }
        reader.join(2_000L)
        result.put("exitCode", process.exitValue())
        result.put("timedOut", false)
        result.put("output", synchronized(output) { output.toString() })
        return result.toString()
    }

    private companion object {
        const val MAX_OUTPUT_CHARS = 30_000
        const val MAX_TIMEOUT_SECONDS = 120
    }
}
