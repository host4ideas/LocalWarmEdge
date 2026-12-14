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
import org.junit.Test

class AgentLimitsTest {
    private val gib = 1024L * 1024L * 1024L

    @Test
    fun lowRamOrSmallDevicesRunOneAtATime() {
        assertEquals(1, AgentLimits.concurrencyFor(isLowRamDevice = true, totalMemoryBytes = 8 * gib))
        assertEquals(1, AgentLimits.concurrencyFor(isLowRamDevice = false, totalMemoryBytes = 4 * gib))
        assertEquals(1, AgentLimits.concurrencyFor(isLowRamDevice = false, totalMemoryBytes = 0L))
    }

    @Test
    fun sixGbDeviceRunsTwoAtATime() {
        assertEquals(2, AgentLimits.concurrencyFor(isLowRamDevice = false, totalMemoryBytes = 6 * gib))
        assertEquals(2, AgentLimits.concurrencyFor(isLowRamDevice = false, totalMemoryBytes = 12 * gib))
    }
}
