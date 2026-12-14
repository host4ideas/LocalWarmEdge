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
import android.content.Intent
import androidx.core.net.toUri

/**
 * Optional Shizuku awareness for code mode. LocalWarmEdge does not embed the Shizuku API or
 * start Shizuku: it only detects the app, opens it or its official website, and points the user
 * and coding model at the `rish` setup from Shizuku's "Use Shizuku in terminal apps" export
 * (see [CodeHarness.rishSetupCommand] and [CodeHarness.RISH_TEST_COMMAND]).
 */
class ShizukuBridge(context: Context) {
    private val appContext = context.applicationContext

    fun isInstalled(): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(CodeHarness.SHIZUKU_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun openApp(): Boolean = runCatching {
        val intent = appContext.packageManager
            .getLaunchIntentForPackage(CodeHarness.SHIZUKU_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openWebsite(): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, CodeHarness.SHIZUKU_URL.toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        true
    }.getOrDefault(false)

    /** Opens the Shizuku app when installed, otherwise its official website. */
    fun open(): Boolean = if (isInstalled() && openApp()) true else openWebsite()
}
