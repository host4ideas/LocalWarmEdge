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
