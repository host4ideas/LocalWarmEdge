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

import android.app.ActivityManager
import android.content.Context

/** Shared RAM and concurrency policy for automatic and manual subagents. */
object AgentLimits {
    private const val GIB = 1024L * 1024L * 1024L

    fun concurrencyFor(isLowRamDevice: Boolean, totalMemoryBytes: Long): Int {
        val totalGb = if (totalMemoryBytes > 0L) totalMemoryBytes / GIB else 0L
        return if (isLowRamDevice || totalGb < 6L) 1 else 2
    }

    fun subagentConcurrency(context: Context): Int {
        val manager = context.getSystemService(ActivityManager::class.java)
        if (manager == null) return 1
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return concurrencyFor(manager.isLowRamDevice, info.totalMem)
    }
}
