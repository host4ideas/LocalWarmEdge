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

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.host4ideas.localwarmedge.core.WarmTtl
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-app E2E flow: launch the Compose UI, create a preloaded chat through the bottom sheet,
 * navigate every tab, and verify settings survive Activity recreation.
 *
 * Inference itself needs a user-supplied .litertlm model, so model-dependent assertions use the
 * visible no-model state. The full warm pipeline is covered by the engine and service code paths
 * plus [DocumentSearchE2ETest] for the real SQLite/FTS5 index.
 */
@RunWith(AndroidJUnit4::class)
class MainFlowE2ETest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val app: LocalWarmEdgeApp
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun prepareDeterministicState() {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching {
                InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                    app.packageName,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            }
        }
        // The E2E suite must not depend on a model left over from a manual debug install.
        app.container.settings.setActiveModelPath(null)
    }

    @After
    fun cleanUp() = runBlocking {
        app.container.preloadedChatRepository.getAll()
            .filter { it.title.startsWith(E2E_PREFIX) }
            .forEach { profile ->
                app.container.chatRepository.clear(profile.id)
                app.container.preloadedChatRepository.delete(profile.id)
            }
        app.container.settings.setWarmTtl(WarmTtl.FIFTEEN_MINUTES)
        app.container.settings.setPrewarmOnUnlock(false)
        app.container.settings.setPrewarmOnBoot(false)
        app.container.settings.setShareChatHistory(false)
    }

    @Test
    fun createPreloadedChatAndSeeItInTheEditorList() {
        composeRule.onNodeWithTag("main_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_chats").performClick()
        composeRule.onNodeWithTag("profiles_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("add_profile_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodes(hasTestTag("profile_title"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val title = "$E2E_PREFIX ${System.currentTimeMillis()}"
        composeRule.onNodeWithTag("profile_title").performTextReplacement(title)
        composeRule.onNodeWithTag("profile_prompt").performTextReplacement(
            "Reply with one short sentence and cite local documents when available.",
        )
        composeRule.onNodeWithTag("profile_save").performScrollTo().performClick()
        composeRule.waitUntil(7_000) {
            composeRule.onAllNodes(hasTestTag("profile_save"))
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("profiles_list")
            .performScrollToNode(androidx.compose.ui.test.hasText(title))
        composeRule.onAllNodes(androidx.compose.ui.test.hasText(title))
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun settingsPersistAcrossActivityRecreation() {
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ttl_ONE_HOUR").performClick()
        composeRule.onNodeWithTag("ttl_ONE_HOUR").assertIsSelected()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ttl_ONE_HOUR").assertIsSelected()
    }

    @Test
    fun sharedChatHistorySettingPersists() {
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("share_chat_history_switch"))
        composeRule.onNodeWithTag("share_chat_history_switch")
            .assertIsOff()
        composeRule.onNodeWithTag("share_chat_history_switch").performClick()
        composeRule.onNodeWithTag("share_chat_history_switch").assertIsOn()

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_settings").performClick()
        composeRule.onNodeWithTag("settings_screen")
            .performScrollToNode(hasTestTag("share_chat_history_switch"))
        composeRule.onNodeWithTag("share_chat_history_switch")
            .assertIsOn()
    }

    @Test
    fun coldStartShowsImportCtaAndModelsTab() {
        composeRule.onNodeWithTag("no_model_cta").assertIsDisplayed()
        composeRule.onNodeWithTag("no_model_cta").performClick()
        composeRule.onNodeWithTag("models_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("import_model_button").assertIsDisplayed()
        composeRule.onNodeWithTag("models_screen")
            .performScrollToNode(hasTestTag("download_url"))
        composeRule.onNodeWithTag("download_url").assertIsDisplayed()
    }

    private companion object {
        const val E2E_PREFIX = "E2E -"
    }
}
