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
