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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Thin, reference-counted client for [AiWarmService]. Activities call [connect] in onStart and
 * [disconnect] in onStop. Requests are queued until the local binder is ready, and every method is
 * safe to call from the main thread.
 */
class WarmServiceClient(context: Context) {
    private val appContext = context.applicationContext
    private val statusStore = WarmStatusStore(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(statusStore.read())
    val state: StateFlow<WarmSnapshot> = _state.asStateFlow()

    private val _events = MutableSharedFlow<WarmEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<WarmEvent> = _events.asSharedFlow()

    private var binder: AiWarmService.WarmBinder? = null
    private var referenceCount = 0
    private var shouldBind = false
    private var stateJob: Job? = null
    private var eventJob: Job? = null
    private val pendingAsks = mutableListOf<PendingAsk>()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val local = service as? AiWarmService.WarmBinder ?: return
            binder = local
            stateJob?.cancel()
            eventJob?.cancel()
            stateJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                local.state().collect { _state.value = it }
            }
            eventJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                local.events().collect { _events.emit(it) }
            }
            val queued = pendingAsks.toList()
            pendingAsks.clear()
            queued.forEach { request ->
                local.ask(
                    request.requestId,
                    request.profileId,
                    request.prompt,
                    request.useDocuments,
                    request.imagePath,
                    request.contextPrefix,
                    request.deviceActions,
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binder = null
            stateJob?.cancel()
            eventJob?.cancel()
            _state.value = statusStore.read()
        }
    }

    fun connect() {
        referenceCount += 1
        if (referenceCount == 1) {
            shouldBind = true
            val intent = Intent(appContext, AiWarmService::class.java)
            val bound = runCatching {
                appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
            if (!bound) {
                shouldBind = false
                Log.w(TAG, "Could not bind to the warm service.")
            }
        }
    }

    fun disconnect() {
        referenceCount = (referenceCount - 1).coerceAtLeast(0)
        if (referenceCount == 0 && shouldBind) {
            shouldBind = false
            runCatching { appContext.unbindService(connection) }
            binder = null
            stateJob?.cancel()
            eventJob?.cancel()
            _state.value = statusStore.read()
        }
    }

    /**
     * Starts the foreground warm-up path and asks the service to prefill the target conversation.
     * Must be called while an Activity is visible on Android 12+.
     */
    fun prewarm(profileId: Long) {
        AiWarmService.requestPrewarm(appContext, profileId)
        binder?.ensureWarm(profileId)
    }

    fun ask(
        profileId: Long,
        prompt: String,
        useDocuments: Boolean,
        imagePath: String? = null,
        contextPrefix: String? = null,
        deviceActions: Boolean = false,
    ): String {
        val requestId = UUID.randomUUID().toString()
        // This both ensures a foreground service exists and starts loading the right model.
        AiWarmService.requestPrewarm(appContext, profileId)
        val local = binder
        if (local == null) {
            pendingAsks += PendingAsk(
                requestId,
                profileId,
                prompt,
                useDocuments,
                imagePath,
                contextPrefix,
                deviceActions,
            )
        } else {
            local.ask(
                requestId,
                profileId,
                prompt,
                useDocuments,
                imagePath,
                contextPrefix,
                deviceActions,
            )
        }
        return requestId
    }

    fun cancel(requestId: String) {
        binder?.cancel(requestId)
    }

    fun unload(manual: Boolean = false) {
        binder?.unload(manual) ?: AiWarmService.requestUnload(appContext, manual)
    }

    fun clearChat(profileId: Long) {
        binder?.clearChat(profileId)
    }

    fun resetConversation(profileId: Long) {
        binder?.ensureWarm(profileId)
    }

    fun rescheduleWarmTtl() {
        binder?.rescheduleWarmTtl()
    }

    fun close() {
        while (referenceCount > 0) disconnect()
        scope.cancel()
    }

    private data class PendingAsk(
        val requestId: String,
        val profileId: Long,
        val prompt: String,
        val useDocuments: Boolean,
        val imagePath: String?,
        val contextPrefix: String?,
        val deviceActions: Boolean,
    )

    private companion object {
        const val TAG = "WarmServiceClient"
    }
}
