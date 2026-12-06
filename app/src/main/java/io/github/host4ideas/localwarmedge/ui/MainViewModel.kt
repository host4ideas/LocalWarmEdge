/*
 * Copyright 2026 LocalWarmEdge contributors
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
 */
package io.github.host4ideas.localwarmedge.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.core.CatalogModel
import io.github.host4ideas.localwarmedge.core.ChatImageStore
import io.github.host4ideas.localwarmedge.core.GalleryImport
import io.github.host4ideas.localwarmedge.core.HuggingFaceUrl
import io.github.host4ideas.localwarmedge.core.ModelDownloadScheduler
import io.github.host4ideas.localwarmedge.core.ModelDownloadWorker
import io.github.host4ideas.localwarmedge.core.ModelStorage
import io.github.host4ideas.localwarmedge.core.WarmTtl
import io.github.host4ideas.localwarmedge.data.db.ChatMessage
import io.github.host4ideas.localwarmedge.data.db.PreloadedChat
import io.github.host4ideas.localwarmedge.rag.DocumentIndexScheduler
import io.github.host4ideas.localwarmedge.rag.DocumentIndexWorker
import io.github.host4ideas.localwarmedge.service.WarmEvent
import io.github.host4ideas.localwarmedge.service.WarmPhase
import io.github.host4ideas.localwarmedge.service.WarmSnapshot
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StreamingUi(
    val requestId: String,
    val profileId: Long,
    val text: String = "",
    val thinking: String? = null,
    val started: Boolean = false,
    val sourceCount: Int = 0,
)

data class IndexUi(
    val running: Boolean = false,
    val text: String? = null,
    val summary: String? = null,
)

data class DownloadUi(
    val running: Boolean = false,
    val progress: Int = -1,
    val message: String? = null,
    val error: String? = null,
)

class MainViewModel(private val app: LocalWarmEdgeApp) : ViewModel() {
    private val container = app.container
    private val client = container.warmClient
    private val settings = container.settings
    private val imageStore = ChatImageStore(app)
    private val opened = AtomicBoolean(false)

