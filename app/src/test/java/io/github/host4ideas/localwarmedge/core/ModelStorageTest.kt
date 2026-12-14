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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStorageTest {
    @Test
    fun sanitizesPathTraversalAndSpaces() {
        assertEquals("evil_name.litertlm", ModelStorage.sanitizeFileName("../evil name.litertlm"))
        assertEquals("model.litertlm", ModelStorage.sanitizeFileName("   "))
        assertEquals("model.litertlm", ModelStorage.sanitizeFileName(".litertlm"))
    }

    @Test
    fun limitsNameLength() {
        val name = "a".repeat(400) + ".litertlm"
        val sanitized = ModelStorage.sanitizeFileName(name)
        assertTrue(sanitized.length <= 120)
    }

    @Test
    fun formatsBytes() {
        assertEquals("512 B", ModelStorage.formatBytes(512))
        assertEquals("1.0 KB", ModelStorage.formatBytes(1024))
        assertEquals("1.5 MB", ModelStorage.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertTrue(ModelStorage.formatBytes(2L * 1024 * 1024 * 1024).contains("GB"))
    }

    @Test
    fun rejectsUntrustedDownloadHosts() {
        assertEquals(
            "https://huggingface.co/google/model/resolve/main/model.litertlm",
            HuggingFaceUrl.validate(
                "https://huggingface.co/google/model/resolve/main/model.litertlm",
            ),
        )
        val badHosts = listOf(
            "https://example.com/model.litertlm",
            "http://huggingface.co/model.litertlm",
            "https://huggingface.co.evil.test/model.litertlm",
            "https://huggingface.co/model.bin",
        )
        badHosts.forEach { url ->
            var threw = false
            try {
                HuggingFaceUrl.validate(url)
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            assertTrue("Expected rejection for $url", threw)
        }
    }

    @Test
    fun derivesSafeFileNameFromUrl() {
        assertEquals(
            "my_model.litertlm",
            HuggingFaceUrl.fileNameFrom(
                "https://huggingface.co/x/y/resolve/main/my%20model.litertlm",
            ),
        )
    }
}
