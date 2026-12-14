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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.Action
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.service.WarmStatusStore
import io.github.host4ideas.localwarmedge.service.WarmStatusText
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun widgetTheme() = MaterialColorProviders(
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

private data class DeckWidgetData(
    val chats: List<PreloadedChat>,
    val targets: WidgetTargets,
)

/**
 * 4x1 Quick AI Bar: status header plus Search Docs, Ask and one Warm/Unload toggle.
 */
class AiControlWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val snapshot = WarmStatusStore(context).read()
        val targets = withContext(Dispatchers.IO) {
            runCatching {
                val app = context.applicationContext as LocalWarmEdgeApp
                val all = app.container.preloadedChatRepository.getAll()
                val pinned = app.container.preloadedChatRepository.getPinned()
                resolveWidgetTargets(
                    chats = all,
                    pinned = pinned,
                    activeId = app.container.settings.activeProfileIdValue(),
                    selectedId = WidgetSelection.selectedChatId(context),
                    warmProfileId = snapshot.profileId,
                )
            }.getOrDefault(WidgetTargets(ask = null, docs = null, warm = null))
        }
        provideContent {
            GlanceTheme(colors = widgetTheme()) {
                QuickContent(snapshot = snapshot, targets = targets)
            }
        }
    }
}

class AiControlWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AiControlWidget()
}

@androidx.compose.runtime.Composable
private fun QuickContent(
    snapshot: WarmSnapshot,
    targets: WidgetTargets,
) {
    val context = LocalContext.current
    val warm = snapshot.isWarm || snapshot.isLoading
    val title = snapshot.profileTitle ?: targets.warm?.title ?: targets.ask?.title
        ?: "No chat selected"

    val docsAction = targets.docs?.let {
        actionStartActivity(
            WidgetIntents.quickOverlay(context, it.id, QuickOverlayActivity.MODE_SEARCH_DOCS),
        )
    } ?: actionStartActivity(WidgetIntents.openApp(context))
    val askAction = targets.ask?.let {
        actionStartActivity(
            WidgetIntents.quickOverlay(context, it.id, QuickOverlayActivity.MODE_PROMPT),
        )
    } ?: actionStartActivity(WidgetIntents.openApp(context))
    val warmAction = if (warm) {
        actionStartActivity(
            WidgetIntents.quickOverlay(
                context,
                targets.warm?.id,
                QuickOverlayActivity.MODE_UNLOAD,
            ),
        )
    } else {
        targets.warm?.let {
            actionStartActivity(
                WidgetIntents.quickOverlay(context, it.id, QuickOverlayActivity.MODE_PREWARM),
            )
        } ?: actionStartActivity(WidgetIntents.openApp(context))
    }

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ColorProvider(WidgetPalette.Background))
            .cornerRadius(22.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(snapshot)
            Spacer(modifier = GlanceModifier.width(7.dp))
            Text(
                text = title,
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextPrimary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            StatusLabel(snapshot)
        }

        Spacer(modifier = GlanceModifier.height(5.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactButton(
                text = "Search Docs",
                modifier = GlanceModifier.defaultWeight().height(30.dp),
                onClick = docsAction,
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
            CompactButton(
                text = "Ask",
                modifier = GlanceModifier.defaultWeight().height(30.dp),
                onClick = askAction,
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
            CompactButton(
                text = if (warm) "Unload" else "Warm",
                modifier = GlanceModifier.defaultWeight().height(30.dp),
                emphasized = !warm,
                onClick = warmAction,
            )
        }
    }
}

/**
 * 4x2 Preloaded Chat Deck: up to four pinned chat shortcuts and one Warm/Unload toggle.
 */
class PreloadedChatDeckWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val snapshot = WarmStatusStore(context).read()
        val data = withContext(Dispatchers.IO) {
            runCatching {
                val app = context.applicationContext as LocalWarmEdgeApp
                val chats = app.container.preloadedChatRepository.getPinned()
                val all = app.container.preloadedChatRepository.getAll()
                val targets = resolveWidgetTargets(
                    chats = all,
                    pinned = chats,
                    activeId = app.container.settings.activeProfileIdValue(),
                    selectedId = WidgetSelection.selectedChatId(context),
                    warmProfileId = snapshot.profileId,
                )
                DeckWidgetData(chats = chats, targets = targets)
            }.getOrDefault(
                DeckWidgetData(
                    chats = emptyList(),
                    targets = WidgetTargets(ask = null, docs = null, warm = null),
                ),
            )
        }
        provideContent {
            GlanceTheme(colors = widgetTheme()) {
                DeckContent(snapshot = snapshot, data = data)
            }
        }
    }
}

class PreloadedChatDeckWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PreloadedChatDeckWidget()
}

@androidx.compose.runtime.Composable
private fun DeckContent(
    snapshot: WarmSnapshot,
    data: DeckWidgetData,
) {
    val context = LocalContext.current
    val warm = snapshot.isWarm || snapshot.isLoading
    val chats = data.chats
    val warmTarget = data.targets.warm
    val warmAction = if (warm) {
        actionStartActivity(
            WidgetIntents.quickOverlay(
                context,
                warmTarget?.id,
                QuickOverlayActivity.MODE_UNLOAD,
            ),
        )
    } else {
        warmTarget?.let {
            actionStartActivity(
                WidgetIntents.quickOverlay(context, it.id, QuickOverlayActivity.MODE_PREWARM),
            )
        } ?: actionStartActivity(WidgetIntents.openApp(context))
    }

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ColorProvider(WidgetPalette.Background))
            .cornerRadius(22.dp)
            .padding(8.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(snapshot)
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "Preloaded chats",
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextPrimary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            StatusLabel(snapshot)
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        if (chats.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().height(60.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Pin chats in LocalWarmEdge to fill this deck.",
                    style = TextStyle(
                        color = ColorProvider(WidgetPalette.TextSecondary),
                        fontSize = 9.sp,
                    ),
                    maxLines = 2,
                )
            }
        } else {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    ChatSlot(
                        chat = chats.getOrNull(0),
                        modifier = GlanceModifier.defaultWeight().height(28.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    ChatSlot(
                        chat = chats.getOrNull(1),
                        modifier = GlanceModifier.defaultWeight().height(28.dp),
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    ChatSlot(
                        chat = chats.getOrNull(2),
                        modifier = GlanceModifier.defaultWeight().height(28.dp),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    ChatSlot(
                        chat = chats.getOrNull(3),
                        modifier = GlanceModifier.defaultWeight().height(28.dp),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        CompactButton(
            text = if (warm) "Unload" else "Warm",
            modifier = GlanceModifier.fillMaxWidth().height(28.dp),
            emphasized = !warm,
            onClick = warmAction,
        )
    }
}

@androidx.compose.runtime.Composable
private fun ChatSlot(
    chat: PreloadedChat?,
    modifier: GlanceModifier,
) {
    if (chat == null) {
        Spacer(modifier = modifier)
    } else {
        ChatCard(chat = chat, modifier = modifier)
    }
}

@androidx.compose.runtime.Composable
private fun ChatCard(
    chat: PreloadedChat,
    modifier: GlanceModifier,
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .background(ColorProvider(WidgetPalette.Card))
            .cornerRadius(8.dp)
            .clickable(actionStartActivity(WidgetIntents.openApp(context, chat.id)))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = chat.title,
            style = TextStyle(
                color = ColorProvider(WidgetPalette.TextPrimary),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@androidx.compose.runtime.Composable
private fun StatusDot(snapshot: WarmSnapshot) {
    Box(
        modifier = GlanceModifier.size(8.dp)
            .background(ColorProvider(snapshot.dotColor()))
            .cornerRadius(4.dp),
    ) {}
}

@androidx.compose.runtime.Composable
private fun StatusLabel(snapshot: WarmSnapshot) {
    Box(
        modifier = GlanceModifier.width(56.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            text = WarmStatusText.label(snapshot.phase, compact = true),
            style = TextStyle(
                color = ColorProvider(snapshot.dotColor()),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
            ),
            maxLines = 1,
        )
    }
}

@androidx.compose.runtime.Composable
private fun CompactButton(
    text: String,
    modifier: GlanceModifier,
    emphasized: Boolean = false,
    onClick: Action,
) {
    Button(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = true,
        style = TextStyle(
            color = ColorProvider(if (emphasized) WidgetPalette.Background else WidgetPalette.TextPrimary),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
        ),
        colors = ButtonDefaults.buttonColors(
            backgroundColor = ColorProvider(if (emphasized) WidgetPalette.Ember else WidgetPalette.CardPressed),
            contentColor = ColorProvider(if (emphasized) WidgetPalette.Background else WidgetPalette.TextPrimary),
        ),
    )
}
