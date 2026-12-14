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
package io.github.host4ideas.localwarmedge.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromBackend(value: InferenceBackend): String = value.name

    @TypeConverter
    fun toBackend(value: String): InferenceBackend =
        InferenceBackend.entries.firstOrNull { it.name == value } ?: InferenceBackend.GPU

    @TypeConverter
    fun fromRole(value: ChatRole): String = value.name

    @TypeConverter
    fun toRole(value: String): ChatRole =
        ChatRole.entries.firstOrNull { it.name == value } ?: ChatRole.ASSISTANT
}
