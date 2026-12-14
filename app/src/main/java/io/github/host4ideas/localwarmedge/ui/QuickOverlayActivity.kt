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
package io.github.host4ideas.localwarmedge.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.MainActivity
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.ui.components.BrandMark
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.components.ReasoningBlock
import io.github.host4ideas.localwarmedge.ui.components.WarmDot
import io.github.host4ideas.localwarmedge.ui.components.WarmStatusPill
import io.github.host4ideas.localwarmedge.ui.theme.LocalWarmEdgeTheme
import io.github.host4ideas.localwarmedge.service.WarmStatusText
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater
import kotlinx.coroutines.delay

/**
 * Translucent, bottom-sheet style entry point launched by Glance widgets and notification actions.
 * For PREWARM/UNLOAD modes it performs the action and immediately finishes without showing UI.
 */
class QuickOverlayActivity : ComponentActivity() {
    private val chatId: Long by lazy { intent.getLongExtra(EXTRA_CHAT_ID, -1L) }
    private val mode: String by lazy { intent.getStringExtra(EXTRA_MODE) ?: MODE_PROMPT }
    private val isSpecialMode: Boolean get() = mode == MODE_PREWARM || mode == MODE_UNLOAD

    private val viewModel: QuickOverlayViewModel by viewModels {
        QuickOverlayViewModel.Factory(application as LocalWarmEdgeApp, chatId, mode)
    }

