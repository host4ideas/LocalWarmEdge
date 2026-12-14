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
package io.github.host4ideas.localwarmedge.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.glance.appwidget.updateAll
import io.github.host4ideas.localwarmedge.MainActivity
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.service.WarmStatusText
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object WidgetPalette {
    val Background = Color(0xFF10151D)
    val Card = Color(0xFF1B2431)
    val CardPressed = Color(0xFF243044)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF9AA7B8)
    val Ember = Color(0xFFFF8A3D)
    val Gold = Color(0xFFFFC857)
    val Green = Color(0xFF4ADE80)
    val Amber = Color(0xFFFBBF24)
    val Gray = Color(0xFF64748B)
    val Red = Color(0xFFF87171)
}

fun WarmSnapshot.dotColor(): Color = when (phase) {
    WarmPhase.READY -> WidgetPalette.Green
    WarmPhase.LOADING -> WidgetPalette.Amber
    WarmPhase.ERROR -> WidgetPalette.Red
    WarmPhase.IDLE -> WidgetPalette.Gray
}

fun WarmSnapshot.shortLabel(): String = WarmStatusText.label(phase, compact = true)

fun PreloadedChat.widgetSubtitle(): String = when {
    supportsVision -> "Vision + text"
    useDocumentContext -> "Local docs RAG"
    backend.name == "CPU" -> "CPU · low power"
    else -> "GPU · fast chat"
}

object WidgetSelection {
    private const val PREFS = "widget_selection"
    private const val KEY_CHAT_ID = "chat_id"

    fun selectedChatId(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_CHAT_ID, 0L)

    fun setSelectedChatId(context: Context, chatId: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_CHAT_ID, chatId)
            .apply()
    }
}

object WidgetIntents {
    fun quickOverlay(
        context: Context,
        chatId: Long?,
        mode: String,
    ): Intent = Intent(context, QuickOverlayActivity::class.java).apply {
        if (chatId != null) putExtra(QuickOverlayActivity.EXTRA_CHAT_ID, chatId)
        putExtra(QuickOverlayActivity.EXTRA_MODE, mode)
    }

    /** Opens the full app with the requested preloaded chat selected. */
    fun openApp(context: Context, chatId: Long? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            if (chatId != null && chatId > 0L) {
                putExtra(MainActivity.EXTRA_CHAT_ID, chatId)
            }
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
}

object WidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAsync(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching { AiControlWidget().updateAll(appContext) }
            runCatching { PreloadedChatDeckWidget().updateAll(appContext) }
        }
    }

    suspend fun updateAll(context: Context) {
        runCatching { AiControlWidget().updateAll(context.applicationContext) }
        runCatching { PreloadedChatDeckWidget().updateAll(context.applicationContext) }
    }
}
