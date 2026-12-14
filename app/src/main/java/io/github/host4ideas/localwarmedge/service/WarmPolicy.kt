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

/** Pure decisions for automatic warm/unload behavior. */
object WarmPolicy {
    fun shouldWarmOnEnter(
        enabled: Boolean,
        phase: WarmPhase,
        manualCold: Boolean,
    ): Boolean = enabled && !manualCold &&
        (phase == WarmPhase.IDLE || phase == WarmPhase.ERROR)

    fun shouldWarmOnInput(
        enabled: Boolean,
        phase: WarmPhase,
        hasModel: Boolean,
    ): Boolean = enabled && hasModel && phase == WarmPhase.IDLE

    fun shouldUnloadOnClose(
        enabled: Boolean,
        phase: WarmPhase,
        streaming: Boolean,
        alwaysWarm: Boolean,
        changingConfigurations: Boolean,
    ): Boolean = enabled && !streaming && !alwaysWarm && !changingConfigurations &&
        phase == WarmPhase.READY
}
