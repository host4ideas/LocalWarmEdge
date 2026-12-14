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
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONArray
import org.json.JSONObject

data class RemoteReply(
    val text: String,
    val model: String,
)

data class RemoteTurn(
    val role: String,
    val content: String,
)

/**
 * Minimal OpenAI-compatible client used by the "remote compute" mode. It supports the streaming
 * chat-completions shape and a plain JSON response; the app remains a thin proxy around a server the
 * user explicitly configured.
 */
class RemoteChatClient {
    /**
     * Blocking multi-turn completion used by the coding agent. Call it from Dispatchers.IO.
     */
    fun complete(
        endpoint: RemoteEndpoint,
        token: String?,
        systemPrompt: String,
        turns: List<RemoteTurn>,
    ): String {
        val base = endpoint.baseUrl.trim().trimEnd('/')
        val url = HttpFetch.validate(
            when {
                base.endsWith("/v1/chat/completions") -> base
                base.endsWith("/v1") -> "$base/chat/completions"
                else -> "$base/v1/chat/completions"
            },
            allowPrivateHttp = true,
        )
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            turns.forEach { turn ->
                put(JSONObject().put("role", turn.role).put("content", turn.content))
            }
        }
        val body = JSONObject()
            .put("model", endpoint.model.ifBlank { "default" })
            .put("stream", false)
            .put("messages", messages)
            .toString()
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 180_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LocalWarmEdge/3.3")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    ?.take(500)
                throw IOException(
                    "Remote server returned HTTP $status${detail?.let { ": $it" } ?: ""}.",
                )
            }
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            val text = OpenAiSseParser.fullText(raw).trim()
            if (text.isBlank()) throw IOException("The remote server returned no text.")
            return text
        } finally {
            connection.disconnect()
        }
    }

    fun stream(
        endpoint: RemoteEndpoint,
        token: String?,
        prompt: String,
        systemPrompt: String? = null,
    ): Flow<String> = flow {
        val base = endpoint.baseUrl.trim().trimEnd('/')
        val url = HttpFetch.validate(
            when {
                base.endsWith("/v1/chat/completions") -> base
                base.endsWith("/v1") -> "$base/chat/completions"
                else -> "$base/v1/chat/completions"
            },
            allowPrivateHttp = true,
        )
        val body = JSONObject()
            .put("model", endpoint.model.ifBlank { "default" })
            .put("stream", true)
            .put(
                "messages",
                JSONArray().apply {
                    if (!systemPrompt.isNullOrBlank()) {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                    }
                    put(JSONObject().put("role", "user").put("content", prompt))
                },
            )
            .toString()
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 180_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream, application/json")
            setRequestProperty("User-Agent", "LocalWarmEdge/3.3")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                    ?.take(500)
                throw IOException("Remote server returned HTTP $status${detail?.let { ": $it" } ?: ""}.")
            }
            val contentType = connection.contentType.orEmpty()
            if (contentType.contains("text/event-stream", ignoreCase = true)) {
                var emitted = false
                connection.inputStream.bufferedReader().use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val delta = OpenAiSseParser.delta(line)
                        if (!delta.isNullOrEmpty()) {
                            emitted = true
                            emit(delta)
                        }
                        if (line.trim() == "data: [DONE]") break
                    }
                }
                if (!emitted) throw IOException("The remote server returned no text.")
            } else {
                val raw = connection.inputStream.bufferedReader().use { it.readText() }
                val text = OpenAiSseParser.fullText(raw)
                if (text.isNotBlank()) emit(text)
                else throw IOException("The remote server returned no text.")
            }
        } finally {
            connection.disconnect()
        }
    }.flowOn(Dispatchers.IO)
}

/**
 * Pure parser used by tests and by the client. A line is either an SSE `data:` frame or a JSON body.
 */
object OpenAiSseParser {
    fun delta(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:", ignoreCase = true)) return null
        val payload = trimmed.substringAfter(':').trim()
        if (payload.isEmpty() || payload == "[DONE]") return null
        return runCatching {
            val json = JSONObject(payload)
            json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("delta")
                ?.optString("content")
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun fullText(raw: String): String {
        if (raw.isBlank()) return ""
        val direct = runCatching { JSONObject(raw) }.getOrNull()
        if (direct != null) {
            return jsonText(direct)
        }
        // Concatenate SSE frames as a fallback.
        return raw.lineSequence()
            .mapNotNull { delta(it) }
            .joinToString("")
    }

    fun jsonText(json: JSONObject): String {
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
        val message = choice?.optJSONObject("message")?.optString("content")
        if (!message.isNullOrBlank()) return message
        val delta = choice?.optJSONObject("delta")?.optString("content")
        if (!delta.isNullOrBlank()) return delta
        return json.optString("response").takeIf { it.isNotBlank() }.orEmpty()
    }
}
