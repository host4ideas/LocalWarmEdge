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

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Tiny read-only HTTP server for a folder the user selected (SAF or app-private). It is intentionally
 * LAN-facing and has no upload, shell or directory traversal surface. The caller is expected to keep
 * the app in the foreground while sharing and to stop the server when done.
 */
class LanWebServer(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var clients = Executors.newCachedThreadPool()
    @Volatile private var socket: ServerSocket? = null
    @Volatile private var running = false
    @Volatile private var rootFile: File? = null
    @Volatile private var rootDocument: DocumentFile? = null

    val isRunning: Boolean get() = running

    @Synchronized
    fun start(
        port: Int = 8080,
        treeUri: Uri? = null,
        fileRoot: File? = null,
    ): String {
        stop()
        rootFile = fileRoot?.takeIf { it.isDirectory }
        rootDocument = treeUri?.let { uri ->
            runCatching { DocumentFile.fromTreeUri(appContext, uri) }.getOrNull()
        }?.takeIf { it.isDirectory }
        if (rootFile == null && rootDocument == null) {
            throw IOException("Choose a folder to serve first.")
        }
        val server = ServerSocket(port, 20, InetAddress.getByName("0.0.0.0"))
        socket = server
        running = true
        clients = Executors.newCachedThreadPool()
        thread(name = "lan-web-server-$port", isDaemon = true) {
            while (running && !server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                clients.execute { runCatching { handle(client) } }
            }
        }
        return baseUrl(port)
    }

    @Synchronized
    fun stop() {
        running = false
        runCatching { socket?.close() }
        socket = null
        clients.shutdownNow()
    }

    fun baseUrl(port: Int): String {
        val address = lanAddress()
        return "http://$address:$port/"
    }

    private fun handle(client: Socket) {
        client.use { connection ->
            connection.soTimeout = 10_000
            val input = connection.getInputStream().bufferedReader(Charsets.UTF_8)
            val requestLine = input.readLine() ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase(Locale.ROOT)
            if (method != "GET" && method != "HEAD") {
                write(connection, 405, "text/plain", "Method not allowed".toByteArray())
                return
            }
            // Drain headers so the client can finish the request.
            while (true) {
                val line = input.readLine() ?: break
                if (line.isEmpty()) break
            }
            val rawPath = parts[1].substringBefore('?')
            val decoded = runCatching { URLDecoder.decode(rawPath, "UTF-8") }
                .getOrDefault(rawPath)
            val relative = decoded.trimStart('/')
            val segments = relative.split('/').filter { it.isNotBlank() }
            if (segments.any { it == ".." || it == "." || it.contains('\\') }) {
                write(connection, 400, "text/plain", "Bad path".toByteArray())
                return
            }
            serve(connection, segments, method == "HEAD")
        }
    }

    private fun serve(connection: Socket, segments: List<String>, headOnly: Boolean) {
        val file = rootFile
        if (file != null) {
            var current = file
            for (segment in segments) {
                current = File(current, segment)
                if (!current.canonicalPath.startsWith(file.canonicalPath + File.separator) &&
                    current.canonicalPath != file.canonicalPath
                ) {
                    write(connection, 403, "text/plain", "Forbidden".toByteArray())
                    return
                }
            }
            if (current.isDirectory) {
                val index = File(current, "index.html")
                if (index.isFile) serveFile(connection, index, headOnly) else serveListing(
                    connection,
                    current.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty(),
                    segments,
                    headOnly,
                )
            } else if (current.isFile) {
                serveFile(connection, current, headOnly)
            } else {
                write(connection, 404, "text/plain", "Not found".toByteArray())
            }
            return
        }

        var document = rootDocument ?: return
        for (segment in segments) {
            document = document.findFile(segment) ?: run {
                write(connection, 404, "text/plain", "Not found".toByteArray())
                return
            }
        }
        if (document.isDirectory) {
            val index = document.findFile("index.html")
            if (index != null && index.isFile) {
                serveDocument(connection, index, headOnly)
            } else {
                serveListing(
                    connection,
                    document.listFiles().sortedBy { it.name?.lowercase() ?: "" },
                    segments,
                    headOnly,
                )
            }
        } else if (document.isFile) {
            serveDocument(connection, document, headOnly)
        } else {
            write(connection, 404, "text/plain", "Not found".toByteArray())
        }
    }

    private fun serveFile(connection: Socket, file: File, headOnly: Boolean) {
        val bytes = file.readBytes()
        write(connection, 200, mimeType(file.name), bytes, headOnly)
    }

    private fun serveDocument(connection: Socket, document: DocumentFile, headOnly: Boolean) {
        val bytes = appContext.contentResolver.openInputStream(document.uri)?.use { it.readBytes() }
            ?: ByteArray(0)
        if (bytes.isEmpty()) {
            write(connection, 404, "text/plain", "Not found".toByteArray())
            return
        }
        write(connection, 200, mimeType(document.name ?: "index.html"), bytes, headOnly)
    }

    private fun serveListing(
        connection: Socket,
        entries: List<Any>,
        segments: List<String>,
        headOnly: Boolean,
    ) {
        val base = if (segments.isEmpty()) "/" else "/${segments.joinToString("/")}/"
        val html = buildString {
            append("<!doctype html><meta name=viewport content=\"width=device-width\">")
            append("<title>LocalWarmEdge · ${base.escapeHtml()}</title>")
            append("<style>body{font-family:system-ui;background:#10151d;color:#f8fafc;padding:24px}")
            append("a{color:#ff9a5c;display:block;padding:6px 0}small{color:#9aa7b8}</style>")
            append("<h1>${base.escapeHtml()}</h1><small>Served locally by LocalWarmEdge</small><hr>")
            if (segments.isNotEmpty()) append("<a href=\"/\">../</a>")
            entries.forEach { entry ->
                val name = when (entry) {
                    is File -> entry.name
                    is DocumentFile -> entry.name ?: return@forEach
                    else -> return@forEach
                }
                val isDir = when (entry) {
                    is File -> entry.isDirectory
                    is DocumentFile -> entry.isDirectory
                    else -> false
                }
                val href = base + Uri.encode(name) + if (isDir) "/" else ""
                append("<a href=\"").append(href).append("\">")
                    .append(name.escapeHtml()).append(if (isDir) "/" else "").append("</a>")
            }
        }.toByteArray(Charsets.UTF_8)
        write(connection, 200, "text/html; charset=utf-8", html, headOnly)
    }

    private fun write(
        connection: Socket,
        status: Int,
        contentType: String,
        body: ByteArray,
        headOnly: Boolean = false,
    ) {
        val reason = when (status) {
            200 -> "OK"
            301 -> "Moved Permanently"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            else -> "OK"
        }
        val headers = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.US_ASCII)
        connection.getOutputStream().use { out ->
            out.write(headers)
            if (!headOnly) out.write(body)
            out.flush()
        }
    }

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "text/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff2" -> "font/woff2"
        "txt", "md" -> "text/plain; charset=utf-8"
        "pdf" -> "application/pdf"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        else -> "application/octet-stream"
    }

    private fun String.escapeHtml(): String = replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun lanAddress(): String {
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<java.net.Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                ?.hostAddress
        }.getOrNull() ?: "127.0.0.1"
    }
}
