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

import android.content.Context
import android.content.SharedPreferences

/**
 * Small, non-sensitive mirror of the warm state so Glance widgets and a cold-started Activity can
 * render the correct status dot before binding to the service. Chats, documents and tokens never
 * pass through this file.
 */
class WarmStatusStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): WarmSnapshot {
        val phase = WarmPhase.entries.firstOrNull {
            it.name == prefs.getString(KEY_PHASE, null)
        } ?: WarmPhase.IDLE
        return WarmSnapshot(
            phase = phase,
            profileId = prefs.getLong(KEY_PROFILE_ID, -1L).takeIf { it >= 0L },
            profileTitle = prefs.getString(KEY_PROFILE_TITLE, null),
            modelName = prefs.getString(KEY_MODEL_NAME, null),
            message = prefs.getString(KEY_MESSAGE, null),
            updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
        )
    }

    fun write(snapshot: WarmSnapshot) {
        prefs.edit()
            .putString(KEY_PHASE, snapshot.phase.name)
            .putLong(KEY_PROFILE_ID, snapshot.profileId ?: -1L)
            .putString(KEY_PROFILE_TITLE, snapshot.profileTitle)
            .putString(KEY_MODEL_NAME, snapshot.modelName)
            .putString(KEY_MESSAGE, snapshot.message)
            .putLong(KEY_UPDATED_AT, snapshot.updatedAt)
            .apply()
    }

    /** Called once per process start: a persisted READY state is not warm after process death. */
    fun resetForNewProcess() {
        if (read().phase != WarmPhase.IDLE) {
            write(WarmSnapshot())
        }
    }

    private companion object {
        const val PREFS_NAME = "localwarmedge_warm_status"
        const val KEY_PHASE = "phase"
        const val KEY_PROFILE_ID = "profile_id"
        const val KEY_PROFILE_TITLE = "profile_title"
        const val KEY_MODEL_NAME = "model_name"
        const val KEY_MESSAGE = "message"
        const val KEY_UPDATED_AT = "updated_at"
    }
}
