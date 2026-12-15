# LocalWarmEdge

**Warm-cache, on-device AI for Android. Widget tap → tokens — without the cold-start wait.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![LiteRT-LM](https://img.shields.io/badge/LiteRT--LM-0.20.1-FF8A3D)](https://github.com/google-ai-edge/LiteRT-LM)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Telemetry](https://img.shields.io/badge/telemetry-zero-4ADE80)](#privacy--zero-telemetry)

LocalWarmEdge is a clean-room, Apache-2.0 Android app that loads user-supplied **`.litertlm`** models with
[LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) and keeps the right conversation **hot in RAM**.
Instead of launching a full app and waiting for weights to load, a Glance widget opens a translucent
bottom-sheet prompt, reuses a pre-initialized engine, and streams the first token from a conversation
whose system prompt is already in the KV cache.

> Inspired by Google AI Edge Gallery, built independently as an open-source playground for warm-start
> architecture, local document RAG and home-screen AI entry points. Not affiliated with Google.

**Website:** `https://host4ideas.github.io/LocalWarmEdge/` (deploy the included `docs/` site with GitHub Pages).

---

## Why it feels instant

Most local-AI demos pay three cold costs on every launch:

1. native library + weight loading,
2. KV-cache construction for the system prompt,
3. navigating through a full app before typing.

LocalWarmEdge attacks all three:

- A **single-owner inference daemon** keeps one `Engine` and one `Conversation` alive.
- `prefillPrefaceOnInit = true` puts the chat profile's **system prompt into the KV cache** before the
  user ever taps.
- Widgets jump straight to a **translucent QuickOverlayActivity** with an auto-focused field and voice
  dictation — no full-app cold navigation.
- A user-configurable TTL (5 min / 15 min / 1 h / while charging / always) bounds RAM and battery use,
  with a silent notification and an instant **Unload RAM** action.

Cold starts are for coffee.

---

## Features

| Area | What you get |
| --- | --- |
| **Warm engine** | `AiWarmService`, a bound + started foreground service owning a single-thread executor. All LiteRT-LM creation, initialization, generation, cancellation and close calls run there. |
| **Preloaded chat profiles** | Room-backed templates with title, system prompt, model path, GPU/CPU backend, thinking-token budget, optional SAF folder, vision toggle and pin state. |
| **Optional shared chat memory** | `Settings -> Chat memory` can prefill a bounded transcript of recent messages from the user's other chats into every warm conversation. The transcript stays on-device, is capped in size, and is never added to the visible chat. |
| **KV-cache prefill** | `ConversationConfig(prefillPrefaceOnInit = true)` so the preface/system prompt is evaluated during pre-warm, not on first prompt. |
| **Two Glance widgets** | 4×1 Quick AI Bar (live warm/cold dot, Search Docs, Ask, Warm/Unload) and 4×2 Preloaded Chat Deck (up to four pinned chat shortcuts plus one Warm/Unload toggle; a chat tap opens it in the app). |
| **Quick overlay** | Bottom-sheet Compose UI with auto-focus, speech recognition, streaming tokens, reasoning channel, source count, stop and “open full app”. |
| **Subagents** | `Tools → Allow manual subagents`; `/parallel task one || task two` runs two independent one-shot local models. **Automatic subagents** lets the model choose this path without a slash command. Concurrency is 2 on 6 GB+ devices and 1 on low-RAM devices. |
| **Model handoff** | `/handoff prompt` runs the selected secondary model. **Automatic model handoff** lets the model choose it for device actions or specialized work. Built-in catalog entry `MobileActions-270M` (gated) can propose JSON device actions; only an allow-list is executable and every action requires confirmation. |
| **Skills** | Install Markdown/JSON skills or a registry index from any HTTPS URL in **Tools**. Installed skills appear in the chat `/` menu and inject their instructions for one turn. Bundled `/device-actions` and `/code-mode` skills are seeded offline. |
| **Device actions skill** | A bundled `/device-actions` skill turns one request into a confirmation-gated JSON action: open app/URL/settings, share text, flashlight, contact, email, map location or calendar draft. |
| **Coding agent & code-mode harness** | `/code task` runs a bounded multi-step coding agent on the selected on-device model, with an OpenAI-compatible endpoint as fallback. A shared `CodeHarness` prompt teaches every model the Termux workflow (fresh shells, project folder, package installs, detached servers, Android limits), preview options, and when to suggest optional [Shizuku](https://shizuku.rikka.app/) for ADB-level commands. Quick start chips in Chat and Tools prefill `/code` tasks such as small bash scripts, a static site, Python and a local web server. It executes shell commands in a Termux project folder and feeds the output back to the model. Modes: Off, Ask (one approval per task) or Auto. See [`docs/CODE-MODE.md`](docs/CODE-MODE.md). |
| **MCP** | Connect MCP servers over HTTPS using the HTTP/SSE transport (loopback HTTP is allowed for development), import tools via `tools/list`, refresh them, and call with `/mcp server tool {"json":"args"}`. stdio is intentionally unsupported on Android. |
| **Remote AI** | Enable an HTTPS OpenAI-compatible endpoint in **Tools** (loopback/emulator HTTP is allowed for testing), then Send streams from the remote server. The app is a client to the user's server, never a developer proxy. |
| **LAN preview server** | Serve the sample site or a SAF folder read-only on the local network (default port 8080) while the Tools screen is open; stop closes the socket. |
| **Local RAG** | SAF folder scanner → PDF/text extraction → paragraph-aware chunker → Room + **bundled SQLite FTS5** external-content index → top-K snippets injected into the warm conversation. |
| **Background indexing** | `DocumentIndexWorker` (WorkManager) with foreground progress, periodic refresh, stale-document cleanup and folder-prefix filtering. |
| **Keep-alive controls** | Silent low-priority FGS notification with **Unload RAM**; TTL auto-unload; “while charging” and “always warm” modes; optional boot/unlock pre-warm; warm on app/chat entry, unload on chat close and warm on input. |
| **Vision** | Attach an image to a multimodal `.litertlm` model through `Content.ImageFile`; per-profile vision toggle. |
| **Optional gated downloads** | One-tap model library using the same pinned LiteRT-LM bundles as Google AI Edge Gallery, plus direct `.litertlm` URLs from allow-listed Hugging Face HTTPS hosts. Token lives only in EncryptedSharedPreferences / Android Keystore - never in `BuildConfig`, Room, WorkManager inputs or logs. |
| **Zero telemetry** | No analytics, crash reporting, ads or account. Network features (downloads, skills, MCP, remote AI, LAN preview) are off by default and user-started. |
| **Tests** | 104 JVM unit tests for chunking, query sanitation, model storage/catalog, Gallery scanning, shared context, skill parsing, device-action validation, code-mode harness prompts, starter tasks, direct Shizuku `[[SHIZUKU]]` protocol, heredoc/fenced script parsing, `adb shell` wrapper mapping, rish setup/test verdicts, OpenAI SSE parsing, orchestration protocol, terminal safety/path mapping/result parsing (including the Error Code 2 hint), RAM limits, widget target routing, warm policy and status text; instrumented Compose/FTS5 E2E tests. |

---

## Architecture

```mermaid
flowchart LR
  W["Glance widgets<br/>4×1 Quick AI · 4×2 Chat Deck"]
  O["QuickOverlayActivity<br/>translucent bottom sheet"]
  M["MainActivity<br/>Compose Material 3"]
  C["WarmServiceClient<br/>binder + SharedFlow"]
  S["AiWarmService<br/>single-thread executor"]
  E["LiteRtEngineManager<br/>Engine + Conversation"]
  K[("KV cache<br/>prefilled system prompt")]
  R[("Room DB<br/>chats · messages · chunks")]
  F[("FTS5<br/>document_chunks_fts")]
  I["DocumentIndexWorker<br/>WorkManager"]
  D["SAF folders<br/>txt · md · csv · pdf"]

  W -->|PendingIntent| O
  M --> C
  O --> C
  C <-->|local binder| S
  S --> E
  E <--> K
  S --> R
  R --- F
  D --> I
  I --> R
  E -->|streaming Flow| S
  S -->|WarmEvent tokens| C
```

```text
┌────────────────────┐      binder / SharedFlow      ┌─────────────────────────────┐
│ MainActivity        │ ───────────────────────────▶ │ AiWarmService               │
│ QuickOverlayActivity│ ◀─────────────────────────── │ single-thread executor      │
└─────────┬──────────┘                               │  ├─ LiteRtEngineManager     │
          │ Glance PendingIntent                     │  │   ├─ Engine (hot)       │
          ▼                                          │  │   └─ Conversation       │
┌────────────────────┐                               │  │       + prefilled KV    │
│ Home-screen widgets │                               │  ├─ Room (chat/RAG)         │
└────────────────────┘                               │  └─ FTS5 retriever          │
                                                     └─────────────────────────────┘
                                                                 ▲
                                         SAF folders ── WorkManager DocumentIndexWorker
```

### Warm path, end to end

1. A profile is pinned to a widget. Its model is resolved from app-private storage (or the active model).
2. The widget launches `QuickOverlayActivity` (or a PREWARM/UNLOAD trampoline mode).
3. `WarmServiceClient` starts/binds `AiWarmService`; the service posts a silent foreground notification.
4. `LiteRtEngineManager.prewarm()` runs on the single executor: `Engine(config).initialize()` then
   `createConversation(ConversationConfig(systemInstruction, prefillPrefaceOnInit = true, …))`.
5. On send, optional RAG retrieval prepends top-K FTS5 snippets, then `sendMessageAsync(contents)`
   streams deltas from the already-warm conversation.
6. Tokens are broadcast as cumulative `WarmEvent.Token` events (drop-safe) and persisted to Room.
7. The TTL timer unloads the engine, removes the notification and updates both widgets.

### Why a single executor

LiteRT-LM holds native handles. Mixing engine creation, generation, cancellation and close across
threads is a crash recipe. `AiWarmService` creates exactly one
`Executors.newSingleThreadExecutor()` and passes it to `LiteRtEngineManager`. The manager wraps it in
a coroutine dispatcher and routes **every** native call there. Each `Engine` / `Conversation` has an
`AtomicBoolean` close guard, so overlapping unload/TTL/error paths can never double-close.

---

## Project structure

```
LocalWarmEdge/
├── docs/                              # static GitHub Pages site + privacy page
├── gradle/libs.versions.toml          # pinned versions
├── app/src/main/java/io/github/host4ideas/localwarmedge/
│   ├── AppContainer.kt                # manual DI
│   ├── LocalWarmEdgeApp.kt            # process init, unlock receiver
│   ├── MainActivity.kt
│   ├── core/                          # settings, tokens, models, code harness, Termux/Shizuku bridges
│   ├── data/db/                       # Room entities, DAOs, FTS5 schema
│   ├── data/repository/               # chat, profiles, documents
│   ├── engine/LiteRtEngineManager.kt  # thread-safe Engine/Conversation owner
│   ├── rag/                           # chunker, PDF extractor, indexer, worker, retriever
│   ├── service/AiWarmService.kt       # warm daemon, TTL, notification, binder
│   ├── service/WarmServiceClient.kt
│   ├── widget/                        # Glance 4×1 + 4×2 widgets, targets, intents, updater
│   └── ui/                            # Compose screens, quick overlay, ViewModels, theme
├── app/src/test/                      # JVM unit tests
├── app/src/androidTest/               # Compose E2E + FTS5 E2E
├── app/src/main/res/xml/              # widget providers, network security config
├── store-assets/                      # Ready 512px icon + 1024x500 feature graphic
└── docs/PLAY_STORE.md                 # Publishing checklist
```

---

## Supported `.litertlm` models

LocalWarmEdge does **not** ship model weights. The Models tab offers a one-tap library of pinned
LiteRT-LM bundles (the same files used by Google AI Edge Gallery), plus a normal file import for any
compatible bundle:

- Qwen 2.5 1.5B Instruct - Apache-2.0, no Hugging Face account
- DeepSeek-R1 Distill Qwen 1.5B - MIT, no account
- Gemma 4 E2B / E4B - Apache-2.0, no account
- CCORE Web Coder 4B - Apache-2.0, no account; single-file React/HTML coding, 16K context, 12 GB+ RAM
- Gemma 3 1B IT - Gemma Terms, free Hugging Face token required
- Gemma 3n E2B / E4B - Gemma Terms, manual Hugging Face approval required
- Any other LiteRT-LM compatible `.litertlm` bundle you import yourself

Converting a custom Hugging Face/PyTorch model to `.litertlm` needs a computer; the Android app is
the runtime/import target. Use [LiteRT-LM Forge](https://github.com/host4ideas/litertlm-forge) for the
packaged CLI/Docker conversion workflow. See also
[`docs/MODEL-CREATION.md`](docs/MODEL-CREATION.md) for the conversion pipeline, Android feasibility
limits and the desktop Model Forge background.

The catalog pins each file to a commit hash and builds the download URL locally; nothing is fetched
from a mutable "latest" tag. Gated models reuse the encrypted Hugging Face token from Settings, and
you must also accept the model license on Hugging Face.

Google AI Edge Gallery keeps its downloads in its own app-specific folder. Android 11+ blocks other
apps from reading that folder, so **Models -> Google AI Edge Gallery** scans it only where the OS
allows and otherwise offers the same catalog entries or a SAF import. If you copy a Gallery model to
`Download` with a computer or a file manager, **Import a .litertlm file** picks it up.

Guidance:

- **64-bit only.** LiteRT-LM 0.20.x ships `arm64-v8a` and `x86_64` native libraries. The Gradle config
  filters ABIs accordingly.
- **RAM matters.** A 1B model needs roughly several GB of headroom depending on KV cache size and
  backend. Start with a small model on 6–8 GB phones.
- **Vision** requires a multimodal bundle and the per-chat “Vision model” toggle. Gemma 3n vision is
  configured to use the GPU vision backend.
- **Thinking** is enabled by a per-profile token budget. `0` disables the reasoning channel.
- Model metadata/chat templates come from the `.litertlm` file; LocalWarmEdge does not hardcode a
  template.

Model files are copied to `filesDir/models` and are excluded from git, backup and any upload.

---

## Build & install

### Requirements

- Android Studio (a recent version with AGP 8.13 support) or command-line SDK
- **JDK 17**
- **Android SDK 36** (compile/target SDK 36, min SDK 26)
- A 64-bit Android 8.0+ device or emulator (`arm64-v8a` / `x86_64`)

### Command line

```bash
git clone https://github.com/host4ideas/LocalWarmEdge.git
cd LocalWarmEdge

# Debug APK
./gradlew :app:assembleDebug

# Unit tests
./gradlew testDebugUnitTest

# Instrumented E2E (device/emulator required; do not run on a production daily driver)
./gradlew connectedDebugAndroidTest

# Install on a connected device
./gradlew :app:installDebug
```

The debug build uses the application id suffix `.debug`; release builds use
`ai.host4ideas.localwarmedge`. (The Kotlin namespace remains
`io.github.host4ideas.localwarmedge`; Android application ID and code namespace are independent.)

> **Build note:** AGP 8.13's bundled R8 prints non-fatal “error parsing Kotlin metadata” warnings
> while shrinking Kotlin 2.4 classes. The build still succeeds. Keep AGP/R8 and Kotlin paired when
> upgrading; the test and release builds in this repository are green with this pinned set.

### Release signing

Release signing credentials live in **Azure Key Vault** (resource group `localwarmedge-signing-rg`,
vault `localwarmedge-signing-kv`):

| Secret | Content |
| --- | --- |
| `localwarmedge-upload-keystore` | Base64-encoded upload keystore (JKS) |
| `localwarmedge-upload-password` | Keystore and key password |
| `localwarmedge-upload-alias` | Key alias (`localwarmedge-upload`) |

Sign in with `az login` (or provide `AZURE_TENANT_ID` / `AZURE_CLIENT_ID` /
`AZURE_CLIENT_SECRET` for a service principal) and build with:

```powershell
.\scripts\build-release-azure.ps1
# or pass Gradle tasks explicitly:
.\scripts\build-release-azure.ps1 testDebugUnitTest bundleRelease assembleRelease
```

The script reads the three secrets with `az keyvault secret show`, decodes the keystore into
`%USERPROFILE%\.localwarmedge\azure\localwarmedge-upload.jks`, exports the
`LWE_KEYSTORE_PATH` / `LWE_KEYSTORE_PASSWORD` / `LWE_KEY_ALIAS` / `LWE_KEY_PASSWORD` variables for
that Gradle process and runs Gradle. `keystore.properties` only holds the non-secret
`azureKeyVault=<name>` pointer.

The legacy local fallback still works without Azure: copy `keystore.properties.example` to
`keystore.properties` (git-ignored), point `storeFile` at a keystore **outside the repository** and
fill in `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew :app:bundleRelease`.
Without any signing configuration the AAB is unsigned, which is fine for local verification but
cannot be uploaded to Play. See [docs/PLAY_STORE.md](docs/PLAY_STORE.md) for the full signing/upload
flow.

### First run

1. Open **Models** and tap **Download** on a recommended model, or use **Import .litertlm** to pick
   a file you already have (copied into private storage).
2. Select it as the active model.
3. Open **Chats** and edit a preloaded profile: choose model/backend, thinking budget, optional
   document folder, vision and pin state.
4. Tap the warm pill in the top bar or the **Warm** button on the 4×1 widget.
5. Long-press the home screen → Widgets → LocalWarmEdge, then add:
   - **Quick AI Bar (4×1)** — status dot, Search Docs, Ask, Warm/Unload.
   - **Preloaded Chat Deck (4×2)** — up to four pinned chat shortcuts plus one **Warm/Unload**
     toggle; tapping a chat opens the app with that profile selected.
   - The former 4×4 chat transcript widget was removed in 3.5.0; the deck and Quick AI Bar replace it.
6. Optional: open **Tools** to enable manual or automatic subagents/handoffs, configure the coding
   terminal, pick a secondary model, install skills, connect an MCP server, add a remote AI endpoint
   or start the LAN preview server.
7. Optional: grant notification permission in **Settings** so the keep-alive notification and
   **Unload RAM** action are visible.
8. Optional: add a global document folder in **Settings** and press **Reindex now**, or bind a folder
   per chat.
9. Optional: enable **Settings → Chat memory → Share history across chats**. New warm conversations
   then start with a size-capped transcript of recent messages from your other chats. The transcript
   is prefilled into the system prompt and never leaves the device.

### Slash commands

| Command | What it does |
| --- | --- |
| `/parallel task one || task two` | Runs both tasks on the secondary local model and posts a two-branch answer. Needs **Allow manual subagents**. |
| `/handoff prompt` | Runs one prompt on the secondary model; JSON device actions are parsed and require confirmation. Needs **Allow model handoffs**. |
| `/skill <id> prompt` | Injects one installed skill's instructions into the next local prompt. Typing `/` lists installed skills. |
| `/device-actions request` | Uses the bundled Device actions skill to produce one safe action. The app validates it and asks for confirmation. |
| `/code-mode task` | Uses the bundled Android code-mode skill in normal chat to plan a Termux/Shizuku workflow without running commands. |
| `/code task` | Runs the multi-step coding agent in the selected Termux project. Uses the selected on-device model when available, otherwise a remote AI endpoint. Needs terminal mode Ask or Auto. |
| `/mcp server tool {"key":"value"}` | Calls an imported MCP tool and posts its result in the chat. |
| `/remote prompt` | Sends one prompt to the configured remote endpoint even if remote mode is off. |

### Termux coding terminal

#### Configure Termux to run commands (one-time setup)

1. **Download and install the latest Termux release** from
   [GitHub releases](https://github.com/termux/termux-app/releases) or
   [F-Droid](https://f-droid.org/packages/com.termux/). Do not use the Google Play Store build: it
   is outdated and does not provide the `RUN_COMMAND` API LocalWarmEdge needs. Open Termux once.
2. **Allow restricted settings for Termux** (Android 13+ / sideloaded builds): Android Settings →
   Apps → Termux → ⋮ (menu) → **Allow restricted settings**. Some OEMs place this in the Termux
   app-info menu.
3. **Grant LocalWarmEdge the Termux command permission**: Android Settings → Apps →
   LocalWarmEdge → **App permissions** (or **Permissions**) → **Additional permissions** →
   **Run commands in Termux environment** → **Allow**. Some phones call this *Other permissions*.
   You can also use **Grant permission** or **App settings** in **Tools → Coding terminal**.
   This permission belongs to LocalWarmEdge, not Termux.
4. **Enable external apps in Termux**: in **Tools → Coding terminal** tap **Copy Termux setup**
   and paste the command into Termux once. It runs:

   ```bash
   mkdir -p ~/.termux && sed -i '/^allow-external-apps[[:space:]]*=/d' ~/.termux/termux.properties 2>/dev/null; echo 'allow-external-apps=true' >> ~/.termux/termux.properties && termux-reload-settings && termux-setup-storage
   ```

   This sets `allow-external-apps=true` in `~/.termux/termux.properties` (replacing any old value),
   reloads Termux settings and requests shared-storage access so Termux can open project folders
   such as `/storage/emulated/0/Documents/Termux_AI`. Approve the storage permission dialog if it
   appears.
5. In **Tools → Coding terminal**, tap **Test**. A working setup returns `Terminal OK: ...` with
   `LWE_TERMUX_OK`. Then choose **Ask** or **Auto**, select a Termux project folder, and use
   `/code <task>` in Chat. A remote endpoint is only used when no local model is selected.

Ask mode shows one approval per task; Auto mode runs the agent's commands in the selected project
without further prompts. Root, partition and destructive system commands remain blocked. The warm
chat model is unloaded while the local coding agent works, so only one model copy is in RAM. Termux
returns stdout, stderr, the exit code and setup errors through the `RUN_COMMAND` PendingIntent.

#### Troubleshooting Termux setup

**`RunCommandService requires allow-external-apps property to be set to true in
~/.termux/termux.properties` / Error Code 2** — the Termux side is not configured yet. In Termux run
the **Copy Termux setup** command from step 4 above, then tap **Test** again. The same command is
shown as a visible copyable **“Termux fix for Error Code 2 (allow-external-apps)”** note in
**Tools → Coding terminal**. If it still fails, restart Termux (close its sessions or force-stop
it), open Termux once, and tap **Test** again. LocalWarmEdge maps this Termux error to a short
actionable hint instead of the long diagnostic report, and shows the last Test result in
**Tools → Coding terminal**.

**The "Run commands in Termux environment" permission does not exist in Android Settings:**

- Use the right Termux build: the Play Store Termux is unmaintained and lacks the `RUN_COMMAND`
  permission/service. Install the latest GitHub or F-Droid release.
- Look under **LocalWarmEdge**, not Termux: Settings → Apps → LocalWarmEdge → App permissions →
  Additional permissions (or *Other permissions*). Allow restricted settings for Termux first if
  Android hides or blocks the grant.
- If Termux was installed after LocalWarmEdge, Android may not register the permission until you
  reinstall/update LocalWarmEdge or reboot the phone.
- Use **Tools → Coding terminal → Grant permission** (system dialog) or **App settings** (opens
  LocalWarmEdge's app details).
- Grant it directly with ADB or Shizuku:
  `pm grant ai.host4ideas.localwarmedge com.termux.permission.RUN_COMMAND` — from a PC as
  `adb shell pm grant ...`, or on-device in Termux through Shizuku as `rish -c 'pm grant ...'`. The
  exact command for the installed build (including `.debug`) is shown with a **Copy** button in
  Tools → Coding terminal.

**Test still fails or the project folder is not accessible** — run `termux-setup-storage` in
Termux (included in the setup command) and approve the storage permission, then reselect a folder
on primary storage such as `Documents/Termux_AI`.

#### Code-mode harness

Both the on-device and remote coding agents get their instructions from `CodeHarness`, a shared
framework prompt built for Android. It tells the model to:

- execute commands itself: reply with `[[RUN]] <command>` in the selected project folder (or use a
  heredoc / fenced block to create a script) and never claim it cannot run commands; every command
  gets a fresh Termux bash shell, with a 6-command limit and a short timeout;
- map "use adb" and ADB-level requests (`pm`, `am`, `settings`, `cmd`, `appops`, APK installs,
  permission grants) to `[[SHIZUKU]] <command>` without an `adb shell` prefix when Shizuku is
  authorized (Termux has no `adb` binary; the app also strips an accidental `adb shell` prefix);
- check tools first (`command -v`), install missing Termux packages with `pkg install -y <name>`,
  use non-interactive commands and stay inside the project folder;
- start web servers detached (`nohup ... &`), verify them with `curl`, use high ports, and prefer
  the built-in read-only LAN preview server (**Tools → Local web server**) for static sites;
- respect the `TerminalSafety` block list (`sudo`/`su`, `pm uninstall`, block-device writes,
  `mkfs`, `reboot`, `mount`, `rm -rf /`).

On-device models receive a compact version of the same contract to protect their context window.
**Quick start chips** in Chat (above the input bar) and in Tools → Coding terminal prefill `/code`
with six starter tasks: three small bash scripts (greeting script, file sorter, word count), a
static site, a Python todo list and a tiny background web server. See
[`docs/CODE-MODE.md`](docs/CODE-MODE.md) for the full harness design and extension notes.

#### Optional Shizuku for advanced Android commands

Termux cannot install APKs into Android, grant permissions, or run `pm`, `am`, `settings` or `cmd`
as the ADB shell user. For those tasks the harness tells the model to suggest
**[Shizuku](https://shizuku.rikka.app/)** instead of trying `su`/`sudo`. Shizuku is optional and
user-managed: LocalWarmEdge detects whether it is installed/running/authorized, shows its
capabilities and link, and never installs, starts or silently drives it.

**Direct Shizuku integration (recommended, like Canta).** LocalWarmEdge declares Shizuku's provider
and ships a small Shizuku `UserService`, so the coding agent can execute privileged commands
directly as the ADB shell user without Termux `rish`:

1. Install Shizuku and start its service (wireless debugging on Android 11+, ADB from a PC, or root).
2. In **Tools → Coding terminal → Shizuku (optional)** tap **Grant Shizuku access**.
3. Approve LocalWarmEdge in Shizuku (**Authorized apps** / **App management**).
4. Tap **Test Shizuku**; success shows `uid=2000(shell)` (or `uid=0` if Shizuku runs as root).
5. `/code` can now emit `[[SHIZUKU]] <command>` for `pm install`, `pm grant`, `appops`, `am`,
   `settings`, `cmd`, `dumpsys` and similar ADB-level commands. `TerminalSafety` still blocks
   `su`/`sudo`, `pm uninstall`, `reboot`, `mount`, `mkfs`, block-device writes and `rm -rf /`.

**Optional Termux `rish` fallback.** If you want `rish -c '<command>'` inside Termux as well:

1. Disable battery optimization (**No restrictions**) for both Shizuku and Termux — required on
   Xiaomi/HyperOS/MIUI so Termux ↔ Shizuku binder calls do not time out.
2. Android's folder picker cannot export into the **Download** folder itself. First create a
   subfolder such as `Download/Shizuku` (Files app, or `mkdir -p ~/storage/shared/Download/Shizuku`
   in Termux). Then in Shizuku open **Use Shizuku in terminal apps → Export files** and export
   `rish` and `rish_shizuku.dex` into `Download/Shizuku`.
3. In **Tools → Coding terminal → Shizuku (optional)** tap **Copy** on the rish setup command and
   paste it into Termux:

   ```bash
   rm -f "$PREFIX/bin/rish" "$PREFIX/bin/rish_shizuku.dex" && cp "$HOME/storage/shared/Download/Shizuku/rish" "$HOME/storage/shared/Download/Shizuku/rish_shizuku.dex" "$PREFIX/bin/" && sed -i 's/PKG/com.termux/g' "$PREFIX/bin/rish" && sed -i '1a export MANAGER_APPLICATION_ID="${MANAGER_APPLICATION_ID:-moe.shizuku.privileged.api}"' "$PREFIX/bin/rish" && chmod 700 "$PREFIX/bin/rish" && chmod 400 "$PREFIX/bin/rish_shizuku.dex" && hash -r && rish -c 'id'
   ```

   The command expects `$HOME/storage/shared/Download/Shizuku`; if you exported into another folder,
   change both source paths in the command. The `rm -f` avoids `Permission denied` when an old
   read-only `rish_shizuku.dex` already exists; the `sed` lines replace `PKG` with `com.termux` and
   add the `MANAGER_APPLICATION_ID` fallback for stealth-mode Shizuku. `chmod 400` is required for
   DEX files on Android 14+.
4. Approve Shizuku's permission prompt for Termux (**Allow all the time**). Success prints
   `uid=2000(shell)`.
5. Tap **Test rish** in Tools to verify again from the app.

rish troubleshooting: `Request timeout` / `MANAGER_APPLICATION_ID` means background binder calls were
blocked or Shizuku is running in stealth mode — disable battery optimization for Termux and Shizuku,
keep Shizuku running, and set `MANAGER_APPLICATION_ID` to Shizuku's actual package name (default
`moe.shizuku.privileged.api`). `RISH_APPLICATION_ID` errors mean `PKG` was not replaced; re-run Copy
rish setup. `Permission denied` on copy means the destination `rish_shizuku.dex` is read-only; the
updated setup command removes it first. `rish` must be on PATH, both files must stay together, and
`rish` starts in `/` with `/system/bin/sh` without Termux's PATH, so use absolute paths.

Shizuku adds ADB-level access, not root: install APKs with `pm install`, manage permissions with
`pm grant`/`appops`, control and inspect apps with `am`/`dumpsys`/`cmd`, and change some settings
with `settings put`. It cannot read other apps' private data or modify system partitions, must be
restarted after reboot on non-rooted phones, and LocalWarmEdge still blocks `pm uninstall`, `reboot`,
`mount` and other destructive commands.

### Backend tips

- **GPU** gives the lowest latency when the device/driver supports LiteRT GPU delegation.
- **CPU** is the compatibility path and can be surprisingly good for 270M–1B models with 2–6 threads.
- If initialization fails, switch the profile to CPU, choose a smaller bundle, or lower the thinking
  budget. The error appears in the notification and the in-app warm pill.

---

## Local document RAG

- Scans only folders granted through `OpenDocumentTree` (SAF). No `MANAGE_EXTERNAL_STORAGE`.
- Supported text: `.txt`, `.md`, `.markdown`, `.csv`, `.tsv`, `.log`, plus other `text/*` documents.
- PDFs are text-extracted on-device with PDFBox; encrypted PDFs and files above the size cap are
  skipped safely.
- Chunks are paragraph-aware, ~1,400 chars with ~180-char overlap, capped at 500 docs / 30 MB per doc.
- Content lives in Room (`document_chunks`). An external-content **FTS5** table is maintained by
  triggers; retrieval uses `bm25()` ranking and `snippet()` markers.
- The app ships the official AndroidX `sqlite-bundled` driver, so FTS5 is present even on devices
  whose platform SQLite omits the module. A defensive `LIKE` path remains for abnormal database
  states.
- `DocumentIndexWorker` runs in the background and cleans chunks for deleted files.
- Search scope: a chat's bound folder wins; otherwise the global folder; otherwise all indexed docs.

---

## Privacy & zero telemetry

- **No analytics, no crash SDK, no ads, no accounts and no developer-operated server.**
- Chat text, prompts, document text, embeddings/chunks, extension metadata and settings stay in
  app-private storage by default.
- Android backup is disabled (`allowBackup=false`), so chats/models/documents are not uploaded to
  Google backup.
- `INTERNET` is used only for features the user starts: model downloads, HTTPS skill installs, MCP
  calls, remote AI and the LAN preview server. Remote AI prompts go only to the endpoint the user
  configured; there is no silent fallback to another host.
- The optional Hugging Face, remote-AI and MCP tokens are stored with `EncryptedSharedPreferences` +
  Android Keystore and are never logged or persisted in WorkManager input data.
- The coding terminal runs commands only in a project folder the user selects. Termux is a separate
  app; its own permissions and privacy policy apply. Auto mode is opt-in and can be switched to Ask
  or Off at any time.
- Home-screen widgets show only warm status, chat names and pinned shortcuts; they no longer show a
  chat transcript. Opening a widget shortcut uses the translucent overlay, whose chats stay on the
  device.
- See [PRIVACY.md](PRIVACY.md) for the store-ready privacy policy.

### Security guidelines for contributors

- Never commit API keys, HF tokens, signing files, keystore passwords, `local.properties`, device IDs,
  personal paths or real user documents.
- Never add `.litertlm`, `.task`, `.bin` or `.gguf` files to git. The `.gitignore` blocks them, but do
  not rely on it alone.
- Do not add telemetry or hidden network calls. Any network permission/use must be reviewable and
  user-initiated.
- Keep the single-executor and safe-close invariants intact.
- Treat SAF content as untrusted: no path traversal, no execution, bounded sizes, no logging of text.
- Use release signing via CI secrets/local keystore only; never hardcode a signing password.

---

## Testing

### JVM unit tests

```bash
./gradlew testDebugUnitTest
```

- `TextChunkerTest` — paragraph boundaries, overlap, bounds, Unicode, invalid args.
- `FtsQueryTest` — FTS5 MATCH injection sanitization, stop words, term limits, deduplication.
- `ModelStorageTest` — filename sanitization, path traversal, size formatting, Hugging Face URL
  allow-list and extension checks.

### Instrumented E2E tests

```bash
./gradlew connectedDebugAndroidTest
```

- `MainFlowE2ETest` — launches the real Compose app, creates a preloaded chat through the modal editor,
  navigates all tabs, verifies the no-model CTA, and checks settings persist across Activity recreation.
- `QuickOverlayE2ETest` — launches the widget overlay Activity with a profile and verifies the focused
  prompt/close flow.
- `DocumentSearchE2ETest` — runs the real Room + bundled SQLite FTS5 pipeline in memory, including
  external-content triggers, `bm25()` retrieval and folder-prefix filtering. The bundled driver makes
  this deterministic across devices and emulators.

Full inference E2E requires a user-supplied `.litertlm` model (weights are intentionally never
committed). With a model installed, run the unit/E2E suites and manually exercise a widget → overlay →
streaming turn on a physical device; CI does not download multi-GB weights.

---

## Website (GitHub Pages)

The repo includes a dependency-free static landing page in [`docs/`](docs/index.html):

- `docs/index.html` — hero, interactive phone mockup, features, architecture, privacy, model guide.
- `docs/styles.css` — responsive dark/orange visual system.
- `docs/privacy.html` — public privacy policy URL for the Play Store listing.
- `.github/workflows/pages.yml` — deploys `docs/` to GitHub Pages on every push to `main`.

### One-time Pages setup (required)

1. Push the repository to GitHub.
2. Open **Settings → Pages**.
3. Under **Build and deployment → Source**, choose **GitHub Actions** and save/enable it.
4. Then push to `main` (or run **Actions → Deploy website to GitHub Pages → Run workflow**).

The workflow intentionally does **not** call `configure-pages` with `enablement: true`: a
`GITHUB_TOKEN` cannot create a Pages site on accounts/organizations where that API is restricted.
That restriction is what produces `Resource not accessible by integration` or
`Get Pages site failed: Not Found`. Enabling Pages once in the repository settings avoids it.

If your organization blocks GitHub Actions Pages deployment entirely, use the no-workflow fallback:
**Settings → Pages → Deploy from a branch → `main` / `docs`**. The site is a plain static directory.

The site will be available at `https://host4ideas.github.io/LocalWarmEdge/`.

---

## Publishing to Google Play

A full click-by-click checklist lives in [`docs/PLAY_STORE.md`](docs/PLAY_STORE.md), covering signing,
AAB builds, store listing, Data safety, foreground-service declarations, testing tracks and staged
rollout. Key facts:

- Release application id: `ai.host4ideas.localwarmedge`
- Build a signed bundle with `./gradlew bundleRelease`
- Never commit upload keystores or passwords
- The developer collects no data; complete the Data safety form with the optional user-configured
  remote AI/MCP transfers described in `docs/PLAY_STORE.md`
- Declare the `specialUse`/`dataSync` foreground services and their user-visible purpose
- Provide the GitHub Pages privacy policy URL

---

## Roadmap

The 3.5 feature set - the two-widget layout, collapsible reasoning and warm-lifecycle settings - is
implemented and tracked with acceptance criteria, scope decisions and verification evidence in
[`docs/PLAN-3.0.md`](docs/PLAN-3.0.md). Deferred items are listed there for later releases.

---

## Support

LocalWarmEdge is free and open source. If it saves you time, you can
[donate via PayPal](https://www.paypal.me/felixmartinezmb).

## License

Licensed under the **Apache License, Version 2.0 (Apache-2.0)**. See [LICENSE](LICENSE),
[NOTICE](NOTICE) and the [license-change notice](LICENSE-CHANGE.md).

Redistributions and modified versions must retain the `LICENSE`, copyright notices and the
`NOTICE` attribution notice:

**LocalWarmEdge by host4ideas — https://github.com/host4ideas/LocalWarmEdge**

The current source tree and future releases are Apache-2.0. Releases **3.4.1–3.6.0** remain
available under AGPL-3.0-only and releases before **3.4.1** remain available under Apache-2.0, as
published; those earlier grants cannot be revoked. Model weights have their own licenses — check
each model card before shipping. Third-party components are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Acknowledgements

- [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) for the on-device inference runtime.
- AndroidX, Jetpack Compose, Glance, Room, WorkManager and PDFBox-Android.
- The Android on-device AI community for demonstrating what local-first assistants can be.

This project is independent and is not affiliated with or endorsed by Google.
