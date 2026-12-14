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
package io.github.host4ideas.localwarmedge

import android.content.Context
import io.github.host4ideas.localwarmedge.core.ExtensionsStore
import io.github.host4ideas.localwarmedge.core.LanWebServer
import io.github.host4ideas.localwarmedge.core.McpClient
import io.github.host4ideas.localwarmedge.core.ModelStorage
import io.github.host4ideas.localwarmedge.core.RemoteChatClient
import io.github.host4ideas.localwarmedge.core.SecondaryModelRunner
import io.github.host4ideas.localwarmedge.core.SecureTokenStore
import io.github.host4ideas.localwarmedge.core.SettingsRepository
import io.github.host4ideas.localwarmedge.core.ShizukuBridge
import io.github.host4ideas.localwarmedge.core.TermuxBridge
import io.github.host4ideas.localwarmedge.data.db.AppDatabase
import io.github.host4ideas.localwarmedge.data.repository.ChatRepository
import io.github.host4ideas.localwarmedge.data.repository.DocumentRepository
import io.github.host4ideas.localwarmedge.data.repository.PreloadedChatRepository
import io.github.host4ideas.localwarmedge.rag.DocumentIndexScheduler
import io.github.host4ideas.localwarmedge.rag.LocalDocIndexer
import io.github.host4ideas.localwarmedge.service.WarmServiceClient
import io.github.host4ideas.localwarmedge.widget.preferredStartingChat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Simple manual dependency container; no reflection-based DI and no third-party analytics. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(appContext)
    val secureTokenStore = SecureTokenStore(appContext)
    val modelStorage = ModelStorage(appContext)
    val extensions = ExtensionsStore(appContext)
    val secondaryRunner = SecondaryModelRunner(appContext)
    val remoteClient = RemoteChatClient()
    val mcpClient = McpClient()
    val lanWebServer = LanWebServer(appContext)
    val termuxBridge = TermuxBridge(appContext)
    val shizukuBridge = ShizukuBridge(appContext)

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val preloadedChatRepository = PreloadedChatRepository(database.preloadedChatDao())
    val chatRepository = ChatRepository(database.chatMessageDao())
    val documentRepository = DocumentRepository(database.documentChunkDao())
    val documentIndexer = LocalDocIndexer(appContext, documentRepository)
    val warmClient = WarmServiceClient(appContext)

    fun start() {
        appScope.launch {
            withContext(Dispatchers.IO) {
                preloadedChatRepository.seedDefaultsIfEmpty()
                val activeId = settings.activeProfileIdValue()
                if (preloadedChatRepository.get(activeId) == null) {
                    preferredStartingChat(preloadedChatRepository.getAll())?.let {
                        settings.setActiveProfileId(it.id)
                    }
                }
                if (settings.activeModelPathValue() != null &&
                    modelStorage.findModel(settings.activeModelPathValue()) == null
                ) {
                    settings.setActiveModelPath(null)
                }
                DocumentIndexScheduler.schedulePeriodic(appContext)
            }
        }
    }
}
