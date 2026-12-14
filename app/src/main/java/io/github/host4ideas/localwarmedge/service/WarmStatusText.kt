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
