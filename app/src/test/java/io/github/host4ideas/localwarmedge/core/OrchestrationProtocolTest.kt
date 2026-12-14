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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrchestrationProtocolTest {
    @Test
    fun instructionsIncludeOnlyEnabledTools() {
        val parallelOnly = OrchestrationProtocol.systemInstructions(
            autoSubagents = true,
            autoHandoff = false,
        ).orEmpty()
        assertTrue(parallelOnly.contains(OrchestrationProtocol.PARALLEL_MARKER))
        assertTrue(!parallelOnly.contains(OrchestrationProtocol.HANDOFF_MARKER))

        val handoffOnly = OrchestrationProtocol.systemInstructions(
            autoSubagents = false,
            autoHandoff = true,
        ).orEmpty()
        assertTrue(handoffOnly.contains(OrchestrationProtocol.HANDOFF_MARKER))
        assertTrue(!handoffOnly.contains(OrchestrationProtocol.PARALLEL_MARKER))

        assertNull(OrchestrationProtocol.systemInstructions(false, false))
    }

    @Test
    fun parsesParallelTwoTasks() {
        val command = OrchestrationProtocol.parse(
            "${OrchestrationProtocol.PARALLEL_MARKER} compare cats || compare dogs",
            allowParallel = true,
            allowHandoff = true,
        )
        assertEquals(
            OrchestrationCommand.Parallel(listOf("compare cats", "compare dogs")),
            command,
        )
    }

    @Test
    fun capsParallelTasksAtTwo() {
        val command = OrchestrationProtocol.parse(
            "${OrchestrationProtocol.PARALLEL_MARKER} one || two || three",
            allowParallel = true,
            allowHandoff = true,
        ) as OrchestrationCommand.Parallel
        assertEquals(2, command.tasks.size)
    }

    @Test
    fun parsesHandoffAndTrims() {
        val command = OrchestrationProtocol.parse(
            "${OrchestrationProtocol.HANDOFF_MARKER} Open settings for me\n",
            allowParallel = true,
            allowHandoff = true,
        )
        assertEquals(OrchestrationCommand.Handoff("Open settings for me"), command)
    }

    @Test
    fun respectsDisabledTools() {
        val text = "${OrchestrationProtocol.PARALLEL_MARKER} a || b"
        assertNull(OrchestrationProtocol.parse(text, allowParallel = false, allowHandoff = true))
    }

    @Test
    fun rejectsMalformedCommands() {
        assertNull(
            OrchestrationProtocol.parse(
                "${OrchestrationProtocol.PARALLEL_MARKER} only one task",
                allowParallel = true,
                allowHandoff = true,
            ),
        )
        assertNull(
            OrchestrationProtocol.parse(
                "${OrchestrationProtocol.HANDOFF_MARKER}   ",
                allowParallel = true,
                allowHandoff = true,
            ),
        )
    }

    @Test
    fun parsesFencedCommand() {
        val command = OrchestrationProtocol.parse(
            "```text\n${OrchestrationProtocol.HANDOFF_MARKER} summarize this\n```",
            allowParallel = false,
            allowHandoff = true,
        )
        assertEquals(OrchestrationCommand.Handoff("summarize this"), command)
    }

    @Test
    fun parsesRoleLabelBeforeCommand() {
        val command = OrchestrationProtocol.parse(
            "Assistant:\n${OrchestrationProtocol.PARALLEL_MARKER} cats || dogs",
            allowParallel = true,
            allowHandoff = true,
        )
        assertEquals(
            OrchestrationCommand.Parallel(listOf("cats", "dogs")),
            command,
        )
    }

    @Test
    fun filterWaitsForRoleLabelAndCommand() {
        val filter = CommandStreamFilter()
        assertEquals("", filter.accept("Assis"))
        assertEquals("", filter.accept("tant:"))
        assertEquals("", filter.accept("\n[[LWE_PARALLEL]] cats || dogs"))
        assertEquals(
            "Assistant:\n[[LWE_PARALLEL]] cats || dogs",
            filter.finish(),
        )
    }

    @Test
    fun filterHoldsCommandsAndStreamsNormalText() {
        val filter = CommandStreamFilter()
        assertEquals("", filter.accept("[[LWE_"))
        assertEquals("", filter.accept("PARALLEL]] a || b"))
        assertEquals("[[LWE_PARALLEL]] a || b", filter.finish())
    }

    @Test
    fun filterReleasesNormalAnswerImmediately() {
        val filter = CommandStreamFilter()
        assertEquals("The answer", filter.accept("The answer"))
        assertEquals(" continues", filter.accept(" continues"))
        assertEquals("", filter.finish())
    }

    @Test
    fun resultPromptCarriesBothInputs() {
        val prompt = OrchestrationProtocol.resultPrompt(
            originalPrompt = "Compare two things",
            command = OrchestrationCommand.Parallel(listOf("a", "b")),
            result = "Branch 1: A\nBranch 2: B",
        )
        assertTrue(prompt.contains("Compare two things"))
        assertTrue(prompt.contains("Branch 2: B"))
        assertTrue(prompt.contains("Do not mention the tool markers"))
    }
}
