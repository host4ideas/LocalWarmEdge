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
package io.github.host4ideas.localwarmedge.widget

import io.github.host4ideas.localwarmedge.data.db.PreloadedChat

/** Explicit widget roles so Docs, Ask and Warm never depend on a mutated active profile. */
data class WidgetTargets(
    val ask: PreloadedChat?,
    val docs: PreloadedChat?,
    val warm: PreloadedChat?,
)

fun preferredStartingChat(chats: List<PreloadedChat>): PreloadedChat? =
    chats.firstOrNull { it.title.equals(QUICK_ASSISTANT, ignoreCase = true) }
        ?: chats.firstOrNull { !it.useDocumentContext }
        ?: chats.firstOrNull()

fun resolveWidgetTargets(
    chats: List<PreloadedChat>,
    pinned: List<PreloadedChat>,
    activeId: Long,
    selectedId: Long,
    warmProfileId: Long?,
): WidgetTargets {
    val active = chats.firstOrNull { it.id == activeId }
    val selected = chats.firstOrNull { it.id == selectedId }
    val warmChat = warmProfileId?.let { id -> chats.firstOrNull { it.id == id } }

    val ask = pinned.firstOrNull { it.title.equals(QUICK_ASSISTANT, ignoreCase = true) }
        ?: pinned.firstOrNull { !it.useDocumentContext }
        ?: active?.takeIf { !it.useDocumentContext }
        ?: chats.firstOrNull { !it.useDocumentContext }

    val docs = pinned.firstOrNull { it.useDocumentContext }
        ?: chats.firstOrNull { it.useDocumentContext }
        ?: ask

    val warm = warmChat
        ?: selected
        ?: active
        ?: pinned.firstOrNull()
        ?: chats.firstOrNull()
        ?: ask

    return WidgetTargets(ask = ask, docs = docs, warm = warm)
}

private const val QUICK_ASSISTANT = "Quick Assistant"
