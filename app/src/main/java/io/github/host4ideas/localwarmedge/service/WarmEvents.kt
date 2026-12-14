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

enum class WarmPhase {
    IDLE,
    LOADING,
    READY,
    ERROR,
}

/** Public, process-local view of the warm engine. Safe to show in widgets; contains no secrets. */
data class WarmSnapshot(
    val phase: WarmPhase = WarmPhase.IDLE,
    val profileId: Long? = null,
    val profileTitle: String? = null,
    val modelName: String? = null,
    val message: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isWarm: Boolean get() = phase == WarmPhase.READY
    val isLoading: Boolean get() = phase == WarmPhase.LOADING
}

sealed interface WarmEvent {
    val requestId: String

    data class Started(
        override val requestId: String,
        val profileId: Long,
        val prompt: String,
        val sourceCount: Int,
    ) : WarmEvent

    /** [text] and [thinking] are cumulative, so a dropped UI event cannot corrupt the transcript. */
    data class Token(
        override val requestId: String,
        val text: String,
        val thinking: String?,
    ) : WarmEvent

    data class Completed(
        override val requestId: String,
        val text: String,
        val thinking: String?,
    ) : WarmEvent

    /** Progress from an automatic orchestration step; not part of the answer transcript. */
    data class Notice(
        override val requestId: String,
        val message: String,
    ) : WarmEvent

    /** A handoff produced a safe device action that still needs explicit user confirmation. */
    data class DeviceActionProposed(
        override val requestId: String,
        val type: String,
        val value: String,
        val label: String,
        val args: Map<String, String> = emptyMap(),
    ) : WarmEvent

    data class Cancelled(
        override val requestId: String,
        val partialText: String,
    ) : WarmEvent

    data class Failed(
        override val requestId: String,
        val message: String,
    ) : WarmEvent
}
