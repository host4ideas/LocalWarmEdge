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

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class LocalModel(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
)

/**
 * Models are copied into app-private storage through SAF. No model binary is ever committed to
 * the repository or packaged in assets.
 */
class ModelStorage(context: Context) {
    private val appContext = context.applicationContext
    val modelsDirectory: File = File(appContext.filesDir, MODELS_DIR).apply { mkdirs() }

    fun listModels(): List<LocalModel> =
        modelsDirectory.listFiles()
            ?.asSequence()
            ?.filter { it.isFile && it.extension.equals(MODEL_EXTENSION, ignoreCase = true) }
            ?.map { file ->
                LocalModel(
                    file = file,
                    displayName = file.name,
                    sizeBytes = file.length(),
                )
            }
            ?.sortedBy { it.displayName.lowercase() }
            ?.toList()
            .orEmpty()

    fun findModel(path: String?): LocalModel? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return null
        if (file.parentFile?.canonicalPath != modelsDirectory.canonicalPath) return null
        return LocalModel(file, file.name, file.length())
    }

    fun deleteModel(path: String): Boolean {
        val file = File(path)
        if (file.parentFile?.canonicalPath != modelsDirectory.canonicalPath) return false
        return file.delete()
    }

    suspend fun importFromUri(
        uri: Uri,
        onProgress: (bytesCopied: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): LocalModel = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val displayName = resolveDisplayName(resolver, uri) ?: "imported-model.litertlm"
        require(displayName.endsWith(".$MODEL_EXTENSION", ignoreCase = true)) {
            "Please choose a .litertlm model file."
        }
        val safeName = sanitizeFileName(displayName)
        val target = uniqueTarget(safeName)
        val partial = File(target.parentFile, "${target.name}.part")
        val total = querySize(resolver, uri)
        try {
            resolver.openInputStream(uri)?.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    val copied = AtomicLong(0L)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied.addAndGet(read.toLong())
                        onProgress(copied.get(), total)
                    }
                }
            } ?: throw IOException("The selected document could not be opened.")
            if (partial.length() <= 0L) throw IOException("The selected model file is empty.")
            if (!partial.renameTo(target)) {
                throw IOException("Could not finalize the imported model file.")
            }
            onProgress(target.length(), target.length())
            LocalModel(target, target.name, target.length())
        } catch (error: Exception) {
            partial.delete()
            target.delete()
            throw error
        }
    }

    suspend fun importFromFile(
        source: File,
        onProgress: (bytesCopied: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): LocalModel = withContext(Dispatchers.IO) {
        require(source.isFile && source.length() > 0L) {
            "The Gallery model file could not be read."
        }
        require(source.name.endsWith(".$MODEL_EXTENSION", ignoreCase = true)) {
            "Please choose a .litertlm model file."
        }
        val target = uniqueTarget(sanitizeFileName(source.name))
        val partial = File(target.parentFile, "${target.name}.part")
        val total = source.length()
        try {
            source.inputStream().buffered().use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(copied, total)
                    }
                }
            }
            if (partial.length() <= 0L) throw IOException("The copied model file is empty.")
            if (!partial.renameTo(target)) {
                throw IOException("Could not finalize the imported model file.")
            }
            onProgress(target.length(), target.length())
            LocalModel(target, target.name, target.length())
        } catch (error: Exception) {
            partial.delete()
            target.delete()
            throw error
        }
    }

    fun fileForDownload(suggestedName: String): File {
        val safe = sanitizeFileName(suggestedName)
            .let { if (it.endsWith(".$MODEL_EXTENSION", ignoreCase = true)) it else "$it.$MODEL_EXTENSION" }
        return uniqueTarget(safe)
    }

    @Synchronized
    private fun uniqueTarget(name: String): File {
        val base = name.substringBeforeLast('.', name)
        val extension = name.substringAfterLast('.', MODEL_EXTENSION)
        var candidate = File(modelsDirectory, "$base.$extension")
        var index = 1
        while (candidate.exists()) {
            candidate = File(modelsDirectory, "$base-$index.$extension")
            index += 1
        }
        return candidate
    }

    private fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String? {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index)
            }
        }
        val mime = resolver.getType(uri)
        val extension = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        val lastSegment = uri.lastPathSegment?.substringAfterLast('/')
        return when {
            !lastSegment.isNullOrBlank() -> lastSegment
            !extension.isNullOrBlank() -> "imported-model.$extension"
            else -> null
        }
    }

    private fun querySize(resolver: ContentResolver, uri: Uri): Long =
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else 0L
            } else {
                0L
            }
        } ?: 0L

    companion object {
        private const val MODELS_DIR = "models"
        const val MODEL_EXTENSION = "litertlm"

        fun sanitizeFileName(name: String): String {
            val leaf = name.substringAfterLast('/').substringAfterLast('\\')
            val hasModelExtension = leaf.endsWith(".$MODEL_EXTENSION", ignoreCase = true)
            val base = if (hasModelExtension) {
                leaf.dropLast(MODEL_EXTENSION.length + 1)
            } else {
                leaf
            }
            val cleaned = base
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('_', '.')
                .take(MAX_FILE_NAME_LENGTH - MODEL_EXTENSION.length - 1)
            return "${cleaned.ifBlank { "model" }}.$MODEL_EXTENSION"
        }

        private const val MAX_FILE_NAME_LENGTH = 120

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
            return String.format(Locale.US, "%.2f GB", mb / 1024.0)
        }
    }
}
