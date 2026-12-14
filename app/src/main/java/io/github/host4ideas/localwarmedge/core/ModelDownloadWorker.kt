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

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.host4ideas.localwarmedge.LocalWarmEdgeApp
import io.github.host4ideas.localwarmedge.MainActivity
import io.github.host4ideas.localwarmedge.R
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.net.UnknownHostException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object HuggingFaceUrl {
    private val ALLOWED_HOSTS = setOf(
        "huggingface.co",
        "www.huggingface.co",
        "hf.co",
    )

    fun validate(raw: String): String {
        val url = runCatching { URL(raw.trim()) }
            .getOrElse { throw IllegalArgumentException("Enter a valid HTTPS model URL.") }
        if (!url.protocol.equals("https", ignoreCase = true)) {
            throw IllegalArgumentException("Only HTTPS URLs are accepted.")
        }
        if (!isAllowedHost(url.host)) {
            throw IllegalArgumentException("Only huggingface.co / hf.co model URLs are accepted.")
        }
        if (!url.path.endsWith(".litertlm", ignoreCase = true)) {
            throw IllegalArgumentException("The URL must point directly to a .litertlm file.")
        }
        return url.toString()
    }

    fun isAllowedHost(host: String?): Boolean {
        val normalized = host?.lowercase() ?: return false
        return ALLOWED_HOSTS.contains(normalized) ||
            normalized.endsWith(".huggingface.co") ||
            normalized.endsWith(".hf.co")
    }

    fun fileNameFrom(url: String): String {
        val path = runCatching { URL(url).path }.getOrDefault("")
        val last = path.substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
        return ModelStorage.sanitizeFileName(
            if (decoded.endsWith(".litertlm", ignoreCase = true)) decoded else "$decoded.litertlm",
        )
    }
}

/**
 * Optional gated-model downloader. The Hugging Face token is read from EncryptedSharedPreferences
 * inside the worker, never placed in WorkManager input data. Only HTTPS hosts owned by Hugging Face
 * receive the Authorization header.
 */
