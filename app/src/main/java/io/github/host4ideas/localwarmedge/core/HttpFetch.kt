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

/**
 * Small HTTP helper for user-provided extension URLs. Public registries and remote AI endpoints
 * must use HTTPS; MCP servers on the local network may use HTTP with an explicit private-host
 * check. Every call has a byte cap and a timeout so a bad extension cannot exhaust the app.
 */
object HttpFetch {
    private const val DEFAULT_MAX_BYTES = 1_500_000
    private const val TIMEOUT_MS = 30_000

    fun fetchText(
        rawUrl: String,
        token: String? = null,
        allowPrivateHttp: Boolean = false,
        maxBytes: Int = DEFAULT_MAX_BYTES,
    ): String {
        val url = validate(rawUrl, allowPrivateHttp)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "text/plain, application/json, text/markdown, */*")
            setRequestProperty("User-Agent", "LocalWarmEdge/3.3 (+https://github.com/host4ideas/LocalWarmEdge)")
            if (!token.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
            }
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("HTTP $status from ${url.host}.")
            }
            val declared = connection.contentLengthLong
            if (declared > maxBytes) {
                throw IOException("The response is larger than ${maxBytes / 1024} KB.")
            }
            val bytes = connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val output = java.io.ByteArrayOutputStream()
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw IOException("The response is too large.")
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            return bytes.toString(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    fun validate(rawUrl: String, allowPrivateHttp: Boolean = false): URL {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "Enter a URL." }
        val url = runCatching { URL(trimmed) }.getOrElse {
            throw IllegalArgumentException("Enter a valid URL.")
        }
        require(url.userInfo.isNullOrBlank()) { "URLs with credentials are not allowed." }
        val scheme = url.protocol.lowercase()
        if (scheme == "https") return url
        if (scheme == "http" && allowPrivateHttp && isPrivateHost(url.host)) return url
        throw IllegalArgumentException(
            if (scheme == "http") {
                "HTTP is only allowed for private LAN addresses."
            } else {
                "Only HTTPS URLs are accepted."
            },
        )
    }

    fun isPrivateHost(host: String?): Boolean {
        val value = host?.lowercase()?.removeSuffix(".") ?: return false
        if (value == "localhost" || value == "::1" || value.endsWith(".local")) return true
        if (value.startsWith("127.")) return true
        if (value.startsWith("10.")) return true
        if (value.startsWith("192.168.")) return true
        val parts = value.split('.')
        if (parts.size == 4 && parts[0] == "172") {
            val second = parts[1].toIntOrNull() ?: return false
            return second in 16..31
        }
        return false
    }
}
