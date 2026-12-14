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
package io.github.host4ideas.localwarmedge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.rag.DocumentIndexScheduler
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater

/** Reschedules document indexing and optionally pre-warms after a reboot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val app = context.applicationContext as? LocalWarmEdgeApp ?: return
        DocumentIndexScheduler.schedulePeriodic(context)
        WidgetUpdater.updateAsync(context)
        if (app.container.settings.prewarmOnBootValue()) {
            AiWarmService.requestPrewarm(context)
        }
    }
}

/**
 * Registers ACTION_USER_PRESENT at runtime. This broadcast cannot be declared in the manifest, so
 * unlock pre-warm is active whenever the app process is alive and the user enables the setting.
 */
object UnlockPrewarmController {
    private var registered = false

    fun register(context: Context) {
        if (registered) return
        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_USER_PRESENT) return
                val app = appContext as? LocalWarmEdgeApp ?: return
                if (!app.container.settings.prewarmOnUnlockValue()) return
                AiWarmService.requestPrewarm(appContext)
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            registered = true
        }
    }
}
