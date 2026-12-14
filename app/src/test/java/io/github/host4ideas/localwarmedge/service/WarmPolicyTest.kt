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

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmPolicyTest {
    @Test
    fun warmOnEnterRespectsManualColdAndPhase() {
        assertTrue(WarmPolicy.shouldWarmOnEnter(true, WarmPhase.IDLE, false))
        assertTrue(WarmPolicy.shouldWarmOnEnter(true, WarmPhase.ERROR, false))
        assertFalse(WarmPolicy.shouldWarmOnEnter(true, WarmPhase.IDLE, true))
        assertFalse(WarmPolicy.shouldWarmOnEnter(true, WarmPhase.LOADING, false))
        assertFalse(WarmPolicy.shouldWarmOnEnter(true, WarmPhase.READY, false))
        assertFalse(WarmPolicy.shouldWarmOnEnter(false, WarmPhase.IDLE, false))
    }

    @Test
    fun warmOnInputOnlyStartsFromIdleWithAModel() {
        assertTrue(WarmPolicy.shouldWarmOnInput(true, WarmPhase.IDLE, true))
        assertFalse(WarmPolicy.shouldWarmOnInput(true, WarmPhase.IDLE, false))
        assertFalse(WarmPolicy.shouldWarmOnInput(true, WarmPhase.ERROR, true))
        assertFalse(WarmPolicy.shouldWarmOnInput(true, WarmPhase.LOADING, true))
        assertFalse(WarmPolicy.shouldWarmOnInput(false, WarmPhase.IDLE, true))
    }

    @Test
    fun unloadOnCloseOnlyRunsForAnIdleReadySession() {
        assertTrue(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.READY, false, false, false))
        assertFalse(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.READY, true, false, false))
        assertFalse(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.READY, false, true, false))
        assertFalse(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.READY, false, false, true))
        assertFalse(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.LOADING, false, false, false))
        assertFalse(WarmPolicy.shouldUnloadOnClose(true, WarmPhase.IDLE, false, false, false))
        assertFalse(WarmPolicy.shouldUnloadOnClose(false, WarmPhase.READY, false, false, false))
    }
}