class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val container = (applicationContext as LocalWarmEdgeApp).container
        val rawUrl = inputData.getString(KEY_URL)
            ?: return@withContext Result.failure(workDataOf(KEY_ERROR to "Missing model URL."))
        val url = try {
            HuggingFaceUrl.validate(rawUrl)
        } catch (error: IllegalArgumentException) {
            return@withContext Result.failure(workDataOf(KEY_ERROR to error.message))
        }
        val suggested = inputData.getString(KEY_FILE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: HuggingFaceUrl.fileNameFrom(url)
        val target = container.modelStorage.fileForDownload(suggested)
        val partial = File(target.parentFile, "${target.name}.part")
        val token = container.secureTokenStore.getToken()
        try {
            updateForeground("Connecting to Hugging Face…", -1)
            downloadToFile(url, token, partial) { copied, total ->
                val percent = if (total > 0L) ((copied * 100) / total).toInt() else -1
                setProgress(
                    workDataOf(
                        KEY_PROGRESS to percent,
                        KEY_BYTES to copied,
                        KEY_TOTAL_BYTES to total,
                    ),
                )
                updateForeground(
                    if (percent >= 0) "Downloading model… $percent%" else
                        "Downloading model… ${ModelStorage.formatBytes(copied)}",
                    percent,
                )
            }
            if (partial.length() <= 0L) throw IOException("The downloaded file is empty.")
            if (!partial.renameTo(target)) throw IOException("Could not finalize the model file.")
            postReadyNotification(target.name)
            Result.success(
                workDataOf(
                    KEY_PATH to target.absolutePath,
                    KEY_NAME to target.name,
                    KEY_PROGRESS to 100,
                ),
            )
        } catch (cancelled: CancellationException) {
            partial.delete()
            throw cancelled
        } catch (error: Exception) {
            partial.delete()
            val raw = error.message.orEmpty()
            val message = when {
                raw.contains("401") || raw.contains("403") ->
                    "Access denied ($raw). Add a Hugging Face token in Settings, or accept the " +
                        "model license on Hugging Face."
                error is UnknownHostException ->
                    "No network connection. Check Wi-Fi or mobile data and try again."
                error is SocketTimeoutException ->
                    "The connection timed out. Check your network and try again."
                error is SocketException || raw.contains("connection abort", ignoreCase = true) ->
                    "The connection dropped. Check Wi-Fi and try again."
                raw.isBlank() -> "Download failed."
                else -> raw
            }
            Result.failure(workDataOf(KEY_ERROR to message))
        }
    }

    private suspend fun downloadToFile(
        rawUrl: String,
        token: String?,
        target: File,
        onProgress: suspend (copied: Long, total: Long) -> Unit,
    ) {
        var current = URL(rawUrl)
        var redirects = 0
        while (true) {
            val connection = (current.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 30_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/octet-stream")
                setRequestProperty("User-Agent", "LocalWarmEdge/1.0 (+https://github.com/host4ideas/LocalWarmEdge)")
                if (!token.isNullOrBlank() && HuggingFaceUrl.isAllowedHost(current.host)) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
            }
            try {
                val status = connection.responseCode
                if (status in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("Redirect without a destination.")
                    if (redirects++ >= 5) throw IOException("Too many redirects.")
                    current = URL(current, location)
                    if (!current.protocol.equals("https", ignoreCase = true) ||
                        !HuggingFaceUrl.isAllowedHost(current.host)
                    ) {
                        throw IOException("Refusing to follow a redirect to an untrusted host.")
                    }
                    continue
                }
                if (status == 401 || status == 403) {
                    throw IOException("HTTP $status. This model may be gated; add your token in Settings.")
                }
                if (status !in 200..299) {
                    throw IOException("HTTP $status while downloading the model.")
                }
                val total = connection.contentLengthLong.coerceAtLeast(0L)
                val input = connection.inputStream
                val output = target.outputStream().buffered()
                try {
                    val buffer = ByteArray(256 * 1024)
                    var copied = 0L
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (copied - lastReport >= 1_000_000L) {
                            lastReport = copied
                            onProgress(copied, total)
                        }
                    }
                    output.flush()
                    onProgress(copied, total)
                } finally {
                    runCatching { input.close() }
                    runCatching { output.close() }
                }
                return
            } finally {
                connection.disconnect()
            }
        }
    }

    private suspend fun updateForeground(text: String, progressPercent: Int) {
        runCatching { setForeground(createForegroundInfo(text, progressPercent)) }
    }

    private fun createForegroundInfo(text: String, progressPercent: Int): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Model downloads",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Downloads .litertlm files from Hugging Face into private app storage."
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
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Downloading .litertlm model")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .apply {
                if (progressPercent in 0..100) {
                    setProgress(100, progressPercent, false)
                } else {
                    setProgress(0, 0, true)
                }
            }
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun postReadyNotification(fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val openApp = PendingIntent.getActivity(
            applicationContext,
            2,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            READY_NOTIFICATION_ID,
            NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle("Model ready")
                .setContentText("$fileName is in private app storage. Open Models to select it.")
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build(),
        )
    }

    companion object {
        const val KEY_URL = "url"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_PROGRESS = "progress"
        const val KEY_BYTES = "bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_PATH = "path"
        const val KEY_NAME = "name"
        const val KEY_ERROR = "error"
        private const val CHANNEL_ID = "model_download"
        private const val NOTIFICATION_ID = 4103
        private const val READY_NOTIFICATION_ID = 4104
    }
}

object ModelDownloadScheduler {
    const val WORK_NAME = "model_download"

    fun start(context: Context, url: String, fileName: String? = null): UUID {
        val data = workDataOf(
            ModelDownloadWorker.KEY_URL to url,
            ModelDownloadWorker.KEY_FILE_NAME to fileName,
        )
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
        return request.id
    }
}