    val profiles: StateFlow<List<PreloadedChat>> = container.preloadedChatRepository.chats
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeProfile: StateFlow<PreloadedChat?> =
        combine(profiles, settings.activeProfileId) { list, id ->
            list.firstOrNull { it.id == id } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessage>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else container.chatRepository.messages(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val warm: StateFlow<WarmSnapshot> = client.state

    val warmTtl: StateFlow<WarmTtl> = settings.warmTtl
    val prewarmOnUnlock: StateFlow<Boolean> = settings.prewarmOnUnlock
    val prewarmOnBoot: StateFlow<Boolean> = settings.prewarmOnBoot
    val shareChatHistory: StateFlow<Boolean> = settings.shareChatHistory
    val activeModelPath: StateFlow<String?> = settings.activeModelPath
    val documentFolderUri: StateFlow<String?> = settings.documentFolderUri

    private val _models = MutableStateFlow<List<LocalModelUi>>(emptyList())
    val models: StateFlow<List<LocalModelUi>> = _models.asStateFlow()

    private val _streaming = MutableStateFlow<StreamingUi?>(null)
    val streaming: StateFlow<StreamingUi?> = _streaming.asStateFlow()

    private val _pendingImagePath = MutableStateFlow<String?>(null)
    val pendingImagePath: StateFlow<String?> = _pendingImagePath.asStateFlow()

    private val _importingModel = MutableStateFlow(false)
    val importingModel: StateFlow<Boolean> = _importingModel.asStateFlow()

    private val _importProgress = MutableStateFlow<Float?>(null)
    val importProgress: StateFlow<Float?> = _importProgress.asStateFlow()

    private val _galleryInstalled = MutableStateFlow(false)
    val galleryInstalled: StateFlow<Boolean> = _galleryInstalled.asStateFlow()

    private val _galleryScanning = MutableStateFlow(false)
    val galleryScanning: StateFlow<Boolean> = _galleryScanning.asStateFlow()

    private val _galleryModels = MutableStateFlow<List<GalleryModelUi>>(emptyList())
    val galleryModels: StateFlow<List<GalleryModelUi>> = _galleryModels.asStateFlow()

    private val _hasToken = MutableStateFlow(false)
    val hasToken: StateFlow<Boolean> = _hasToken.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    val chunkCount: StateFlow<Int> = container.documentRepository.chunkCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val workManager = WorkManager.getInstance(app)

    val indexUi: StateFlow<IndexUi> =
        workManager.getWorkInfosForUniqueWorkFlow(DocumentIndexScheduler.MANUAL_WORK_NAME)
            .map { infos -> infos.firstOrNull().toIndexUi() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IndexUi())

    private val _dismissedDownloadError = MutableStateFlow<String?>(null)

    val downloadUi: StateFlow<DownloadUi> =
        combine(
            workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadScheduler.WORK_NAME),
            _dismissedDownloadError,
        ) { infos, dismissed ->
            val ui = infos.firstOrNull().toDownloadUi()
            if (ui.error != null && ui.error == dismissed) ui.copy(error = null) else ui
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadUi())

    data class LocalModelUi(
        val path: String,
        val name: String,
        val sizeLabel: String,
        val sizeBytes: Long,
    )

    data class GalleryModelUi(
        val path: String,
        val name: String,
        val sizeLabel: String,
        val sizeBytes: Long,
    )

    init {
        refreshModels()
        viewModelScope.launch(Dispatchers.IO) {
            _hasToken.value = container.secureTokenStore.hasToken()
        }
        viewModelScope.launch { observeWarmEvents() }
        viewModelScope.launch {
            var lastSucceeded: String? = null
            workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadScheduler.WORK_NAME)
                .collect { infos ->
                    val info = infos.firstOrNull() ?: return@collect
                    if (info.state == WorkInfo.State.SUCCEEDED) {
                        val path = info.outputData.getString(ModelDownloadWorker.KEY_PATH)
                        val name = info.outputData.getString(ModelDownloadWorker.KEY_NAME)
                        if (path != null && path != lastSucceeded) {
                            lastSucceeded = path
                            refreshModels()
                            if (settings.activeModelPathValue() == null) {
                                settings.setActiveModelPath(path)
                            }
                            _uiMessages.tryEmit("${name ?: "Model"} downloaded and ready to select.")
                        }
                    }
                }
        }
    }

    /** Called once when MainActivity first appears. Opens the app directly into a warm session. */
    fun onAppOpened() {
        if (!opened.compareAndSet(false, true)) return
        refreshModels()
        viewModelScope.launch {
            val profile = activeProfile.filterNotNull().first()
            var path = profile.modelPath.takeIf { it.isNotBlank() }
                ?: settings.activeModelPathValue()
            if (path == null) {
                path = withContext(Dispatchers.IO) {
                    container.modelStorage.listModels().firstOrNull()?.file?.absolutePath
                }
                if (path != null && settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(path)
                }
            }
            if (container.modelStorage.findModel(path) == null) return@launch
            client.prewarm(profile.id)
        }
    }

    fun selectProfile(profileId: Long) {
        if (_streaming.value != null) {
            _uiMessages.tryEmit("Stop the current response before switching chats.")
            return
        }
        settings.setActiveProfileId(profileId)
        viewModelScope.launch {
            val profile = container.preloadedChatRepository.get(profileId) ?: return@launch
            val path = profile.modelPath.takeIf { it.isNotBlank() }
                ?: settings.activeModelPathValue()
            if (container.modelStorage.findModel(path) != null) {
                client.prewarm(profileId)
            }
        }
    }

    fun send(text: String, useDocuments: Boolean = false) {
        val prompt = text.trim()
        val image = _pendingImagePath.value
        if (prompt.isEmpty() && image == null) return
        val profile = activeProfile.value ?: return
        val path = profile.modelPath.takeIf { it.isNotBlank() }
            ?: settings.activeModelPathValue()
        if (container.modelStorage.findModel(path) == null) {
            _uiMessages.tryEmit("Import and select a .litertlm model first.")
            return
        }
        if (_streaming.value != null) {
            _uiMessages.tryEmit("A response is already streaming.")
            return
        }
        _pendingImagePath.value = null
        val requestId = client.ask(
            profileId = profile.id,
            prompt = prompt,
            useDocuments = useDocuments || profile.useDocumentContext,
            imagePath = image,
        )
        _streaming.value = StreamingUi(requestId = requestId, profileId = profile.id)
    }

