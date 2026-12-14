# Third-party notices

LocalWarmEdge is licensed under the GNU Affero General Public License v3.0
(AGPL-3.0-only) with an attribution additional term under section 7(b) (see
[NOTICE](NOTICE)). It depends on the following open-source projects and runtime
components. Model weights are **not** distributed with this app; each model has its
own license on its model card.

| Component | Use | License |
| --- | --- | --- |
| [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) (`com.google.ai.edge.litertlm:litertlm-android`) | On-device LLM runtime and native JNI library | Apache-2.0 |
| AndroidX / Jetpack Compose / Material 3 | UI toolkit | Apache-2.0 |
| [Glance](https://developer.android.com/jetpack/androidx/releases/glance) (`glance-appwidget`, `glance-material3`) | Home-screen widgets | Apache-2.0 |
| [Room](https://developer.android.com/training/data-storage/room) | SQLite persistence and FTS5 access | Apache-2.0 |
| [AndroidX SQLite bundled driver](https://developer.android.com/jetpack/androidx/releases/sqlite) | Bundled SQLite build that guarantees FTS5 | Apache-2.0 |
| [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) | Background indexing/downloads | Apache-2.0 |
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) | On-device PDF text extraction | Apache-2.0 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Concurrency | Apache-2.0 |
| [Kotlin](https://kotlinlang.org) | Language/runtime | Apache-2.0 |
| Material Symbols / Material Icons | UI icons | Apache-2.0 |
| [Gson](https://github.com/google/gson) | Transitive dependency of LiteRT-LM | Apache-2.0 |

If you redistribute a modified version, retain the AGPL-3.0-only license and notices
and comply with the licenses of any model files, fonts or assets you add. If you run a
modified version as a network service, the AGPL requires you to offer its corresponding
source to users.
