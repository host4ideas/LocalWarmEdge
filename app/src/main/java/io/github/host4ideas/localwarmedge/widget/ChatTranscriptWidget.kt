/*
 * Copyright 2026 LocalWarmEdge contributors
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
 */
package io.github.host4ideas.localwarmedge.widget

import android.content.Context
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
import io.github.host4ideas.localwarmedge.service.WarmStatusStore
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 4x4 conversation widget. Android app widgets cannot host an editable text field, so the Reply
 * action opens the translucent overlay with the keyboard focused; the widget still shows the real
 * transcript and stays warm.
 */
class ChatTranscriptWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val app = context.applicationContext as LocalWarmEdgeApp
        val snapshot = WarmStatusStore(context).read()
        val data = withContext(Dispatchers.IO) {
            runCatching {
                val activeId = app.container.settings.activeProfileIdValue()
                val profile = app.container.preloadedChatRepository.get(activeId)
                    ?: app.container.preloadedChatRepository.first()
                val messages = profile?.let {
                    app.container.chatRepository.recent(it.id, 4).asReversed()
                }.orEmpty()
                profile to messages
            }.getOrDefault(null to emptyList())
        }
        provideContent {
            GlanceTheme(colors = chatWidgetTheme()) {
                ChatContent(
                    context = context,
                    snapshot = snapshot,
                    profileTitle = data.first?.title ?: "No chat selected",
                    profileId = data.first?.id,
                    messages = data.second,
                )
            }
        }
    }
}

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
    snapshot: io.github.host4ideas.localwarmedge.service.WarmSnapshot,
    profileTitle: String,
    profileId: Long?,
    messages: List<ChatMessage>,
) {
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
                text = profileTitle,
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
        Spacer(GlanceModifier.height(8.dp))
        if (messages.isEmpty()) {
            Text(
                text = "No messages yet. Tap Reply to start a warm chat.",
                style = TextStyle(color = ColorProvider(WidgetPalette.TextSecondary), fontSize = 11.sp),
                maxLines = 3,
            )
        } else {
            messages.forEach { message ->
                val isUser = message.role == ChatRole.USER
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(bottom = 5.dp),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                ) {
                    Text(
                        text = (if (isUser) "You · " else "AI · ") +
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
        Spacer(GlanceModifier.defaultWeight())
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactWidgetButton(
                text = "Reply",
                modifier = GlanceModifier.defaultWeight().height(34.dp),
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(context, profileId, QuickOverlayActivity.MODE_PROMPT),
                ),
            )
            Spacer(GlanceModifier.width(6.dp))
            CompactWidgetButton(
                text = "Open",
                modifier = GlanceModifier.defaultWeight().height(34.dp),
                onClick = actionStartActivity(
                    WidgetIntents.quickOverlay(context, profileId, QuickOverlayActivity.MODE_PROMPT),
                ),
            )
        }
    }
}

@Composable
private fun CompactWidgetButton(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    onClick: androidx.glance.action.Action,
) {
    Button(
        text = text,
        modifier = modifier,
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            backgroundColor = ColorProvider(WidgetPalette.Ember),
            contentColor = ColorProvider(WidgetPalette.Background),
        ),
        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
    )
}
