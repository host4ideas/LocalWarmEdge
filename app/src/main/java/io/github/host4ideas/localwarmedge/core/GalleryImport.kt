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
import android.content.Intent
import android.net.Uri
import android.os.Environment
import java.io.File

data class GalleryModel(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
)

/**
 * Google AI Edge Gallery keeps downloaded models in its own app-specific external storage:
 * `Android/data/com.google.ai.edge.gallery/files/<model>/<version>/<file>.litertlm`.
 *
 * Android 11+ blocks one app from reading another app's private directory, so this helper reports
 * only files the OS actually lets us open. When Gallery's folder is hidden, the app still offers the
 * same LiteRT-LM bundles in [ModelCatalog] and a normal SAF import.
 */
object GalleryImport {
    const val PACKAGE = "com.google.ai.edge.gallery"

    private const val MIN_MODEL_BYTES = 1_000_000L
    private const val MAX_DEPTH = 6

    fun isInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getLaunchIntentForPackage(PACKAGE) != null }
            .getOrDefault(false)

    fun openGallery(context: Context): Boolean {
        val launch = runCatching {
            context.packageManager.getLaunchIntentForPackage(PACKAGE)
        }.getOrNull()
        if (launch != null) {
            return runCatching {
                context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
        }
        val market = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$PACKAGE"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(market) }.isSuccess) return true
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(web) }.isSuccess
    }

    fun scan(): List<GalleryModel> {
        val seen = mutableSetOf<String>()
        val files = candidateRoots()
            .flatMap { collectModelFiles(it) }
            .filter { seen.add(it.absolutePath) }
        return files
            .map {
                GalleryModel(
                    file = it,
                    displayName = it.name,
                    sizeBytes = it.length(),
                )
            }
            .sortedBy { it.displayName.lowercase() }
    }

    internal fun candidateRoots(): List<File> {
        val external = Environment.getExternalStorageDirectory()
        return listOf(
            File(external, "Android/data/$PACKAGE/files"),
            File(external, "Android/data/$PACKAGE/files/models"),
            File(external, "Android/media/$PACKAGE"),
        ).distinctBy { it.absolutePath }
    }

    /**
     * Depth-limited walk that never throws when an OEM or Android version hides the directory.
     * Temporary and partial downloads are ignored, as is anything smaller than a plausible model.
     */
    internal fun collectModelFiles(root: File, maxDepth: Int = MAX_DEPTH): List<File> {
        if (!root.isDirectory || !root.canRead()) return emptyList()
        val output = mutableListOf<File>()
        val visited = mutableSetOf<String>()

        fun walk(directory: File, depth: Int) {
            if (depth > maxDepth) return
            val canonical = runCatching { directory.canonicalPath }.getOrNull() ?: return
            if (!visited.add(canonical)) return
            val children = runCatching { directory.listFiles() }.getOrNull() ?: return
            for (child in children) {
                when {
                    child.isDirectory -> walk(child, depth + 1)
                    child.isFile && isModelFile(child) -> output += child
                }
            }
        }

        walk(root, 0)
        return output
    }

    private fun isModelFile(file: File): Boolean {
        val name = file.name
        if (!name.endsWith(".litertlm", ignoreCase = true)) return false
        if (name.contains(".tmp", ignoreCase = true)) return false
        if (name.contains(".part", ignoreCase = true)) return false
        return runCatching { file.length() >= MIN_MODEL_BYTES }.getOrDefault(false)
    }
}
