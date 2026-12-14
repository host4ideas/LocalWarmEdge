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
