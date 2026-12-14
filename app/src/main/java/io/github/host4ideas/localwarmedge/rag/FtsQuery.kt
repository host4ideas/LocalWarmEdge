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
