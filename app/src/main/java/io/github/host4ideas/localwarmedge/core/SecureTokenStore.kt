/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: Apache-2.0
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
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
 *
 * Attribution notices: see NOTICE.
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
