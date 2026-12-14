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

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.data.db.InferenceBackend
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.components.EmptyState
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.theme.WarmAmber
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(viewModel: MainViewModel) {
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val shareChatHistory by viewModel.shareChatHistory.collectAsStateWithLifecycle()
    var editorProfile by remember { mutableStateOf<PreloadedChat?>(null) }
    var editorVisible by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<PreloadedChat?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profiles_screen"),
    ) {
        if (profiles.isEmpty()) {
            EmptyState(
                title = "No preloaded chats yet",
                body = "A preloaded chat stores a system prompt, model choice and optional document " +
                    "folder. Pin it to a widget for a zero-latency entry point.",
                modifier = Modifier.align(Alignment.Center),
                action = {
                    Button(onClick = {
                        editorProfile = newProfile(profiles)
                        editorVisible = true
                    }) { Text("Create your first chat") }
                },
            )
        } else {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("profiles_list"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 10.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Preloaded chats",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (shareChatHistory) {
                            InfoChip("Shared context", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        "Pin up to four cards to the home-screen deck. The active conversation is " +
                            "prefilled into the KV cache." +
                            if (shareChatHistory) {
                                " New chats also start with recent context from your other chats."
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                }
                items(profiles.size, key = { profiles[it].id }) { index ->
                    val profile = profiles[index]
                    ProfileCard(
                        profile = profile,
                        onTogglePin = { viewModel.togglePinned(profile) },
                        onEdit = {
                            editorProfile = profile
                            editorVisible = true
                        },
                        onDelete = { deleteTarget = profile },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editorProfile = newProfile(profiles)
                editorVisible = true
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_profile_button"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add preloaded chat")
        }
    }

    if (editorVisible && editorProfile != null) {
        ProfileEditorSheet(
            initial = editorProfile!!,
            models = models,
            onDismiss = { editorVisible = false },
            onSave = { updated ->
                viewModel.saveProfile(updated) { editorVisible = false }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = {
                Text("Its local chat history is removed. Imported models and document indexes stay.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProfile(target)
                        deleteTarget = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

private fun newProfile(profiles: List<PreloadedChat>) = PreloadedChat(
    title = "",
    systemPrompt = "You are a helpful, concise on-device assistant. " +
        "Answer using only information you can verify. State uncertainty clearly.",
    backend = InferenceBackend.GPU,
    thinkingTokenBudget = 0,
    isPinned = true,
    sortOrder = (profiles.maxOfOrNull { it.sortOrder } ?: 0) + 1,
)

@Composable
private fun ProfileCard(
    profile: PreloadedChat,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_card_${profile.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    profile.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (profile.isPinned) Icons.Rounded.PushPin else Icons.Rounded.Star,
                        contentDescription = if (profile.isPinned) "Unpin" else "Pin to widget deck",
                        tint = if (profile.isPinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("edit_profile_${profile.id}"),
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit ${profile.title}",
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("delete_profile_${profile.id}"),
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete ${profile.title}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Text(
                profile.systemPrompt.ifBlank { "No system prompt" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfoChip(if (profile.backend == InferenceBackend.GPU) "GPU" else "CPU")
                if (profile.thinkingTokenBudget > 0) {
                    InfoChip("Think ${profile.thinkingTokenBudget}", color = WarmAmber)
                }
                if (profile.useDocumentContext) InfoChip("Local docs")
                if (profile.supportsVision) InfoChip("Vision")
                if (profile.isPinned) InfoChip("Pinned")
            }
            if (profile.boundFolderUri != null) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "Bound folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            val modelLabel = if (profile.modelPath.isBlank()) {
                "Uses the active model from Models"
            } else {
                profile.modelPath.substringAfterLast('/')
            }
            Text(
                modelLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileEditorSheet(
    initial: PreloadedChat,
    models: List<MainViewModel.LocalModelUi>,
    onDismiss: () -> Unit,
    onSave: (PreloadedChat) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var prompt by remember(initial.id) { mutableStateOf(initial.systemPrompt) }
    var modelPath by remember(initial.id) { mutableStateOf(initial.modelPath) }
    var backend by remember(initial.id) { mutableStateOf(initial.backend) }
    var thinking by remember(initial.id) { mutableFloatStateOf(initial.thinkingTokenBudget.toFloat()) }
    var folderUri by remember(initial.id) { mutableStateOf(initial.boundFolderUri) }
    var useDocs by remember(initial.id) { mutableStateOf(initial.useDocumentContext) }
    var vision by remember(initial.id) { mutableStateOf(initial.supportsVision) }
    var pinned by remember(initial.id) { mutableStateOf(initial.isPinned) }
    var modelMenu by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            folderUri = uri.toString()
        }
    }

    val folderName = remember(folderUri) {
        folderUri?.let {
            runCatching {
                DocumentFile.fromTreeUri(context, Uri.parse(it))?.name
            }.getOrNull()
        }
    }
    val selectedModelLabel = when {
        modelPath.isBlank() -> "Use active model"
        else -> modelPath.substringAfterLast('/')
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (initial.id == 0L) "New preloaded chat" else "Edit preloaded chat",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = { Text("e.g. Search My Docs") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_title"),
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("System prompt") },
                supportingText = {
                    Text("Prefilled into the KV cache when this chat is pre-warmed.")
                },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_prompt"),
            )

            Column {
                Text("Model", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Box {
                    OutlinedButton(
                        onClick = { modelMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(selectedModelLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Use active model") },
                            onClick = {
                                modelPath = ""
                                modelMenu = false
                            },
                        )
                        models.forEach { model ->
                            DropdownMenuItem(
                                text = {
                                    Text("${model.name} · ${model.sizeLabel}", maxLines = 1)
                                },
                                onClick = {
                                    modelPath = model.path
                                    modelMenu = false
                                },
                            )
                        }
                    }
                }
            }

            Column {
                Text("Backend", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = backend == InferenceBackend.GPU,
                        onClick = { backend = InferenceBackend.GPU },
                        label = { Text("GPU · faster") },
                    )
                    FilterChip(
                        selected = backend == InferenceBackend.CPU,
                        onClick = { backend = InferenceBackend.CPU },
                        label = { Text("CPU · compatible") },
                    )
                }
            }

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Thinking budget", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (thinking < 1f) "Off" else "${thinking.roundToInt()} tokens",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Slider(
                    value = thinking,
                    onValueChange = { thinking = it },
                    valueRange = 0f..4096f,
                    steps = 31,
                )
            }

            HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Use local document context", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Retrieve top-K FTS5 snippets from bound or global folders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = useDocs, onCheckedChange = { useDocs = it })
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Vision model", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Enable image attachments. Requires a multimodal .litertlm model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = vision, onCheckedChange = { vision = it })
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pin to deck", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Show this chat in the 4x2 widget (up to four pinned chats).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }

            Column {
                Text("Bound folder", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            folderLauncher.launch(null)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            folderName ?: "Choose a SAF folder",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (folderUri != null) {
                        TextButton(onClick = { folderUri = null }) { Text("Clear") }
                    }
                }
                Text(
                    "Read through Android's Storage Access Framework. The app never requests all-files access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim(),
                            systemPrompt = prompt.trim(),
                            modelPath = modelPath,
                            backend = backend,
                            thinkingTokenBudget = thinking.roundToInt(),
                            boundFolderUri = folderUri,
                            useDocumentContext = useDocs,
                            supportsVision = vision,
                            isPinned = pinned,
                        ),
                    )
                },
                enabled = title.isNotBlank() && prompt.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_save"),
            ) {
                Text(if (initial.id == 0L) "Create preloaded chat" else "Save changes")
            }
        }
    }
}
