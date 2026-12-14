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
package io.github.host4ideas.localwarmedge.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.core.CodeHarness
import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.ChatRole
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.StreamingUi
import io.github.host4ideas.localwarmedge.ui.components.GradientHero
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.components.ReasoningBlock
import io.github.host4ideas.localwarmedge.ui.components.WarmDot
import io.github.host4ideas.localwarmedge.ui.components.warmLabel
import io.github.host4ideas.localwarmedge.ui.theme.WarmAmber
import io.github.host4ideas.localwarmedge.ui.theme.WarmRed

@Composable
fun ChatScreen(
    viewModel: MainViewModel,
    onNavigateToModels: () -> Unit,
    onNavigateToProfiles: () -> Unit,
    pendingDraft: String? = null,
    onDraftConsumed: () -> Unit = {},
) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val activeModelPath by viewModel.activeModelPath.collectAsStateWithLifecycle()
    val streaming by viewModel.streaming.collectAsStateWithLifecycle()
    val warm by viewModel.warm.collectAsStateWithLifecycle()
    val pendingImage by viewModel.pendingImagePath.collectAsStateWithLifecycle()
    val remoteEnabled by viewModel.remoteEnabled.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val pendingDeviceAction by viewModel.pendingDeviceAction.collectAsStateWithLifecycle()
    val pendingCodingTask by viewModel.pendingCodingTask.collectAsStateWithLifecycle()
    val terminalProjectPath by viewModel.terminalProjectPath.collectAsStateWithLifecycle()

    val effectiveModelPath = activeProfile?.modelPath?.takeIf { it.isNotBlank() } ?: activeModelPath
    val hasModel = effectiveModelPath != null && models.any { it.path == effectiveModelPath }
    val canChat = hasModel || remoteEnabled
    val context = LocalContext.current
    val activity = LocalActivity.current
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var useDocs by remember(activeProfile?.id) {
        mutableStateOf(activeProfile?.useDocumentContext == true)
    }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pendingDraft) {
        if (!pendingDraft.isNullOrBlank()) {
            input = pendingDraft
            onDraftConsumed()
            viewModel.onChatInput()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onChatSurfaceOpened()
    }
    DisposableEffect(Unit) {
        onDispose {
            viewModel.onChatSurfaceClosed(activity?.isChangingConfigurations == true)
        }
    }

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
    val imageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            viewModel.attachImage(uri)
            viewModel.onChatInput()
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.executePendingDeviceAction()
    }

    fun launchVoice() {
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
            Toast.makeText(context, "No speech recognizer is installed.", Toast.LENGTH_SHORT).show()
        }
    }

    fun send() {
        if (streaming != null) return
        viewModel.send(input, useDocs)
        input = ""
    }

    val itemCount = messages.size + if (streaming != null) 1 else 0
    val density = LocalDensity.current
    val atBottomThreshold = with(density) { 32.dp.toPx() }
    var followBottom by remember { mutableStateOf(true) }

    // Track whether the newest content is visible. If the user scrolls up to read, stop
    // following the stream until they return to the bottom.
    fun isAtBottom(): Boolean {
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull() ?: return true
        return last.index == info.totalItemsCount - 1 &&
            last.offset + last.size <= info.viewportEndOffset + atBottomThreshold
    }
    var userDragging by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> userDragging = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> userDragging = false
            }
        }
    }
    LaunchedEffect(listState, atBottomThreshold) {
        snapshotFlow { listState.isScrollInProgress to listState.lastScrolledBackward }
            .collect { (scrolling, backward) ->
                if (!scrolling) {
                    followBottom = isAtBottom()
                } else if (userDragging && backward) {
                    followBottom = false
                }
            }
    }

    // Opening a chat or switching profiles starts at the newest message.
    LaunchedEffect(activeProfile?.id, messages.firstOrNull()?.id) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex, Int.MAX_VALUE)
            followBottom = true
        }
    }

    // New messages and generated tokens stick to the bottom, but only while following.
    LaunchedEffect(itemCount, messages.lastOrNull()?.id, streaming?.text?.length) {
        if (itemCount > 0 && followBottom) {
            listState.scrollToItem((itemCount - 1).coerceAtLeast(0), Int.MAX_VALUE)
        }
    }

    // Sending a new prompt always resumes following, even if the user had scrolled up.
    LaunchedEffect(streaming?.requestId) {
        if (streaming != null) followBottom = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("chat_screen"),
    ) {
        ProfileSwitcher(
            profiles = profiles,
            activeProfile = activeProfile,
            streaming = streaming != null,
            onSelect = viewModel::selectProfile,
            onManage = onNavigateToProfiles,
        )

        if (!canChat) {
            NoModelCard(
                onImport = onNavigateToModels,
                onManageChats = onNavigateToProfiles,
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (messages.isEmpty() && streaming == null) {
                ColdStartHero(
                    profile = activeProfile,
                    warmLabel = warmLabel(warm),
                    warmPhase = warm.phase,
                    hasModel = canChat,
                    onPrewarm = viewModel::warmToggle,
                    onImportModel = onNavigateToModels,
                    onQuickPrompt = { prompt -> input = prompt },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 18.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(messages, key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                    val liveStream = streaming
                    if (liveStream != null) {
                        item(key = "streaming") {
                            StreamingBubble(liveStream)
                        }
                    }
                }
            }
        }

        if (streaming == null && (input.isBlank() || input.startsWith("/"))) {
            LazyRow(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("quick_code_chips"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    AssistChip(
                        onClick = { input = "/code " },
                        label = { Text("/code", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                }
                items(CodeHarness.starterTasks, key = { "starter_${it.id}" }) { task ->
                    AssistChip(
                        onClick = { input = "/code ${task.prompt}" },
                        label = { Text(task.title, maxLines = 1) },
                        modifier = Modifier.testTag("quick_code_${task.id}"),
                    )
                }
                if (input.startsWith("/") && skills.isNotEmpty()) {
                    items(skills, key = { "skill_${it.id}" }) { skill ->
                        AssistChip(
                            onClick = { input = "/${skill.id} " },
                            label = { Text("/${skill.id}", maxLines = 1) },
                        )
                    }
                }
            }
        }

        ChatInputBar(
            input = input,
            onInputChange = {
                input = it
                if (it.isNotBlank()) viewModel.onChatInput()
            },
            streaming = streaming,
            supportsVision = activeProfile?.supportsVision == true,
            useDocs = useDocs || activeProfile?.useDocumentContext == true,
            docsForced = activeProfile?.useDocumentContext == true,
            pendingImage = pendingImage,
            hasModel = canChat,
            onSend = ::send,
            onStop = viewModel::stopStreaming,
            onMic = ::launchVoice,
            onImage = { imageLauncher.launch("image/*") },
            onRemoveImage = viewModel::clearPendingImage,
            onToggleDocs = { useDocs = !(useDocs || activeProfile?.useDocumentContext == true) },
            onClearChat = { confirmClear = true },
            messagesEmpty = messages.isEmpty(),
        )
    }

    pendingDeviceAction?.let { action ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingDeviceAction,
            title = { Text("Confirm device action") },
            text = {
                Text(
                    buildString {
                        append(action.label)
                        if (action.args.isNotEmpty()) {
                            append("\n")
                            action.args.forEach { (key, value) ->
                                if (value.isNotBlank()) {
                                    append("\n${key.replace('_', ' ')}: $value")
                                }
                            }
                        } else if (action.value.isNotBlank()) {
                            append("\n${action.type}: ${action.value}")
                        }
                        append(
                            "\n\nLocalWarmEdge never runs a device action without this " +
                                "confirmation.",
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val needsCamera = action.type == "flashlight_on" ||
                            action.type == "flashlight_off"
                        if (
                            needsCamera &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            viewModel.executePendingDeviceAction()
                        }
                    },
                ) {
                    Text("Execute")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingDeviceAction) {
                    Text("Cancel")
                }
            },
        )
    }

    pendingCodingTask?.let { task ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCodingTask,
            title = { Text("Run coding agent?") },
            text = {
                Text(
                    "The coding agent can run shell commands in the Termux project without " +
                        "asking again for each command. It may create or edit files there. It " +
                        "uses the selected on-device model when available, and the warm chat " +
                        "model is unloaded while it works.\n\n" +
                        "Project: ${terminalProjectPath ?: "not selected"}\n\n" +
                        "Task: ${task.take(400)}",
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::approveCodingTask) {
                    Text("Run")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCodingTask) {
                    Text("Cancel")
                }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Start a fresh conversation?") },
            text = {
                Text(
                    "Chat history for \"${activeProfile?.title ?: "this chat"}\" will be removed. " +
                        "The model stays warm and the system prompt is re-prefilled into the KV cache.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        viewModel.clearChat()
                    },
                ) { Text("Clear chat") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProfileSwitcher(
    profiles: List<PreloadedChat>,
    activeProfile: PreloadedChat?,
    streaming: Boolean,
    onSelect: (Long) -> Unit,
    onManage: () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeProfile?.title ?: "Choose a chat",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        activeProfile == null -> "Create a preloaded chat to begin"
                        activeProfile.useDocumentContext -> "Retrieval-augmented with your local files"
                        activeProfile.supportsVision -> "Vision-capable preloaded chat"
                        else -> "Preloaded system prompt · warm KV cache"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (activeProfile != null) {
                InfoChip(
                    text = if (activeProfile.backend == InferenceBackend.GPU) "GPU" else "CPU",
                )
                Spacer(Modifier.width(6.dp))
                if (activeProfile.thinkingTokenBudget > 0) {
                    InfoChip(
                        text = "Think ${activeProfile.thinkingTokenBudget}",
                        color = WarmAmber,
                    )
                }
            }
            IconButton(onClick = onManage) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Manage preloaded chats",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (profiles.size > 1) {
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles, key = { it.id }) { profile ->
                    FilterChip(
                        selected = profile.id == activeProfile?.id,
                        onClick = { onSelect(profile.id) },
                        enabled = !streaming,
                        label = { Text(profile.title, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun NoModelCard(
    onImport: () -> Unit,
    onManageChats: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarmAmber)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "No .litertlm model selected",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Import a model to pre-warm chats. Nothing leaves this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onImport, modifier = Modifier.testTag("no_model_cta")) {
                Text("Import")
            }
        }
    }
}

@Composable
private fun ColdStartHero(
    profile: PreloadedChat?,
    warmLabel: String,
    warmPhase: WarmPhase,
    hasModel: Boolean,
    onPrewarm: () -> Unit,
    onImportModel: () -> Unit,
    onQuickPrompt: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GradientHero {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WarmDot(warmPhase, size = 11.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = warmLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Cold start,\ncancelled.",
                    style = MaterialTheme.typography.displaySmall,
                    lineHeight = 40.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Your system prompt is prefilled into the KV cache and the weights " +
                        "stay hot in RAM. Widget taps open a conversation that is already listening.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = if (hasModel) onPrewarm else onImportModel,
                        modifier = Modifier.testTag("hero_primary_action"),
                    ) {
                        Text(if (hasModel) "Keep this chat warm" else "Import a model")
                    }
                    if (profile != null) {
                        OutlinedButton(onClick = onImportModel) {
                            Text("Models")
                        }
                    }
                }
            }
        }

        if (profile != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "System prompt",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            profile.systemPrompt.take(280).ifBlank { "No system prompt set." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (profile.useDocumentContext) {
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "Answers cite your local documents",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column {
                    Text(
                        "Try a warm prompt",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPrompts(profile)) { prompt ->
                            AssistChip(
                                onClick = { onQuickPrompt(prompt) },
                                label = { Text(prompt, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun quickPrompts(profile: PreloadedChat): List<String> = when {
    profile.useDocumentContext -> listOf(
        "What did I save about pricing?",
        "Summarize my latest notes",
        "Find action items in my documents",
    )
    profile.supportsVision -> listOf(
        "Describe the image I attach",
        "Read the text in a photo",
        "What is unusual in this picture?",
    )
    profile.title.contains("Code", ignoreCase = true) -> listOf(
        "Summarize this code",
        "Find risks in this text",
        "Write a concise changelog",
    )
    else -> listOf(
        "Plan my afternoon",
        "Explain this simply",
        "Draft a short reply",
    )
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isUser) 20.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 20.dp,
                    ),
                )
                .background(
                    when {
                        message.isError -> MaterialTheme.colorScheme.errorContainer
                        isUser -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                )
                .then(
                    if (isUser) Modifier else Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp),
                    ),
                )
                .padding(horizontal = 15.dp, vertical = 11.dp)
                .animateContentSize(),
        ) {
            if (!isUser) {
                Text(
                    text = if (message.isError) "Could not finish" else "LocalWarmEdge",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(5.dp))
            }
            message.imagePath?.let { path ->
                val bitmap = remember(path) { decodeSampledBitmap(path, 720) }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Attached image",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .padding(bottom = 8.dp),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (message.thinkingContent != null && !isUser) {
                ReasoningBlock(
                    text = message.thinkingContent,
                    stateKey = "message-${message.id}",
                )
                Spacer(Modifier.height(8.dp))
            }
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    text = message.content.ifBlank { "(empty response)" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        message.isError -> MaterialTheme.colorScheme.onErrorContainer
                        isUser -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

@Composable
private fun StreamingBubble(streaming: StreamingUi) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 15.dp, vertical = 11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WarmDot(WarmPhase.LOADING, size = 7.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = streaming.status ?: if (streaming.started) {
                        "Streaming from RAM"
                    } else {
                        "Warming + prefilling KV cache"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                if (streaming.sourceCount > 0) {
                    Spacer(Modifier.width(8.dp))
                    InfoChip(
                        text = "${streaming.sourceCount} doc passage" +
                            if (streaming.sourceCount == 1) "" else "s",
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (streaming.thinking != null) {
                ReasoningBlock(
                    text = streaming.thinking,
                    stateKey = "streaming-${streaming.requestId}",
                )
                Spacer(Modifier.height(8.dp))
            }
            if (streaming.text.isBlank()) {
                TypingDots()
            } else {
                Text(
                    text = streaming.text + "▌",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(520, delayMillis = index * 130),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot-$index",
            )
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(6.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun ChatInputBar(
    input: String,
    onInputChange: (String) -> Unit,
    streaming: StreamingUi?,
    supportsVision: Boolean,
    useDocs: Boolean,
    docsForced: Boolean,
    pendingImage: String?,
    hasModel: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMic: () -> Unit,
    onImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onToggleDocs: () -> Unit,
    onClearChat: () -> Unit,
    messagesEmpty: Boolean,
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            if (pendingImage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val bitmap = remember(pendingImage) { decodeSampledBitmap(pendingImage, 160) }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Attached image preview",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Image attached",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onRemoveImage, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove image")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (!messagesEmpty) {
                    IconButton(onClick = onClearChat, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Clear chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (supportsVision) {
                    IconButton(onClick = onImage, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = "Attach image",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                TextField(
                    value = input,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input"),
                    placeholder = {
                        Text(
                            if (useDocs) "Ask across your local docs…" else "Ask anything…",
                            maxLines = 1,
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (hasModel) onSend() }),
                    trailingIcon = {
                        IconButton(onClick = onMic, modifier = Modifier.size(38.dp)) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Voice dictation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
                Spacer(Modifier.width(6.dp))
                FilledIconButton(
                    onClick = if (streaming != null) onStop else onSend,
                    enabled = streaming != null || (hasModel && (input.isNotBlank() || pendingImage != null)),
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("chat_send"),
                ) {
                    Icon(
                        imageVector = if (streaming != null) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (streaming != null) "Stop generation" else "Send",
                    )
                }
            }

            if (hasModel) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = useDocs,
                        onClick = { if (!docsForced) onToggleDocs() },
                        enabled = !docsForced,
                        label = {
                            Text(
                                if (docsForced) "Local docs always on" else "Local docs",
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
                        text = "On-device · private · no telemetry",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

private fun decodeSampledBitmap(path: String, maxDimension: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension ||
            bounds.outHeight / sample > maxDimension
        ) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    }.getOrNull()
}
