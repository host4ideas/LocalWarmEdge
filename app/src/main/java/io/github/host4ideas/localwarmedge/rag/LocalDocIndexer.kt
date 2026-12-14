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
package io.github.host4ideas.localwarmedge.rag

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import io.github.host4ideas.localwarmedge.data.db.DocumentChunk
import io.github.host4ideas.localwarmedge.data.db.DocumentSnippet
import io.github.host4ideas.localwarmedge.data.db.Fts5Schema
import io.github.host4ideas.localwarmedge.data.db.IndexResult
import io.github.host4ideas.localwarmedge.data.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.coroutineContext

data class RagPrompt(
    val text: String,
    val sourceCount: Int,
    val sources: List<String>,
)

/**
 * SAF folder scanner + FTS5 retriever. The scan is resilient: an unreadable or corrupt document is
 * skipped without aborting the rest of the folder.
 */
class LocalDocIndexer(
    context: Context,
    private val documents: DocumentRepository,
) {
    private val appContext = context.applicationContext
    private val extractor = DocumentTextExtractor(appContext)

    suspend fun indexFolder(
        treeUri: Uri,
        onProgress: suspend (currentFile: String, documentsIndexed: Int, chunksWritten: Int) -> Unit =
            { _, _, _ -> },
    ): IndexResult = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(appContext, treeUri)
            ?: throw IOException("The folder permission is no longer valid.")
        if (!root.exists() || !root.isDirectory) {
            throw IOException("The selected folder is unavailable.")
        }

        val files = mutableListOf<DocumentFile>()
        collectFiles(root, files, depth = 0)
        val seenUris = mutableSetOf<String>()
        var indexed = 0
        var failed = 0
        var chunks = 0
        val folderPrefix = treeUri.toString()

        files.forEachIndexed { index, document ->
            coroutineContext.ensureActive()
            val uriString = document.uri.toString()
            seenUris += uriString
            val name = document.name ?: return@forEachIndexed
            if (!extractor.isSupported(name, document.type)) return@forEachIndexed
            val length = document.length()
            if (length > MAX_DOCUMENT_BYTES) {
                Log.i(TAG, "Skipping oversized document: $name")
                return@forEachIndexed
            }
            onProgress("Indexing $name (${index + 1}/${files.size})", indexed, chunks)
            try {
                val text = extractor.extract(document.uri, document.type, name).trim()
                if (text.isEmpty()) return@forEachIndexed
                val pieces = TextChunker.chunk(text)
                if (pieces.isEmpty()) return@forEachIndexed
                val modified = document.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                val rows = pieces.mapIndexed { chunkIndex, piece ->
                    DocumentChunk(
                        documentUri = uriString,
                        displayName = name,
                        mimeType = document.type ?: "application/octet-stream",
                        chunkIndex = chunkIndex,
                        content = piece,
                        lastModified = modified,
                    )
                }
                // Room 2.8 + BundledSQLiteDriver: RoomDatabase.withTransaction uses the
                // SupportSQLite path, which is unavailable when a driver is configured.
                // Each DAO call uses the driver; the next index pass repairs a partial write.
                documents.replaceDocumentChunks(uriString, rows)
                indexed += 1
                chunks += rows.size
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                failed += 1
                Log.w(TAG, "Could not index local document.", error)
            }
        }

        val staleUris = documents.indexedDocumentUris()
            .filter { it.startsWith(folderPrefix) && it !in seenUris }
        if (staleUris.isNotEmpty()) {
            documents.deleteDocuments(staleUris)
        }

        IndexResult(
            folderUri = folderPrefix,
            documentsIndexed = indexed,
            documentsFailed = failed,
            chunksWritten = chunks,
        )
    }

    /**
     * Returns top-K snippets in well under 50 ms for typical local indexes. If FTS5 is missing on
     * an old OEM build, a LIKE query keeps search functional instead of crashing.
     */
    suspend fun retrieve(
        query: String,
        limit: Int = 5,
        folderUri: String? = null,
    ): List<DocumentSnippet> = withContext(Dispatchers.IO) {
        // A trivial DAO query opens the database, running Room's FTS5 creation callback first.
        documents.count()
        val fts = FtsQuery.build(query) ?: return@withContext emptyList()
        if (Fts5Schema.available) {
            runCatching {
                documents.searchFts(buildFtsQuery(fts, folderUri, limit))
            }.onFailure {
                Log.w(TAG, "FTS5 query failed; falling back to LIKE.", it)
            }.getOrNull()?.let { return@withContext it }
        }
        val like = FtsQuery.likeTerm(query) ?: return@withContext emptyList()
        runCatching {
            documents.searchLike(buildLikeQuery(like, folderUri, limit))
        }.onFailure {
            Log.w(TAG, "LIKE document query failed.", it)
        }.getOrDefault(emptyList())
    }

    fun buildRagPrompt(question: String, snippets: List<DocumentSnippet>): RagPrompt {
        if (snippets.isEmpty()) {
            return RagPrompt(
                text = "The local document index returned no relevant passages for this question. " +
                    "Answer that no matching local document was found, then offer general guidance " +
                    "only if the user asks for it.\n\nQUESTION: $question",
                sourceCount = 0,
                sources = emptyList(),
            )
        }

        val builder = StringBuilder()
        builder.appendLine("Use the following CONTEXT from the user's private local files.")
        builder.appendLine("Cite source names in square brackets. If the context is insufficient,")
        builder.appendLine("say so instead of inventing an answer.")
        builder.appendLine()
        builder.appendLine("CONTEXT:")
        var usedChars = 0
        var index = 1
        val sources = linkedSetOf<String>()
        for (snippet in snippets) {
            val body = snippet.snippet.trim().take(MAX_SNIPPET_CHARS)
            if (body.isEmpty()) continue
            if (usedChars + body.length > MAX_CONTEXT_CHARS) break
            builder.appendLine("[$index] ${snippet.displayName}")
            builder.appendLine(body)
            builder.appendLine()
            sources += snippet.displayName
            usedChars += body.length
            index += 1
        }
        builder.appendLine("QUESTION: $question")
        return RagPrompt(
            text = builder.toString().trim(),
            sourceCount = index - 1,
            sources = sources.toList(),
        )
    }

    private fun collectFiles(directory: DocumentFile, output: MutableList<DocumentFile>, depth: Int) {
        if (depth > MAX_DEPTH || output.size >= MAX_FILES) return
        val children = runCatching { directory.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            if (output.size >= MAX_FILES) return
            if (child.isDirectory) {
                collectFiles(child, output, depth + 1)
            } else if (child.isFile) {
                val name = child.name ?: continue
                if (name.startsWith('.')) continue
                if (extractor.isSupported(name, child.type)) output += child
            }
        }
    }

    private fun buildFtsQuery(
        match: String,
        folderUri: String?,
        limit: Int,
    ): SupportSQLiteQuery {
        val sql = buildString {
            append(
                "SELECT c.id AS id, c.documentUri AS documentUri, " +
                    "c.displayName AS displayName, " +
                    "snippet(document_chunks_fts, 0, '[', ']', '…', 28) AS snippet, " +
                    "bm25(document_chunks_fts) AS score " +
                    "FROM document_chunks_fts " +
                    "JOIN document_chunks AS c ON c.id = document_chunks_fts.rowid " +
                    "WHERE document_chunks_fts MATCH ?",
            )
            if (!folderUri.isNullOrBlank()) {
                append(" AND c.documentUri LIKE ? || '%'")
            }
            append(" ORDER BY score ASC LIMIT ?")
        }
        val args = buildList<Any> {
            add(match)
            if (!folderUri.isNullOrBlank()) add(folderUri)
            add(limit)
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private fun buildLikeQuery(
        term: String,
        folderUri: String?,
        limit: Int,
    ): SupportSQLiteQuery {
        val sql = buildString {
            append(
                "SELECT id, documentUri, displayName, " +
                    "substr(content, 1, 600) AS snippet, 0.0 AS score " +
                    "FROM document_chunks WHERE content LIKE '%' || ? || '%'",
            )
            if (!folderUri.isNullOrBlank()) {
                append(" AND documentUri LIKE ? || '%'")
            }
            append(" ORDER BY lastModified DESC LIMIT ?")
        }
        val args = buildList<Any> {
            add(term)
            if (!folderUri.isNullOrBlank()) add(folderUri)
            add(limit)
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private companion object {
        const val TAG = "LocalDocIndexer"
        const val MAX_FILES = 500
        const val MAX_DEPTH = 8
        const val MAX_DOCUMENT_BYTES = 30L * 1024 * 1024
        const val MAX_SNIPPET_CHARS = 900
        const val MAX_CONTEXT_CHARS = 6_000
    }
}
