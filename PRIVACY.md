# Privacy Policy — LocalWarmEdge

_Last updated: December 7, 2026_

LocalWarmEdge is an offline-first Android application. It does not operate a developer server,
require an account, or collect telemetry. Optional features let **you** connect the app to services
that you choose: model downloads, skill registries, MCP servers, remote AI endpoints, and a local
network preview server.

## What stays on your device

- Chat messages and preloaded chat profiles (Room database in app-private storage)
- Selected `.litertlm` model files (app-private storage)
- Text extracted from folders you explicitly grant through Android's Storage Access Framework
- The local full-text search index (SQLite FTS5)
- Installed skill instructions, MCP tool lists, endpoint names/URLs and settings
  (non-sensitive SharedPreferences)
- Warm-state and widget status (non-sensitive SharedPreferences)
- Your optional Hugging Face, remote-AI and MCP tokens, encrypted with an Android Keystore key

None of this is sold, shared with advertisers, or used to train anything. It is sent off the device
only to destinations you configure and only when you start the matching action.

## Network access

The app declares the `INTERNET` permission for features that are **off until you enable them**:

- **Model downloads.** A request goes directly to the pinned Hugging Face URL or CDN that you start.
  The optional Hugging Face token is attached only to allow-listed Hugging Face hosts.
- **Skills.** When you install from a URL, the app fetches that URL and any skill files listed in its
  registry. The source URL is stored so you can review it.
- **MCP servers.** When you connect, refresh tools, or run `/mcp`, JSON-RPC tool requests go to the
  server URL you added. Arguments and results are sent to that server and stored locally in the chat.
- **Remote AI.** When remote mode is enabled, your prompt and the active profile's system prompt are
  sent to the OpenAI-compatible endpoint you configured. The app does not silently fall back or send
  to any other host.
- **LAN preview server.** While you run it, the app serves the folder you selected, read-only, to
  devices that can reach your phone on the same network. Stop sharing to close the socket.

No developer-operated proxy sits in the middle. The app does not include prompts, documents, chat
history or device identifiers in model-download or skill-registry requests. Third-party endpoints
you configure have their own privacy policies.

## Widgets

The home-screen widgets show warm status, pinned chat names and action shortcuts. They do not show a
chat transcript. Tapping a chat opens the app; tapping Ask or Search Docs opens the translucent
QuickOverlayActivity, where prompts and replies stay on the device.

## Automatic local orchestration

If you enable **Automatic subagents** or **Automatic model handoff** in Tools, the on-device model
may ask the app to run the secondary local model without a slash command. This happens entirely on
your device and sends no data to the developer. Device actions proposed by a handoff still require
the confirmation dialog before anything is launched. Automatic orchestration does not apply to
Remote AI mode.

## Device actions skill

The bundled **Device actions** skill turns a request into one JSON action. The app validates it
against a fixed allowlist and asks for confirmation before opening an app, URL or settings page,
sharing text, composing an email/contact/calendar draft, showing a map location, or turning the
flashlight on or off. The model never gets raw OS or shell access. Android's own UI completes
contact, email and calendar drafts.

## Coding terminal (Termux)

The optional coding terminal uses the separate Termux app to run shell commands in a project folder
you select. Commands are planned by the selected on-device model. If you add a remote AI endpoint
and no local model is selected, the task and command output are sent to that endpoint while the
agent is working. In **Ask** mode you approve each task once; in **Auto** mode the agent runs
commands in the selected folder without further prompts. Root, partition and destructive system
commands are blocked, and a Stop action cancels the task. Termux has its own permissions, storage
access and privacy policy. Disable the terminal or switch to Off at any time.

## Permissions

- `INTERNET`: optional model download, skill install, MCP, remote AI, and the local preview server.
- `CAMERA`: only to toggle the flashlight after you confirm a Device actions request.
- `com.termux.permission.RUN_COMMAND`: only when you enable the coding terminal and grant it to
  LocalWarmEdge in Android Settings; lets the app ask Termux to run an approved command.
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
