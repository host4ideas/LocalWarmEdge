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

class SkillParserTest {
    @Test
    fun parsesFrontMatterAndMarkdown() {
        val skill = SkillParser.parse(
            """
            ---
            id: website-builder
            name: Website builder
            description: Build a static site
            version: 2
            ---
            # Build a website

            Use semantic HTML.
            """.trimIndent(),
            "https://example.test/skill.md",
        )
        assertEquals("website-builder", skill.id)
        assertEquals("Website builder", skill.name)
        assertEquals("Build a static site", skill.description)
        assertEquals("2", skill.version)
        assertTrue(skill.instructions.contains("semantic HTML"))
    }

    @Test
    fun parsesJsonSkill() {
        val skill = SkillParser.parse(
            """{"name":"Summarizer","description":"Summarize text","instructions":"Be brief."}""",
            "https://example.test/skill.json",
        )
        assertEquals("summarizer", skill.id)
        assertEquals("Be brief.", skill.instructions)
    }

    @Test
    fun parsesRegistryEntries() {
        val entries = SkillParser.parseRegistry(
            """{"skills":[{"id":"a","name":"A","description":"d","url":"https://e.test/a.md"}]}""",
        )
        assertEquals(1, entries.size)
        assertEquals("https://e.test/a.md", entries.first().url)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyInstructions() {
        SkillParser.parse("---\nname: x\n---\n", "https://e.test/x")
    }

    @Test
    fun privateHttpPolicy() {
        assertTrue(HttpFetch.isPrivateHost("192.168.1.4"))
        assertTrue(HttpFetch.isPrivateHost("10.0.0.2"))
        assertTrue(HttpFetch.isPrivateHost("172.16.2.2"))
        assertTrue(HttpFetch.isPrivateHost("localhost"))
        assertTrue(!HttpFetch.isPrivateHost("172.32.2.2"))
        assertTrue(!HttpFetch.isPrivateHost("8.8.8.8"))
    }
}
