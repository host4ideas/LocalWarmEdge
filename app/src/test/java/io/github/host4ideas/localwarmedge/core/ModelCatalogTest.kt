/*
 * Copyright 2026 LocalWarmEdge contributors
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
 */
package io.github.host4ideas.localwarmedge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {
    @Test
    fun everyEntryIsAPinnedHttpsLitertlmFile() {
        assertTrue(ModelCatalog.models.size >= 5)
        assertEquals(
            ModelCatalog.models.size,
            ModelCatalog.models.map { it.id }.distinct().size,
        )
        ModelCatalog.models.forEach { model ->
            assertTrue(model.id.isNotBlank())
            assertTrue(model.name.isNotBlank())
            assertTrue(model.description.isNotBlank())
            assertTrue(model.downloadUrl.startsWith("https://huggingface.co/"))
            assertTrue(model.downloadUrl.endsWith(".litertlm"))
            assertTrue(
                "${model.id} revision must be a full commit hash",
                model.revision.matches(Regex("[0-9a-f]{40}")),
            )
            assertTrue(model.sizeBytes > 200_000_000L)
            assertTrue(model.minRamGb >= 6)
            assertTrue(model.license.isNotBlank())
        }
    }

    @Test
    fun buildsPinnedDownloadUrl() {
        val gemma = ModelCatalog.byId("gemma3-1b-it")
        assertNotNull(gemma)
        assertEquals(
            "https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/" +
                "42d538a932e8d5b12e6b3b455f5572560bd60b2c/gemma3-1b-it-int4.litertlm",
            gemma!!.downloadUrl,
        )
    }

    @Test
    fun marksOnlyGatedEntries() {
        assertFalse(ModelCatalog.byId("qwen2.5-1.5b-instruct")!!.requiresToken)
        assertFalse(ModelCatalog.byId("deepseek-r1-distill-qwen-1.5b")!!.requiresToken)
        assertFalse(ModelCatalog.byId("gemma-4-e2b")!!.requiresToken)
        assertTrue(ModelCatalog.byId("gemma3-1b-it")!!.requiresToken)
        assertTrue(ModelCatalog.byId("gemma-3n-e2b")!!.requiresApproval)
        assertEquals(null, ModelCatalog.byId("missing"))
    }
}
