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
