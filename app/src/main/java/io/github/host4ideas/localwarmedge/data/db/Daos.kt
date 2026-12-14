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
package io.github.host4ideas.localwarmedge.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PreloadedChatDao {
    @Query("SELECT * FROM preloaded_chats ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<PreloadedChat>>

    @Query(
        "SELECT * FROM preloaded_chats WHERE isPinned = 1 ORDER BY sortOrder ASC, id ASC LIMIT :limit",
    )
    fun observePinned(limit: Int = 4): Flow<List<PreloadedChat>>

    @Query(
        "SELECT * FROM preloaded_chats WHERE isPinned = 1 ORDER BY sortOrder ASC, id ASC LIMIT :limit",
    )
    suspend fun getPinnedOnce(limit: Int = 4): List<PreloadedChat>

    @Query("SELECT * FROM preloaded_chats ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<PreloadedChat>

    @Query("SELECT * FROM preloaded_chats WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PreloadedChat?

    @Query("SELECT * FROM preloaded_chats ORDER BY sortOrder ASC, id ASC LIMIT 1")
    suspend fun getFirst(): PreloadedChat?

    @Query("SELECT COUNT(*) FROM preloaded_chats")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(chat: PreloadedChat): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(chats: List<PreloadedChat>): List<Long>

    @Update
    suspend fun update(chat: PreloadedChat)

    @Upsert
    suspend fun upsert(chat: PreloadedChat): Long

    @Delete
    suspend fun delete(chat: PreloadedChat)

    @Query("DELETE FROM preloaded_chats WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT DISTINCT boundFolderUri FROM preloaded_chats WHERE boundFolderUri IS NOT NULL")
    suspend fun getBoundFolders(): List<String>
}

@Dao
interface ChatMessageDao {
    @Query(
        "SELECT * FROM chat_messages WHERE profileId = :profileId " +
            "ORDER BY createdAt ASC, id ASC",
    )
    fun observeForProfile(profileId: Long): Flow<List<ChatMessage>>

    @Query(
        "SELECT * FROM chat_messages WHERE profileId = :profileId " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit",
    )
    suspend fun recentForProfile(profileId: Long, limit: Int): List<ChatMessage>

    @Query(
        "SELECT * FROM chat_messages WHERE profileId != :profileId AND isError = 0 " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit",
    )
    suspend fun recentExcludingProfile(profileId: Long, limit: Int): List<ChatMessage>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE profileId = :profileId")
    fun observeCount(profileId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE profileId = :profileId")
    suspend fun count(profileId: Long): Int

    @Insert
    suspend fun insert(message: ChatMessage): Long

    @Query("DELETE FROM chat_messages WHERE profileId = :profileId")
    suspend fun clearProfile(profileId: Long)
}

@Dao
interface DocumentChunkDao {
    @Query(
        "SELECT DISTINCT documentUri FROM document_chunks " +
            "WHERE documentUri LIKE :prefix || '%'",
    )
    suspend fun getDocumentUrisUnder(prefix: String): List<String>

    @Query("SELECT DISTINCT documentUri FROM document_chunks")
    suspend fun getAllIndexedDocumentUris(): List<String>

    @Query("SELECT COUNT(*) FROM document_chunks")
    fun observeChunkCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM document_chunks")
    suspend fun chunkCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<DocumentChunk>)

    @Query("DELETE FROM document_chunks WHERE documentUri = :documentUri")
    suspend fun deleteForDocument(documentUri: String)

    @Query("DELETE FROM document_chunks WHERE documentUri IN (:uris)")
    suspend fun deleteForDocuments(uris: List<String>)

    @Query("DELETE FROM document_chunks")
    suspend fun clearAll()

    @androidx.room.RawQuery
    suspend fun searchFts(query: androidx.sqlite.db.SupportSQLiteQuery): List<DocumentSnippet>

    @androidx.room.RawQuery
    suspend fun searchLike(query: androidx.sqlite.db.SupportSQLiteQuery): List<DocumentSnippet>
}
