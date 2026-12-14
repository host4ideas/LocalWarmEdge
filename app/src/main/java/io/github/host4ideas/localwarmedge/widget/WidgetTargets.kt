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
