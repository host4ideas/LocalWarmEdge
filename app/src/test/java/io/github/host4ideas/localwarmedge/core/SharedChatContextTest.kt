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

import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.ChatRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedChatContextTest {
    @Test
    fun buildsChronologicalTranscriptWithChatTitles() {
        val messages = listOf(
            message(1, ChatRole.ASSISTANT, "The build passes now."),
            message(1, ChatRole.USER, "Please fix the failing build."),
        )
        val context = SharedChatContext.build(messages, mapOf(1L to "Build helper"))

        assertNotNull(context)
        assertTrue(context!!.contains("[Chat: Build helper]"))
        assertTrue(context.indexOf("User: Please fix") < context.indexOf("Assistant: The build"))
        assertTrue(context.contains("background memory"))
    }

    @Test
    fun ignoresErrorsAndBlankMessages() {
        val messages = listOf(
            message(1, ChatRole.ASSISTANT, "failed", isError = true),
            message(1, ChatRole.USER, "   "),
        )
        assertTrue(SharedChatContext.build(messages, emptyMap()).isNullOrEmpty())
        assertTrue(SharedChatContext.build(emptyList(), emptyMap()) == null)
    }

    @Test
    fun truncatesVeryLongMessages() {
        val context = SharedChatContext.build(
            listOf(message(1, ChatRole.USER, "x".repeat(5_000))),
            mapOf(1L to "Long chat"),
        )
        assertNotNull(context)
        assertTrue(context!!.length < 1_500)
        assertTrue(context.contains("…"))
    }

    @Test
    fun keepsNewestMessagesWhenBudgetIsTight() {
        val newestFirst = (1..40).map { index ->
            message(
                profileId = 1,
                role = if (index % 2 == 0) ChatRole.USER else ChatRole.ASSISTANT,
                content = "message-$index " + "word ".repeat(100),
            )
        }
        val context = SharedChatContext.build(newestFirst, mapOf(1L to "Busy chat"))
        assertNotNull(context)
        assertTrue(context!!.contains("message-1"))
        assertFalse(context.contains("message-40"))
    }

    @Test
    fun fallsBackWhenTitleIsMissing() {
        val context = SharedChatContext.build(
            listOf(message(9, ChatRole.USER, "hello")),
            emptyMap(),
        )
        assertNotNull(context)
        assertTrue(context!!.contains("[Chat: Another chat]"))
    }

    private fun message(
        profileId: Long,
        role: ChatRole,
        content: String,
        isError: Boolean = false,
    ) = ChatMessage(
        profileId = profileId,
        role = role,
        content = content,
        isError = isError,
    )
}
