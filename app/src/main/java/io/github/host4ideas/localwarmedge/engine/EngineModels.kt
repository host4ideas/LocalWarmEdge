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
