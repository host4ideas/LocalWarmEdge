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
package io.github.host4ideas.localwarmedge.widget

import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetTargetsTest {
    private fun chat(
        id: Long,
        title: String,
        docs: Boolean = false,
        pinned: Boolean = true,
        order: Int = 0,
    ) = PreloadedChat(
        id = id,
        title = title,
        systemPrompt = "",
        useDocumentContext = docs,
        isPinned = pinned,
        sortOrder = order,
    )

    @Test
    fun askNeverUsesTheDocumentChat() {
        val docs = chat(1, "Search My Docs", docs = true, order = 0)
        val quick = chat(2, "Quick Assistant", order = 1)
        val targets = resolveWidgetTargets(
            chats = listOf(docs, quick),
            pinned = listOf(docs, quick),
            activeId = docs.id,
            selectedId = docs.id,
            warmProfileId = null,
        )
        assertEquals(quick.id, targets.ask?.id)
        assertEquals(docs.id, targets.docs?.id)
    }

    @Test
    fun docsTargetIsThePinnedDocumentChat() {
        val docs = chat(1, "Search My Docs", docs = true)
        val quick = chat(2, "Quick Assistant")
        val targets = resolveWidgetTargets(
            listOf(docs, quick),
            listOf(quick, docs),
            activeId = quick.id,
            selectedId = quick.id,
            warmProfileId = null,
        )
        assertEquals(docs.id, targets.docs?.id)
    }

    @Test
    fun docsFallBackToAskWithForcedDocumentSearch() {
        val quick = chat(2, "Quick Assistant")
        val targets = resolveWidgetTargets(
            listOf(quick),
            listOf(quick),
            activeId = quick.id,
            selectedId = quick.id,
            warmProfileId = null,
        )
        assertEquals(quick.id, targets.ask?.id)
        assertEquals(quick.id, targets.docs?.id)
    }

    @Test
    fun renamedQuickAssistantFallsBackToAPinnedNonDocsChat() {
        val docs = chat(1, "Search My Docs", docs = true, order = 0)
        val code = chat(2, "Code", order = 1)
        val quick = chat(3, "General", order = 2)
        val targets = resolveWidgetTargets(
            listOf(docs, code, quick),
            listOf(docs, code, quick),
            activeId = docs.id,
            selectedId = docs.id,
            warmProfileId = null,
        )
        assertEquals(code.id, targets.ask?.id)
    }

    @Test
    fun warmProfileWinsOverSelectionAndActive() {
        val quick = chat(2, "Quick Assistant")
        val code = chat(3, "Code")
        val targets = resolveWidgetTargets(
            listOf(quick, code),
            listOf(quick, code),
            activeId = quick.id,
            selectedId = quick.id,
            warmProfileId = code.id,
        )
        assertEquals(code.id, targets.warm?.id)
    }

    @Test
    fun deletedWarmProfileFallsBackToSelection() {
        val quick = chat(2, "Quick Assistant")
        val targets = resolveWidgetTargets(
            listOf(quick),
            listOf(quick),
            activeId = quick.id,
            selectedId = quick.id,
            warmProfileId = 999L,
        )
        assertEquals(quick.id, targets.warm?.id)
    }

    @Test
    fun emptyDatabaseHasNoTargets() {
        val targets = resolveWidgetTargets(
            chats = emptyList(),
            pinned = emptyList(),
            activeId = 0L,
            selectedId = 0L,
            warmProfileId = null,
        )
        assertNull(targets.ask)
        assertNull(targets.docs)
        assertNull(targets.warm)
    }

    @Test
    fun firstRunPrefersQuickAssistantOverTheDocsChat() {
        val docs = chat(1, "Search My Docs", docs = true, order = 0)
        val quick = chat(2, "Quick Assistant", order = 1)
        assertEquals(quick.id, preferredStartingChat(listOf(docs, quick))?.id)
    }
}
