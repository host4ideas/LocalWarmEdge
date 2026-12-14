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

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.ui.components.BrandMark
import io.github.host4ideas.localwarmedge.ui.components.WarmStatusPill
import io.github.host4ideas.localwarmedge.ui.screens.ChatScreen
import io.github.host4ideas.localwarmedge.ui.screens.ExtensionsScreen
import io.github.host4ideas.localwarmedge.ui.screens.ModelsScreen
import io.github.host4ideas.localwarmedge.ui.screens.ProfilesScreen
import io.github.host4ideas.localwarmedge.ui.screens.SettingsScreen

private data class Destination(
    val label: String,
    val icon: ImageVector,
    val tag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeVisible by remember(density, imeInsets) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    val warm by viewModel.warm.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val activeModelPath by viewModel.activeModelPath.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val effectiveModelPath =
        activeProfile?.modelPath?.takeIf { it.isNotBlank() } ?: activeModelPath
    val hasModel = effectiveModelPath != null && models.any { it.path == effectiveModelPath }
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingChatDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationsRequested by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.warmToggle() }

    LaunchedEffect(viewModel) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val destinations = listOf(
        Destination("Chat", Icons.Outlined.ChatBubbleOutline, "tab_chat"),
        Destination("Chats", Icons.Outlined.ViewAgenda, "tab_chats"),
        Destination("Models", Icons.Outlined.Memory, "tab_models"),
        Destination("Tools", Icons.Outlined.Extension, "tab_tools"),
        Destination("Settings", Icons.Outlined.Settings, "tab_settings"),
    )

    val background = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.background,
        ),
    )

    Box(modifier = Modifier.fillMaxSize().background(background)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("main_screen"),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    ),
                    title = {
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandMark()
                            androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
                            Column {
                                Text(
                                    "LocalWarmEdge",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "private · warm · on-device",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        WarmStatusPill(
                            snapshot = warm,
                            compact = true,
                            onClick = {
                                if (warm.phase == WarmPhase.IDLE || warm.phase == WarmPhase.ERROR) {
                                    if (!hasModel) {
                                        // Let the ViewModel explain the missing model without
                                        // showing a notification-permission prompt first.
                                        viewModel.warmToggle()
                                    } else if (Build.VERSION.SDK_INT >= 33 &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) != PackageManager.PERMISSION_GRANTED &&
                                        !notificationsRequested
                                    ) {
                                        notificationsRequested = true
                                        notificationLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        )
                                    } else {
                                        viewModel.warmToggle()
                                    }
                                } else {
                                    viewModel.warmToggle()
                                }
                            },
                            modifier = Modifier.padding(end = 12.dp),
                        )
                    },
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            },
            contentWindowInsets = if (imeVisible) {
                WindowInsets.systemBars.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                )
            } else {
                ScaffoldDefaults.contentWindowInsets
            },
            bottomBar = {
                if (!imeVisible) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                    ) {
                        destinations.forEachIndexed { index, destination ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        destination.icon,
                                        contentDescription = destination.label,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                                label = { Text(destination.label) },
                                modifier = Modifier.testTag(destination.tag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (selectedTab) {
                    0 -> ChatScreen(
                        viewModel = viewModel,
                        onNavigateToModels = { selectedTab = 2 },
                        onNavigateToProfiles = { selectedTab = 1 },
                        pendingDraft = pendingChatDraft,
                        onDraftConsumed = { pendingChatDraft = null },
                    )
                    1 -> ProfilesScreen(viewModel)
                    2 -> ModelsScreen(viewModel)
                    3 -> ExtensionsScreen(
                        viewModel = viewModel,
                        onQuickCodeTask = { prompt ->
                            pendingChatDraft = "/code $prompt"
                            selectedTab = 0
                        },
                    )
                    else -> SettingsScreen(viewModel)
                }
            }
        }
    }
}
