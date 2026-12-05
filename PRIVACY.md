# Privacy Policy — LocalWarmEdge

_Last updated: December 5, 2026_

LocalWarmEdge is an offline-first Android application. It does not operate a server, require an
account, or collect telemetry.

## What stays on your device

- Chat messages and preloaded chat profiles (Room database in app-private storage)
- Selected `.litertlm` model files (app-private storage)
- Text extracted from folders you explicitly grant through Android's Storage Access Framework
- The local full-text search index (SQLite FTS5)
- Warm-state and widget status (non-sensitive SharedPreferences)
- Your optional Hugging Face token, encrypted with an Android Keystore key

None of this is uploaded, sold, shared with advertisers, or used to train anything.

## Network access

The app declares the `INTERNET` permission solely to download a model file that **you** explicitly
request from a Hugging Face URL. The request goes directly to Hugging Face / its CDN. The optional
token is attached only to Hugging Face hosts. No prompts, documents, chat history or device
identifiers are included. If you never use the download button, the app makes no network requests.

## Permissions

- `INTERNET`: optional model download.
- `POST_NOTIFICATIONS`: visible keep-alive notification with the "Unload RAM" action.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` / `FOREGROUND_SERVICE_SPECIAL_USE`: hold a
  user-selected model hot in RAM and index local folders.
- `RECEIVE_BOOT_COMPLETED`: optional pre-warm toggle.
- `WAKE_LOCK`: lets WorkManager finish local indexing.

The app does not request contacts, location, camera, microphone recording, phone state, or
all-files access. Voice dictation delegates to the user's installed Android speech recognizer when
the user taps the microphone; that separate recognizer service may have its own network/processing
policy and is not operated by LocalWarmEdge.

## Backup

Android backup is disabled for LocalWarmEdge (`android:allowBackup="false"`), so model files,
chats and documents are not uploaded to Google's backup service.

## Children

The app is a general-purpose local AI tool and is not directed at children under 13.

## Contact

Open a private security report or a public issue at
`https://github.com/host4ideas/LocalWarmEdge`.
