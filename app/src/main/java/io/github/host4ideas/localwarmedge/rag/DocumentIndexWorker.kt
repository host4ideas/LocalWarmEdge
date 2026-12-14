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
package io.github.host4ideas.localwarmedge.rag

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.MainActivity
import io.github.host4ideas.localwarmedge.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Background SAF scanner. It indexes the global document folder, every profile-bound folder, or a
 * single folder passed by the UI. Work is unique so repeated taps cannot race the index.
 */
class DocumentIndexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val container = (applicationContext as LocalWarmEdgeApp).container
        val requestedFolder = inputData.getString(KEY_FOLDER_URI)
        val folders = buildList {
            if (!requestedFolder.isNullOrBlank()) {
                add(requestedFolder)
            } else {
                container.settings.documentFolderUriValue()?.let(::add)
                addAll(container.preloadedChatRepository.boundFolderUris())
            }
        }.distinct()

        if (folders.isEmpty()) {
            return@withContext Result.success(
                workDataOf(KEY_SUMMARY to "No document folders are configured yet."),
            )
        }

        var totalIndexed = 0
        var totalFailed = 0
        var totalChunks = 0
        val failures = mutableListOf<String>()
        try {
            folders.forEachIndexed { folderIndex, folder ->
                updateProgress(
                    "Scanning folder ${folderIndex + 1}/${folders.size}",
                    totalIndexed,
                    totalChunks,
                )
                try {
                    val result = container.documentIndexer.indexFolder(
                        android.net.Uri.parse(folder),
                    ) { file, indexed, chunks ->
                        setProgress(
                            workDataOf(
                                KEY_PROGRESS_TEXT to file,
                                KEY_DOCUMENTS_INDEXED to indexed + totalIndexed,
                                KEY_CHUNKS_WRITTEN to chunks + totalChunks,
                            ),
                        )
                        updateForeground(file, indexed + totalIndexed)
                    }
                    totalIndexed += result.documentsIndexed
                    totalFailed += result.documentsFailed
                    totalChunks += result.chunksWritten
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    Log.w(TAG, "Folder indexing failed.", error)
                    failures += error.message ?: "Unknown folder error"
                }
            }
            val summary = buildString {
                append("Indexed $totalIndexed document(s), $totalChunks chunk(s)")
                if (totalFailed > 0) append(", $totalFailed unreadable")
                if (failures.isNotEmpty()) append(" — ${failures.first()}")
            }
            Result.success(
                workDataOf(
                    KEY_SUMMARY to summary,
                    KEY_DOCUMENTS_INDEXED to totalIndexed,
                    KEY_CHUNKS_WRITTEN to totalChunks,
                ),
            )
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            Log.w(TAG, "Document indexing failed.", error)
            Result.failure(workDataOf(KEY_SUMMARY to (error.message ?: "Indexing failed")))
        }
    }

    private suspend fun updateProgress(text: String, documents: Int, chunks: Int) {
        setProgress(
            workDataOf(
                KEY_PROGRESS_TEXT to text,
                KEY_DOCUMENTS_INDEXED to documents,
                KEY_CHUNKS_WRITTEN to chunks,
            ),
        )
        updateForeground(text, documents)
    }

    private suspend fun updateForeground(text: String, documents: Int) {
        runCatching {
            setForeground(createForegroundInfo(text, documents))
        }.onFailure {
            Log.i(TAG, "Foreground indexing notification unavailable: ${it.message}")
        }
    }

    private fun createForegroundInfo(text: String, documents: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Document indexing",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Indexes user-granted local folders for private on-device search."
                    setShowBadge(false)
                },
            )
        }
        val openApp = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_index)
            .setContentTitle("Indexing local documents")
            .setContentText(if (documents > 0) "$text · $documents indexed" else text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_FOLDER_URI = "folder_uri"
        const val KEY_SUMMARY = "summary"
        const val KEY_PROGRESS_TEXT = "progress_text"
        const val KEY_DOCUMENTS_INDEXED = "documents_indexed"
        const val KEY_CHUNKS_WRITTEN = "chunks_written"
        private const val TAG = "DocumentIndexWorker"
        private const val CHANNEL_ID = "document_index"
        private const val NOTIFICATION_ID = 4102
    }
}

object DocumentIndexScheduler {
    const val PERIODIC_WORK_NAME = "document_index_periodic"
    const val MANUAL_WORK_NAME = "document_index_now"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<DocumentIndexWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .setRequiresStorageNotLow(true)
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun indexNow(context: Context, folderUri: String? = null): Data {
        val data = if (folderUri.isNullOrBlank()) {
            Data.EMPTY
        } else {
            workDataOf(DocumentIndexWorker.KEY_FOLDER_URI to folderUri)
        }
        val request = OneTimeWorkRequestBuilder<DocumentIndexWorker>()
            .setInputData(data)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            MANUAL_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return data
    }
}
