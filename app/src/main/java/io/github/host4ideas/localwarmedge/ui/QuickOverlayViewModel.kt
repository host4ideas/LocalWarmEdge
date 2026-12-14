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
package io.github.host4ideas.localwarmedge.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.core.WarmTtl
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.service.WarmEvent
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.service.WarmPolicy
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity.Companion.MODE_SEARCH_DOCS
import io.github.host4ideas.localwarmedge.widget.WidgetSelection
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater
import io.github.host4ideas.localwarmedge.widget.preferredStartingChat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class QuickTurn(
    val id: String,
    val prompt: String,
    val answer: String,
    val thinking: String? = null,
    val sourceCount: Int = 0,
    val isError: Boolean = false,
)

data class QuickStreaming(
    val requestId: String,
    val prompt: String,
    val text: String = "",
    val thinking: String? = null,
    val started: Boolean = false,
    val sourceCount: Int = 0,
)

class QuickOverlayViewModel(
    private val app: LocalWarmEdgeApp,
    private val requestedChatId: Long,
    private val mode: String,
) : ViewModel() {
    private val container = app.container
    private val client = container.warmClient
    private val settings = container.settings

    private val _turns = MutableStateFlow<List<QuickTurn>>(emptyList())
    val turns: StateFlow<List<QuickTurn>> = _turns.asStateFlow()

    private val _streaming = MutableStateFlow<QuickStreaming?>(null)
    val streaming: StateFlow<QuickStreaming?> = _streaming.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val _hasModel = MutableStateFlow(false)
    val hasModel: StateFlow<Boolean> = _hasModel.asStateFlow()

    val warm: StateFlow<WarmSnapshot> = client.state
    val warmOnInput: StateFlow<Boolean> = settings.warmOnInput

    val profile: StateFlow<PreloadedChat?> = container.preloadedChatRepository.chats
        .map { chats ->
            chats.firstOrNull { it.id == requestedChatId }
                ?: chats.firstOrNull { it.id == settings.activeProfileIdValue() }
                ?: preferredStartingChat(chats)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val initialUseDocs: Boolean = mode == MODE_SEARCH_DOCS

    init {
        viewModelScope.launch { observeEvents() }
        viewModelScope.launch {
            profile.filterNotNull().collect { active ->
                val path = active.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                _hasModel.value = container.modelStorage.findModel(path) != null
            }
        }
    }

    fun onChatInput() {
        val active = profile.value ?: return
        if (!WarmPolicy.shouldWarmOnInput(
                enabled = settings.warmOnInputValue(),
                phase = warm.value.phase,
                hasModel = _hasModel.value,
            )
        ) {
            return
        }
        settings.setManualCold(false)
        client.prewarm(active.id)
    }

    fun onClosed(isChangingConfigurations: Boolean, openedFullApp: Boolean) {
        if (openedFullApp) return
        val shouldUnload = WarmPolicy.shouldUnloadOnClose(
            enabled = settings.unloadOnChatCloseValue(),
            phase = warm.value.phase,
            streaming = _streaming.value != null,
            alwaysWarm = settings.warmTtlValue() == WarmTtl.ALWAYS,
            changingConfigurations = isChangingConfigurations,
        )
        if (shouldUnload) client.unload(manual = false)
    }

    fun send(prompt: String, useDocuments: Boolean) {
        val text = prompt.trim()
        if (text.isEmpty()) return
        if (_streaming.value != null) return
        val active = profile.value ?: return
        val path = active.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        if (container.modelStorage.findModel(path) == null) {
            _notice.value = "No model selected. Open the full app to import one."
            return
        }
        settings.setActiveProfileId(active.id)
        settings.setManualCold(false)
        WidgetSelection.setSelectedChatId(app, active.id)
        WidgetUpdater.updateAsync(app)
        _notice.value = null
        val requestId = client.ask(
            profileId = active.id,
            prompt = text,
            useDocuments = useDocuments || active.useDocumentContext,
        )
        _streaming.value = QuickStreaming(requestId = requestId, prompt = text)
    }

    fun stop() {
        val current = _streaming.value ?: return
        client.cancel(current.requestId)
    }

    fun warmToggle() {
        when (warm.value.phase) {
            WarmPhase.READY, WarmPhase.LOADING -> client.unload(manual = true)
            WarmPhase.IDLE, WarmPhase.ERROR -> {
                val id = profile.value?.id ?: return
                if (_hasModel.value) {
                    settings.setManualCold(false)
                    client.prewarm(id)
                } else {
                    _notice.value = "Import a model in the full app first."
                }
            }
        }
    }

    private suspend fun observeEvents() {
        client.events.collect { event ->
            val current = _streaming.value ?: return@collect
            when (event) {
                is WarmEvent.Started -> {
                    if (event.requestId == current.requestId) {
                        _streaming.value = current.copy(
                            started = true,
                            sourceCount = event.sourceCount,
                        )
                    }
                }
                is WarmEvent.Token -> {
                    if (event.requestId == current.requestId) {
                        _streaming.value = current.copy(
                            text = event.text,
                            thinking = event.thinking,
                            started = true,
                        )
                    }
                }
                is WarmEvent.Notice -> {
                    if (event.requestId == current.requestId) {
                        _notice.value = event.message
                    }
                }
                is WarmEvent.DeviceActionProposed -> {
                    if (event.requestId == current.requestId) {
                        _notice.value = "Device action ready. Confirm it in the full app."
                    }
                }
                is WarmEvent.Completed -> {
                    if (event.requestId == current.requestId) {
                        _turns.value += QuickTurn(
                            id = current.requestId,
                            prompt = current.prompt,
                            answer = event.text,
                            thinking = event.thinking,
                            sourceCount = current.sourceCount,
                        )
                        _streaming.value = null
                    }
                }
                is WarmEvent.Cancelled -> {
                    if (event.requestId == current.requestId) {
                        _turns.value += QuickTurn(
                            id = current.requestId,
                            prompt = current.prompt,
                            answer = event.partialText.ifBlank { "(stopped)" },
                            thinking = current.thinking,
                            sourceCount = current.sourceCount,
                        )
                        _streaming.value = null
                    }
                }
                is WarmEvent.Failed -> {
                    if (event.requestId == current.requestId) {
                        _turns.value += QuickTurn(
                            id = current.requestId,
                            prompt = current.prompt,
                            answer = event.message,
                            isError = true,
                        )
                        _streaming.value = null
                    }
                }
            }
        }
    }

    fun dismissNotice() {
        _notice.value = null
    }

    class Factory(
        private val app: LocalWarmEdgeApp,
        private val chatId: Long,
        private val mode: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(QuickOverlayViewModel::class.java))
            return QuickOverlayViewModel(app, chatId, mode) as T
        }
    }
}
