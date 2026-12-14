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
package io.github.host4ideas.localwarmedge.core

import org.json.JSONObject

data class SkillRegistryEntry(
    val id: String,
    val name: String,
    val description: String,
    val url: String,
)

/**
 * Parses the simple public skill format used by LocalWarmEdge: optional YAML front matter followed
 * by Markdown instructions, or a JSON object with `name`, `description` and `instructions`.
 */
object SkillParser {
    private const val MAX_INSTRUCTIONS = 60_000

    fun parse(raw: String, sourceUrl: String, fallbackId: String = "skill"): Skill {
        val text = raw.removePrefix("\uFEFF").trim()
        require(text.isNotEmpty()) { "The skill file is empty." }
        if (text.startsWith("{")) {
            val json = runCatching { JSONObject(text) }.getOrNull()
            if (json != null && json.has("instructions")) {
                val name = json.optString("name").ifBlank { fallbackId }
                return build(
                    id = json.optString("id").ifBlank { ExtensionsStore.slug(name) },
                    name = name,
                    description = json.optString("description"),
                    instructions = json.getString("instructions"),
                    sourceUrl = sourceUrl,
                    version = json.optString("version", "1"),
                )
            }
        }

        var body = text
        var id = ""
        var name = ""
        var description = ""
        var version = "1"
        if (text.startsWith("---")) {
            val end = text.indexOf("\n---", startIndex = 3)
            if (end > 0) {
                val front = text.substring(3, end).trim()
                body = text.substring(end + 4).trim()
                front.lineSequence().forEach { line ->
                    val colon = line.indexOf(':')
                    if (colon <= 0) return@forEach
                    val key = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim().trim('"', '\'')
                    when (key) {
                        "id" -> id = value
                        "name", "title" -> name = value
                        "description" -> description = value
                        "version" -> version = value
                    }
                }
            }
        }
        if (name.isBlank()) {
            name = body.lineSequence()
                .firstOrNull { it.startsWith("# ") }
                ?.removePrefix("# ")
                ?.trim()
                ?.take(80)
                .orEmpty()
                .ifBlank { fallbackId }
        }
        return build(
            id = id.ifBlank { ExtensionsStore.slug(name) },
            name = name,
            description = description,
            instructions = body,
            sourceUrl = sourceUrl,
            version = version,
        )
    }

    fun parseRegistry(raw: String): List<SkillRegistryEntry> {
        val root = JSONObject(raw)
        val array = root.optJSONArray("skills") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("url")
                if (url.isBlank()) continue
                val name = obj.optString("name").ifBlank { "Skill ${i + 1}" }
                add(
                    SkillRegistryEntry(
                        id = obj.optString("id").ifBlank { ExtensionsStore.slug(name) },
                        name = name,
                        description = obj.optString("description"),
                        url = url,
                    ),
                )
            }
        }
    }

    private fun build(
        id: String,
        name: String,
        description: String,
        instructions: String,
        sourceUrl: String,
        version: String,
    ): Skill {
        require(instructions.isNotBlank()) { "The skill has no instructions." }
        require(instructions.length <= MAX_INSTRUCTIONS) { "The skill is too large." }
        return Skill(
            id = ExtensionsStore.slug(id),
            name = name.take(80),
            description = description.take(200),
            instructions = instructions.take(MAX_INSTRUCTIONS),
            sourceUrl = sourceUrl,
            version = version.take(24),
        )
    }
}
