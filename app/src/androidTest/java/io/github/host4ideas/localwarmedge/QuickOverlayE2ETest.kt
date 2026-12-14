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
package io.github.host4ideas.localwarmedge

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.host4ideas.localwarmedge.ui.QuickOverlayActivity
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickOverlayE2ETest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val app: LocalWarmEdgeApp
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun widgetOverlayOpensFocusedAndCloses() {
        val profileId = runBlocking {
            app.container.preloadedChatRepository.seedDefaultsIfEmpty()
            app.container.preloadedChatRepository.first()?.id
        } ?: error("Expected seeded preloaded chats")

        val intent = Intent(app, QuickOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(QuickOverlayActivity.EXTRA_CHAT_ID, profileId)
            putExtra(QuickOverlayActivity.EXTRA_MODE, QuickOverlayActivity.MODE_PROMPT)
        }

        ActivityScenario.launch<QuickOverlayActivity>(intent).use {
            composeRule.waitUntil(7_000) {
                composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("quick_overlay"))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("quick_overlay").assertIsDisplayed()
            composeRule.onNodeWithTag("quick_input").assertIsDisplayed()
            composeRule.onNodeWithTag("quick_open_app").assertExists()
            composeRule.onNodeWithTag("quick_close").performClick()
        }
    }
}
