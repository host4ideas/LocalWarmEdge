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
    fun detectsDeviceActionIntent() {
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Open the Android settings app."))
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Share this text with another app"))
        assertTrue(DeviceActionParser.looksLikeDeviceAction("Open https://example.com in the browser"))
        assertTrue(!DeviceActionParser.looksLikeDeviceAction("Explain how cats sleep."))
        assertTrue(!DeviceActionParser.looksLikeDeviceAction("Open a discussion about AI."))
    }
}
