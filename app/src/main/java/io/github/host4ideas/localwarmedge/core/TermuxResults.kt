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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred

/** A pending Termux command result, keyed by the PendingIntent request code. */
data class TermuxResultRoute(
    val requestCode: Int,
    val token: String,
    val result: CompletableDeferred<TerminalRunResult>,
)

/**
 * In-process registry that lets [TermuxBridge] wait for the result Termux sends through a
 * PendingIntent. A random token prevents a third-party app from spoofing the result broadcast.
 */
object TermuxResultRegistry {
    private val sequence = AtomicInteger(10_000)
    private val pending = ConcurrentHashMap<Int, Pending>()

    private data class Pending(
        val token: String,
        val result: CompletableDeferred<TerminalRunResult>,
    )

    fun register(): TermuxResultRoute {
        val requestCode = sequence.incrementAndGet()
        val route = TermuxResultRoute(
            requestCode = requestCode,
            token = UUID.randomUUID().toString(),
            result = CompletableDeferred(),
        )
        pending[requestCode] = Pending(route.token, route.result)
        return route
    }

    fun deliver(requestCode: Int, token: String?, result: TerminalRunResult): Boolean {
        val entry = pending[requestCode] ?: return false
        if (entry.token != token) return false
        if (!pending.remove(requestCode, entry)) return false
        entry.result.complete(result)
        return true
    }

    fun forget(requestCode: Int) {
        pending.remove(requestCode)
    }
}

/**
 * Receives the result bundle Termux sends back through the RUN_COMMAND PendingIntent, including
 * setup errors such as `allow-external-apps=false`, a missing permission or a bad work directory.
 */
class TermuxResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, -1)
        val token = intent.getStringExtra(EXTRA_TOKEN)
        val bundle = intent.getBundleExtra(EXTRA_TERMUX_RESULT)
        val result = if (bundle == null) {
            TerminalRunResult(error = "Termux returned an empty result. Check its notification.")
        } else {
            TerminalResultFormat.runResult(
                stdout = bundle.getString(KEY_STDOUT),
                stderr = bundle.getString(KEY_STDERR),
                exitCode = if (bundle.containsKey(KEY_EXIT_CODE)) {
                    bundle.getInt(KEY_EXIT_CODE)
                } else {
                    null
                },
                errCode = bundle.getInt(KEY_ERR, TerminalResultFormat.NO_TERMUX_ERROR),
                errMsg = bundle.getString(KEY_ERRMSG),
            )
        }
        TermuxResultRegistry.deliver(requestCode, token, result)
    }

    companion object {
        const val EXTRA_REQUEST_CODE = "io.github.host4ideas.localwarmedge.termux.REQUEST_CODE"
        const val EXTRA_TOKEN = "io.github.host4ideas.localwarmedge.termux.TOKEN"

        // Keys from TermuxConstants.TERMUX_APP.TERMUX_SERVICE and
        // TermuxConstants.TERMUX_APP.RUN_COMMAND_SERVICE.
        const val EXTRA_TERMUX_RESULT = "result"
        const val KEY_STDOUT = "stdout"
        const val KEY_STDERR = "stderr"
        const val KEY_EXIT_CODE = "exitCode"
        const val KEY_ERR = "err"
        const val KEY_ERRMSG = "errmsg"
    }
}
