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
package io.github.host4ideas.localwarmedge.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How long a loaded engine/conversation should stay hot after its last use.
 * No scheduled work is involved; the service merely keeps a low-priority notification visible.
 */
enum class WarmTtl(
    val label: String,
    val durationMillis: Long?,
    val alwaysWarm: Boolean = false,
) {
    FIVE_MINUTES("5 minutes", 5 * 60_000L),
    FIFTEEN_MINUTES("15 minutes", 15 * 60_000L),
    ONE_HOUR("1 hour", 60 * 60_000L),
    WHILE_CHARGING("While charging", null),
    ALWAYS("Always warm", null, alwaysWarm = true),
}

/** How much autonomy the coding agent gets in the selected Termux project folder. */
enum class TerminalMode(val label: String) {
    OFF("Off"),
    ASK("Ask"),
    AUTO("Auto"),
}

/**
 * Non-secret preferences. The optional Hugging Face token lives exclusively in
 * [SecureTokenStore] (EncryptedSharedPreferences backed by the Android Keystore).
 */
class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeProfileId = MutableStateFlow(prefs.getLong(KEY_ACTIVE_PROFILE, -1L))
    val activeProfileId: StateFlow<Long> = _activeProfileId.asStateFlow()

    private val _activeModelPath = MutableStateFlow(prefs.getString(KEY_ACTIVE_MODEL, null))
    val activeModelPath: StateFlow<String?> = _activeModelPath.asStateFlow()

    private val _warmTtl = MutableStateFlow(
        WarmTtl.entries.firstOrNull { it.name == prefs.getString(KEY_WARM_TTL, null) }
            ?: WarmTtl.FIFTEEN_MINUTES,
    )
    val warmTtl: StateFlow<WarmTtl> = _warmTtl.asStateFlow()

    private val _prewarmOnUnlock = MutableStateFlow(prefs.getBoolean(KEY_PREWARM_UNLOCK, false))
    val prewarmOnUnlock: StateFlow<Boolean> = _prewarmOnUnlock.asStateFlow()

    private val _prewarmOnBoot = MutableStateFlow(prefs.getBoolean(KEY_PREWARM_BOOT, false))
    val prewarmOnBoot: StateFlow<Boolean> = _prewarmOnBoot.asStateFlow()

    private val _warmOnEnter = MutableStateFlow(prefs.getBoolean(KEY_WARM_ON_ENTER, true))
    val warmOnEnter: StateFlow<Boolean> = _warmOnEnter.asStateFlow()

    private val _unloadOnChatClose = MutableStateFlow(
        prefs.getBoolean(KEY_UNLOAD_ON_CLOSE, false),
    )
    val unloadOnChatClose: StateFlow<Boolean> = _unloadOnChatClose.asStateFlow()

    private val _warmOnInput = MutableStateFlow(prefs.getBoolean(KEY_WARM_ON_INPUT, true))
    val warmOnInput: StateFlow<Boolean> = _warmOnInput.asStateFlow()

    /** Transient: an explicit Unload should survive the next app/chat entry. */
    private val _manualCold = MutableStateFlow(false)
    val manualCold: StateFlow<Boolean> = _manualCold.asStateFlow()

    private val _documentFolderUri = MutableStateFlow(
        prefs.getString(KEY_DOCUMENT_FOLDER, null),
    )
    val documentFolderUri: StateFlow<String?> = _documentFolderUri.asStateFlow()

    private val _shareChatHistory = MutableStateFlow(
        prefs.getBoolean(KEY_SHARE_CHAT_HISTORY, false),
    )
    val shareChatHistory: StateFlow<Boolean> = _shareChatHistory.asStateFlow()

    private val _allowSubagents = MutableStateFlow(
        prefs.getBoolean(KEY_ALLOW_SUBAGENTS, false),
    )
    val allowSubagents: StateFlow<Boolean> = _allowSubagents.asStateFlow()

    private val _allowHandoff = MutableStateFlow(
        prefs.getBoolean(KEY_ALLOW_HANDOFF, false),
    )
    val allowHandoff: StateFlow<Boolean> = _allowHandoff.asStateFlow()

    private val _autoSubagents = MutableStateFlow(
        prefs.getBoolean(KEY_ALLOW_SUBAGENTS, false) &&
            prefs.getBoolean(KEY_AUTO_SUBAGENTS, false),
    )
    val autoSubagents: StateFlow<Boolean> = _autoSubagents.asStateFlow()

    private val _autoHandoff = MutableStateFlow(
        prefs.getBoolean(KEY_ALLOW_HANDOFF, false) &&
            prefs.getBoolean(KEY_AUTO_HANDOFF, false),
    )
    val autoHandoff: StateFlow<Boolean> = _autoHandoff.asStateFlow()

    private val _secondaryModelPath = MutableStateFlow(
        prefs.getString(KEY_SECONDARY_MODEL, null),
    )
    val secondaryModelPath: StateFlow<String?> = _secondaryModelPath.asStateFlow()

    private val _remoteEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_REMOTE_ENABLED, false),
    )
    val remoteEnabled: StateFlow<Boolean> = _remoteEnabled.asStateFlow()

    private val _terminalMode = MutableStateFlow(
        TerminalMode.entries.firstOrNull {
            it.name == prefs.getString(KEY_TERMINAL_MODE, null)
        } ?: TerminalMode.OFF,
    )
    val terminalMode: StateFlow<TerminalMode> = _terminalMode.asStateFlow()

    private val _terminalProjectUri = MutableStateFlow(
        prefs.getString(KEY_TERMINAL_PROJECT_URI, null),
    )
    val terminalProjectUri: StateFlow<String?> = _terminalProjectUri.asStateFlow()

    private val _terminalProjectPath = MutableStateFlow(
        prefs.getString(KEY_TERMINAL_PROJECT_PATH, null),
    )
    val terminalProjectPath: StateFlow<String?> = _terminalProjectPath.asStateFlow()

    fun setActiveProfileId(id: Long) {
        prefs.edit().putLong(KEY_ACTIVE_PROFILE, id).apply()
        _activeProfileId.value = id
    }

    fun setActiveModelPath(path: String?) {
        prefs.edit().putString(KEY_ACTIVE_MODEL, path).apply()
        _activeModelPath.value = path
    }

    fun setWarmTtl(ttl: WarmTtl) {
        prefs.edit().putString(KEY_WARM_TTL, ttl.name).apply()
        _warmTtl.value = ttl
    }

    fun setPrewarmOnUnlock(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREWARM_UNLOCK, enabled).apply()
        _prewarmOnUnlock.value = enabled
    }

    fun setPrewarmOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREWARM_BOOT, enabled).apply()
        _prewarmOnBoot.value = enabled
    }

    fun setWarmOnEnter(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WARM_ON_ENTER, enabled).apply()
        _warmOnEnter.value = enabled
    }

    fun setUnloadOnChatClose(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_UNLOAD_ON_CLOSE, enabled).apply()
        _unloadOnChatClose.value = enabled
    }

    fun setWarmOnInput(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WARM_ON_INPUT, enabled).apply()
        _warmOnInput.value = enabled
    }

    fun setManualCold(enabled: Boolean) {
        _manualCold.value = enabled
    }

    fun setDocumentFolderUri(uri: String?) {
        prefs.edit().putString(KEY_DOCUMENT_FOLDER, uri).apply()
        _documentFolderUri.value = uri
    }

    fun setShareChatHistory(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_CHAT_HISTORY, enabled).apply()
        _shareChatHistory.value = enabled
    }

    fun setAllowSubagents(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ALLOW_SUBAGENTS, enabled)
            .putBoolean(KEY_AUTO_SUBAGENTS, enabled && _autoSubagents.value)
            .apply()
        _allowSubagents.value = enabled
        _autoSubagents.value = enabled && _autoSubagents.value
    }

    fun setAllowHandoff(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ALLOW_HANDOFF, enabled)
            .putBoolean(KEY_AUTO_HANDOFF, enabled && _autoHandoff.value)
            .apply()
        _allowHandoff.value = enabled
        _autoHandoff.value = enabled && _autoHandoff.value
    }

    fun setAutoSubagents(enabled: Boolean) {
        val allowed = enabled && _allowSubagents.value
        prefs.edit()
            .putBoolean(KEY_ALLOW_SUBAGENTS, allowed)
            .putBoolean(KEY_AUTO_SUBAGENTS, allowed)
            .apply()
        _allowSubagents.value = allowed
        _autoSubagents.value = allowed
    }

    fun setAutoHandoff(enabled: Boolean) {
        val allowed = enabled && _allowHandoff.value
        prefs.edit()
            .putBoolean(KEY_ALLOW_HANDOFF, allowed)
            .putBoolean(KEY_AUTO_HANDOFF, allowed)
            .apply()
        _allowHandoff.value = allowed
        _autoHandoff.value = allowed
    }

    fun setSecondaryModelPath(path: String?) {
        prefs.edit().putString(KEY_SECONDARY_MODEL, path).apply()
        _secondaryModelPath.value = path
    }

    fun setRemoteEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMOTE_ENABLED, enabled).apply()
        _remoteEnabled.value = enabled
    }

    fun setTerminalMode(mode: TerminalMode) {
        prefs.edit().putString(KEY_TERMINAL_MODE, mode.name).apply()
        _terminalMode.value = mode
    }

    fun setTerminalProject(uri: String?, path: String?) {
        prefs.edit()
            .putString(KEY_TERMINAL_PROJECT_URI, uri)
            .putString(KEY_TERMINAL_PROJECT_PATH, path)
            .apply()
        _terminalProjectUri.value = uri
        _terminalProjectPath.value = path
    }

    fun warmTtlValue(): WarmTtl = _warmTtl.value

    fun activeProfileIdValue(): Long = _activeProfileId.value

    fun activeModelPathValue(): String? = _activeModelPath.value

    fun prewarmOnUnlockValue(): Boolean = _prewarmOnUnlock.value

    fun prewarmOnBootValue(): Boolean = _prewarmOnBoot.value

    fun warmOnEnterValue(): Boolean = _warmOnEnter.value

    fun unloadOnChatCloseValue(): Boolean = _unloadOnChatClose.value

    fun warmOnInputValue(): Boolean = _warmOnInput.value

    fun manualColdValue(): Boolean = _manualCold.value

    fun documentFolderUriValue(): String? = _documentFolderUri.value

    fun shareChatHistoryValue(): Boolean = _shareChatHistory.value

    fun allowSubagentsValue(): Boolean = _allowSubagents.value

    fun allowHandoffValue(): Boolean = _allowHandoff.value

    fun autoSubagentsValue(): Boolean = _autoSubagents.value

    fun autoHandoffValue(): Boolean = _autoHandoff.value

    fun secondaryModelPathValue(): String? = _secondaryModelPath.value

    fun remoteEnabledValue(): Boolean = _remoteEnabled.value

    fun terminalModeValue(): TerminalMode = _terminalMode.value

    fun terminalProjectUriValue(): String? = _terminalProjectUri.value

    fun terminalProjectPathValue(): String? = _terminalProjectPath.value

    private companion object {
        const val PREFS_NAME = "localwarmedge_settings"
        const val KEY_ACTIVE_PROFILE = "active_profile_id"
        const val KEY_ACTIVE_MODEL = "active_model_path"
        const val KEY_WARM_TTL = "warm_ttl"
        const val KEY_PREWARM_UNLOCK = "prewarm_on_unlock"
        const val KEY_PREWARM_BOOT = "prewarm_on_boot"
        const val KEY_WARM_ON_ENTER = "warm_on_enter"
        const val KEY_UNLOAD_ON_CLOSE = "unload_on_chat_close"
        const val KEY_WARM_ON_INPUT = "warm_on_input"
        const val KEY_DOCUMENT_FOLDER = "document_folder_uri"
        const val KEY_SHARE_CHAT_HISTORY = "share_chat_history"
        const val KEY_ALLOW_SUBAGENTS = "allow_subagents"
        const val KEY_ALLOW_HANDOFF = "allow_handoff"
        const val KEY_AUTO_SUBAGENTS = "auto_subagents"
        const val KEY_AUTO_HANDOFF = "auto_handoff"
        const val KEY_SECONDARY_MODEL = "secondary_model_path"
        const val KEY_REMOTE_ENABLED = "remote_enabled"
        const val KEY_TERMINAL_MODE = "terminal_mode"
        const val KEY_TERMINAL_PROJECT_URI = "terminal_project_uri"
        const val KEY_TERMINAL_PROJECT_PATH = "terminal_project_path"
    }
}
