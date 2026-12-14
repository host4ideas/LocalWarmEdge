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
