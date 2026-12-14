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
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.host4ideas.localwarmedge.ui.MainScreen
import io.github.host4ideas.localwarmedge.ui.MainViewModel
import io.github.host4ideas.localwarmedge.ui.theme.LocalWarmEdgeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application as LocalWarmEdgeApp)
    }

    private val warmClient get() = (application as LocalWarmEdgeApp).container.warmClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LocalWarmEdgeTheme {
                MainScreen(viewModel)
            }
        }
        handleChatIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleChatIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        warmClient.connect()
        viewModel.onAppEntered()
    }

    override fun onStop() {
        warmClient.disconnect()
        super.onStop()
    }

    private fun handleChatIntent(intent: Intent?) {
        val chatId = intent?.getLongExtra(EXTRA_CHAT_ID, -1L) ?: return
        if (chatId > 0L) viewModel.selectProfile(chatId)
        intent.removeExtra(EXTRA_CHAT_ID)
    }

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
    }
}
