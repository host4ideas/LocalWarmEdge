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
package io.github.host4ideas.localwarmedge.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.core.CodeHarness
import io.github.host4ideas.localwarmedge.core.ShizukuState
import io.github.host4ideas.localwarmedge.core.TerminalMode
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.components.GradientHero
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.components.SectionTitle
import io.github.host4ideas.localwarmedge.ui.theme.WarmGreen

private const val TERMUX_RUN_PERMISSION = "com.termux.permission.RUN_COMMAND"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtensionsScreen(
    viewModel: MainViewModel,
    onQuickCodeTask: (String) -> Unit = {},
) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val mcpServers by viewModel.mcpServers.collectAsStateWithLifecycle()
    val remoteEndpoint by viewModel.remoteEndpoint.collectAsStateWithLifecycle()
    val allowSubagents by viewModel.allowSubagents.collectAsStateWithLifecycle()
    val allowHandoff by viewModel.allowHandoff.collectAsStateWithLifecycle()
    val autoSubagents by viewModel.autoSubagents.collectAsStateWithLifecycle()
    val autoHandoff by viewModel.autoHandoff.collectAsStateWithLifecycle()
    val terminalMode by viewModel.terminalMode.collectAsStateWithLifecycle()
    val terminalProjectPath by viewModel.terminalProjectPath.collectAsStateWithLifecycle()
    val terminalMessage by viewModel.terminalMessage.collectAsStateWithLifecycle()
    val termuxAvailable by viewModel.termuxAvailable.collectAsStateWithLifecycle()
    val termuxSupportsRunCommand by viewModel.termuxSupportsRunCommand.collectAsStateWithLifecycle()
    val termuxPermissionGranted by viewModel.termuxPermissionGranted.collectAsStateWithLifecycle()
    val shizukuInstalled by viewModel.shizukuInstalled.collectAsStateWithLifecycle()
    val shizukuState by viewModel.shizukuState.collectAsStateWithLifecycle()
    val shizukuTestMessage by viewModel.shizukuTestMessage.collectAsStateWithLifecycle()
    val secondaryModelPath by viewModel.secondaryModelPath.collectAsStateWithLifecycle()
    val remoteEnabled by viewModel.remoteEnabled.collectAsStateWithLifecycle()
    val extensionBusy by viewModel.extensionBusy.collectAsStateWithLifecycle()
    val webRunning by viewModel.webServerRunning.collectAsStateWithLifecycle()
    val webUrl by viewModel.webServerUrl.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var skillUrl by rememberSaveable { mutableStateOf("") }
    var mcpName by rememberSaveable { mutableStateOf("") }
    var mcpUrl by rememberSaveable { mutableStateOf("") }
    var mcpToken by rememberSaveable { mutableStateOf("") }
    var remoteUrl by rememberSaveable { mutableStateOf(remoteEndpoint?.baseUrl.orEmpty()) }
    var remoteModel by rememberSaveable { mutableStateOf(remoteEndpoint?.model.orEmpty()) }
    var remoteToken by rememberSaveable { mutableStateOf("") }
    var portText by rememberSaveable { mutableStateOf("8080") }
    var webFolderUri by rememberSaveable { mutableStateOf<String?>(null) }
    var modelMenu by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            webFolderUri = uri.toString()
        }
    }

    val terminalFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setTerminalProject(uri)
        }
    }

    val termuxPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onTermuxPermissionResult(granted)
    }

    // Termux may have been installed or its permission granted while this tab was hidden
    // or while the user was away in Android Settings / Termux.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshTermux()
    }

    val selectedModel = models.firstOrNull { it.path == secondaryModelPath }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("extensions_screen"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            GradientHero {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Tools & extensions",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    InfoChip("On-device", color = WarmGreen)
                }
                Spacer(Modifier.height(10.dp))
                Text("One engine.\nMore reach.", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Subagents, local model handoffs, skills, MCP servers, remote AI and a LAN " +
                        "preview server. Every network feature is opt-in and user-started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                )
            }
        }

        if (extensionBusy != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text(extensionBusy!!, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item { SectionTitle("Agent capabilities", "Optional model orchestration.") }
        item {
            ExtensionCard {
                SwitchRow(
                    title = "Allow manual subagents",
                    body = "Run /parallel tasks on up to two local models at once.",
                    checked = allowSubagents,
                    testTag = "allow_subagents_switch",
                    onCheckedChange = viewModel::setAllowSubagents,
                )
                SwitchRow(
                    title = "Automatic subagents",
                    body = "The model may start parallel branches by itself when a prompt needs " +
                        "independent work. Requires Allow manual subagents.",
                    checked = autoSubagents,
                    enabled = allowSubagents,
                    testTag = "auto_subagents_switch",
                    onCheckedChange = viewModel::setAutoSubagents,
                )
                SwitchRow(
                    title = "Allow manual model handoffs",
                    body = "Let /handoff run a second local model, such as MobileActions-270M.",
                    checked = allowHandoff,
                    testTag = "allow_handoff_switch",
                    onCheckedChange = viewModel::setAllowHandoff,
                )
                SwitchRow(
                    title = "Automatic model handoff",
                    body = "The model may run the secondary model by itself for device actions " +
                        "or specialized tasks. Device actions still need confirmation.",
                    checked = autoHandoff,
                    enabled = allowHandoff,
                    testTag = "auto_handoff_switch",
                    onCheckedChange = viewModel::setAutoHandoff,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Secondary model",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Box {
                    OutlinedButton(
                        onClick = { modelMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(selectedModel?.name ?: "Choose an installed model")
                    }
                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                        models.forEach { model ->
                            DropdownMenuItem(
                                text = { Text(model.name) },
                                onClick = {
                                    viewModel.setSecondaryModel(model.path)
                                    modelMenu = false
                                },
                            )
                        }
                    }
                }
                if (models.isEmpty()) {
                    Text(
                        "Install a model in Models first.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Commands: /parallel task one || task two · /handoff prompt · /mcp server tool JSON",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Automatic mode applies to normal on-device sends. Slash commands are always " +
                        "available and manual device actions still require confirmation.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionTitle("Skills", "Public Markdown skills, installed from any HTTPS URL.") }
        item {
            ExtensionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Skill registry or single skill URL", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = skillUrl,
                    onValueChange = { skillUrl = it },
                    label = { Text("https://example.com/skills.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.installSkillFromUrl(skillUrl) }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Install skill")
                }
                if (skills.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No skills installed. The registry may list skills with name, description " +
                            "and url; LocalWarmEdge fetches each file and verifies size.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                skills.forEach { skill ->
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(skill.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "/${skill.id} · ${skill.description.ifBlank { "No description" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { viewModel.deleteSkill(skill.id) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete skill",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("MCP servers", "Remote tools over HTTP/SSE. stdio is not supported on Android.") }
        item {
            ExtensionCard {
                OutlinedTextField(
                    value = mcpName,
                    onValueChange = { mcpName = it },
                    label = { Text("Server name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = mcpUrl,
                    onValueChange = { mcpUrl = it },
                    label = { Text("MCP endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = mcpToken,
                    onValueChange = { mcpToken = it },
                    label = { Text("Bearer token (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.addMcpServer(mcpName, mcpUrl, mcpToken) }) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect & import tools")
                }
                mcpServers.forEach { server ->
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(server.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${server.tools.size} tools · ${server.url}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (server.tools.isNotEmpty()) {
                                Text(
                                    server.tools.take(4).joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Text(
                                "/mcp ${server.id} ${server.tools.firstOrNull()?.name ?: "tool"} {\"key\":\"value\"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        IconButton(onClick = { viewModel.refreshMcpServer(server.id) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh MCP tools")
                        }
                        IconButton(onClick = { viewModel.deleteMcpServer(server.id) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete MCP server",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Remote AI", "OpenAI-compatible endpoint; the app becomes a proxy.") }
        item {
            ExtensionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        remoteEndpoint?.let { "${it.name} · ${it.model.ifBlank { "default" }}" }
                            ?: "No endpoint saved",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = remoteEnabled,
                        onCheckedChange = viewModel::setRemoteEnabled,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { remoteUrl = it },
                    label = { Text("Base URL, e.g. https://host/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = remoteModel,
                    onValueChange = { remoteModel = it },
                    label = { Text("Model id") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = remoteToken,
                    onValueChange = { remoteToken = it },
                    label = { Text("Bearer token (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(onClick = { viewModel.saveRemoteEndpoint(remoteUrl, remoteToken, remoteModel) }) {
                        Text("Save endpoint")
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { viewModel.testRemoteEndpoint() }) {
                        Text("Test")
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { viewModel.clearRemoteEndpoint() }) {
                        Text("Remove")
                    }
                }
                Text(
                    "When enabled, Send uses the remote endpoint instead of the local model. " +
                        "Tokens are encrypted and never logged.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { SectionTitle("Local web server", "Share a generated site with devices on the same Wi-Fi.") }
        item {
            ExtensionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (webRunning) "Serving on the LAN" else "Not sharing",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    if (webRunning) InfoChip("LIVE", color = WarmGreen)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Folder: ${webFolderUri?.substringAfterLast("/") ?: "sample site (filesDir/sites)"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedButton(onClick = { folderLauncher.launch(null) }) {
                        Text("Choose folder")
                    }
                    Spacer(Modifier.width(8.dp))
                    if (webRunning) {
                        Button(onClick = viewModel::stopWebServer) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop")
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.startWebServer(
                                    portText.toIntOrNull() ?: 8080,
                                    webFolderUri?.let(Uri::parse),
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start")
                        }
                    }
                }
                webUrl?.let { url ->
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { copyToClipboard(context, url) }) {
                            Text("Copy")
                        }
                    }
                    Text(
                        "Keep the app open while sharing. The server is read-only and limited to the " +
                            "selected folder.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionTitle(
                "Coding terminal",
                "Code-mode harness: /code runs Termux commands in your project. Ask approves once; Auto runs directly.",
            )
        }
        item {
            ExtensionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            !termuxAvailable -> "Termux not detected"
                            !termuxSupportsRunCommand -> "Termux build lacks RUN_COMMAND"
                            !termuxPermissionGranted -> "Termux detected · permission needed"
                            else -> "Termux ready"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    if (terminalMode == TerminalMode.AUTO) InfoChip("AUTO", color = WarmGreen)
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TerminalMode.entries.forEach { mode ->
                        FilterChip(
                            selected = terminalMode == mode,
                            onClick = { viewModel.setTerminalMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when (terminalMode) {
                        TerminalMode.OFF -> "Terminal tools are disabled."
                        TerminalMode.ASK -> "One approval is required before /code can run commands."
                        TerminalMode.AUTO -> "The coding agent can run commands in the project without further prompts."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Project folder",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    terminalProjectPath ?: "Not selected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Setup Termux to run commands:\n" +
                        "1. Download and install the latest Termux release from GitHub or " +
                        "F-Droid (not the Play Store build).\n" +
                        "2. Android Settings → Apps → Termux → Allow restricted settings " +
                        "(menu ⋮ on some phones).\n" +
                        "3. Android Settings → Apps → LocalWarmEdge → App permissions → " +
                        "Additional permissions → Run commands in Termux environment → Allow " +
                        "(or tap Grant permission / App settings below). It belongs to " +
                        "LocalWarmEdge, not Termux.\n" +
                        "4. Tap Copy Termux setup, paste the command into Termux once, then " +
                        "tap Test.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("termux_setup_steps"),
                )
                if (!termuxAvailable) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Install Termux from F-Droid or GitHub (the Play Store build is outdated " +
                            "and lacks the RUN_COMMAND API LocalWarmEdge needs), open it once, " +
                            "then tap Test.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!termuxSupportsRunCommand) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The installed Termux build does not provide the RUN_COMMAND service. " +
                            "The Play Store build is outdated — install Termux from F-Droid or " +
                            "GitHub, open it once, then tap Test.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (!termuxPermissionGranted) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Android has not granted LocalWarmEdge the \"Run commands in Termux " +
                            "environment\" permission. Tap Grant permission; if no dialog appears, " +
                            "open App settings → Permissions → Additional permissions (also called " +
                            "Other permissions on some phones). It belongs to LocalWarmEdge, not " +
                            "to Termux.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "If Android does not list it: keep Termux installed from F-Droid/GitHub, " +
                            "reinstall LocalWarmEdge or reboot if Termux was installed later, or " +
                            "grant it with Shizuku (Termux: rish -c '<command>') or from a PC " +
                            "(adb shell <command>):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            viewModel.termuxGrantCommand(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { copyToClipboard(context, viewModel.termuxGrantCommand()) },
                            modifier = Modifier.testTag("termux_grant_copy"),
                        ) {
                            Text("Copy")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(
                        onClick = { terminalFolderLauncher.launch(null) },
                        modifier = Modifier.testTag("terminal_folder_button"),
                    ) {
                        Text("Choose folder")
                    }
                    if (termuxAvailable) {
                        OutlinedButton(onClick = viewModel::openTermux) {
                            Text("Open Termux")
                        }
                    } else {
                        OutlinedButton(
                            onClick = viewModel::openTermuxInstallPage,
                            modifier = Modifier.testTag("termux_install_button"),
                        ) {
                            Text("Get Termux")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::testTerminal,
                        modifier = Modifier.testTag("terminal_test_button"),
                    ) {
                        Text("Test")
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard(context, viewModel.termuxSetupCommand()) },
                        modifier = Modifier.testTag("termux_setup_copy"),
                    ) {
                        Text("Copy Termux setup")
                    }
                    if (termuxAvailable && termuxSupportsRunCommand && !termuxPermissionGranted) {
                        Button(
                            onClick = { termuxPermissionLauncher.launch(TERMUX_RUN_PERMISSION) },
                            modifier = Modifier.testTag("terminal_grant_button"),
                        ) {
                            Text("Grant permission")
                        }
                        OutlinedButton(
                            onClick = viewModel::openTermuxAppSettings,
                            modifier = Modifier.testTag("termux_app_settings_button"),
                        ) {
                            Text("App settings")
                        }
                    }
                }
                terminalMessage?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (message.startsWith("Terminal OK")) {
                            WarmGreen
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.testTag("terminal_status_message"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("termux_setup_note"),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Termux fix for Error Code 2 (allow-external-apps)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    copyToClipboard(context, viewModel.termuxSetupCommand())
                                },
                                modifier = Modifier.testTag("termux_setup_note_copy"),
                            ) {
                                Text("Copy")
                            }
                        }
                        Text(
                            "Paste this command into Termux once, or when Test reports " +
                                "allow-external-apps / Error Code 2:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            viewModel.termuxSetupCommand(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("termux_setup_command"),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "It sets allow-external-apps=true in ~/.termux/termux.properties " +
                                "(replacing any old value), runs termux-reload-settings and " +
                                "termux-setup-storage. Then tap Test again; if it still fails, " +
                                "restart Termux and tap Test.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Quick start tasks",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Tap a task to open Chat with /code pre-filled. Includes small bash scripts, " +
                        "a static site, Python and a local web server.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CodeHarness.starterTasks.forEach { task ->
                        AssistChip(
                            onClick = { onQuickCodeTask(task.prompt) },
                            label = { Text(task.title, maxLines = 1) },
                            modifier = Modifier.testTag("tools_quick_${task.id}"),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Use /code in Chat. The code-mode harness teaches the selected model the " +
                        "Termux workflow, Android limits, preview options and when to suggest " +
                        "Shizuku. It runs one approved shell command at a time in this folder " +
                        "(scripts via heredocs, and adb requests through authorized Shizuku " +
                        "without adb shell); a remote endpoint is only needed when no local " +
                        "model is selected.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Shizuku (optional)", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    InfoChip(
                        when (shizukuState) {
                            ShizukuState.AUTHORIZED -> "AUTHORIZED"
                            ShizukuState.NOT_AUTHORIZED -> "NOT AUTHORIZED"
                            ShizukuState.NOT_RUNNING -> "NOT RUNNING"
                            ShizukuState.NOT_INSTALLED -> "NOT INSTALLED"
                        },
                        color = when (shizukuState) {
                            ShizukuState.AUTHORIZED -> WarmGreen
                            ShizukuState.NOT_AUTHORIZED -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Advanced Android commands that Termux cannot run (install APKs, grant " +
                        "permissions, am, settings, cmd or a privileged shell) need ADB-level " +
                        "access. LocalWarmEdge can run them directly through Shizuku after you " +
                        "authorize it in Shizuku (like Canta), or through rish inside Termux.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                CodeHarness.shizukuCapabilities().forEach { capability ->
                    Text(
                        "• $capability",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    CodeHarness.shizukuLimits(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Direct Shizuku (recommended):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "1. Install Shizuku and start its service. 2. Tap Grant Shizuku access here " +
                        "and approve LocalWarmEdge in Shizuku (Authorized apps / App management). " +
                        "3. Tap Test Shizuku; /code can then run [[SHIZUKU]] <command> directly as " +
                        "the ADB shell user (UID 2000) without Termux rish.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shizukuState == ShizukuState.NOT_RUNNING) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Shizuku is installed but its service is not running. Open Shizuku and " +
                            "start it with wireless debugging (or ADB/root), then tap Grant Shizuku access.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Termux rish fallback (one-time):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                CodeHarness.rishSetupSteps().forEachIndexed { index, step ->
                    Text(
                        "${index + 1}. $step",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shizuku_setup_note"),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "rish setup command (paste into Termux)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = {
                                    copyToClipboard(context, viewModel.shizukuSetupCommand())
                                },
                                modifier = Modifier.testTag("shizuku_setup_copy"),
                            ) {
                                Text("Copy")
                            }
                        }
                        Text(
                            viewModel.shizukuSetupCommand(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("shizuku_setup_command"),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Android's export picker cannot select Download itself: create the " +
                                "folder Download/Shizuku first, then in Shizuku open \"Use Shizuku " +
                                "in terminal apps\" → Export files and export rish and " +
                                "rish_shizuku.dex into Download/Shizuku. The command expects " +
                                "\$HOME/storage/shared/Download/Shizuku (edit the path if you " +
                                "chose another folder); it copies both files to \$PREFIX/bin, " +
                                "replaces PKG with com.termux, sets chmod 700/400 and tests " +
                                "rish -c 'id'. Approve Shizuku's prompt for Termux; success " +
                                "prints uid=2000(shell).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                shizukuTestMessage?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (
                            message.startsWith("Shizuku rish OK") ||
                            message.startsWith("Shizuku OK") ||
                            message.contains("authorized for LocalWarmEdge")
                        ) {
                            WarmGreen
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.testTag("shizuku_test_message"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(
                        onClick = viewModel::openShizuku,
                        modifier = Modifier.testTag("shizuku_button"),
                    ) {
                        Text(if (shizukuInstalled) "Open Shizuku" else "Get Shizuku")
                    }
                    if (shizukuState == ShizukuState.NOT_AUTHORIZED) {
                        Button(
                            onClick = viewModel::requestShizukuAccess,
                            modifier = Modifier.testTag("shizuku_grant_button"),
                        ) {
                            Text("Grant Shizuku access")
                        }
                    }
                    if (shizukuState == ShizukuState.AUTHORIZED) {
                        OutlinedButton(
                            onClick = viewModel::testShizukuDirect,
                            modifier = Modifier.testTag("shizuku_direct_test_button"),
                        ) {
                            Text("Test Shizuku")
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::testShizukuRish,
                        modifier = Modifier.testTag("shizuku_test_button"),
                    ) {
                        Text("Test rish")
                    }
                    Text(
                        CodeHarness.SHIZUKU_URL,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = viewModel::openShizuku)
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }

        item {
            Text(
                "Security: remote AI, MCP, skills and the LAN server only run when you start them. " +
                    "Tokens are stored in EncryptedSharedPreferences. Skills are prompt instructions, " +
                    "not executable code.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExtensionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                body,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
        )
    }
    Spacer(Modifier.height(10.dp))
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("LocalWarmEdge", text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}
