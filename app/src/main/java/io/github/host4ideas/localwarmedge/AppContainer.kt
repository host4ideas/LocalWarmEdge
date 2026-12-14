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
