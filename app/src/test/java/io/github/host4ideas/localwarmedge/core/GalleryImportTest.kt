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

import java.io.File
import java.io.RandomAccessFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GalleryImportTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun findsOnlyPlausibleFinishedModels() {
        val root = temp.newFolder("gallery")
        val real = file(root, "Gemma3-1B-IT/42d538/model.litertlm", 1_000_001)
        file(root, "Gemma3-1B-IT/42d538/model.litertlm.tmp", 2_000_000)
        file(root, "Gemma3-1B-IT/42d538/model.litertlm.part", 2_000_000)
        file(root, "small.litertlm", 1_024)
        file(root, "notes.txt", 2_000_000)
        file(root, "nested/deeper/another.litertlm", 1_500_000)

        val found = GalleryImport.collectModelFiles(root)

        assertEquals(2, found.size)
        assertTrue(found.contains(real))
        assertTrue(found.any { it.name == "another.litertlm" })
    }

    @Test
    fun returnsEmptyForMissingOrUnreadableRoot() {
        assertTrue(GalleryImport.collectModelFiles(File(temp.root, "missing")).isEmpty())
    }

    @Test
    fun respectsMaximumDepth() {
        val root = temp.newFolder("shallow")
        file(root, "a/b/c/d/e/far.litertlm", 1_000_001)
        assertTrue(GalleryImport.collectModelFiles(root, maxDepth = 2).isEmpty())
    }

    private fun file(root: File, path: String, bytes: Int): File {
        val file = File(root, path)
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(bytes.toLong()) }
        return file
    }
}
