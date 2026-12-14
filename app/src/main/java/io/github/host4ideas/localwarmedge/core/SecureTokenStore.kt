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
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores the optional Hugging Face access token at runtime only.
 *
 * Security properties:
 * - The value is encrypted with a key held by the Android Keystore.
 * - It is never written to BuildConfig, local.properties, Room, WorkManager input data or logs.
 * - Backup is disabled for the app, so the encrypted file is not uploaded to cloud backup.
 * - The token is read only by the download worker and sent only to allow-listed HTTPS hosts.
 */
@Suppress("DEPRECATION")
class SecureTokenStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.onFailure {
            Log.w(TAG, "Encrypted preferences are unavailable; token storage is disabled.", it)
        }.getOrNull()
    }

    fun hasToken(): Boolean = getToken() != null

    fun getToken(): String? {
        val token = prefs?.getString(KEY_HF_TOKEN, null)?.trim()
        return token?.takeIf { it.isNotEmpty() }
    }

    fun saveToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            clearToken()
            return
        }
        prefs?.edit()?.putString(KEY_HF_TOKEN, trimmed)?.apply()
    }

    fun clearToken() {
        prefs?.edit()?.remove(KEY_HF_TOKEN)?.apply()
    }

    /**
     * Generic encrypted secret slots for user-configured remote AI endpoints and MCP servers.
     * Keys are internal identifiers, never user-visible secrets.
     */
    fun getSecret(key: String): String? {
        val value = prefs?.getString(key, null)?.trim()
        return value?.takeIf { it.isNotEmpty() }
    }

    fun saveSecret(key: String, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            clearSecret(key)
            return
        }
        prefs?.edit()?.putString(key, trimmed)?.apply()
    }

    fun clearSecret(key: String) {
        prefs?.edit()?.remove(key)?.apply()
    }

    private companion object {
        const val TAG = "SecureTokenStore"
        const val PREFS_NAME = "localwarmedge_secrets"
        const val KEY_HF_TOKEN = "huggingface_token"
    }
}
