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
