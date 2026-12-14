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
package io.github.host4ideas.localwarmedge.engine

import io.github.host4ideas.localwarmedge.data.db.InferenceBackend

/** Immutable configuration handed to the inference daemon for a single warm conversation. */
data class EngineProfile(
    val id: Long,
    val title: String,
    val systemPrompt: String,
    val sharedContext: String? = null,
    val modelPath: String,
    val backend: InferenceBackend,
    val thinkingTokenBudget: Int,
    val supportsVision: Boolean,
)

enum class EnginePhase {
    UNLOADED,
    LOADING,
    READY,
    ERROR,
}

data class EngineStatus(
    val phase: EnginePhase = EnginePhase.UNLOADED,
    val profileId: Long? = null,
    val profileTitle: String? = null,
    val modelName: String? = null,
    val message: String? = null,
)

/** One streamed token/delta from LiteRT-LM. [isFinal] marks a clean end of generation. */
data class EngineChunk(
    val text: String,
    val thinking: String? = null,
    val isFinal: Boolean = false,
)
