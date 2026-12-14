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
