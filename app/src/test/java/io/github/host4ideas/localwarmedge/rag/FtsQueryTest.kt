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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtsQueryTest {
    @Test
    fun buildsQuotedPrefixTerms() {
        assertEquals(
            "\"quarterly\"* OR \"budget\"* OR \"2026\"*",
            FtsQuery.build("Quarterly budget 2026"),
        )
    }

    @Test
    fun stripsFtsOperatorsAndQuotes() {
        val query = FtsQuery.build("\"pricing\" OR (secret*)")
        assertTrue(query != null)
        assertFalse(query!!.contains("("))
        assertFalse(query.contains(")"))
        assertFalse(query.contains("**"))
        assertTrue(query.startsWith("\"pricing\"*"))
    }

    @Test
    fun ignoresOneLetterAndStopWords() {
        assertNull(FtsQuery.build("a of the and with"))
    }

    @Test
    fun limitsTermCount() {
        val input = (1..30).joinToString(" ") { "term$it" }
        val query = FtsQuery.build(input)!!
        assertEquals(12, query.split(" OR ").size)
    }

    @Test
    fun deduplicatesTerms() {
        val query = FtsQuery.build("pricing pricing PRICING budget")!!
        assertEquals("\"pricing\"* OR \"budget\"*", query)
    }

    @Test
    fun likeTermRemovesWildcardsAndBackslashes() {
        assertEquals("100 pricing", FtsQuery.likeTerm("  100% pricing_\\  "))
        assertNull(FtsQuery.likeTerm("%%%___"))
    }

    @Test
    fun sanitizesInjectionAttempts() {
        val query = FtsQuery.build("x' OR content MATCH 'secret")!!
        assertFalse(query.contains("'"))
        assertFalse(query.contains("MATCH"))
    }
}
