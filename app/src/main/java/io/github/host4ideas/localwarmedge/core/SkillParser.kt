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