    private val warmClient get() = (application as LocalWarmEdgeApp).container.warmClient
    private var openedFullApp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.setDimAmount(0.47f)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        when (mode) {
            MODE_PREWARM -> {
                window.setWindowAnimations(0)
                val targetId = chatId.takeIf { it > 0L }
                    ?: (application as LocalWarmEdgeApp).container.settings.activeProfileIdValue()
                if (targetId > 0L) {
                    warmClient.prewarm(targetId)
                    Toast.makeText(this, "Pre-warming chat into RAM…", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Choose a preloaded chat first.", Toast.LENGTH_SHORT).show()
                }
                finish()
                return
            }
            MODE_UNLOAD -> {
                window.setWindowAnimations(0)
                warmClient.unload(manual = true)
                Toast.makeText(this, "Warm model unloaded from RAM.", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }

        setContent {
            LocalWarmEdgeTheme {
                QuickOverlayScreen(
                    viewModel = viewModel,
                    onClose = { finish() },
                    onOpenFullApp = {
                        openedFullApp = true
                        val targetId = viewModel.profile.value?.id
                            ?: chatId.takeIf { it > 0L }
                        val intent = Intent(this, MainActivity::class.java)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                            )
                        if (targetId != null && targetId > 0L) {
                            intent.putExtra(MainActivity.EXTRA_CHAT_ID, targetId)
                        }
                        startActivity(intent)
                        finish()
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (isSpecialMode) return
        warmClient.connect()
    }

    override fun onStop() {
        if (!isSpecialMode) {
            WidgetUpdater.updateAsync(this)
            warmClient.disconnect()
        }
        super.onStop()
    }

    override fun onDestroy() {
        if (!isSpecialMode && isFinishing) {
            viewModel.onClosed(
                isChangingConfigurations = isChangingConfigurations,
                openedFullApp = openedFullApp,
            )
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_MODE = "extra_mode"
        const val MODE_PROMPT = "prompt"
        const val MODE_SEARCH_DOCS = "search_docs"
        const val MODE_PREWARM = "prewarm"
        const val MODE_UNLOAD = "unload"
    }
}

@Composable
private fun QuickOverlayScreen(
    viewModel: QuickOverlayViewModel,
    onClose: () -> Unit,
    onOpenFullApp: () -> Unit,
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val warm by viewModel.warm.collectAsStateWithLifecycle()
    val turns by viewModel.turns.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val hasModel by viewModel.hasModel.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val warmOnInput by viewModel.warmOnInput.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    var useDocs by rememberSaveable(profile?.id) {
        mutableStateOf(viewModel.initialUseDocs || profile?.useDocumentContext == true)
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            input = spoken
            viewModel.onChatInput()
        }
    }

    fun send() {
        val value = input
        if (value.isBlank() || streaming != null) return
        viewModel.send(value, useDocs)
        input = ""
    }

    LaunchedEffect(Unit) {
        delay(240)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    val itemCount = turns.size + if (streaming != null) 1 else 0
    LaunchedEffect(itemCount, streaming?.text?.length) {
        if (itemCount > 0) {
            listState.scrollToItem((itemCount - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ComposeColor.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .imePadding()
                .testTag("quick_overlay"),
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandMark()
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            profile?.title ?: "Quick AI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WarmDot(warm.phase, size = 7.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                WarmStatusText.overlayDetail(warm.phase, warmOnInput),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    WarmStatusPill(
                        snapshot = warm,
                        compact = true,
                        onClick = viewModel::warmToggle,
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("quick_close"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close quick AI")
                    }
                }

                AnimatedVisibility(visible = notice != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                notice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                viewModel.dismissNotice()
                                onOpenFullApp()
                            }) { Text("Open app") }
                        }
                    }
                }

                if (!hasModel) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "One import away",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Add a .litertlm model in the full app. Widgets share the same warm " +
                                    "session and local document index.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = onOpenFullApp) {
                                Text("Open LocalWarmEdge")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(modifier = Modifier.heightIn(min = 120.dp, max = 340.dp)) {
                    if (turns.isEmpty() && streaming == null) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Auto-focused. Type or dictate — no cold navigation.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SuggestionChip(viewModel.initialUseDocs) { prompt ->
                                    input = prompt
                                    viewModel.onChatInput()
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
                        ) {
                            items(turns, key = { it.id }) { turn ->
                                QuickTurnView(turn)
                            }
                            val liveStream = streaming
                            if (liveStream != null) {
                                item { QuickStreamingView(viewModel, liveStream) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (hasModel) {
                    Row(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = useDocs,
                            onClick = {
                                if (profile?.useDocumentContext != true) useDocs = !useDocs
                            },
                            enabled = profile?.useDocumentContext != true,
                            label = {
                                Text(
                                    if (profile?.useDocumentContext == true) {
                                        "Local docs · always on"
                                    } else {
                                        "Search local docs"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            modifier = Modifier.height(28.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Top-K FTS5 snippets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    TextField(
                        value = input,
                        onValueChange = {
                            input = it
                            if (it.isNotBlank()) viewModel.onChatInput()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag("quick_input"),
                        placeholder = {
                            Text(
                                if (useDocs) "Search your local documents…" else "Ask anything…",
                                maxLines = 1,
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = ComposeColor.Transparent,
                            unfocusedIndicatorColor = ComposeColor.Transparent,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your question")
                                    }
                                    try {
                                        speechLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "No speech recognizer installed.",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Voice dictation",
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        },
                    )
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = { if (streaming != null) viewModel.stop() else send() },
                        enabled = streaming != null || (hasModel && input.isNotBlank()),
                        modifier = Modifier
                            .size(46.dp)
                            .testTag(if (streaming != null) "quick_stop" else "quick_send"),
                    ) {
                        Icon(
                            if (streaming != null) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (streaming != null) "Stop" else "Send",
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "On-device · prompts never leave the phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onOpenFullApp,
                        modifier = Modifier.testTag("quick_open_app"),
                    ) {
                        Text("Full app", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTurnView(turn: QuickTurn) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                modifier = Modifier.fillMaxWidth(0.86f),
            ) {
                Text(
                    turn.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                )
            }
        }
        Surface(
            color = if (turn.isError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
            modifier = Modifier.fillMaxWidth(0.94f),
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                if (turn.sourceCount > 0) {
                    InfoChip(
                        text = "${turn.sourceCount} local passage" +
                            if (turn.sourceCount == 1) "" else "s",
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (!turn.thinking.isNullOrBlank()) {
                    ReasoningBlock(
                        text = turn.thinking,
                        stateKey = "turn-${turn.id}",
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    turn.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (turn.isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun QuickStreamingView(
    viewModel: QuickOverlayViewModel,
    streaming: QuickStreaming,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                modifier = Modifier.fillMaxWidth(0.86f),
            ) {
                Text(
                    streaming.prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                )
            }
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
            modifier = Modifier.fillMaxWidth(0.94f),
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WarmDot(io.github.host4ideas.localwarmedge.service.WarmPhase.LOADING, size = 7.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (streaming.started) "Streaming from RAM" else "Warming + prefilling…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (streaming.sourceCount > 0) {
                        Spacer(Modifier.width(6.dp))
                        InfoChip(
                            "${streaming.sourceCount} docs",
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (!streaming.thinking.isNullOrBlank() && streaming.text.isBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Thinking…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                if (!streaming.thinking.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    ReasoningBlock(
                        text = streaming.thinking,
                        stateKey = "stream-${streaming.requestId}",
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (streaming.text.isBlank()) "…" else streaming.text + "▌",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = viewModel::stop,
                    modifier = Modifier.height(28.dp),
                ) {
                    Text("Stop", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun SuggestionChip(docs: Boolean, onClick: (String) -> Unit) {
    val suggestions = if (docs) {
        listOf("Find pricing notes", "Summarize my docs")
    } else {
        listOf("Plan my day", "Explain briefly")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { suggestion ->
            OutlinedButton(onClick = { onClick(suggestion) }) {
                Text(suggestion, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}
