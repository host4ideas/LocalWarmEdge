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
