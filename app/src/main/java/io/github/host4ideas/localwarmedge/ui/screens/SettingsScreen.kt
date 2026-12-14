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
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.core.WarmTtl
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.components.SectionTitle
import io.github.host4ideas.localwarmedge.ui.theme.WarmGreen
import io.github.host4ideas.localwarmedge.ui.theme.WarmRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val ttl by viewModel.warmTtl.collectAsStateWithLifecycle()
    val prewarmUnlock by viewModel.prewarmOnUnlock.collectAsStateWithLifecycle()
    val prewarmBoot by viewModel.prewarmOnBoot.collectAsStateWithLifecycle()
    val warmOnEnter by viewModel.warmOnEnter.collectAsStateWithLifecycle()
    val unloadOnClose by viewModel.unloadOnChatClose.collectAsStateWithLifecycle()
    val warmOnInput by viewModel.warmOnInput.collectAsStateWithLifecycle()
    val shareChatHistory by viewModel.shareChatHistory.collectAsStateWithLifecycle()
    val documentFolderUri by viewModel.documentFolderUri.collectAsStateWithLifecycle()
    val chunkCount by viewModel.chunkCount.collectAsStateWithLifecycle()
    val indexUi by viewModel.indexUi.collectAsStateWithLifecycle()
    val hasToken by viewModel.hasToken.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var tokenInput by rememberSaveable { mutableStateOf("") }
    val notificationsGranted = remember {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
    var notificationsNow by remember { mutableStateOf(notificationsGranted) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsNow = granted
    }

    fun askNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && !notificationsNow) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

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
            viewModel.setDocumentFolder(uri)
        }
    }

    val folderName = remember(documentFolderUri) {
        documentFolderUri?.let {
            runCatching { DocumentFile.fromTreeUri(context, Uri.parse(it))?.name }.getOrNull()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionTitle(
                title = "Warm behavior",
                subtitle = "When the model loads, how long it stays warm and when it unloads.",
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Keep model in RAM",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WarmTtl.entries.forEach { option ->
                            FilterChip(
                                selected = ttl == option,
                                onClick = { viewModel.setWarmTtl(option) },
                                label = { Text(option.label) },
                                modifier = Modifier.testTag("ttl_${option.name}"),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when (ttl) {
                            WarmTtl.FIVE_MINUTES ->
                                "Unload 5 minutes after the last message. Best for memory-constrained phones."
                            WarmTtl.FIFTEEN_MINUTES ->
                                "A balanced default for repeated widget taps throughout the day."
                            WarmTtl.ONE_HOUR ->
                                "Keep a large model hot for longer sessions. Uses significant RAM."
                            WarmTtl.WHILE_CHARGING ->
                                "Stay warm indefinitely while plugged in; 15 minutes after unplugging."
                            WarmTtl.ALWAYS ->
                                "Always warm until you tap Unload RAM in the notification. Watch battery and thermals."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep-alive notification", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (notificationsNow) "Permission granted. The Unload RAM action is available."
                                else "Allow notifications so the warm session and Unload action stay visible.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (notificationsNow) {
                            InfoChip("On", color = WarmGreen)
                        } else {
                            TextButton(onClick = ::askNotificationsIfNeeded) { Text("Allow") }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "When the model warms",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Warm when I enter the app or chat",
                        body = "Load the active chat when the app opens or the Chat tab returns. " +
                            "Turn off to keep the model cold until you type or ask.",
                        checked = warmOnEnter,
                        testTag = "warm_on_enter_switch",
                        onCheckedChange = {
                            viewModel.setWarmOnEnter(it)
                            if (it) askNotificationsIfNeeded()
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    SettingsSwitchRow(
                        title = "Unload when I close the chat",
                        body = "Free RAM when you leave the Chat tab or dismiss the QuickOverlay. " +
                            "Skipped while streaming and when Always warm is selected.",
                        checked = unloadOnClose,
                        testTag = "unload_on_close_switch",
                        onCheckedChange = { viewModel.setUnloadOnChatClose(it) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    SettingsSwitchRow(
                        title = "Warm when I start typing",
                        body = "Start loading on the first keystroke, dictation or image attach, " +
                            "before you press Send.",
                        checked = warmOnInput,
                        testTag = "warm_on_input_switch",
                        onCheckedChange = {
                            viewModel.setWarmOnInput(it)
                            if (it) askNotificationsIfNeeded()
                        },
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = "Chat memory",
                subtitle = "Optional context from your other local chats.",
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingsSwitchRow(
                        title = "Share history across chats",
                        body = "When enabled, each warm conversation starts with a compact " +
                            "transcript of recent messages from your other chats. It is prefilled " +
                            "as background memory, stays on this device, and is never added to the " +
                            "visible chat.",
                        checked = shareChatHistory,
                        testTag = "share_chat_history_switch",
                        onCheckedChange = { viewModel.setShareChatHistory(it) },
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = "Background warm-up",
                subtitle = "Optional conveniences. Android may defer background starts to save power.",
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingsSwitchRow(
                        title = "Prewarm on screen unlock",
                        body = "When the app process is alive, initialize the active chat right after unlock.",
                        checked = prewarmUnlock,
                        testTag = "prewarm_unlock_switch",
                        onCheckedChange = {
                            viewModel.setPrewarmOnUnlock(it)
                            if (it) askNotificationsIfNeeded()
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    SettingsSwitchRow(
                        title = "Prewarm after reboot",
                        body = "Load the active model after BOOT_COMPLETED. The OS may deny foreground starts.",
                        checked = prewarmBoot,
                        testTag = "prewarm_boot_switch",
                        onCheckedChange = {
                            viewModel.setPrewarmOnBoot(it)
                            if (it) askNotificationsIfNeeded()
                        },
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = "Local documents",
                subtitle = "SAF folders are scanned into a private FTS5 index.",
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                folderName ?: "No global document folder",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "$chunkCount indexed chunks · FTS5",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InfoChip("On-device", color = MaterialTheme.colorScheme.tertiary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { folderLauncher.launch(null) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (documentFolderUri == null) "Choose folder" else "Change folder")
                        }
                        if (documentFolderUri != null) {
                            TextButton(onClick = viewModel::clearDocumentFolder) {
                                Text("Remove")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = viewModel::indexNow,
                        enabled = !indexUi.running,
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reindex now")
                    }
                    if (indexUi.running) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            indexUi.text ?: "Scanning local folders…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    } else if (indexUi.summary != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            indexUi.summary!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Per-chat folders override this global folder. Only .txt, .md, .csv, .pdf " +
                            "and similar text formats are indexed; 30 MB per document, 500 documents " +
                            "per folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = "Privacy & Hugging Face",
                subtitle = "Zero telemetry, zero analytics, no account required.",
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = WarmGreen,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Private by construction",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Inference, RAG, chat history and settings never leave the device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "The only network request is an optional .litertlm download you start. " +
                            "The app contains no analytics SDK, crash reporter or ad library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasToken) "Hugging Face token stored securely"
                            else "Optional gated-model token",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.weight(1f))
                        if (hasToken) {
                            InfoChip("Encrypted", color = WarmGreen)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Hugging Face token") },
                        placeholder = { Text("hf_…") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hf_token_input"),
                        supportingText = {
                            Text("Stored only in EncryptedSharedPreferences backed by the Keystore.")
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveHuggingFaceToken(tokenInput)
                                tokenInput = ""
                            },
                            enabled = tokenInput.isNotBlank(),
                        ) { Text("Save token") }
                        if (hasToken) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.clearHuggingFaceToken()
                                    tokenInput = ""
                                },
                            ) {
                                Text("Remove", color = WarmRed)
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(title = "Widgets", subtitle = "Zero-latency entry points on your home screen.")
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Long-press the home screen → Widgets → LocalWarmEdge.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Add the 4x1 Quick AI Bar for status, document search and instant prompts. " +
                            "Add the 4x2 Preloaded Chat Deck to launch up to four pinned chats.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionTitle(title = "About")
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "LocalWarmEdge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(8.dp))
                        InfoChip("AGPL-3.0")
                        Spacer(Modifier.weight(1f))
                        Text(
                            versionName(context),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Warm-cache on-device AI with local RAG and Glance widgets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "LocalWarmEdge by host4ideas — https://github.com/host4ideas/LocalWarmEdge",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("about_attribution"),
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                openUrl(context, "https://github.com/host4ideas/LocalWarmEdge")
                            },
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Source")
                        }
                        OutlinedButton(
                            onClick = {
                                openUrl(
                                    context,
                                    "https://github.com/host4ideas/LocalWarmEdge/blob/main/NOTICE",
                                )
                            },
                            modifier = Modifier.testTag("license_notice_button"),
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("License & notices")
                        }
                        OutlinedButton(
                            onClick = {
                                openUrl(context, "https://github.com/host4ideas/litertlm-forge")
                            },
                            modifier = Modifier.testTag("forge_repo"),
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create models")
                        }
                        OutlinedButton(
                            onClick = {
                                openUrl(
                                    context,
                                    "https://host4ideas.github.io/LocalWarmEdge/privacy.html",
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Privacy")
                        }
                        OutlinedButton(
                            onClick = {
                                openUrl(
                                    context,
                                    "https://github.com/host4ideas/LocalWarmEdge/issues/new/choose",
                                )
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Feedback")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Need a compatible model? LiteRT-LM Forge converts Hugging Face or PyTorch " +
                            "models into Android-ready .litertlm bundles.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            openUrl(context, "https://www.paypal.me/felixmartinezmb")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donate_paypal"),
                    ) {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Donate with PayPal")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Local AI can be wrong or produce unexpected content. Verify important answers " +
                            "and use the Feedback link to report harmful or broken outputs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Built on LiteRT-LM. No model binaries are distributed with this app.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

@Suppress("DEPRECATION")
private fun versionName(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
}.getOrDefault("1.0.0")
