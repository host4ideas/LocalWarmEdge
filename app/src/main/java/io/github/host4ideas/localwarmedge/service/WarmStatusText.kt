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

/** Single user-facing vocabulary for the warm engine. */
object WarmStatusText {
    fun label(phase: WarmPhase, compact: Boolean = false): String = when (phase) {
        WarmPhase.IDLE -> if (compact) "COLD" else "Cold"
        WarmPhase.LOADING -> if (compact) "WARMING" else "Warming…"
        WarmPhase.READY -> if (compact) "WARM" else "Warm"
        WarmPhase.ERROR -> if (compact) "ERROR" else "Needs attention"
    }

    fun notificationTitle(phase: WarmPhase, chatTitle: String?): String {
        val title = chatTitle?.takeIf { it.isNotBlank() }
        return when (phase) {
            WarmPhase.IDLE -> "LocalWarmEdge"
            WarmPhase.LOADING -> "Warming ${title ?: "local model"}"
            WarmPhase.READY -> "Warm · ${title ?: "AI session"}"
            WarmPhase.ERROR -> "Warm engine needs attention"
        }
    }

    fun overlayDetail(phase: WarmPhase, warmOnInput: Boolean): String = when (phase) {
        WarmPhase.IDLE ->
            if (warmOnInput) "Cold · warms when you type" else "Cold · warms on send"
        WarmPhase.LOADING -> "Warming and prefilling…"
        WarmPhase.READY -> "Warm in RAM · instant tokens"
        WarmPhase.ERROR -> "Needs a model"
    }
}
