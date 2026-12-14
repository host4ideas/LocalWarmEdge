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
import androidx.core.net.toUri

/**
 * Optional Shizuku awareness for code mode. LocalWarmEdge does not embed the Shizuku API or
 * start Shizuku: it only detects the app, opens it or its official website, and tells the coding
 * model what ADB-level capabilities Shizuku can add once the user sets up `rish` in Termux.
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
