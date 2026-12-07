/*
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge.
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

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Skill(
    val id: String,
    val name: String,
    val description: String,
    val instructions: String,
    val sourceUrl: String,
    val version: String = "1",
)

data class McpTool(
    val name: String,
    val description: String,
    val inputSchema: String = "{}",
)

data class McpServer(
    val id: String,
    val name: String,
    val url: String,
    val tools: List<McpTool> = emptyList(),
    val enabled: Boolean = true,
)

data class RemoteEndpoint(
    val name: String,
    val baseUrl: String,
    val model: String,
    val protocol: String = "openai-chat",
)

/**
 * Non-secret extension configuration. Tokens stay in [SecureTokenStore]; this store only keeps
 * names, URLs, tool descriptions and source metadata so the UI can render offline.
 */
class ExtensionsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        seedBundledSkills()
    }

    private fun seedBundledSkills() {
        if (prefs.getBoolean(KEY_SEEDED_BUNDLED, false)) return
        runCatching {
            val raw = appContext.assets.open("skills/device-actions.md")
                .bufferedReader()
                .use { it.readText() }
            val skill = SkillParser.parse(
                raw = raw,
                sourceUrl = "asset://skills/device-actions.md",
                fallbackId = "device-actions",
            )
            saveSkill(skill)
            prefs.edit().putBoolean(KEY_SEEDED_BUNDLED, true).apply()
        }
    }

    fun skills(): List<Skill> = readArray(KEY_SKILLS).mapNotNull { obj ->
        runCatching {
            Skill(
                id = obj.getString("id"),
                name = obj.getString("name"),
                description = obj.optString("description"),
                instructions = obj.getString("instructions"),
                sourceUrl = obj.optString("sourceUrl"),
                version = obj.optString("version", "1"),
            )
        }.getOrNull()
    }

    fun saveSkill(skill: Skill) {
        val next = skills().filterNot { it.id == skill.id } + skill
        writeArray(KEY_SKILLS, next.map(::skillToJson))
    }

    fun deleteSkill(id: String) {
        writeArray(KEY_SKILLS, skills().filterNot { it.id == id }.map(::skillToJson))
    }

    fun mcpServers(): List<McpServer> = readArray(KEY_MCP).mapNotNull { obj ->
        runCatching {
            val toolsJson = obj.optJSONArray("tools") ?: JSONArray()
            val tools = buildList {
                for (i in 0 until toolsJson.length()) {
                    val tool = toolsJson.optJSONObject(i) ?: continue
                    add(
                        McpTool(
                            name = tool.optString("name"),
                            description = tool.optString("description"),
                            inputSchema = tool.optString("inputSchema", "{}"),
                        ),
                    )
                }
            }
            McpServer(
                id = obj.getString("id"),
                name = obj.getString("name"),
                url = obj.getString("url"),
                tools = tools,
                enabled = obj.optBoolean("enabled", true),
            )
        }.getOrNull()
    }

    fun saveMcpServer(server: McpServer) {
        val next = mcpServers().filterNot { it.id == server.id } + server
        writeArray(KEY_MCP, next.map(::mcpToJson))
    }

    fun deleteMcpServer(id: String) {
        writeArray(KEY_MCP, mcpServers().filterNot { it.id == id }.map(::mcpToJson))
    }

    fun remoteEndpoint(): RemoteEndpoint? {
        val raw = prefs.getString(KEY_REMOTE, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            RemoteEndpoint(
                name = obj.optString("name", "Remote"),
                baseUrl = obj.getString("baseUrl"),
                model = obj.optString("model"),
                protocol = obj.optString("protocol", "openai-chat"),
            )
        }.getOrNull()
    }

    fun saveRemoteEndpoint(endpoint: RemoteEndpoint) {
        prefs.edit().putString(
            KEY_REMOTE,
            JSONObject()
                .put("name", endpoint.name)
                .put("baseUrl", endpoint.baseUrl)
                .put("model", endpoint.model)
                .put("protocol", endpoint.protocol)
                .toString(),
        ).apply()
    }

    fun clearRemoteEndpoint() {
        prefs.edit().remove(KEY_REMOTE).apply()
    }

    private fun readArray(key: String): List<JSONObject> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeArray(key: String, values: List<JSONObject>) {
        prefs.edit().putString(key, JSONArray(values).toString()).apply()
    }

    private fun skillToJson(skill: Skill) = JSONObject()
        .put("id", skill.id)
        .put("name", skill.name)
        .put("description", skill.description)
        .put("instructions", skill.instructions)
        .put("sourceUrl", skill.sourceUrl)
        .put("version", skill.version)

    private fun mcpToJson(server: McpServer) = JSONObject()
        .put("id", server.id)
        .put("name", server.name)
        .put("url", server.url)
        .put("enabled", server.enabled)
        .put(
            "tools",
            JSONArray(
                server.tools.map { tool ->
                    JSONObject()
                        .put("name", tool.name)
                        .put("description", tool.description)
                        .put("inputSchema", tool.inputSchema)
                },
            ),
        )

    companion object {
        private const val PREFS_NAME = "localwarmedge_extensions"
        private const val KEY_SKILLS = "skills"
        private const val KEY_MCP = "mcp_servers"
        private const val KEY_REMOTE = "remote_endpoint"
        private const val KEY_SEEDED_BUNDLED = "seeded_bundled_skills"

        fun slug(value: String): String = value
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifBlank { "item" }
    }
}
