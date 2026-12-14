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
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONObject

data class DeviceAction(
    val type: String,
    val value: String,
    val label: String,
    val args: Map<String, String> = emptyMap(),
)

/**
 * The device-actions skill returns one JSON action. Only this explicit allowlist is executable, and
 * the UI always asks for confirmation first. There is no shell, accessibility automation, purchase
 * flow or silent intent launching here.
 */
object DeviceActionParser {
    private val safePackage = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    private val safeEmail = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val actionVerb = Regex(
        "\\b(open|launch|start|share|send|compose|create|add|show|navigate|turn on|turn off|enable|disable)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val deviceTarget = Regex(
        "\\b(app|application|settings|wifi|wi-fi|bluetooth|url|link|website|browser|screen|" +
            "flashlight|torch|contact|email|calendar|event|map|location)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val settingsPages = mapOf(
        "settings" to Settings.ACTION_SETTINGS,
        "wifi" to Settings.ACTION_WIFI_SETTINGS,
        "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
        "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
        "apps" to Settings.ACTION_APPLICATION_SETTINGS,
        "display" to Settings.ACTION_DISPLAY_SETTINGS,
        "sound" to Settings.ACTION_SOUND_SETTINGS,
        "battery" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
        "privacy" to Settings.ACTION_PRIVACY_SETTINGS,
        "security" to Settings.ACTION_SECURITY_SETTINGS,
    )

    /** Best-effort intent check used to reject malformed device-action handoff output. */
    fun looksLikeDeviceAction(prompt: String): Boolean =
        actionVerb.containsMatchIn(prompt) && deviceTarget.containsMatchIn(prompt)

