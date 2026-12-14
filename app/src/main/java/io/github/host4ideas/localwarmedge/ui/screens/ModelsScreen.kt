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
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.core.CatalogModel
import io.github.host4ideas.localwarmedge.core.GalleryImport
import io.github.host4ideas.localwarmedge.core.ModelCatalog
import io.github.host4ideas.localwarmedge.ui.DownloadUi
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.components.GradientHero
import io.github.host4ideas.localwarmedge.ui.components.InfoChip
import io.github.host4ideas.localwarmedge.ui.components.SectionTitle
import io.github.host4ideas.localwarmedge.ui.theme.WarmGreen

@Composable
fun ModelsScreen(viewModel: MainViewModel) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val activePath by viewModel.activeModelPath.collectAsStateWithLifecycle()
    val importing by viewModel.importingModel.collectAsStateWithLifecycle()
    val importProgress by viewModel.importProgress.collectAsStateWithLifecycle()
    val download by viewModel.downloadUi.collectAsStateWithLifecycle()
    val hasToken by viewModel.hasToken.collectAsStateWithLifecycle()
    val galleryInstalled by viewModel.galleryInstalled.collectAsStateWithLifecycle()
    val galleryScanning by viewModel.galleryScanning.collectAsStateWithLifecycle()
    val galleryModels by viewModel.galleryModels.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var downloadUrl by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<MainViewModel.LocalModelUi?>(null) }

    LaunchedEffect(Unit) {
        viewModel.scanGalleryModels()
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importModel(uri)
    }

    var pendingDownload by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        pendingDownload?.invoke()
        pendingDownload = null
        if (!granted) {
            viewModel.showMessage(
                "Notifications are off. Enable them in Settings to see download progress.",
            )
        }
    }

    fun startDownload(action: () -> Unit) {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingDownload = action
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("models_screen"),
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
                    Icon(
                        Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Local models",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.weight(1f))
                    InfoChip("Zero upload", color = WarmGreen)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Your weights,\nyour RAM.",
                    style = MaterialTheme.typography.displaySmall,
                    lineHeight = 40.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Download a recommended bundle in one tap, or import a .litertlm file. " +
                        "Everything is copied into app-private storage and loaded directly by " +
                        "LiteRT-LM. Model files are never committed, uploaded or backed up.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    enabled = !importing,
                    modifier = Modifier.testTag("import_model_button"),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import .litertlm")
                }
                if (importing) {
                    Spacer(Modifier.height(12.dp))
                    if (importProgress != null) {
                        LinearProgressIndicator(
                            progress = { importProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        "Copying model into private storage…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        if (download.running || download.error != null) {
            item {
                DownloadStatusCard(
                    download = download,
                    onDismiss = { viewModel.dismissDownloadError() },
                )
            }
        }

        item {
            SectionTitle(
                title = "Model library",
                subtitle = "One tap downloads the same LiteRT-LM builds used by Google AI Edge " +
                    "Gallery. Files are pinned to a commit and downloaded from Hugging Face.",
            )
        }

        items(ModelCatalog.models.size, key = { "catalog_${ModelCatalog.models[it].id}" }) { index ->
            val entry = ModelCatalog.models[index]
            val installed = models.firstOrNull { installedNameMatches(it.name, entry.fileName) }
            CatalogModelCard(
                entry = entry,
                installed = installed != null,
                active = installed?.path == activePath,
                busy = download.running || importing,
                hasToken = hasToken,
                onDownload = { startDownload { viewModel.downloadCatalogModel(entry) } },
            )
        }

        item {
            SectionTitle(
                title = "Installed models",
                subtitle = "Only 64-bit ARM and x86_64 devices are supported by LiteRT-LM.",
            )
        }

        if (models.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            "No model imported yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Use a LiteRT-LM compatible .litertlm file, such as a Gemma 3 or " +
                                "Gemma 3n bundle. Text-only models work with CPU or GPU backends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(models.size, key = { models[it].path }) { index ->
                val model = models[index]
                val selected = model.path == activePath
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_row_${model.name}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = { viewModel.selectModel(model) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                model.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (selected) "Active · ${model.sizeLabel}" else model.sizeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Active model",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        IconButton(onClick = { deleteTarget = model }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete ${model.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            GalleryImportCard(
                installed = galleryInstalled,
                scanning = galleryScanning,
                found = galleryModels,
                busy = importing || download.running,
                onScan = { viewModel.scanGalleryModels() },
                onOpenGallery = { GalleryImport.openGallery(context) },
                onImport = { viewModel.importGalleryModel(it) },
                onPickFile = { importLauncher.launch(arrayOf("*/*")) },
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.width(8.dp))
                        SectionTitle(
                            title = "Download from Hugging Face",
                            subtitle = "Optional. Public and gated .litertlm files.",
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it },
                        label = { Text("Direct .litertlm URL") },
                        placeholder = {
                            Text("https://huggingface.co/…/resolve/main/model.litertlm")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_url"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (hasToken) WarmGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (hasToken) "Hugging Face token stored in EncryptedSharedPreferences"
                            else "No token stored. Add one in Settings for gated models.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val url = downloadUrl
                            startDownload {
                                viewModel.startDownload(url)
                                downloadUrl = ""
                            }
                        },
                        enabled = !download.running && downloadUrl.isNotBlank(),
                        modifier = Modifier.testTag("download_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download in background")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Only huggingface.co / hf.co HTTPS links ending in .litertlm are accepted. " +
                            "The token is attached only to Hugging Face hosts and is never logged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Supported .litertlm models",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "LiteRT-LM bundles such as Gemma 3 (270M / 1B), Gemma 3n E2B / E4B, " +
                            "Qwen 2.5 instruct bundles and other .litertlm builds. Vision needs a " +
                            "multimodal bundle plus the Vision toggle in the chat editor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse(
                                            "https://github.com/host4ideas/LocalWarmEdge" +
                                                "#supported-litertlm-models",
                                        ),
                                    ),
                                )
                            }
                        },
                    ) {
                        Text("Model guide")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${target.name}?") },
            text = {
                Text(
                    "The model file is removed from app-private storage. Preloaded chats that use " +
                        "it will need a different model.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteModel(target)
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

private fun installedNameMatches(installed: String, catalogFileName: String): Boolean {
    if (installed.equals(catalogFileName, ignoreCase = true)) return true
    val base = catalogFileName.substringBeforeLast('.')
    return installed.startsWith("$base-", ignoreCase = true) &&
        installed.endsWith(".litertlm", ignoreCase = true)
}

@Composable
private fun DownloadStatusCard(
    download: DownloadUi,
    onDismiss: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (download.error != null) "Download failed" else "Downloading model",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            if (download.running) {
                if (download.progress in 0..100) {
                    LinearProgressIndicator(
                        progress = { download.progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(6.dp))
            }
            val detail = when {
                download.error != null -> download.error!!
                download.running && download.progress in 0..100 ->
                    "${download.progress}% · ${download.message ?: "Downloading"}"
                else -> download.message ?: "Preparing download…"
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (download.error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (download.error != null && !download.running) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Dismiss")
                }
            }
        }
    }
}

@Composable
private fun CatalogModelCard(
    entry: CatalogModel,
    installed: Boolean,
    active: Boolean,
    busy: Boolean,
    hasToken: Boolean,
    onDownload: () -> Unit,
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_row_${entry.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (active) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (installed) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = WarmGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (active) "Active" else "Installed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) MaterialTheme.colorScheme.primary else WarmGreen,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoChip(entry.sizeLabel)
                InfoChip(entry.ramLabel)
            }
            Spacer(Modifier.height(6.dp))
            val access = entry.accessLabel
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoChip(entry.license)
                if (access != null) {
                    InfoChip(
                        access,
                        color = if (hasToken) WarmGreen else MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (entry.requiresToken && !hasToken) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Add a Hugging Face token in Settings. Gated models also require accepting " +
                        "their license on Hugging Face.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!installed) {
                    Button(
                        onClick = onDownload,
                        enabled = !busy,
                        modifier = Modifier.testTag("catalog_download_${entry.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Download")
                    }
                } else {
                    InfoChip(
                        if (active) "Selected for chat" else "Already installed",
                        color = WarmGreen,
                    )
                }
                Spacer(Modifier.width(6.dp))
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://huggingface.co/${entry.repoId}"),
                                ),
                            )
                        }
                    },
                ) {
                    Text("Model card")
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryImportCard(
    installed: Boolean,
    scanning: Boolean,
    found: List<MainViewModel.GalleryModelUi>,
    busy: Boolean,
    onScan: () -> Unit,
    onOpenGallery: () -> Unit,
    onImport: (MainViewModel.GalleryModelUi) -> Unit,
    onPickFile: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Google AI Edge Gallery",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Gallery saves models in its own app folder. Android 11+ blocks other apps " +
                    "from reading it; older devices, or copies you move to Downloads, can be " +
                    "imported here. The library above uses the same Google LiteRT-LM builds.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            when {
                scanning -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Checking Gallery folders…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                found.isNotEmpty() -> {
                    Text(
                        "Readable Gallery models",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    found.forEach { model ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    model.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    model.sizeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = { onImport(model) },
                                enabled = !busy,
                            ) {
                                Text("Import")
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        if (installed) {
                            "No readable .litertlm files were found in Gallery's app folder."
                        } else {
                            "Gallery is not installed on this device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (installed) {
                    OutlinedButton(
                        onClick = onScan,
                        enabled = !scanning && !busy,
                    ) {
                        Text("Scan again")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                TextButton(onClick = onOpenGallery) {
                    Text(if (installed) "Open Gallery" else "Get Gallery")
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            TextButton(onClick = onPickFile, enabled = !busy) {
                Icon(
                    Icons.Rounded.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Import a .litertlm file")
            }
            Text(
                "Tip: with a computer you can copy a Gallery model out of " +
                    "Android/data/com.google.ai.edge.gallery/files into Downloads, then import it.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
