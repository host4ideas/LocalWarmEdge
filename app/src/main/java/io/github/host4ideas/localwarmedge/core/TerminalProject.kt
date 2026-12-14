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
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File

data class TerminalProject(
    val treeUri: String,
    val path: String,
    val displayName: String,
)

/** Maps a primary-storage SAF tree to the same path Termux sees under ~/storage/shared. */
object TerminalProjectResolver {
    fun fromTreeUri(context: Context, uri: Uri): TerminalProject? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            ?: return null
        if (uri.authority == "com.termux.documents") {
            if (docId.split('/').any { it == ".." }) return null
            val path = if (docId.startsWith('/')) {
                docId
            } else {
                "/data/data/com.termux/files/home/${docId.trimStart('/')}"
            }
            val home = "/data/data/com.termux/files/home"
            if (path != home && !path.startsWith("$home/")) return null
            val display = DocumentFile.fromTreeUri(context, uri)?.name
                ?: path.substringAfterLast('/')
            return TerminalProject(
                treeUri = uri.toString(),
                path = path,
                displayName = display.ifBlank { "Termux project" },
            )
        }
        val volume = docId.substringBefore(':', "")
        val relative = docId.substringAfter(':', "")
        if (volume.isBlank()) return null
        val root = when (volume) {
            "primary" -> Environment.getExternalStorageDirectory()
            else -> File("/storage/$volume")
        }
        val target = File(root, relative)
        val canonicalRoot = runCatching { root.canonicalFile }.getOrNull() ?: return null
        val canonicalTarget = runCatching { target.canonicalFile }.getOrNull() ?: return null
        if (!canonicalTarget.path.startsWith(canonicalRoot.path)) return null
        val display = DocumentFile.fromTreeUri(context, uri)?.name
            ?: relative.substringAfterLast('/')
        return TerminalProject(
            treeUri = uri.toString(),
            path = canonicalTarget.absolutePath,
            displayName = display.ifBlank { "Project" },
        )
    }

    /** Pure helper for tests and for validating a stored path. */
    fun pathForTreeDocId(docId: String, primaryRoot: String): String? {
        val volume = docId.substringBefore(':', "")
        val relative = docId.substringAfter(':', "")
        if (volume != "primary" || relative.isBlank()) return null
        if (relative.split('/').any { it == ".." || it.isBlank() }) return null
        return File(primaryRoot, relative).path
    }
}

object TerminalSafety {
    private val blocked = listOf(
        Regex("(^|[;&|]\\s*)su(\\s|$)", RegexOption.IGNORE_CASE),
        Regex("(^|[;&|]\\s*)sudo(\\s|$)", RegexOption.IGNORE_CASE),
        Regex("\\bpm\\s+uninstall\\b", RegexOption.IGNORE_CASE),
        Regex("\\bdd\\s+[^\\n]*of=/dev/", RegexOption.IGNORE_CASE),
        Regex("\\bmkfs(\\.|\\s)", RegexOption.IGNORE_CASE),
        Regex("\\breboot\\b", RegexOption.IGNORE_CASE),
        Regex("\\bmount\\b", RegexOption.IGNORE_CASE),
        Regex("\\brm\\s+-[a-z]*r[a-z]*f?\\s+/(\\s|$)", RegexOption.IGNORE_CASE),
        Regex(">\\s*/dev/block", RegexOption.IGNORE_CASE),
    )

    fun blockReason(command: String): String? {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return "The command is empty."
        if (trimmed.length > 8_000) return "The command is too long."
        val match = blocked.firstOrNull { it.containsMatchIn(trimmed) }
        return if (match == null) {
            null
        } else {
            "This command is blocked in Auto mode because it can affect Android or Termux " +
                "outside the project."
        }
    }
}
