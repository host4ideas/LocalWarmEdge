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
