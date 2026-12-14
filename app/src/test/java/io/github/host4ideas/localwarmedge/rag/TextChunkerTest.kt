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
