# Third-party notices

LocalWarmEdge is licensed under the Apache License, Version 2.0 (Apache-2.0).
See [LICENSE](LICENSE) and the project attribution notice in [NOTICE](NOTICE).
It depends on the following open-source and runtime components. Model weights are
**not** distributed with this app; each model has its own license on its model card.

| Component | Use | License |
| --- | --- | --- |
| [LiteRT / LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) (`com.google.ai.edge.litert`, `litertlm-android`) | On-device LLM runtime and native JNI library | Apache-2.0 |
| AndroidX / Jetpack Compose / Material 3 | UI toolkit | Apache-2.0 |
| [Glance](https://developer.android.com/jetpack/androidx/releases/glance) (`glance-appwidget`, `glance-material3`, `glance-appwidget-external-protobuf`) | Home-screen widgets | Apache-2.0; BSD-3-Clause (protobuf) |
| [Room](https://developer.android.com/training/data-storage/room) | SQLite persistence and FTS5 access | Apache-2.0 |
| [AndroidX SQLite bundled driver](https://developer.android.com/jetpack/androidx/releases/sqlite) | Bundled SQLite build that guarantees FTS5 | Apache-2.0 |
| [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) | Background indexing/downloads | Apache-2.0 |
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) | On-device PDF text extraction | Apache-2.0 |
| [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Concurrency | Apache-2.0 |
| [Kotlin](https://kotlinlang.org) | Language/runtime | Apache-2.0 |
| Material Symbols / Material Icons | UI icons | Apache-2.0 |
| [Gson](https://github.com/google/gson) | Transitive dependency of LiteRT-LM | Apache-2.0 |
| [Shizuku API/provider](https://github.com/RikkaApps/Shizuku-API) (`dev.rikka.shizuku:api`, `provider`) | Optional Shizuku permission and UserService bridge for ADB-level commands | Apache-2.0 |
| [Tink](https://github.com/google/tink) (`tink-android`, via AndroidX Security Crypto) | Encryption support | Apache-2.0 |
| [Guava](https://github.com/google/guava) (`guava`, `failureaccess`, `listenablefuture`) | Transitive dependency | Apache-2.0 |
| [Bouncy Castle](https://www.bouncycastle.org/) (`bcprov`, `bcpkix`, `bcutil` via Tink) | Cryptography provider | Bouncy Castle Licence |
| [Google Play services](https://developers.google.com/android/guides/setup) (`play-services-basement`, `play-services-tasks`, via LiteRT-LM) | Runtime dependency of LiteRT-LM | Android Software Development Kit License |
| [Google Play Core](https://developer.android.com/guide/playcore) (`ai-delivery`, `asset-delivery`, `core-common`, via LiteRT-LM) | Runtime dependency of LiteRT-LM | Play Core Software Development Kit Terms of Service |

If you redistribute a modified version, retain `LICENSE`, `NOTICE`, the copyright and
attribution notices, and comply with the licenses of any model files, fonts or assets
you add. The Google Play runtime components remain under their own Google terms.
