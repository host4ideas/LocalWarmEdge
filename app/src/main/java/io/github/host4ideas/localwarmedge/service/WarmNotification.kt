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
