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

/**
 * Deterministic, paragraph-aware text splitter with overlap.
 *
 * No model tokenizer is required: a character budget keeps indexing fast and predictable across
 * every `.litertlm` model. Chunks never exceed [chunkSize] characters.
 */
object TextChunker {
    const val DEFAULT_CHUNK_SIZE = 1_400
    const val DEFAULT_OVERLAP = 180

    fun chunk(
        text: String,
        chunkSize: Int = DEFAULT_CHUNK_SIZE,
        overlap: Int = DEFAULT_OVERLAP,
    ): List<String> {
        require(chunkSize > 0) { "chunkSize must be positive" }
        require(overlap >= 0 && overlap < chunkSize) { "overlap must be in [0, chunkSize)" }

        val normalized = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= chunkSize) return listOf(normalized)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < normalized.length) {
            var end = (start + chunkSize).coerceAtMost(normalized.length)
            if (end < normalized.length) {
                val searchFrom = start + (chunkSize * 2 / 3)
                if (searchFrom < end) {
                    val boundary = findBoundary(normalized, searchFrom, end)
                    if (boundary > start) end = boundary
                }
            }

            val piece = normalized.substring(start, end).trim()
            if (piece.isNotEmpty()) {
                if (piece.length < 48 && chunks.isNotEmpty()) {
                    chunks[chunks.lastIndex] = chunks.last() + "\n" + piece
                } else {
                    chunks += piece
                }
            }

            if (end >= normalized.length) break
            val next = (end - overlap).coerceAtLeast(start + 1)
            start = next
        }
        return chunks
    }

    private fun findBoundary(text: String, from: Int, to: Int): Int {
        val paragraph = text.lastIndexOf("\n\n", to - 1)
        if (paragraph >= from) return paragraph + 2

        val line = text.lastIndexOf('\n', to - 1)
        if (line >= from) return line + 1

        var best = -1
        for (marker in SENTENCE_MARKERS) {
            val index = text.lastIndexOf(marker, to - 1)
            if (index >= from && index > best) {
                best = index + marker.length
            }
        }
        return if (best > 0) best else to
    }

    private val SENTENCE_MARKERS = listOf(". ", "! ", "? ", "。", "！", "？", "; ")
}
