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

import java.io.IOException
import java.net.HttpURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Minimal remote MCP client: JSON-RPC 2.0 over Streamable HTTP/SSE. stdio transport is intentionally
 * unsupported because Android apps cannot reliably spawn and supervise arbitrary server processes.
 */
class McpClient {
    suspend fun listTools(server: McpServer, token: String?): List<McpTool> =
        withContext(Dispatchers.IO) {
            val session = initialize(server, token)
            try {
                val response = request(
                    server = server,
                    token = token,
                    sessionId = session,
                    method = "tools/list",
                    params = JSONObject(),
                    id = 2,
                )
                val tools = response.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
                buildList {
                    for (i in 0 until tools.length()) {
                        val tool = tools.optJSONObject(i) ?: continue
                        add(
                            McpTool(
                                name = tool.optString("name"),
                                description = tool.optString("description"),
                                inputSchema = tool.optJSONObject("inputSchema")?.toString() ?: "{}",
                            ),
                        )
                    }
                }
            } finally {
                closeSession(server, token, session)
            }
        }

    suspend fun callTool(
        server: McpServer,
        token: String?,
        toolName: String,
        argumentsJson: String,
    ): String = withContext(Dispatchers.IO) {
        val session = initialize(server, token)
        try {
            val arguments = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }
                .getOrElse { throw IllegalArgumentException("MCP arguments must be a JSON object.") }
            val response = request(
                server = server,
                token = token,
                sessionId = session,
                method = "tools/call",
                params = JSONObject()
                    .put("name", toolName)
                    .put("arguments", arguments),
                id = 3,
            )
            val result = response.optJSONObject("result")
                ?: throw IOException(errorMessage(response))
            if (result.optBoolean("isError", false)) {
                throw IOException(extractText(result).ifBlank { "MCP tool returned an error." })
            }
            extractText(result).ifBlank { result.toString() }
        } finally {
            closeSession(server, token, session)
        }
    }

    private fun initialize(server: McpServer, token: String?): String? {
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", "initialize")
            .put(
                "params",
                JSONObject()
                    .put("protocolVersion", "2025-03-26")
                    .put("capabilities", JSONObject())
                    .put(
                        "clientInfo",
                        JSONObject().put("name", "LocalWarmEdge").put("version", "3.0"),
                    ),
            )
            .toString()
        val (session, raw) = post(server, token, null, body)
        val json = parseJsonRpc(raw)
        json.optJSONObject("error")?.let {
            throw IOException(it.optString("message", "MCP initialize failed."))
        }
        // The initialized notification is optional for stateless servers; send it best-effort.
        runCatching {
            post(
                server = server,
                token = token,
                sessionId = session,
                body = JSONObject()
                    .put("jsonrpc", "2.0")
                    .put("method", "notifications/initialized")
                    .toString(),
            )
        }
        return session
    }

    private fun closeSession(server: McpServer, token: String?, session: String?) {
        if (session.isNullOrBlank()) return
        runCatching {
            val connection = HttpFetch.validate(server.url, allowPrivateHttp = true)
                .openConnection() as HttpURLConnection
            connection.requestMethod = "DELETE"
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            if (!token.isNullOrBlank()) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            connection.setRequestProperty("Mcp-Session-Id", session)
            connection.responseCode
            connection.disconnect()
        }
    }

    private fun request(
        server: McpServer,
        token: String?,
        sessionId: String?,
        method: String,
        params: JSONObject,
        id: Int,
    ): JSONObject {
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("method", method)
            .put("params", params)
            .toString()
        val (_, raw) = post(server, token, sessionId, body)
        val json = parseJsonRpc(raw)
        json.optJSONObject("error")?.let { throw IOException(it.optString("message", "MCP error.")) }
        return json
    }

    private fun post(
        server: McpServer,
        token: String?,
        sessionId: String?,
        body: String,
    ): Pair<String?, String> {
        val url = HttpFetch.validate(server.url, allowPrivateHttp = true)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            setRequestProperty("User-Agent", "LocalWarmEdge/3.3")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (!sessionId.isNullOrBlank()) {
                setRequestProperty("Mcp-Session-Id", sessionId)
            }
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("MCP server returned HTTP $status.")
            }
            val session = connection.getHeaderField("Mcp-Session-Id")
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            return session to raw
        } finally {
            connection.disconnect()
        }
    }

    private fun parseJsonRpc(raw: String): JSONObject {
        runCatching { JSONObject(raw) }.getOrNull()?.let { return it }
        return raw.lineSequence()
            .mapNotNull { line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("data:", ignoreCase = true)) return@mapNotNull null
                val payload = trimmed.substringAfter(':').trim()
                if (payload.isEmpty() || payload == "[DONE]") return@mapNotNull null
                runCatching { JSONObject(payload) }.getOrNull()
            }
            .firstOrNull { it.has("result") || it.has("error") }
            ?: throw IOException("The MCP server returned an invalid JSON-RPC response.")
    }

    private fun extractText(result: JSONObject): String {
        val contents = result.optJSONArray("content") ?: return ""
        return buildList {
            for (i in 0 until contents.length()) {
                val item = contents.optJSONObject(i) ?: continue
                when (item.optString("type")) {
                    "text" -> add(item.optString("text"))
                    "resource" -> add(item.optJSONObject("resource")?.optString("text").orEmpty())
                }
            }
        }.filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun errorMessage(response: JSONObject): String =
        response.optJSONObject("error")?.optString("message") ?: "MCP request failed."
}