    fun stopStreaming() {
        val current = _streaming.value ?: return
        client.cancel(current.requestId)
    }

    fun clearChat() {
        val profile = activeProfile.value ?: return
        _streaming.value = null
        client.clearChat(profile.id)
    }

    fun warmToggle() {
        if (!opened.get()) opened.set(true)
        when (warm.value.phase) {
            WarmPhase.READY, WarmPhase.LOADING -> client.unload()
            WarmPhase.IDLE, WarmPhase.ERROR -> {
                val profile = activeProfile.value ?: return
                val path = profile.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                if (container.modelStorage.findModel(path) == null) {
                    _uiMessages.tryEmit("Import and select a .litertlm model first.")
                    return
                }
                client.prewarm(profile.id)
            }
        }
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) { imageStore.import(uri) }
                _pendingImagePath.value = path
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Could not attach the image.")
            }
        }
    }

    fun clearPendingImage() {
        _pendingImagePath.value = null
    }

    fun saveProfile(profile: PreloadedChat, onSaved: () -> Unit = {}) {
        if (profile.title.isBlank()) {
            _uiMessages.tryEmit("Give the preloaded chat a title.")
            return
        }
        viewModelScope.launch {
            val id = container.preloadedChatRepository.save(
                profile.copy(updatedAt = System.currentTimeMillis()),
            )
            if (settings.activeProfileIdValue() <= 0L) settings.setActiveProfileId(id)
            WidgetUpdater.updateAll(app)
            if (profile.boundFolderUri != null) {
                DocumentIndexScheduler.indexNow(app, profile.boundFolderUri)
            }
            if (activeProfile.value?.id == id) {
                val path = profile.modelPath.takeIf { it.isNotBlank() }
                    ?: settings.activeModelPathValue()
                if (container.modelStorage.findModel(path) != null) client.prewarm(id)
            }
            onSaved()
            _uiMessages.tryEmit("Saved \"${profile.title}\".")
        }
    }

    fun togglePinned(profile: PreloadedChat) {
        viewModelScope.launch {
            val nextOrder = if (profile.isPinned) {
                profile.sortOrder
            } else {
                (profiles.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
            }
            container.preloadedChatRepository.save(
                profile.copy(isPinned = !profile.isPinned, sortOrder = nextOrder),
            )
            WidgetUpdater.updateAll(app)
        }
    }

    fun deleteProfile(profile: PreloadedChat) {
        viewModelScope.launch {
            if (activeProfile.value?.id == profile.id) {
                client.clearChat(profile.id)
            }
            container.chatRepository.clear(profile.id)
            container.preloadedChatRepository.delete(profile.id)
            val remaining = container.preloadedChatRepository.first()
            if (activeProfile.value?.id == profile.id && remaining != null) {
                settings.setActiveProfileId(remaining.id)
            }
            WidgetUpdater.updateAll(app)
            _uiMessages.tryEmit("Deleted \"${profile.title}\".")
        }
    }

    fun importModel(uri: Uri) {
        viewModelScope.launch {
            _importingModel.value = true
            _importProgress.value = null
            try {
                val imported = withContext(Dispatchers.IO) {
                    container.modelStorage.importFromUri(uri) { copied, total ->
                        if (total > 0L) {
                            _importProgress.value = copied.toFloat() / total.toFloat()
                        }
                    }
                }
                refreshModels()
                if (settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(imported.file.absolutePath)
                }
                _uiMessages.tryEmit("Imported ${imported.displayName}.")
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Model import failed.")
            } finally {
                _importingModel.value = false
                _importProgress.value = null
            }
        }
    }

    fun scanGalleryModels() {
        if (_galleryScanning.value) return
        _galleryScanning.value = true
        viewModelScope.launch {
            try {
                val installed = withContext(Dispatchers.IO) {
                    GalleryImport.isInstalled(app)
                }
                val found = withContext(Dispatchers.IO) {
                    runCatching { GalleryImport.scan() }.getOrDefault(emptyList())
                }
                _galleryInstalled.value = installed
                _galleryModels.value = found.map {
                    GalleryModelUi(
                        path = it.file.absolutePath,
                        name = it.displayName,
                        sizeLabel = ModelStorage.formatBytes(it.sizeBytes),
                        sizeBytes = it.sizeBytes,
                    )
                }
            } finally {
                _galleryScanning.value = false
            }
        }
    }

    fun importGalleryModel(model: GalleryModelUi) {
        viewModelScope.launch {
            _importingModel.value = true
            _importProgress.value = null
            try {
                val source = File(model.path)
                val imported = withContext(Dispatchers.IO) {
                    container.modelStorage.importFromFile(source) { copied, total ->
                        if (total > 0L) {
                            _importProgress.value = copied.toFloat() / total.toFloat()
                        }
                    }
                }
                refreshModels()
                if (settings.activeModelPathValue() == null) {
                    settings.setActiveModelPath(imported.file.absolutePath)
                }
                _galleryModels.value = _galleryModels.value.filterNot { it.path == model.path }
                _uiMessages.tryEmit("Imported ${imported.displayName} from Gallery.")
            } catch (error: Exception) {
                _uiMessages.tryEmit(error.message ?: "Gallery model import failed.")
            } finally {
                _importingModel.value = false
                _importProgress.value = null
            }
        }
    }

    fun selectModel(model: LocalModelUi) {
        settings.setActiveModelPath(model.path)
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            if (container.modelStorage.findModel(model.path) != null) {
                client.prewarm(profile.id)
            }
        }
    }

    fun deleteModel(model: LocalModelUi) {
        viewModelScope.launch {
            if (settings.activeModelPathValue() == model.path) {
                settings.setActiveModelPath(null)
                client.unload()
            }
            val deleted = withContext(Dispatchers.IO) {
                container.modelStorage.deleteModel(model.path)
            }
            refreshModels()
            _uiMessages.tryEmit(
                if (deleted) "Deleted ${model.name}." else "Could not delete that model.",
            )
        }
    }

    fun setWarmTtl(ttl: WarmTtl) {
        settings.setWarmTtl(ttl)
        client.rescheduleWarmTtl()
    }

    fun setPrewarmOnUnlock(enabled: Boolean) = settings.setPrewarmOnUnlock(enabled)

    fun setPrewarmOnBoot(enabled: Boolean) = settings.setPrewarmOnBoot(enabled)

    fun setShareChatHistory(enabled: Boolean) {
        settings.setShareChatHistory(enabled)
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            val path = profile.modelPath.takeIf { it.isNotBlank() }
                ?: settings.activeModelPathValue()
            if (container.modelStorage.findModel(path) != null) {
                client.prewarm(profile.id)
            }
        }
        _uiMessages.tryEmit(
            if (enabled) {
                "New conversations will include recent context from your other chats."
            } else {
                "Cross-chat context disabled."
            },
        )
    }

    fun setDocumentFolder(uri: Uri) {
        settings.setDocumentFolderUri(uri.toString())
        DocumentIndexScheduler.indexNow(app, uri.toString())
        _uiMessages.tryEmit("Folder saved. Indexing started.")
    }

    fun clearDocumentFolder() {
        settings.setDocumentFolderUri(null)
        _uiMessages.tryEmit("Global document folder removed. Chats keep their bound folders.")
    }

    fun indexNow() {
        DocumentIndexScheduler.indexNow(app)
        _uiMessages.tryEmit("Indexing local documents…")
    }

    fun saveHuggingFaceToken(token: String) {
        if (token.isBlank()) {
            _uiMessages.tryEmit("Paste a token first.")
            return
        }
        container.secureTokenStore.saveToken(token)
        val stored = container.secureTokenStore.hasToken()
        _hasToken.value = stored
        _uiMessages.tryEmit(
            if (stored) "Token stored in EncryptedSharedPreferences."
            else "This device could not create secure token storage.",
        )
    }

    fun clearHuggingFaceToken() {
        container.secureTokenStore.clearToken()
        _hasToken.value = false
        _uiMessages.tryEmit("Hugging Face token removed.")
    }

    fun startDownload(url: String) {
        val validated = try {
            HuggingFaceUrl.validate(url)
        } catch (error: IllegalArgumentException) {
            _uiMessages.tryEmit(error.message ?: "Invalid download URL.")
            return
        }
        _dismissedDownloadError.value = null
        ModelDownloadScheduler.start(app, validated)
        _uiMessages.tryEmit("Download started. Progress appears here and in the notification.")
    }

    fun dismissDownloadError() {
        _dismissedDownloadError.value = downloadUi.value.error
    }

    fun downloadCatalogModel(model: CatalogModel) {
        if (model.requiresToken && !_hasToken.value) {
            _uiMessages.tryEmit(
                "Add a Hugging Face token in Settings before downloading ${model.name}.",
            )
            return
        }
        _dismissedDownloadError.value = null
        ModelDownloadScheduler.start(app, model.downloadUrl, model.fileName)
        _uiMessages.tryEmit(
            "Downloading ${model.name}. Progress appears here and in the notification.",
        )
    }

    private suspend fun observeWarmEvents() {
        client.events.collect { event ->
            val current = _streaming.value
            when (event) {
                is WarmEvent.Started -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            started = true,
                            sourceCount = event.sourceCount,
                        )
                    }
                }
                is WarmEvent.Token -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            text = event.text,
                            thinking = event.thinking,
                            started = true,
                        )
                    }
                }
                is WarmEvent.Completed -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = current.copy(
                            text = event.text,
                            thinking = event.thinking,
                            started = true,
                        )
                        finishStreamingAfterCommit(event.requestId)
                    }
                }
                is WarmEvent.Cancelled -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = null
                        _uiMessages.tryEmit("Generation stopped.")
                    }
                }
                is WarmEvent.Failed -> {
                    if (current?.requestId == event.requestId) {
                        _streaming.value = null
                        _uiMessages.tryEmit(event.message)
                    }
                }
            }
        }
    }

    private fun finishStreamingAfterCommit(requestId: String) {
        viewModelScope.launch {
            delay(220)
            if (_streaming.value?.requestId == requestId) {
                _streaming.value = null
            }
        }
    }

    private fun refreshModels() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { container.modelStorage.listModels() }
            _models.value = list.map {
                LocalModelUi(
                    path = it.file.absolutePath,
                    name = it.displayName,
                    sizeLabel = ModelStorage.formatBytes(it.sizeBytes),
                    sizeBytes = it.sizeBytes,
                )
            }
            val active = settings.activeModelPathValue()
            if (active != null && list.none { it.file.absolutePath == active }) {
                settings.setActiveModelPath(null)
            }
            if (settings.activeModelPathValue() == null && list.isNotEmpty()) {
                settings.setActiveModelPath(list.first().file.absolutePath)
            }
        }
    }

    private fun WorkInfo?.toIndexUi(): IndexUi {
        if (this == null) return IndexUi()
        return when (state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> IndexUi(
                running = true,
                text = progress.getString(DocumentIndexWorker.KEY_PROGRESS_TEXT)
                    ?: "Preparing local index…",
            )
            WorkInfo.State.SUCCEEDED -> IndexUi(
                running = false,
                summary = outputData.getString(DocumentIndexWorker.KEY_SUMMARY),
            )
            WorkInfo.State.FAILED -> IndexUi(
                running = false,
                summary = outputData.getString(DocumentIndexWorker.KEY_SUMMARY)
                    ?: "Indexing failed.",
            )
            else -> IndexUi()
        }
    }

    private fun WorkInfo?.toDownloadUi(): DownloadUi {
        if (this == null) return DownloadUi()
        return when (state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED -> DownloadUi(
                running = true,
                progress = progress.getInt(ModelDownloadWorker.KEY_PROGRESS, -1),
                message = "Downloading .litertlm model…",
            )
            WorkInfo.State.SUCCEEDED -> DownloadUi(
                running = false,
                progress = 100,
                message = "Downloaded ${outputData.getString(ModelDownloadWorker.KEY_NAME) ?: "model"}.",
            )
            WorkInfo.State.FAILED -> DownloadUi(
                running = false,
                error = outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Download failed.",
            )
            else -> DownloadUi()
        }
    }

    class Factory(private val app: LocalWarmEdgeApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                "Unknown ViewModel: ${modelClass.name}"
            }
            return MainViewModel(app) as T
        }
    }
}
