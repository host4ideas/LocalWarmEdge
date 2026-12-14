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
