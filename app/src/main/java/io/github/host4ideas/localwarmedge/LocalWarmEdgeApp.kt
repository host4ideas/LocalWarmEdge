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
package io.github.host4ideas.localwarmedge

import android.app.Application
import io.github.host4ideas.localwarmedge.service.UnlockPrewarmController
import io.github.host4ideas.localwarmedge.service.WarmStatusStore
import io.github.host4ideas.localwarmedge.widget.WidgetUpdater

class LocalWarmEdgeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // A persisted READY state cannot survive process death. Reset before the service client
        // or widgets read it.
        WarmStatusStore(this).resetForNewProcess()
        container = AppContainer(this)
        WidgetUpdater.updateAsync(this)
        container.start()
        UnlockPrewarmController.register(this)
    }
}
