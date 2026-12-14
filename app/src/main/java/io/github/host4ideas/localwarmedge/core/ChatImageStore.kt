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

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Copies a picked image into app-private storage so LiteRT-LM always receives a stable path. */
class ChatImageStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, "chat_images").apply { mkdirs() }

    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri) ?: "image/jpeg"
        if (!mime.startsWith("image/")) {
            throw IOException("Please choose an image file.")
        }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{2,5}")) }
            ?: "jpg"
        val target = File(directory, "${UUID.randomUUID()}.$extension")
        val partial = File(directory, "${target.name}.part")
        try {
            resolver.openInputStream(uri)?.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) {
                            throw IOException("Image is larger than 20 MB.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: throw IOException("The image could not be opened.")
            if (!partial.renameTo(target)) throw IOException("Could not save the image.")
            target.absolutePath
        } catch (error: Exception) {
            partial.delete()
            target.delete()
            throw error
        }
    }

    private companion object {
        const val MAX_IMAGE_BYTES = 20L * 1024 * 1024
    }
}
