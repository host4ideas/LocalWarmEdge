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
package io.github.host4ideas.localwarmedge.widget

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders as MaterialColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.ChatRole
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.service.WarmStatusStore
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 4x4 chat widget. It follows the last preloaded chat selected in the app or from the widget and
 * shows that chat's recent messages. Android app widgets cannot host an editable text field, so
 * "Chat" opens the translucent, keyboard-focused overlay instead of the full app.
 */
class ChatTranscriptWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val app = context.applicationContext as LocalWarmEdgeApp
        val snapshot = WarmStatusStore(context).read()
        val data = withContext(Dispatchers.IO) {
            runCatching {
                val all = app.container.preloadedChatRepository.getAll()
                val selectedId = WidgetSelection.selectedChatId(context)
                val selected = all.firstOrNull { it.id == selectedId }
                    ?: all.firstOrNull { it.title.equals("Quick Assistant", ignoreCase = true) }
                    ?: app.container.preloadedChatRepository.get(
                        app.container.settings.activeProfileIdValue(),
                    )
                    ?: all.firstOrNull()
                val choices = (listOfNotNull(selected) + all.filter { it.isPinned } + all)
                    .distinctBy { it.id }
                    .take(4)
                val messages = selected?.let {
                    app.container.chatRepository.recent(it.id, 3).asReversed()
                }.orEmpty()
                WidgetChatData(selected, choices, messages)
            }.getOrDefault(WidgetChatData(null, emptyList(), emptyList()))
        }
        provideContent {
            GlanceTheme(colors = chatWidgetTheme()) {
                ChatContent(
                    context = context,
                    snapshot = snapshot,
                    data = data,
                )
            }
        }
    }
}

private data class WidgetChatData(
    val profile: PreloadedChat?,
    val choices: List<PreloadedChat>,
    val messages: List<ChatMessage>,
)

class ChatTranscriptWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChatTranscriptWidget()
}

private fun chatWidgetTheme() = MaterialColorProviders(
    lightColorScheme(
        primary = WidgetPalette.Ember,
        onPrimary = WidgetPalette.Background,
        surface = WidgetPalette.Background,
        onSurface = WidgetPalette.TextPrimary,
        surfaceVariant = WidgetPalette.Card,
        onSurfaceVariant = WidgetPalette.TextSecondary,
    ),
    darkColorScheme(
        primary = WidgetPalette.Ember,
        onPrimary = WidgetPalette.Background,
        surface = WidgetPalette.Background,
        onSurface = WidgetPalette.TextPrimary,
        surfaceVariant = WidgetPalette.Card,
        onSurfaceVariant = WidgetPalette.TextSecondary,
    ),
)

