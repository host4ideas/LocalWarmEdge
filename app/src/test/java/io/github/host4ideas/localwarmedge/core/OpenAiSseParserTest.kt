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

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenAiSseParserTest {
    @Test
    fun parsesStreamingDelta() {
        val line = """data: {"choices":[{"delta":{"content":"Hello"}}]}"""
        assertEquals("Hello", OpenAiSseParser.delta(line))
    }

    @Test
    fun ignoresDoneAndNonDataLines() {
        assertNull(OpenAiSseParser.delta("data: [DONE]"))
        assertNull(OpenAiSseParser.delta("event: message"))
    }

    @Test
    fun parsesFullJsonResponse() {
        val text = OpenAiSseParser.fullText(
            """{"choices":[{"message":{"content":"Full answer"}}]}""",
        )
        assertEquals("Full answer", text)
    }

    @Test
    fun parsesSseBodyFallback() {
        val body = "data: {\"choices\":[{\"delta\":{\"content\":\"A\"}}]}\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\"B\"}}]}\n"
        assertEquals("AB", OpenAiSseParser.fullText(body))
    }

    @Test
    fun readsGenericResponseField() {
        assertEquals("remote ok", OpenAiSseParser.jsonText(JSONObject("""{"response":"remote ok"}""")))
    }
}
