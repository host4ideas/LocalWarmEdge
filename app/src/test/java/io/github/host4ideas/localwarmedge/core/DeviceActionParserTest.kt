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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceActionParserTest {
    @Test
    fun parsesOpenApp() {
        val action = DeviceActionParser.parse("""{"action":"open_app","package":"com.android.settings"}""")
        assertNotNull(action)
        assertEquals("open_app", action!!.type)
        assertEquals("com.android.settings", action.value)
    }

    @Test
    fun rejectsInvalidPackageAndUnsafeUrl() {
        assertNull(DeviceActionParser.parse("""{"action":"open_app","package":"../evil"}"""))
        assertNull(DeviceActionParser.parse("""{"action":"open_url","url":"javascript:alert(1)"}"""))
    }

    @Test
    fun parsesShareText() {
        val action = DeviceActionParser.parse("""{"type":"share_text","text":"hello"}""")
        assertNotNull(action)
        assertEquals("share_text", action!!.type)
        assertEquals("hello", action.value)
    }

    @Test
    fun ignoresNonJsonText() {
        assertNull(DeviceActionParser.parse("I could not decide."))
    }

    @Test
    fun parsesFlashlight() {
        assertEquals(
            "flashlight_on",
            DeviceActionParser.parse("""{"action":"flashlight_on"}""")?.type,
        )
        assertEquals(
            "flashlight_off",
            DeviceActionParser.parse("""{"action":"flashlight","enabled":false}""")?.type,
        )
    }

    @Test
    fun parsesContactWithFields() {
        val action = DeviceActionParser.parse(
            """{"action":"create_contact","first_name":"Ada","last_name":"Lovelace",
               "phone":"+34600000000","email":"ada@example.com"}""",
        )
        assertNotNull(action)
        assertEquals("create_contact", action!!.type)
        assertEquals("Ada Lovelace", action.value)
        assertEquals("ada@example.com", action.args["email"])
        assertNull(
            DeviceActionParser.parse("""{"action":"create_contact","first_name":"Ada","email":"nope"}"""),
        )
    }

    @Test
    fun parsesEmailAndLocation() {
        val email = DeviceActionParser.parse(
            """{"action":"send_email","to":"a@example.com","subject":"Hi","body":"Hello"}""",
        )
        assertNotNull(email)
        assertEquals("a@example.com", email!!.value)
        assertEquals("Hi", email.args["subject"])
        assertNull(
            DeviceActionParser.parse("""{"action":"send_email","to":"not-an-email"}"""),
        )

        val location = DeviceActionParser.parse(
            """{"action":"show_location","location":"Puerta del Sol, Madrid"}""",
        )
        assertEquals("show_location", location?.type)
        assertEquals("Puerta del Sol, Madrid", location?.value)
    }

    @Test
    fun parsesCalendarAndSettings() {
        val event = DeviceActionParser.parse(
            """{"action":"create_calendar_event","title":"Lunch","datetime":"2026-12-08T12:00:00"}""",
        )
        assertNotNull(event)
        assertEquals("Lunch", event!!.value)
        assertEquals("2026-12-08T12:00", event.args["datetime"])
        assertNull(
            DeviceActionParser.parse(
                """{"action":"create_calendar_event","title":"Lunch","datetime":"tomorrow"}""",
            ),
        )

        val settings = DeviceActionParser.parse("""{"action":"open_settings","page":"wifi"}""")
        assertEquals("open_settings", settings?.type)
        assertEquals("wifi", settings?.value)
        val wifi = DeviceActionParser.parse("""{"action":"open_wifi_settings"}""")
        assertEquals("wifi", wifi?.value)
    }

    @Test
    fun detectsDeviceActionIntent() {
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Open the Android settings app."))
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Share this text with another app"))
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Open https://example.com in the browser"))
        assertTrue(!DeviceActionParser.looksLikeDeviceAction("Explain how cats sleep."))
        assertTrue(!DeviceActionParser.looksLikeDeviceAction("Open a discussion about AI."))
    }
}
