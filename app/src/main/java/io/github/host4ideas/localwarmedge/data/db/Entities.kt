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

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Inference backend chosen for a preloaded chat profile. */
enum class InferenceBackend {
    GPU,
    CPU,
}

/** Authors that can appear in the local chat history. */
enum class ChatRole {
    USER,
    ASSISTANT,
}

/**
 * A reusable, pre-warmed conversation template.
 *
 * [modelPath] is intentionally optional: an empty path means "use the active model selected in
 * Settings". No model binaries, API keys or user data are ever bundled with the app.
 */
@Entity(
    tableName = "preloaded_chats",
    indices = [Index(value = ["isPinned", "sortOrder"])],
)
data class PreloadedChat(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val systemPrompt: String,
    val modelPath: String = "",
    val backend: InferenceBackend = InferenceBackend.GPU,
    val thinkingTokenBudget: Int = 0,
    val boundFolderUri: String? = null,
    val useDocumentContext: Boolean = false,
    val supportsVision: Boolean = false,
    val isPinned: Boolean = true,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["profileId", "createdAt"]), Index(value = ["createdAt"])],
)
data class ChatMessage(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val profileId: Long,
    val role: ChatRole,
    val content: String,
    val thinkingContent: String? = null,
    @ColumnInfo(name = "imagePath")
    val imagePath: String? = null,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A chunk of text from a user-granted SAF folder. The companion FTS5 virtual table is maintained
 * by triggers created in [Fts5Schema]; Room owns this ordinary content table and its schema.
 */
@Entity(
    tableName = "document_chunks",
    indices = [
        Index(value = ["documentUri"]),
        Index(value = ["documentUri", "chunkIndex"], unique = true),
        Index(value = ["lastModified"]),
    ],
)
data class DocumentChunk(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val documentUri: String,
    val displayName: String,
    val mimeType: String,
    val chunkIndex: Int,
    val content: String,
    val lastModified: Long,
)

/** Lightweight projection returned by the FTS5 retriever. */
data class DocumentSnippet(
    val id: Long,
    val documentUri: String,
    val displayName: String,
    val snippet: String,
    val score: Double,
)

/** Result summary shown by the manual indexing UI. */
data class IndexResult(
    val folderUri: String,
    val documentsIndexed: Int,
    val documentsFailed: Int,
    val chunksWritten: Int,
)

object DefaultChatProfiles {
    /**
     * Four starter profiles. They deliberately contain no local file paths or identifiers.
     * Users can edit them, pin them to the deck widget and bind their own folders/models.
     */
    fun create(now: Long = System.currentTimeMillis()): List<PreloadedChat> =
        listOf(
            PreloadedChat(
                title = "Search My Docs",
                systemPrompt = RAG_SYSTEM_PROMPT,
                backend = InferenceBackend.CPU,
                thinkingTokenBudget = 0,
                useDocumentContext = true,
                isPinned = true,
                sortOrder = 0,
                updatedAt = now,
            ),
            PreloadedChat(
                title = "Quick Assistant",
                systemPrompt = "You are a concise, helpful on-device assistant. " +
                    "Prefer short answers unless the user asks for detail.",
                backend = InferenceBackend.GPU,
                thinkingTokenBudget = 512,
                isPinned = true,
                sortOrder = 1,
                updatedAt = now,
            ),
            PreloadedChat(
                title = "Code & Text Summarizer",
                systemPrompt = "You are a senior software engineer and editor. " +
                    "Summarize code and text faithfully, call out risks, and give actionable next steps. " +
                    "Never invent APIs or file contents.",
                backend = InferenceBackend.CPU,
                thinkingTokenBudget = 1024,
                isPinned = true,
                sortOrder = 2,
                updatedAt = now,
            ),
            PreloadedChat(
                title = "Vision Q&A",
                systemPrompt = "You are a careful vision assistant. Describe only what is visible, " +
                    "quote text you can actually read, and state uncertainty instead of guessing.",
                backend = InferenceBackend.GPU,
                thinkingTokenBudget = 0,
                supportsVision = true,
                isPinned = true,
                sortOrder = 3,
                updatedAt = now,
            ),
        )

    const val RAG_SYSTEM_PROMPT: String =
        "You answer questions using the user's private, locally indexed documents. " +
            "Use only the supplied CONTEXT when it contains the answer. Cite sources by their " +
            "display name in square brackets, for example [notes.md]. If the context does not " +
            "contain the answer, say so plainly and do not make anything up."
}