    fun parse(text: String): DeviceAction? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = runCatching {
            JSONObject(text.substring(start, end + 1))
        }.getOrNull() ?: return null
        val type = (json.optString("action").ifBlank { json.optString("type") })
            .trim()
            .lowercase()
            .replace('-', '_')
            .replace(' ', '_')
        return when (type) {
            "open_app", "launch_app", "open_application" -> {
                val packageName = json.optString("package")
                    .ifBlank { json.optString("app") }
                    .trim()
                if (!safePackage.matches(packageName)) return null
                DeviceAction("open_app", packageName, "Open app $packageName")
            }
            "open_url", "browse", "open_website" -> {
                val url = json.optString("url").trim()
                val uri = runCatching { Uri.parse(url) }.getOrNull()
                if (uri == null || (uri.scheme != "https" && uri.scheme != "http")) return null
                DeviceAction("open_url", url, "Open ${uri.host ?: url}")
            }
            "open_settings", "settings" -> {
                val page = json.optString("page", "settings").trim().lowercase()
                    .takeIf { it in settingsPages } ?: "settings"
                DeviceAction(
                    "open_settings",
                    page,
                    if (page == "settings") "Open Android settings" else "Open $page settings",
                )
            }
            "open_wifi_settings", "wifi_settings" ->
                DeviceAction("open_settings", "wifi", "Open Wi-Fi settings")
            "share_text", "share" -> {
                val text = json.optString("text").trim()
                if (text.isBlank()) return null
                DeviceAction("share_text", text.take(4_000), "Share text with another app")
            }
            "flashlight_on", "torch_on" -> DeviceAction(
                type = "flashlight_on",
                value = "",
                label = "Turn the flashlight on",
            )
            "flashlight_off", "torch_off" -> DeviceAction(
                type = "flashlight_off",
                value = "",
                label = "Turn the flashlight off",
            )
            "flashlight", "torch" -> {
                val enabled = json.optBoolean("enabled", false)
                DeviceAction(
                    type = if (enabled) "flashlight_on" else "flashlight_off",
                    value = "",
                    label = if (enabled) "Turn the flashlight on" else "Turn the flashlight off",
                )
            }
            "create_contact", "add_contact" -> {
                val first = json.optString("first_name").trim().take(80)
                val last = json.optString("last_name").trim().take(80)
                val phone = json.optString("phone").trim().take(40)
                val email = json.optString("email").trim().take(160)
                if (first.isBlank() && last.isBlank()) return null
                if (email.isNotBlank() && !safeEmail.matches(email)) return null
                val name = listOf(first, last).filter { it.isNotBlank() }.joinToString(" ")
                DeviceAction(
                    type = "create_contact",
                    value = name,
                    label = "Create contact: $name",
                    args = mapOf(
                        "first_name" to first,
                        "last_name" to last,
                        "phone" to phone,
                        "email" to email,
                    ),
                )
            }
            "send_email", "compose_email" -> {
                val to = json.optString("to").trim().take(160)
                if (!safeEmail.matches(to)) return null
                val subject = json.optString("subject").trim().take(300)
                val body = json.optString("body").trim().take(20_000)
                DeviceAction(
                    type = "send_email",
                    value = to,
                    label = "Compose email to $to",
                    args = mapOf("to" to to, "subject" to subject, "body" to body),
                )
            }
            "show_location", "open_map", "map" -> {
                val location = json.optString("location").trim().take(300)
                if (location.isBlank()) return null
                DeviceAction(
                    type = "show_location",
                    value = location,
                    label = "Show $location on the map",
                )
            }
            "create_calendar_event", "create_event", "add_calendar_event" -> {
                val title = json.optString("title").trim().take(200)
                val datetime = json.optString("datetime").trim().take(30)
                if (title.isBlank()) return null
                val parsed = runCatching { LocalDateTime.parse(datetime) }.getOrNull()
                    ?: return null
                DeviceAction(
                    type = "create_calendar_event",
                    value = title,
                    label = "Create calendar event: $title",
                    args = mapOf(
                        "title" to title,
                        "datetime" to parsed.toString(),
                    ),
                )
            }
            else -> null
        }
    }

    fun execute(context: Context, action: DeviceAction): Boolean = runCatching {
        if (action.type == "flashlight_on" || action.type == "flashlight_off") {
            return@runCatching setFlashlight(context, action.type == "flashlight_on")
        }
        val intent = when (action.type) {
            "open_app" -> context.packageManager.getLaunchIntentForPackage(action.value)
                ?: return false
            "open_url" -> Intent(Intent.ACTION_VIEW, Uri.parse(action.value))
            "open_settings" -> Intent(settingsPages[action.value] ?: Settings.ACTION_SETTINGS)
            "share_text" -> Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, action.value)
                },
                "Share with",
            )
            "create_contact" -> Intent(ContactsContract.Intents.Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
                putExtra(
                    ContactsContract.Intents.Insert.NAME,
                    listOf(action.args["first_name"], action.args["last_name"])
                        .filter { !it.isNullOrBlank() }
                        .joinToString(" "),
                )
                putExtra(ContactsContract.Intents.Insert.PHONE, action.args["phone"].orEmpty())
                putExtra(
                    ContactsContract.Intents.Insert.PHONE_TYPE,
                    ContactsContract.CommonDataKinds.Phone.TYPE_WORK,
                )
                putExtra(ContactsContract.Intents.Insert.EMAIL, action.args["email"].orEmpty())
                putExtra(
                    ContactsContract.Intents.Insert.EMAIL_TYPE,
                    ContactsContract.CommonDataKinds.Email.TYPE_WORK,
                )
            }
            "send_email" -> Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(action.args["to"].orEmpty()))
                putExtra(Intent.EXTRA_SUBJECT, action.args["subject"].orEmpty())
                putExtra(Intent.EXTRA_TEXT, action.args["body"].orEmpty())
            }
            "show_location" -> Intent(
                Intent.ACTION_VIEW,
                Uri.parse("geo:0,0?q=" + URLEncoder.encode(action.value, "UTF-8")),
            )
            "create_calendar_event" -> {
                val datetime = runCatching {
                    LocalDateTime.parse(action.args["datetime"].orEmpty())
                }.getOrNull() ?: return false
                val startMs = datetime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, action.args["title"].orEmpty())
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMs + 3_600_000L)
                }
            }
            else -> return false
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun setFlashlight(context: Context, enabled: Boolean): Boolean {
        val manager = context.getSystemService(CameraManager::class.java) ?: return false
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        manager.setTorchMode(cameraId, enabled)
        return true
    }
}
