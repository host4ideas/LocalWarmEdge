/*
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge.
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