@Composable
private fun ChatContent(
    context: Context,
    snapshot: WarmSnapshot,
    data: WidgetChatData,
) {
    val selected = data.profile
    val selectedId = selected?.id
    val chatAction = actionStartActivity(
        if (selectedId != null) {
            WidgetIntents.quickOverlay(context, selectedId, QuickOverlayActivity.MODE_PROMPT)
        } else {
            WidgetIntents.openApp(context)
        },
    )
    val openAction = actionStartActivity(WidgetIntents.openApp(context, selectedId))

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ColorProvider(WidgetPalette.Background))
            .cornerRadius(22.dp)
            .padding(12.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier.size(9.dp)
                    .background(ColorProvider(snapshot.dotColor()))
                    .cornerRadius(6.dp),
            ) {}
            Spacer(GlanceModifier.width(7.dp))
            Text(
                text = selected?.title ?: "No chat selected",
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                text = snapshot.shortLabel(),
                style = TextStyle(
                    color = ColorProvider(snapshot.dotColor()),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        if (data.choices.isNotEmpty()) {
            Spacer(GlanceModifier.height(7.dp))
            if (data.choices.size <= 2) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    data.choices.forEachIndexed { index, chat ->
                        if (index > 0) Spacer(GlanceModifier.width(4.dp))
                        ChatChoiceChip(
                            chat = chat,
                            selected = chat.id == selectedId,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                    }
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        data.choices.getOrNull(0)?.let { chat ->
                            ChatChoiceChip(
                                chat = chat,
                                selected = chat.id == selectedId,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                        }
                        if (data.choices.size > 1) Spacer(GlanceModifier.width(4.dp))
                        data.choices.getOrNull(1)?.let { chat ->
                            ChatChoiceChip(
                                chat = chat,
                                selected = chat.id == selectedId,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                        }
                    }
                    if (data.choices.size > 2) {
                        Spacer(GlanceModifier.height(4.dp))
                        Row(modifier = GlanceModifier.fillMaxWidth()) {
                            data.choices.getOrNull(2)?.let { chat ->
                                ChatChoiceChip(
                                    chat = chat,
                                    selected = chat.id == selectedId,
                                    modifier = GlanceModifier.defaultWeight(),
                                )
                            }
                            if (data.choices.size > 3) Spacer(GlanceModifier.width(4.dp))
                            data.choices.getOrNull(3)?.let { chat ->
                                ChatChoiceChip(
                                    chat = chat,
                                    selected = chat.id == selectedId,
                                    modifier = GlanceModifier.defaultWeight(),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(GlanceModifier.height(7.dp))

        Column(modifier = GlanceModifier.fillMaxWidth()) {
            if (data.messages.isEmpty()) {
                Text(
                    text = if (selected == null) {
                        "Create a preloaded chat in LocalWarmEdge first."
                    } else {
                        "No messages yet. Tap Chat to start a warm conversation."
                    },
                    style = TextStyle(
                        color = ColorProvider(WidgetPalette.TextSecondary),
                        fontSize = 11.sp,
                    ),
                    maxLines = 3,
                )
            } else {
                data.messages.forEach { message ->
                    val isUser = message.role == ChatRole.USER
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().padding(bottom = 5.dp),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                    ) {
                        Text(
                            text = (if (isUser) "You: " else "AI: ") +
                                message.content.replace('\n', ' ').take(90),
                            style = TextStyle(
                                color = ColorProvider(
                                    if (isUser) WidgetPalette.Ember else WidgetPalette.TextPrimary,
                                ),
                                fontSize = 10.sp,
                            ),
                            maxLines = 2,
                        )
                    }
                }
            }
        }

        Spacer(GlanceModifier.defaultWeight())

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactWidgetButton(
                text = "Chat",
                modifier = GlanceModifier.defaultWeight().height(34.dp),
                emphasized = true,
                onClick = chatAction,
            )
            Spacer(GlanceModifier.width(6.dp))
            CompactWidgetButton(
                text = "Open app",
                modifier = GlanceModifier.defaultWeight().height(34.dp),
                onClick = openAction,
            )
        }
    }
}

@Composable
private fun ChatChoiceChip(
    chat: PreloadedChat,
    selected: Boolean,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .height(28.dp)
            .background(
                ColorProvider(if (selected) WidgetPalette.Ember else WidgetPalette.Card),
            )
            .cornerRadius(9.dp)
            .clickable(
                actionStartActivity(
                    WidgetIntents.quickOverlay(context, chat.id, QuickOverlayActivity.MODE_PROMPT),
                ),
            )
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = chat.title,
            style = TextStyle(
                color = ColorProvider(
                    if (selected) WidgetPalette.Background else WidgetPalette.TextSecondary,
                ),
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactWidgetButton(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    emphasized: Boolean = false,
    onClick: androidx.glance.action.Action,
) {
    Button(
        text = text,
        modifier = modifier,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            backgroundColor = ColorProvider(
                if (emphasized) WidgetPalette.Ember else WidgetPalette.CardPressed,
            ),
            contentColor = ColorProvider(
                if (emphasized) WidgetPalette.Background else WidgetPalette.TextPrimary,
            ),
        ),
        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
    )
}
