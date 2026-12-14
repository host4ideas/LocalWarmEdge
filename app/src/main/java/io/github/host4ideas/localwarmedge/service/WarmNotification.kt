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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.host4ideas.localwarmedge.MainActivity
import io.github.host4ideas.localwarmedge.R

/** Builds the silent, low-priority keep-alive notification with an instant "Unload RAM" action. */
object WarmNotification {
    const val CHANNEL_ID = "warm_engine"
    const val NOTIFICATION_ID = 4101

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Warm model keep-alive",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows when a local model is held in RAM. Silent and dismissible only by stopping the warm session."
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context, snapshot: WarmSnapshot, ttlLabel: String): Notification {
        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val unload = PendingIntent.getService(
            context,
            1,
            Intent(context, AiWarmService::class.java)
                .setAction(AiWarmService.ACTION_UNLOAD)
                .putExtra(AiWarmService.EXTRA_MANUAL_UNLOAD, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = WarmStatusText.notificationTitle(snapshot.phase, snapshot.profileTitle)
        val text = when (snapshot.phase) {
            WarmPhase.READY -> {
                val model = snapshot.modelName?.takeIf { it.isNotBlank() } ?: "on-device model"
                "$model in RAM · $ttlLabel"
            }
            WarmPhase.LOADING -> "Loading weights and prefilling the system prompt into the KV cache…"
            WarmPhase.ERROR -> snapshot.message ?: "Open the app to import or select a model."
            WarmPhase.IDLE -> "No model is loaded."
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_warm)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(R.drawable.ic_stat_unload, "Unload RAM", unload)
            .build()
    }
}
