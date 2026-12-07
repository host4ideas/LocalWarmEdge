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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import io.github.host4ideas.localwarmedge.R
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.service.WarmStatusStore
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

/**
 * 4x1 Quick AI Bar: live warm status, Search Docs, instant prompt and a pre-warm/unload toggle.
 * Every action opens the translucent [QuickOverlayActivity] so Android grants a foreground-service
 * start from a user-visible Activity.
 */
class AiControlWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val app = context.applicationContext as LocalWarmEdgeApp
        val snapshot = WarmStatusStore(context).read()
        val profiles = withContext(Dispatchers.IO) {
            runCatching {
                val activeId = app.container.settings.activeProfileIdValue()
                val active = app.container.preloadedChatRepository.get(activeId)
                    ?: app.container.preloadedChatRepository.first()
                val all = app.container.preloadedChatRepository.getAll()
                active to all
            }.getOrDefault(null to emptyList())
        }
        val activeProfile = profiles.first
        val docsProfile = profiles.second.firstOrNull { it.useDocumentContext } ?: activeProfile

        provideContent {
            GlanceTheme(colors = widgetTheme()) {
                QuickContent(
                    snapshot = snapshot,
                    activeProfile = activeProfile,
                    docsProfile = docsProfile,
                )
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
    activeProfile: PreloadedChat?,
    docsProfile: PreloadedChat?,
) {
    val context = LocalContext.current
    val chatId = activeProfile?.id
    val warm = snapshot.isWarm || snapshot.isLoading
    val statusLabel = snapshot.shortLabel()
    val title = snapshot.profileTitle ?: activeProfile?.title ?: "No chat selected"

    Column(
        modifier = GlanceModifier.fillMaxSize()
            .background(ColorProvider(WidgetPalette.Background))
            .cornerRadius(22.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
            Spacer(modifier = GlanceModifier.width(7.dp))
            Text(
                text = "LocalWarmEdge",
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = title,
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextSecondary),
                    fontSize = 10.sp,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                text = "$statusLabel · $",
                style = TextStyle(
                    color = ColorProvider(snapshot.dotColor()),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactButton(
                text = "Search Docs",
                modifier = GlanceModifier.defaultWeight().height(32.dp),
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(context, docsProfile?.id, QuickOverlayActivity.MODE_SEARCH_DOCS),
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            CompactButton(
                text = "Ask",
                modifier = GlanceModifier.defaultWeight().height(32.dp),
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(context, chatId, QuickOverlayActivity.MODE_PROMPT),
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            CompactButton(
                text = if (warm) "Unload" else "Warm",
                modifier = GlanceModifier.defaultWeight().height(32.dp),
                emphasized = !warm,
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(
                        context,
                        chatId,
                        if (warm) QuickOverlayActivity.MODE_UNLOAD else QuickOverlayActivity.MODE_PREWARM,
                    ),
                ),
            )
        }
    }
}

/**
 * 4x3 Preloaded Chat Deck: up to four pinned chat shortcuts plus Warm and Unload controls.
 * Tapping a chat opens the full app with that preloaded chat selected.
 */
class PreloadedChatDeckWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val app = context.applicationContext as LocalWarmEdgeApp
        val snapshot = WarmStatusStore(context).read()
        val chats = withContext(Dispatchers.IO) {
            runCatching { app.container.preloadedChatRepository.getPinned() }
                .getOrDefault(emptyList())
        }
        val warmTargetId = WidgetSelection.selectedChatId(context).takeIf { it > 0L }
            ?: app.container.settings.activeProfileIdValue().takeIf { it > 0L }
            ?: chats.firstOrNull()?.id
        provideContent {
            GlanceTheme(colors = widgetTheme()) {
                DeckContent(snapshot, chats, warmTargetId)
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
    chats: List<PreloadedChat>,
    warmTargetId: Long?,
) {
    val context = LocalContext.current
    val warm = snapshot.isWarm || snapshot.isLoading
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
            Image(
                provider = ImageProvider(R.drawable.ic_stat_warm),
                contentDescription = null,
                modifier = GlanceModifier.size(14.dp),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "Preloaded chats",
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextPrimary),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = snapshot.shortLabel(),
                style = TextStyle(
                    color = ColorProvider(snapshot.dotColor()),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        if (chats.isEmpty()) {
            Text(
                text = "Pin chats in LocalWarmEdge to fill this deck.",
                style = TextStyle(
                    color = ColorProvider(WidgetPalette.TextSecondary),
                    fontSize = 11.sp,
                ),
                maxLines = 2,
            )
        } else {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    chats.getOrNull(0)?.let { ChatCard(it) }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    chats.getOrNull(2)?.let { ChatCard(it) }
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    chats.getOrNull(1)?.let { ChatCard(it) }
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    chats.getOrNull(3)?.let { ChatCard(it) }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(7.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactButton(
                text = "Warm",
                modifier = GlanceModifier.defaultWeight().height(30.dp),
                emphasized = !warm,
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(
                        context,
                        warmTargetId,
                        QuickOverlayActivity.MODE_PREWARM,
                    ),
                ),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            CompactButton(
                text = "Unload",
                modifier = GlanceModifier.defaultWeight().height(30.dp),
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(
                        context,
                        warmTargetId,
                        QuickOverlayActivity.MODE_UNLOAD,
                    ),
                ),
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun ChatCard(chat: PreloadedChat) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier.fillMaxWidth()
            .height(42.dp)
            .background(ColorProvider(WidgetPalette.Card))
            .cornerRadius(12.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clickable(
                actionStartActivity(WidgetIntents.openApp(context, chat.id)),
            ),
    ) {
        Text(
            text = chat.title,
            style = TextStyle(
                color = ColorProvider(WidgetPalette.TextPrimary),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = chat.widgetSubtitle(),
            style = TextStyle(
                color = ColorProvider(WidgetPalette.TextSecondary),
                fontSize = 8.sp,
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
    onClick: androidx.glance.action.Action,
) {
    Button(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = true,
        style = TextStyle(
            color = ColorProvider(if (emphasized) WidgetPalette.Background else WidgetPalette.TextPrimary),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        ),
        colors = ButtonDefaults.buttonColors(
            backgroundColor = ColorProvider(if (emphasized) WidgetPalette.Ember else WidgetPalette.CardPressed),
            contentColor = ColorProvider(if (emphasized) WidgetPalette.Background else WidgetPalette.TextPrimary),
        ),
    )
}
