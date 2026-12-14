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
package io.github.host4ideas.localwarmedge.data.repository

import androidx.sqlite.db.SupportSQLiteQuery
import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.ChatMessageDao
import io.github.host4ideas.localwarmedge.data.db.ChatRole
import io.github.host4ideas.localwarmedge.data.db.DefaultChatProfiles
import io.github.host4ideas.localwarmedge.data.db.DocumentChunk
import io.github.host4ideas.localwarmedge.data.db.DocumentChunkDao
import io.github.host4ideas.localwarmedge.data.db.DocumentSnippet
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.data.db.PreloadedChatDao
import kotlinx.coroutines.flow.Flow

class PreloadedChatRepository(
    private val dao: PreloadedChatDao,
) {
    val chats: Flow<List<PreloadedChat>> = dao.observeAll()
    val pinnedChats: Flow<List<PreloadedChat>> = dao.observePinned()

    suspend fun seedDefaultsIfEmpty() {
        if (dao.count() == 0) {
            dao.insertAll(DefaultChatProfiles.create())
        }
    }

    suspend fun getAll(): List<PreloadedChat> = dao.getAllOnce()

    suspend fun getPinned(): List<PreloadedChat> = dao.getPinnedOnce()

    suspend fun get(id: Long): PreloadedChat? = dao.getById(id)

    suspend fun first(): PreloadedChat? = dao.getFirst()

    suspend fun save(chat: PreloadedChat): Long =
        if (chat.id == 0L) {
            dao.insert(chat)
        } else {
            dao.update(chat.copy(updatedAt = System.currentTimeMillis()))
            chat.id
        }

    suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    suspend fun boundFolderUris(): List<String> = dao.getBoundFolders()
}

class ChatRepository(
    private val dao: ChatMessageDao,
) {
    fun messages(profileId: Long): Flow<List<ChatMessage>> = dao.observeForProfile(profileId)

    fun messageCount(profileId: Long): Flow<Int> = dao.observeCount(profileId)

    suspend fun addUserMessage(profileId: Long, text: String, imagePath: String? = null): Long =
        dao.insert(
            ChatMessage(
                profileId = profileId,
                role = ChatRole.USER,
                content = text,
                imagePath = imagePath,
            ),
        )

    suspend fun addAssistantMessage(
        profileId: Long,
        text: String,
        thinking: String? = null,
        isError: Boolean = false,
    ): Long =
        dao.insert(
            ChatMessage(
                profileId = profileId,
                role = ChatRole.ASSISTANT,
                content = text,
                thinkingContent = thinking?.takeIf { it.isNotBlank() },
                isError = isError,
            ),
        )

    suspend fun clear(profileId: Long) {
        dao.clearProfile(profileId)
    }

    suspend fun recent(profileId: Long, limit: Int = 24): List<ChatMessage> =
        dao.recentForProfile(profileId, limit)

    suspend fun recentExcluding(profileId: Long, limit: Int = 40): List<ChatMessage> =
        dao.recentExcludingProfile(profileId, limit)

    suspend fun count(profileId: Long): Int = dao.count(profileId)
}

class DocumentRepository(
    private val dao: DocumentChunkDao,
) {
    val chunkCount: Flow<Int> = dao.observeChunkCount()

    suspend fun count(): Int = dao.chunkCount()

    suspend fun indexedDocumentUris(): List<String> = dao.getAllIndexedDocumentUris()

    suspend fun deleteForDocument(uri: String) {
        dao.deleteForDocument(uri)
    }

    suspend fun replaceDocumentChunks(uri: String, chunks: List<DocumentChunk>) {
        dao.deleteForDocument(uri)
        if (chunks.isNotEmpty()) {
            dao.insertAll(chunks)
        }
    }

    suspend fun deleteDocuments(uris: List<String>) {
        if (uris.isNotEmpty()) {
            dao.deleteForDocuments(uris)
        }
    }

    suspend fun clear() {
        dao.clearAll()
    }

    suspend fun searchFts(query: SupportSQLiteQuery): List<DocumentSnippet> = dao.searchFts(query)

    suspend fun searchLike(query: SupportSQLiteQuery): List<DocumentSnippet> = dao.searchLike(query)
}
