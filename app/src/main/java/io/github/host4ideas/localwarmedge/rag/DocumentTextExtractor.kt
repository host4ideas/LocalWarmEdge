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
package io.github.host4ideas.localwarmedge.rag

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Extracts text from SAF documents. PDFs are handled with PDFBox's pure-Java text extractor;
 * plain text/Markdown/CSV are decoded with BOM awareness. Everything stays on the device.
 */
class DocumentTextExtractor(private val context: Context) {
    private val resolver = context.applicationContext.contentResolver

    fun isSupported(displayName: String, mimeType: String?): Boolean {
        val extension = displayName.substringAfterLast('.', "").lowercase()
        if (extension in TEXT_EXTENSIONS) return true
        if (extension == "pdf") return true
        val mime = mimeType?.lowercase().orEmpty()
        return mime.startsWith("text/") && (mime.contains("plain") || mime.contains("markdown") ||
            mime.contains("csv") || mime.contains("tab-separated"))
    }

    fun extract(uri: Uri, mimeType: String?, displayName: String): String {
        val isPdf = displayName.substringAfterLast('.', "").equals("pdf", ignoreCase = true) ||
            mimeType?.equals("application/pdf", ignoreCase = true) == true
        return if (isPdf) extractPdf(uri) else extractText(uri)
    }

    private fun extractText(uri: Uri): String {
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_TEXT_BYTES) {
                    throw IOException("Text document is larger than the 8 MB indexing limit.")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw IOException("Could not open the selected text document.")
        return decode(bytes).take(MAX_EXTRACTED_CHARS)
    }

    private fun extractPdf(uri: Uri): String {
        ensurePdfBoxInitialized()
        return resolver.openInputStream(uri)?.use { input ->
            PDDocument.load(input, MemoryUsageSetting.setupMixed(MAX_PDF_MEMORY_BYTES)).use { document ->
                if (document.isEncrypted) {
                    throw IOException("Encrypted PDFs are not supported.")
                }
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    lineSeparator = "\n"
                }
                stripper.getText(document).take(MAX_EXTRACTED_CHARS)
            }
        } ?: throw IOException("Could not open the selected PDF.")
    }

    private fun decode(bytes: ByteArray): String = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)

        bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)

        bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)

        else -> String(bytes, Charsets.UTF_8)
    }

    private fun ensurePdfBoxInitialized() {
        if (PDFBOX_INITIALIZED.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
    }

    companion object {
        private const val MAX_TEXT_BYTES = 8 * 1024 * 1024
        private const val MAX_PDF_MEMORY_BYTES = 64L * 1024 * 1024
        private const val MAX_EXTRACTED_CHARS = 2_000_000
        private val PDFBOX_INITIALIZED = AtomicBoolean(false)
        private val TEXT_EXTENSIONS = setOf("txt", "md", "markdown", "csv", "tsv", "log", "text")
    }
}
