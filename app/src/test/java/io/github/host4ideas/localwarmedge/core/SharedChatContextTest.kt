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
