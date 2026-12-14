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
 * Turns untrusted user text into a safe FTS5 MATCH expression.
 *
 * Every term is tokenized, double quotes are impossible after tokenization, and terms are quoted
 * with a prefix wildcard. The result can therefore never be interpreted as an FTS5 operator.
 */
object FtsQuery {
    private val TOKEN = Regex("[\\p{L}\\p{N}_]{2,}")
    private val STOP_WORDS = setOf(
        "the", "and", "for", "are", "but", "not", "you", "with", "this", "that", "from",
        "have", "was", "were", "what", "when", "where", "which", "who", "how", "can",
        "of", "in", "on", "at", "to", "is", "it", "or", "as", "by", "be", "an", "if",
        "so", "we", "us", "do", "no", "my", "me", "he", "she", "they", "them", "our",
        "your", "its", "der", "die", "das", "und", "ist", "ein", "eine", "mit", "für",
        "von", "zu", "les", "des", "une", "pour", "avec", "dans", "est", "sur",
    )

    fun build(rawQuery: String, maxTerms: Int = 12): String? {
        val terms = TOKEN.findAll(rawQuery.lowercase())
            .map { it.value }
            .filterNot { it in STOP_WORDS }
            .distinct()
            .take(maxTerms)
            .toList()
        if (terms.isEmpty()) return null
        return terms.joinToString(" OR ") { "\"${it.replace("\"", "")}\"*" }
    }

    fun likeTerm(rawQuery: String): String? =
        rawQuery
            .replace("%", "")
            .replace("_", "")
            .replace("\\", "")
            .trim()
            .take(100)
            .takeIf { it.isNotEmpty() }
}
