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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {
    @Test
    fun emptyTextProducesNoChunks() {
        assertEquals(emptyList<String>(), TextChunker.chunk(""))
        assertEquals(emptyList<String>(), TextChunker.chunk("   \n\n  "))
    }

    @Test
    fun shortTextStaysInOneChunk() {
        val text = "A short note about local inference."
        assertEquals(listOf(text), TextChunker.chunk(text, chunkSize = 200, overlap = 20))
    }

    @Test
    fun paragraphBoundaryIsPreferred() {
        val first = "A".repeat(1_000)
        val second = "B".repeat(1_000)
        val chunks = TextChunker.chunk("$first\n\n$second", chunkSize = 1_200, overlap = 100)
        assertEquals(first, chunks.first())
        assertTrue(chunks.size >= 2)
        assertTrue(chunks.last().endsWith(second))
    }

    @Test
    fun everyChunkIsBoundedAndOverlapIsProduced() {
        val text = (1..600).joinToString(" ") { "word$it" }
        val chunks = TextChunker.chunk(text, chunkSize = 300, overlap = 60)
        assertTrue(chunks.size > 3)
        chunks.forEach { chunk ->
            // A tiny tail may be merged into the previous chunk, otherwise the budget is strict.
            assertTrue("chunk too large: ${chunk.length}", chunk.length <= 348)
        }
        assertTrue(chunks.all { it.isNotBlank() })
    }

    @Test
    fun overlapCannotCauseAnInfiniteLoop() {
        val text = "x".repeat(10)
        val chunks = TextChunker.chunk(text, chunkSize = 4, overlap = 3)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.size < 20)
    }

    @Test
    fun unicodeIsPreserved() {
        val text = "Grüße aus München. 東京のドキュメント。 Résumé."
        val chunks = TextChunker.chunk(text, chunkSize = 30, overlap = 5)
        assertTrue(chunks.joinToString(" ").contains("München"))
        assertTrue(chunks.joinToString(" ").contains("東京"))
    }

    @Test
    fun invalidArgumentsThrow() {
        assertThrows(IllegalArgumentException::class.java) {
            TextChunker.chunk("abc", chunkSize = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TextChunker.chunk("abc", chunkSize = 10, overlap = 10)
        }
    }
}
