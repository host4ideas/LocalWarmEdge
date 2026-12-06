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
package io.github.host4ideas.localwarmedge.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import org.json.JSONObject

data class DeviceAction(
    val type: String,
    val value: String,
    val label: String,
)

/**
 * MobileActions-270M can return a JSON action. Only an explicit allowlist is executable, and the UI
 * always asks for confirmation first. There is no shell, accessibility automation, purchase flow or
 * silent intent launching here.
 */
object DeviceActionParser {
    private val safePackage = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    private val actionVerb = Regex(
        "\\b(open|launch|start|share|send|turn on|turn off|enable|disable)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val deviceTarget = Regex(
        "\\b(app|application|settings|wifi|wi-fi|bluetooth|url|link|website|browser|screen|flashlight)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Best-effort intent check used to reject malformed device-action handoff output. */
    fun looksLikeDeviceAction(prompt: String): Boolean =
        actionVerb.containsMatchIn(prompt) && deviceTarget.containsMatchIn(prompt)

    fun parse(text: String): DeviceAction? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull() ?: return null
        val type = (json.optString("action").ifBlank { json.optString("type") })
            .lowercase()
            .replace('-', '_')
        val value = when (type) {
            "open_app", "launch_app", "open_application" ->
                json.optString("package").ifBlank { json.optString("app") }
            "open_url", "browse", "open_website" -> json.optString("url")
            "open_settings", "settings" -> json.optString("page", "settings")
            "share_text", "share" -> json.optString("text")
            else -> ""
        }.trim()
        if (value.isBlank()) return null
        return when (type) {
            "open_app", "launch_app", "open_application" -> {
                if (!safePackage.matches(value)) null
                else DeviceAction("open_app", value, "Open app $value")
            }
            "open_url", "browse", "open_website" -> {
                val uri = runCatching { Uri.parse(value) }.getOrNull()
                if (uri == null || (uri.scheme != "https" && uri.scheme != "http")) null
                else DeviceAction("open_url", value, "Open ${uri.host ?: value}")
            }
            "open_settings", "settings" -> DeviceAction(
                "open_settings",
                value,
                "Open Android settings",
            )
            "share_text", "share" -> DeviceAction(
                "share_text",
                value.take(2_000),
                "Share text with another app",
            )
            else -> null
        }
    }

    fun execute(context: Context, action: DeviceAction): Boolean = runCatching {
        val intent = when (action.type) {
            "open_app" -> context.packageManager.getLaunchIntentForPackage(action.value)
                ?: return false
            "open_url" -> Intent(Intent.ACTION_VIEW, Uri.parse(action.value))
            "open_settings" -> Intent(Settings.ACTION_SETTINGS)
            "share_text" -> Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, action.value)
                },
                "Share with",
            )
            else -> return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
