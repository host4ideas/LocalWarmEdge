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
package io.github.host4ideas.localwarmedge.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmStatusTextTest {
    @Test
    fun labelsUseOneVocabulary() {
        assertEquals("Cold", WarmStatusText.label(WarmPhase.IDLE))
        assertEquals("Warming…", WarmStatusText.label(WarmPhase.LOADING))
        assertEquals("Warm", WarmStatusText.label(WarmPhase.READY))
        assertEquals("Needs attention", WarmStatusText.label(WarmPhase.ERROR))
        assertEquals("COLD", WarmStatusText.label(WarmPhase.IDLE, compact = true))
        assertEquals("WARMING", WarmStatusText.label(WarmPhase.LOADING, compact = true))
        assertEquals("WARM", WarmStatusText.label(WarmPhase.READY, compact = true))
        assertEquals("ERROR", WarmStatusText.label(WarmPhase.ERROR, compact = true))
    }

    @Test
    fun heatingIsNotAStatusLabel() {
        WarmPhase.entries.forEach { phase ->
            assertFalse(WarmStatusText.label(phase).contains("Heating", ignoreCase = true))
            assertFalse(
                WarmStatusText.label(phase, compact = true)
                    .contains("Heating", ignoreCase = true),
            )
        }
    }

    @Test
    fun notificationTitlesFollowThePhase() {
        assertEquals("LocalWarmEdge", WarmStatusText.notificationTitle(WarmPhase.IDLE, null))
        assertEquals(
            "Warming Quick Assistant",
            WarmStatusText.notificationTitle(WarmPhase.LOADING, "Quick Assistant"),
        )
        assertEquals(
            "Warm · Quick Assistant",
            WarmStatusText.notificationTitle(WarmPhase.READY, "Quick Assistant"),
        )
        assertEquals(
            "Warm engine needs attention",
            WarmStatusText.notificationTitle(WarmPhase.ERROR, "Quick Assistant"),
        )
    }

    @Test
    fun overlayColdCopyFollowsTheInputSetting() {
        assertTrue(
            WarmStatusText.overlayDetail(WarmPhase.IDLE, warmOnInput = true)
                .contains("type"),
        )
        assertTrue(
            WarmStatusText.overlayDetail(WarmPhase.IDLE, warmOnInput = false)
                .contains("send"),
        )
    }
}
