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
