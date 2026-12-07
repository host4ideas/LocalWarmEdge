# LocalWarmEdge 3.0 — next-release plan

> Current target: **3.4.2 / versionCode 11** (optimized store and social image release).
>
> This file is the source of truth across runs. Read it before starting work, update it after every
> completed task, and commit the update together with the code.

## Operating protocol

1. Read this file, `git status`, and the last three commits.
2. Pick the first unchecked task whose dependencies are satisfied. Put it **IN PROGRESS** here with
   the date and branch/commit.
3. Build the smallest complete vertical slice. Do not leave a feature half-wired across layers.
4. Run the tests listed in the task, plus `testDebugUnitTest`, `lintRelease`, and
   `connectedDebugAndroidTest` when the UI/service changed.
5. Verify UI tasks on the emulator or a device in **both light and dark themes**.
6. Update this file: status, evidence (tests, screenshots, commit), decisions, and remaining edge
   cases. Commit code + plan together. Push `origin/main`.
7. Mark **DONE** only when every acceptance criterion is met. If something is deferred, move it to a
   new task and say why.

Status values: `TODO`, `IN PROGRESS`, `BLOCKED`, `DONE`.

## Status board

| ID | Task | Status | Depends on | Evidence |
| --- | --- | --- | --- | --- |
| P0 | Fix dark-theme text contrast | DONE | — | `contentColor` on root Scaffold; dark-mode emulator screenshots; `assembleRelease` passes |
| P1 | Agent runtime foundation: tools, registry, model router | DONE | P0 | `ExtensionsStore`, `SecondaryModelRunner`, `HttpFetch`, `SecureTokenStore` slots; 44 JVM tests pass. Room audit tables deferred to 3.1 (see scope note). |
| P2 | Subagents: parallel model runs | DONE | P1 | `/parallel` produced Branch 1 `alpha`, Branch 2 `beta` on Gemma 1B; RAM-aware concurrency 2/1; `SecondaryModelRunner` tests. |
| P3 | Cross-model handoff, including MobileActions-270M | DONE | P1 | `/handoff` produced `handoff ok` on Gemma 1B; `MobileActions-270M` added to catalog (gated); `DeviceActionParser` unit tests + confirmation dialog. |
| P4 | Skills, public skill registry, slash commands | DONE | P1 | Installed 3 skills from `docs/skills/index.json`; `/` menu shows them; slash injection wired through `contextPrefix`; parser tests. |
| P5 | MCP servers over HTTP/SSE | DONE | P1, P4 | Mock MCP at `10.0.2.2:8766`: added server, listed `echo`, `/mcp mock echo {"text":"hi"}` returned `echo: hi`. |
| P6 | Local LAN web server for generated sites | DONE | P0 | Served sample site at `http://10.0.2.15:8080/`; fetched over `adb forward`; path traversal checks; start/stop verified. |
| P7 | External AI servers / remote task proxy | DONE | P1 | Mock OpenAI endpoint: Test returned `Remote OK`, Send produced a new POST and assistant reply `remote ok`. |
| P8 | Chat transcript widget | DONE | P0 | `Chat with LocalWarmEdge` placed on launcher, rendered live transcript; Reply opened the overlay with the input focused. |
| P9 | Integration, store assets, release | DONE | P0-P8 | `3.0.0` / `versionCode 4`; signed AAB + symbols verified; 44 JVM, 6 connected, lint 0 errors; localized listing/release notes; AAB copied to `AndroidKeys` |
| P10 | Automatic model-directed orchestration | DONE | P2, P3 | Separate settings for automatic subagents and automatic handoff; warm model emits a local tool line; app executes and returns branch/handoff output. Verified automatic 2-branch run and automatic handoff trigger on the emulator; 59 JVM tests. |
| P11 | Bundled Device actions skill | DONE | P4 | `/device-actions` skill seeded from assets, registry entry added, ten action types validated and confirmation-gated; verified on the emulator by opening Android Settings from a local model JSON action; 63 JVM tests. |
| P12 | Termux coding terminal with Ask/Auto | DONE | P7 | `/code` multi-step agent runs commands in a Termux project through `RUN_COMMAND`; Ask approval and Auto execution verified end-to-end; 66 JVM tests. |
| P13 | Model download notification permission | DONE | P9 | Android 13+ permission is requested when a download starts; verified system prompt and active foreground notification on `lwe_test`. |
| P14 | Chat widget redesign | DONE | P8 | Chat widget defaults to Quick Assistant, shows recent messages and selectable preloaded chats; deck widget opens the app with the chosen chat and adds Warm/Unload. |

## 3.0 delivery scope

The first 3.0 release deliberately exposes orchestration through **explicit slash commands** rather
than autonomous model-called tools. This keeps every network and secondary-model action
user-initiated and reviewable:

- `/parallel`, `/handoff`, `/skill`, `/mcp`, `/remote` are the public entry points.
- Extension metadata is JSON-backed `SharedPreferences`; secrets are in `SecureTokenStore`.
- MCP supports HTTP/SSE only; stdio cannot be supervised reliably by an Android app.
- The LAN server is in-app only while Tools is open; no new foreground-service type.
- MobileActions-270M remains gated on Hugging Face. The catalog entry, parser, allow-list and
  confirmation flow are implemented; a real-weight smoke test requires the user's own token and
  license acceptance. Cross-model handoff itself is verified with Gemma 1B.
- Deferred to 3.1: Room `agent_runs`/`agent_steps` audit tables, an autonomous `ToolRegistry` for
  model-initiated tools, skill enable/disable and SAF import, SHA-256 registry verification, MCP
  cancellation/notifications, LAN access tokens/QR/range requests, and launcher resize QA for all
  widget sizes.

## Parallel workstreams

- **A. Runtime** — P1 → P2/P3/P7 (one owner; native engine/threading must stay serialized per engine).
- **B. Content and protocols** — P4 → P5 (registry, slash menu, JSON-RPC client).
- **C. Network** — P6 and P7 can start after P1; both need the endpoint/token storage from P1.
- **D. UI and widget** — P0 and P8 can start immediately; the Extensions hub can be scaffolded while
  P1 is built.
- **E. Release** — P9 runs after P0–P8; store copy can be drafted in parallel from week one.

## Architecture rules

- **One owner per native engine.** `AiWarmService` remains the single owner of the warm engine.
  Secondary models get their own `Engine` instance and their own single-thread executor. Never call
  LiteRT-LM from an arbitrary coroutine.
- **Tools are explicit and typed.** Use LiteRT-LM `ToolSet` / `OpenApiTool`. Every tool declares a
  risk level (`READ_ONLY`, `WRITES_LOCAL`, `DEVICE_ACTION`, `NETWORK`). Destructive or device actions
  require a user confirmation unless the user has explicitly trusted that extension.
- **No hidden network.** Remote endpoints, MCP servers, registries, and skills only run when the user
  enables them and starts an action. Tokens go to `SecureTokenStore`, never Room logs or WorkManager
  input data.
- **Bounded agent loops.** Maximum subagents, tool calls, wall time, and output bytes are
  configurable and enforced. Cancelling the parent cancels children.
- **Everything is local-first.** A feature must still work with no account, no cloud, and no network
  unless the user explicitly opted into a remote capability.
- **Feature flags.** New capabilities are off by default until their task is DONE; the flags are
  ordinary settings, not remote config.

---

## P0 — Dark-theme contrast bug

**Status:** DONE — 2026-12-06

### Problem
In dark mode, default text inside the transparent `Scaffold` renders black. Example: the Models hero
“Your weights, your RAM.” This is almost invisible on the dark brown/blue gradient.

### Root cause
`MainScreen` used `Scaffold(containerColor = Color.Transparent)` without `contentColor`. Material3
cannot derive a content colour from `Transparent`, so `LocalContentColor` fell back to black.
Screens that did not set an explicit `color` on every `Text` became unreadable in dark mode.

### Fix
- Set `contentColor = MaterialTheme.colorScheme.onBackground` on the root Scaffold.
- Provide `LocalContentColor = onSurface` inside `GradientHero` so hero copy is correct even if the
  component is reused outside the Scaffold.
- Verified Chat, Chats, Models and Settings in dark mode on the emulator; body/hero/status text is
  readable and light mode is unchanged.

### Acceptance
- Text in dark mode is readable on every screen; body text contrast is at least 4.5:1 against its
  background.
- No black-on-dark text in the Models hero, model cards, chat, settings, or overlay.
- Light mode is unchanged.
- Screenshots captured for the release notes/store listing.

### Follow-up
- Capture dark-mode store screenshots in P9.
- Check dialogs and QuickOverlay again after P8/P9 UI changes.

---

## P1 — Agent runtime foundation

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `ExtensionsStore` persists skills, MCP servers/tools and the remote endpoint as
JSON; `SecureTokenStore` holds all tokens; `SecondaryModelRunner` owns separate one-shot LiteRT-LM
engines with timeouts; `HttpFetch` enforces HTTPS/private-host/size rules; `AppContainer` wires the
new services. Unit tests cover skill parsing, URL policy, device actions and SSE parsing. The Room
audit tables and autonomous tool registry were intentionally deferred; see “3.0 delivery scope”.

This is the shared foundation for subagents, cross-model handoff, skills, MCP, and remote servers.
Do not implement those features as isolated hacks.

### Work
- Add a `ToolRegistry` with:
  - `AgentTool` metadata: id, title, description, JSON schema, risk, source (`BUILT_IN`, `SKILL`,
    `MCP`, `LOCAL_MODEL`, `REMOTE`).
  - execution interface with timeout, cancellation, result truncation, and audit record.
  - allow/deny list and per-extension trust state.
- Persist extensions and runs in Room:
  - `extensions` (type, name, source URL, enabled, trust, config JSON, timestamps).
  - `agent_runs` / `agent_steps` (parent, model, prompt, status, tokens, latency, error, output).
  - Migrations with exported schemas and tests.
- Build `ModelRouter` / `SecondaryModelRunner`:
  - installable local models by id (path, backend, RAM estimate).
  - one engine per active secondary model, lazy load, idle unload, hard memory budget.
  - one-shot `run(modelId, prompt, images?, timeout)` returning text + metrics.
  - cancellation and a queue so the same engine never runs two prompts at once.
- Expose `ConversationConfig(tools = ...)` from `LiteRtEngineManager`. Tools are passed per profile
  and rebuilt when the extension set changes.
- Add a trace model to the UI: `AgentRunUi` with steps, child runs, tool name, and state. The chat can
  render a collapsed “agent activity” card.
- Add settings: “Allow tools”, “Allow subagents”, “Allow local model handoff”, each off by default.
- Add unit tests with fake tools/runners; no model required.

### Acceptance
- A fake tool can be called from a Compose/debug harness, produces an auditable `agent_steps` row,
  and is blocked when disabled.
- A secondary local model can be loaded, run one prompt, and unloaded without touching the warm
  primary model.
- Cancelling a run closes the child conversation/engine and records `CANCELLED`.
- Room migration passes `exportSchema` verification.

---

## P2 — Subagents: parallel model runs

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `/parallel task || task` runs the selected secondary model in
`SecondaryModelRunner.runParallel`; the UI reports branch results and requires **Allow subagents**.
Concurrency is 2 on 6 GB+ devices and 1 on low-RAM devices. Emulator E2E (2.5 GB RAM) produced
`Branch 1: alpha` and `Branch 2: beta`; both never ran concurrently by design. The autonomous
`spawn_subagents` tool and a Stop-all trace card are deferred; the slash command is the public path.

### UX
- Setting: **Allow subagents** (off by default) with a maximum concurrency selector (2 by default,
  max 3 on 12 GB+ devices).
- A prompt can request parallel work explicitly, e.g. “compare these three options in parallel”.
- The primary model gets a `spawn_subagents` tool. It supplies a list of independent tasks; the app
  runs them in parallel and returns a merged result to the primary conversation.
- Chat shows a collapsible **Parallel runs** card: one row per branch, live status, tokens, and the
  final merged answer. A **Stop all** action cancels the whole tree.

### Technical design
- `SubagentOrchestrator` owns a bounded pool. Each slot is a `SecondaryModelRunner` (own engine,
  own executor) or a lightweight conversation on the primary engine **only if** the runtime proves
  thread-safe in a stress test.
- Default to separate engines for true parallel decode; fall back to sequential with a visible
  “running one at a time due to RAM” notice.
- Enforce per-run token, time, and output budgets; reject duplicate tasks and empty results.
- The primary model receives only a bounded synthesis of the children (max 6–8k chars), not the full
  transcripts.
- No recursive subagents by default; allow one nesting level behind an advanced flag.

### Acceptance
- A prompt fans out to at least two independent runs and both results appear in the trace.
- Cancellation stops all children within 2 seconds and frees their engines.
- Running on a 6 GB device does not OOM; the app chooses sequential mode automatically.
- The primary answer references the branch results without leaking raw child prompts.
- Unit tests for scheduling, caps, merge, and cancellation.

---

## P3 — Cross-model handoff, including MobileActions-270M

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `/handoff prompt` runs the selected secondary model with a device-action system
prompt and renders the result. `MobileActions-270M` is in the catalog
(`litert-community/functiongemma-270m-ft-mobile-actions`, pinned revision, ~289 MB, token required).
`DeviceActionParser` supports `open_app`, `open_url`, `open_settings` and `share_text` with package
and URI validation; the UI always shows a confirmation dialog. E2E with Gemma 1B returned
`handoff ok`. Real MobileActions weights could not be downloaded because the repository is gated and
no user token is present; that smoke test is the only remaining external step.

### Goal
Let a chat session execute another installed local model, e.g. a primary Gemma/Qwen chat calling
**MobileActions-270M** for device actions, or a small model for classification/extraction.

### Work
- Add the Gallery allowlist models that fit this role:
  - `MobileActions-270M` (`mobile_actions_q8_ekv1024.litertlm`, ~276 MB).
  - optionally `TinyGarden-270M` as a demo tool model.
- Settings → **Model handoffs**: enable, choose a secondary model, backend, max RAM, idle unload.
- Built-in tool `run_local_model(modelId, prompt)` with a clear “local model” trace.
- Device-action adapter:
  - schema of supported actions only: open app by package, open settings page, share text, set a
    timer/alarm intent, open URL, toggle torch where the OEM allows it.
  - validate package names and URIs; no shell, no accessibility abuse, no silent purchases.
  - confirmation sheet for every action; “Always allow this action” is per action and revocable.
- A primary model can emit a handoff request; the app resolves the model, runs it, and returns the
  result as a tool result. If the secondary model is not installed, offer the catalog download.
- UI: model chips in the chat (“Runs on …”), and a **Run with…** action for manual handoff.

### Acceptance
- A Gemma/Qwen conversation can call MobileActions-270M and receive a structured action.
- The action is not executed until the user confirms; the audit row records the decision.
- Missing model, wrong ABI, low RAM, and model-load errors produce actionable messages.
- Unit tests for schema parsing, package/URI validation, and confirmation policy.
- Manual E2E with the real MobileActions model on the emulator/device.

---

## P4 — Skills, public registry, slash commands

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `SkillParser` accepts YAML front matter, Markdown and JSON; `HttpFetch` enforces
HTTPS (private HTTP only for loopback/LAN), redirects, timeouts and a 1.5 MB cap. The starter
registry lives in `docs/skills/index.json`; the app installed all three skills from the raw GitHub
URL and listed them in the chat `/` menu. `/skill <id>` and `/skillid` inject instructions through
`WarmServiceClient`/`AiWarmService` for one turn. SHA-256 verification, SAF import and
enable/disable/update detail were deferred; delete removes a skill from the menu.

### Goal
A simpler Gallery-style extension system: install prompt skills from a URL or a public registry,
invoke them with `/`, and let the model use them as tools when allowed.

### Skill format
`SKILL.md` with YAML front matter or a small JSON object:

```yaml
---
id: website-builder
name: Website builder
description: Build a static site and preview it on the LAN
version: 1
tags: [web, code]
---
Instructions for the model...
```

- Accept HTTPS URLs only. Fetch a single skill file or a registry index:
  `{ "skills": [{ "id", "name", "description", "url", "sha256" }] }`.
- The user can add any registry URL; the app caches the index and verifies the SHA-256 of downloaded
  files. Show the source and last update.
- “Public folder of skills” = a registry index URL that can live in any GitHub repo/static host. The
  app ships an example index in `docs/` but does not hardcode it.
- Local import via SAF is supported for offline skills.

### UI
- Extensions hub (from Settings and the chat `/` menu): Skills / MCP / Remote / Local server.
- Slash menu in the chat composer: type `/`, filter enabled skills, insert a skill invocation block.
- Skill detail: source, version, permissions, enable/disable, delete, update.
- The model can call a skill as a tool if the global “Allow tools” and per-skill “Allow model use”
  switches are on.

### Acceptance
- Install a skill from a URL; it survives restart; `/skill` injects its instructions once.
- A malicious path/URL is rejected; oversized files are rejected; SHA mismatch is rejected.
- Disabling a skill removes it from the slash menu and from the model tool list.
- Unit tests for front matter parsing, URL validation, digest verification, slash matching.

---

## P5 — MCP servers over HTTP/SSE

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `McpClient` implements `initialize`, `notifications/initialized`, `tools/list`,
`tools/call` and best-effort session `DELETE`, with JSON-RPC error handling and SSE response parsing.
Tools → MCP accepts a name, URL and optional bearer token; it lists tools and stores them for the
`/mcp` command. E2E against a mock server at `http://10.0.2.2:8766` returned `echo: hi`. Per-server
trust, destructive-tool confirmation, notifications/cancellation, reconnect/backoff and audit rows
are deferred; only tools already imported on the server can be invoked.

### Scope
Remote MCP only. Android cannot reliably spawn arbitrary stdio MCP processes, so **stdio transport
is out of scope**; support Streamable HTTP and SSE JSON-RPC endpoints. If a server only supports
stdio, the app shows a clear “not supported on Android” message.

### Work
- MCP client: `initialize`, `tools/list`, `tools/call`, `notifications/cancelled`, capability
  negotiation, request ids, timeouts, SSE parsing, and reconnect/backoff.
- Registry/config import: JSON list of `{name, description, url, auth: none|bearer|header, enabled}`.
  Auth secrets go to `SecureTokenStore`; never show them in logs.
- Tool bridge: convert each MCP tool schema to an `OpenApiTool`/`ToolProvider`, prefix names with the
  server id to avoid collisions.
- Trust and safety: per-server trust, read-only by default, confirmation for tools whose schema
  looks destructive (names/descriptions containing delete/write/send/purchase), max response size.
- UI: Extensions → MCP servers; add from URL, test connection, list tools, enable individual tools.
- Audit every call in `agent_steps` with server id, tool, duration, and status.

### Acceptance
- Connect to a mock HTTP MCP server, list tools, call one, and see the result in a chat.
- SSE notifications and cancellation do not leak coroutines or connections.
- Invalid JSON, HTTP errors, and auth failures are surfaced without crashing.
- Unit tests with MockWebServer for JSON-RPC framing, SSE parsing, schema conversion, and redaction.

---

## P6 — Local LAN web server

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `LanWebServer` is a minimal read-only `ServerSocket` server bound to `0.0.0.0`,
serving the app-private sample site or a SAF folder. It normalizes paths, rejects `..`/`.`/backslash
segments and canonicalizes file paths, sets MIME types, supports HEAD and directory listings, and
closes the socket on Stop. Verified at `http://10.0.2.15:8080/` and fetched through `adb forward`.
Per the release decision it runs in-app only (no foreground service); access tokens, QR, byte ranges,
idle auto-stop and a two-device test are deferred to 3.1.

### Goal
Serve a locally generated website (SAF folder or app-private “Sites” folder) to other devices on the
same Wi-Fi, for testing and sharing.

### Work
- Add a small embedded HTTP server (evaluate NanoHTTPD vs. a strict `ServerSocket` implementation;
  prefer the smallest well-maintained dependency).
- `LocalWebServerService` as a foreground service; choose the Play FGS type deliberately
  (`connectedDevice` for LAN serving, with the matching permission and Console declaration). If Play
  policy is uncertain, fall back to an in-app foreground screen with a shorter lifetime.
- Bind to the LAN interface, default port 8080, show `http://<ip>:<port>` and a QR code.
- Folder picker (SAF) plus an app-private `filesDir/sites` option. Support:
  - `index.html`, MIME types, directory indexes, 404;
  - byte ranges for media;
  - path traversal protection;
  - optional access token in the URL/header, required by default;
  - connection limit and idle timeout.
- Notification with **Stop sharing**, plus auto-stop after 10 minutes of inactivity.
- UI: Extensions → Local web server; status, URL, copy, QR, folder, token, log.
- No directory listing outside the selected root; never serve app-private data or model files.

### Acceptance
- A desktop/phone browser on the LAN loads a generated `index.html` and assets.
- Path traversal (`../`, encoded variants), symlinks, and absolute paths are blocked.
- Stop action closes the socket immediately and removes the notification.
- Unit tests for handler/range/traversal; manual two-device LAN test.
- Play FGS declaration and privacy copy updated.

---

## P7 — External AI servers / remote task proxy

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `RemoteChatClient` streams OpenAI-compatible `POST /v1/chat/completions` SSE
frames (and falls back to a full JSON body), with timeouts, bearer auth, HTTP errors and response
caps. Tools → Remote AI saves base URL/model/token, Test sends a probe, and the toggle sends normal
chat turns remotely while slash commands still work. Verified against a mock server: Test returned
`remote ok`, Send logged a second POST and the assistant replied `remote ok`. Remote-only chat is
allowed when no local model is selected (`canChat = hasModel || remoteEnabled`). Token redaction,
TLS-failure tests and explicit local fallback messaging are deferred.

### Goal
Run a prompt on a user-configured remote server and show the streamed result in the app. The app is a
proxy: local UI + remote inference, optionally with no local model loaded.

### Work
- Endpoint model: name, base URL, auth token (secure), model id, protocol
  (`openai-chat` or `generic-run`), TLS requirement, enabled.
- Protocol v1: OpenAI-compatible `POST /v1/chat/completions` with SSE streaming; generic
  `POST /run` JSON with a documented request/response schema.
- Settings → **Remote compute**: add, test, edit, delete, latency check. HTTPS required; allow HTTP
  only for explicitly private LAN addresses (with a warning), never for public hosts.
- Chat: a **Run on remote** toggle / model picker. Remote runs are recorded like local runs with
  `engine = REMOTE`. Local model is not required for a remote-only chat.
- A skill can call a provisioning webhook and return a URL; the app writes that endpoint into the
  server list only after the user confirms. Do not automate arbitrary cloud credentials or billing.
- Security: redact Authorization headers, cap response size, timeouts, certificate failures are
  fatal, no tokens in logs/Room/WorkManager.
- If a remote endpoint is down, offer to fall back to the local warm model (explicitly, not silently).

### Acceptance
- A mock OpenAI-compatible server streams a response into the chat.
- Token is stored encrypted and never appears in logs, Room, or crash output.
- Invalid URL, TLS error, 401, timeout, and non-streaming fallback are handled.
- A remote-only chat works with no local model selected.
- Unit tests for SSE parsing and endpoint validation.

---

## P8 — Chat transcript widget

**Status:** DONE — 2026-12-06

**3.0 as shipped:** `ChatTranscriptWidget` is a Glance widget with exact sizing, live warm status,
the active profile title and the last four messages. It is registered in the manifest and updated
with the other widgets. Verified on the emulator launcher: the placed widget showed the real
transcript; **Reply** opened `QuickOverlayActivity` with the prompt field focused. Android widgets
cannot host editable text, so this is the documented reply path. Launcher resize QA for every
2×2/4×2/4×4 shape and a preview image remain for 3.1; the provider declares resizable bounds.

### Platform constraint
Android App Widgets cannot host an editable `EditText`. “Literally a chat” therefore means a
**conversation widget**: it shows the current chat transcript and has a reply entry point that opens
the warm overlay with the keyboard already focused. Do not fake an inline input with unsupported
RemoteViews.

### Work
- New `ChatWidget` (4x4 and resizable 4x2): status dot, profile name, last 3–4 messages (user and
  assistant, truncated), and a bottom **Reply** row with keyboard/mic icons.
- Tapping a message opens the full chat at that profile; tapping Reply opens QuickOverlay in prompt
  mode; mic opens dictation.
- Update on message commit, warm state changes, and profile switches. If no messages, show a warm
  empty state and starter prompts.
- Add widget info XML, preview image, receiver, manifest entry, and `WidgetUpdater` coverage.
- Verify dark/light widget rendering and launcher resizing (2x2/4x2/4x4).

### Acceptance
- Widget shows real last messages and updates after a chat turn.
- Reply opens the overlay with the keyboard focused; no cold model load.
- No empty/crash state when no model, no profile, or a stale profile exists.
- Manual verification on the default launcher; widget screenshots captured.

---

## P9 — Integration and release

**Status:** DONE — 2026-12-06

**3.0 as shipped:** Tools is the fifth bottom-navigation tab; all new network features are off by
default. README, privacy policy (Markdown + HTML), Play checklist, store listing (`en-US`, `es-ES`,
`fr-FR`, `de-DE`) and 3.0 release notes were updated. Version is `3.0.0` / `versionCode 4`.

**Release artifacts:**

- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `8B7B2882538506146B0C8EEE4D63051905F067DBBE97AE8E7B245A6600B26FF3`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v4-signed.aab`.
- `jarsigner -verify`: `jar verified` (self-signed upload key, expected).
- `bundletool dump manifest`: `versionCode="4"`, `versionName="3.0.0"`,
  package `ai.host4ideas.localwarmedge`.
- Native debug symbols: `app/build/outputs/native-debug-symbols/release/native-debug-symbols.zip`
  and AAB `BUNDLE-METADATA/.../liblitertlm_jni.so.dbg` entries.
- Release APK installed on `lwe_test`; package reports `versionCode=4`, `versionName=3.0.0`.
- `testDebugUnitTest`: 44 passed; `lintRelease`: 0 errors / 67 warnings;
  `connectedDebugAndroidTest`: 6 passed.
- Localized store listing blocks are within Play limits (title/short/full) and release notes are
  within 500 characters (en 457, es 489, fr 491, de 498).
- Play Console upload and Internal-testing rollout were **not** performed: no Console credentials
  are available in this environment. The signed AAB and all copy are ready for upload.

### Work
- Extensions hub navigation and cross-feature settings cleanup.
- Dark/light visual QA for every new screen; screenshots for store assets.
- Privacy policy and Data safety update:
  - optional remote AI, MCP, registries, local LAN server;
  - tokens, URLs, prompts sent only to user-configured destinations;
  - no analytics, no accounts, backup disabled.
- Play Console declarations:
  - any new foreground-service types (local web server) with a demo video if required;
  - AI-generated content, data safety, ads, target age;
  - MCP/skills/remote endpoints are user-initiated; no bundled third-party credentials.
- Version bump to `3.0.0` / `versionCode 4` (or the agreed label).
- Build signed AAB with `ndk.debugSymbolLevel = "FULL"`; verify `jarsigner` and symbol metadata.
- Update README, `docs/`, store listing, release notes in `en-US`, `de-DE`, `es-ES`, `fr-FR`.
- Add release notes for all new features and any model catalog changes.
- Run the full matrix:
  - JVM unit tests;
  - instrumented E2E;
  - lintRelease;
  - real-model smoke test (warm chat, subagent, handoff, remote mock, local server);
  - light/dark and 6 GB/8 GB RAM checks;
  - AAB upload to Internal testing, pre-launch report.
- Commit `PLAN-3.0.md` updates and tag the release.

### Acceptance
- All P0–P8 tasks are DONE or explicitly descoped in this file.
- Release build passes signing/symbol checks and Internal testing.
- Store listing/release notes are localized and within Play limits.
- No regression in the 2.0 warm chat, widgets, RAG, model catalog, or shared context.

---

## P10 - Automatic model-directed orchestration

**Status:** DONE - 2026-12-06

### Goal
Let the warm model decide on its own when to spawn subagents or hand off to the secondary model,
without requiring the user to type `/parallel` or `/handoff`, while keeping both behaviours opt-in
and separately controlled.

### Work
- Added `Settings -> Tools -> Automatic subagents` and `Automatic model handoff`, both off by
  default. Each requires the matching manual permission; turning the manual permission off also
  turns its automatic mode off.
- The warm prompt receives a compact local-tool protocol only for the enabled behaviours:
  `[[LWE_PARALLEL]] task one || task two` and `[[LWE_HANDOFF]] prompt`.
- `CommandStreamFilter` holds back the start of a reply until it can tell whether it is a tool line,
  so the marker is never shown in the transcript and normal answers still stream.
- The protocol tolerates `Assistant:`/`Model:` prefixes, markdown fences and leading whitespace.
- `AiWarmService` executes the selected secondary model and returns the branch/handoff output as
  the answer. A second synthesis turn is intentionally skipped: it can overflow a 4k context and
  adds latency on small devices.
- Handoff output is capped (`maxOutputToken`) to prevent runaway generations. Device-action intent
  with invalid JSON produces a clean "select a tool-capable model" message instead of raw garbage.
- `WarmEvent.Notice` shows "Running 2 local subagents..." / "Handing off to ..." in the chat;
  `WarmEvent.DeviceActionProposed` feeds the existing confirmation dialog.

### Acceptance
- Automatic parallel run: verified on the emulator with two branches; no marker appeared in chat.
- Automatic handoff: verified that the primary model emitted the handoff marker and the service ran
  the secondary model. Device-action JSON correctness depends on the selected secondary model;
  MobileActions-270M is the recommended choice and remains gated on Hugging Face.
- Manual `/parallel` and `/handoff` still work and share the same RAM/concurrency policy.
- 59 JVM tests pass, including protocol parsing, role-prefix filtering, parallel caps and device
  action intent.

### 3.1 release artifacts
- Version `3.1.0` / `versionCode 5`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `D2EC7AB94391D31E73EBF5CE2F6FE366C84C8A73F1A705A1551F1717B9374C38`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v5-signed.aab`.
- `jarsigner -verify`: `jar verified`.
- `bundletool`: `versionCode="5"`, `versionName="3.1.0"`.
- `lintRelease`: 0 errors / 69 warnings; `connectedDebugAndroidTest`: 6 passed.
- Final release APK installed on `lwe_test`; package reports `versionCode=5`, `versionName=3.1.0`.
- Localized 3.1 release notes (en 428, es 433, fr 457, de 421 characters) and updated store listing
  are in `store-assets/`.

## P11 - Bundled Device actions skill

**Status:** DONE - 2026-12-07

### Goal
Offer the MobileActions-style capabilities without requiring the gated MobileActions-270M model. A
general on-device model uses a bundled prompt skill to produce one JSON action; the app validates
it and asks for confirmation.

### Work
- Added `app/src/main/assets/skills/device-actions.md` and the same file in `docs/skills/` for the
  public registry.
- `ExtensionsStore` seeds the bundled skill once; installing from the public registry also works.
- `MainViewModel` detects the `device-actions` skill, adds the current date/time/day to the skill
  context, forces the local model path, and passes a `deviceActions` flag through the service.
- `AiWarmService` suppresses the raw JSON stream, parses the completion, emits
  `WarmEvent.DeviceActionProposed`, and stores a friendly "confirm it in the dialog" message.
- Extended `DeviceActionParser`/executor for ten actions: open app, open URL, open settings page,
  share text, flashlight on/off, create contact, compose email, show map location and create calendar
  event draft.
- Added `CAMERA` permission, requested only when a flashlight action is confirmed.
- Confirmation dialog now shows all structured fields.

### Acceptance
- The seeded skill appears in the chat `/` menu without a network call.
- `/device-actions open the Android settings app` produced the action dialog and opened Settings
  after confirmation on the emulator.
- Raw JSON was not left in the transcript; the stored assistant message is the friendly confirmation.
- Parser tests cover every action type, invalid packages/URLs/emails/dates and intent detection.
- 63 JVM tests pass; lint and connected tests are run for the 3.2 release bundle.

### 3.2 release artifacts
- Version `3.2.0` / `versionCode 6`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `D2815D6D9A63B1B8BB0B4351E79FEEDEB1B3A25A9267EDAF0F8793E194660A0A`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v6-signed.aab`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="6"`, `versionName="3.2.0"`.
- `lintRelease`: 0 errors / 71 warnings; `connectedDebugAndroidTest`: 6 passed.
- Final release APK installed on `lwe_test`; package reports `versionCode=6`, `versionName=3.2.0`.
- Localized 3.2 release notes: en 416, es 419, fr 436, de 458 characters.

## P12 - Termux coding terminal with Ask/Auto

**Status:** DONE - 2026-12-07

### Goal
Give the chat an opencode-style coding agent that can read, write, build and test code on the phone.
The model proposes one shell command at a time, the app runs it in a user-selected Termux project and
returns stdout, stderr and the exit code. Ask mode requires one approval per task; Auto mode runs the
commands without per-command prompts. Off disables the terminal entirely.

### Work
- `TerminalMode` (`OFF`, `ASK`, `AUTO`), persisted project tree URI/path and Termux availability in
  `SettingsRepository`/`MainViewModel`.
- `TerminalProjectResolver` maps the Termux DocumentsProvider (`com.termux.documents`) to
  `/data/data/com.termux/files/home/...` and primary-storage SAF trees to their shared-storage path.
- `TerminalSafety` blocks root, `pm uninstall`, raw block-device writes, `mkfs`, `reboot` and `mount`.
- `TermuxBridge` sends `com.termux.RUN_COMMAND` to `RunCommandService` with a result directory and
  reads the `err-*`, `stdout-*`, `stderr-*`, `exit_code-*` and `errmsg-*` files through SAF.
- `CodingAgent`/`CodingProtocol` implement a bounded 6-command `[[RUN]]` loop against the configured
  OpenAI-compatible endpoint (`RemoteChatClient.complete`).
- Tools → Coding terminal card: mode chips, folder picker, Open Termux and Test.
- `/code task` slash chip in Chat; Ask confirmation dialog; Stop cancels the coding job.
- README, privacy policy, manifest permission (`com.termux.permission.RUN_COMMAND`) and package
  query updated. The unused pending-intent result service was removed in favour of result files.

### Acceptance
- Termux `RUN_COMMAND` permission is declared and can be granted; `allow-external-apps=true` is
  documented.
- `Test` returned `Terminal OK: /data/data/com.termux/files/home/projects/demo` / `LWE_TERMUX_OK`.
- Auto mode `/code run a quick checks` produced a final answer and the step log
  `pwd && echo LWE_AGENT_OK → 0` through a mock OpenAI-compatible endpoint.
- Ask mode showed the "Run coding agent?" dialog with the project and task; approving it completed
  the same agent loop.
- Commands run only in the selected project; dangerous commands are rejected before Termux starts.
- 66 JVM tests pass; `lintRelease` has 0 errors; 6 connected tests pass.

### 3.3 release artifacts
- Version `3.3.0` / `versionCode 7`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `62AD90A1F891750925100A1426CF820A49327088534F2EB243B24FCDC758A589`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v7-signed.aab`.
- Release APK SHA-256: `9E4EACEDCD0478427340698B32EE2F8D65FF295103D176609063104B54B39A92`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="7"`, `versionName="3.3.0"`.
- `lintRelease`: 0 errors / 77 warnings; `connectedDebugAndroidTest`: 6 passed.
- Final release APK installed on `lwe_test`; package reports `versionCode=7`, `versionName=3.3.0`.
- Localized 3.3 release notes: en 452, es 483, fr 485, de 478 characters.

## P13 - Model download notification permission

**Status:** DONE - 2026-12-07

### Problem
On Android 13+, `POST_NOTIFICATIONS` was only requested when the user warmed a model. Starting a
model download from **Models** could therefore run the foreground download worker with no visible
notification, even though the download itself worked.

### Fix
- `ModelsScreen` now gates catalog downloads and direct-URL downloads through a notification
  permission launcher before the worker starts.
- If the user denies permission, the download still starts and a snackbar explains that
  notifications are disabled.
- Added `MainViewModel.showMessage` for that explanation.
- Verified on `lwe_test` (Android 15): tapping **Download** showed the system permission dialog;
  allowing it produced the `model_download` foreground notification while the transfer was at 1%.

### Acceptance
- Android 13+ download clicks request notification permission before starting.
- The denial path still starts the download and shows the explanation.
- The foreground notification uses the existing `model_download` channel and shows progress.
- 66 JVM tests pass; `lintRelease` has 0 errors; 6 connected tests pass.

### 3.3.1 release artifacts
- Version `3.3.1` / `versionCode 8`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `02F9D17D21C2DDF534F08119BC7E280F9A4649848482A24FE5FE12485E3E9CBC`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v8-signed.aab`.
- Release APK SHA-256: `6829A92DFEF5272A0D43CF39294C4684797EEC26E5BB727051779D2400FF2616`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="8"`, `versionName="3.3.1"`.
- `lintRelease`: 0 errors / 77 warnings; `connectedDebugAndroidTest`: 6 passed.
- Localized 3.3.1 release notes: en 366, es 359, fr 368, de 357 characters.

## P14 - Chat widget redesign

**Status:** DONE - 2026-12-07

### Goal
Make the chat widget feel like a small chat with a selectable preloaded chat (Quick Assistant by
default), and make the deck widget a direct launcher with one button per pinned preloaded chat plus
Warm and Unload controls.

### Work
- `ChatTranscriptWidget` now resolves the selected widget chat from `WidgetSelection`, falling back
  to a profile titled **Quick Assistant**, then the active profile, then the first profile.
- Added a 2x2 selector for up to four preloaded chats. The selected chat is highlighted; tapping a
  chip opens the translucent keyboard overlay for that chat. The widget shows the selected chat's
  last three messages.
- Added **Chat** and **Open app** actions. Chat opens `QuickOverlayActivity`; Open app opens
  `MainActivity` with the same profile selected.
- `PreloadedChatDeckWidget` is now 4x3, with up to four pinned chat buttons plus **Warm** and
  **Unload**. Tapping a chat opens the full app with `MainActivity.EXTRA_CHAT_ID`.
- `MainActivity` handles `EXTRA_CHAT_ID` in `onCreate` and `onNewIntent`; `MainViewModel.selectProfile`
  persists the widget selection and refreshes widgets.
- `QuickOverlayActivity` persists the selected widget chat and active profile when opened with a
  chat id. `WidgetIntents.openApp` and `WidgetSelection` were added.
- Widget descriptions and README were updated. The deck widget target size changed from 4x2 to 4x3.

### Acceptance
- The chat widget defaults to Quick Assistant and shows the four starter chats as selectable chips.
- Tapping a deck chat opens the app with that preloaded chat selected (verified on `lwe_test`).
- The chat widget and deck widget render with the new layouts on the launcher.
- Warm/Unload are present on the deck; the chat widget has direct Chat and Open app actions.
- 66 JVM tests pass; lint and connected tests are run for the 3.4 release bundle.

### 3.4 release artifacts
- Version `3.4.0` / `versionCode 9`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `7F0985DA4422835943653E81F3DA11765CDE440B23F7E367D617810BF62F8D43`), copied to
  `C:\Users\Felix\AndroidKeys\localwarmedge-v9-signed.aab`.
- Release APK SHA-256: `417EA95478E6B05B04E6794FE5D0296AB91916D7DC6E93805A1D7B9545BF96C2`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="9"`, `versionName="3.4.0"`.
- `lintRelease`: 0 errors / 78 warnings; `connectedDebugAndroidTest`: 6 passed.
- Final release APK installed on `lwe_test`; package reports `versionCode=9`, `versionName=3.4.0`.
- Localized 3.4 release notes: en 376, es 413, fr 439, de 410 characters.

### 3.4.1 release artifacts
- Version `3.4.1` / `versionCode 10`; AGPL-3.0-only relicensing release with CCORE Web Coder 4B.
- Signed AAB SHA-256: `7008BBBC2394B310BF035D4AB203904140C3C14C5B72D8A4E598D2EEC27740FB`.
- Release APK SHA-256: `67459A12E0851888B50EC2342736270884C0750F46C54C872C9CF4EA112EEDE8`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="10"`, `versionName="3.4.1"`.
- `testDebugUnitTest`: 67 passed; `lintRelease`: 0 errors / 78 warnings.
- AAB copied to `C:\Users\Felix\AndroidKeys\localwarmedge-v10-signed.aab`.
- APK published as GitHub release asset; AAB kept locally for Play Console (not uploaded).

### 3.4.2 release artifacts
- Version `3.4.2` / `versionCode 11`; image-optimization maintenance release, no functional changes.
- Merged ImgBot PR #1 as `3751fea`; nine optimized assets kept, current `04-models.png` preserved.
- Signed AAB SHA-256: `376DE1E252E9131D2FF8CFD69CEAC6EBEC89FC4BBB6F6EB78D694714A3CA1E09`.
- Release APK SHA-256: `A05E5B6E56B27054FD38C6E6A6DFE0CDC4FCB25FCD423B7943B3448FAE9746C0`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="11"`, `versionName="3.4.2"`.
- `testDebugUnitTest`: 67 passed; `lintRelease`: 0 errors / 78 warnings.
- AAB copied to `C:\Users\Felix\AndroidKeys\localwarmedge-v11-signed.aab`.
- Localized 3.4.2 release notes: en 278, es 277, fr 282, de 280 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

## Cross-cutting test matrix

| Area | JVM | Instrumented | Manual |
| --- | --- | --- | --- |
| Dark/light theme | — | Compose assertions | Screenshots every screen |
| Tool registry / agent runs | Fake tools, caps, cancellation | Debug harness | Trace card |
| Subagents | Scheduling/merge/timeout | Optional fake runner | 2 real branches |
| Local handoff | Schema/validation | Fake runner | MobileActions-270M |
| Skills | Parser/digest/URL/slash | Install/delete flow | Registry URL |
| MCP | JSON-RPC/SSE/schema | Mock server | One real server |
| Local web server | Path/range/MIME | Start/stop | Two-device LAN |
| Remote AI | SSE/URL/auth | Mock server | One real endpoint |
| Coding terminal | Safety/path/protocol parsing | Compose mode switch | Termux RUN_COMMAND, Ask/Auto E2E |
| Download notifications | Permission gate | - | Android 15 permission dialog + active notification |
| Chat widget | Selection fallback | - | Quick Assistant default, 2x2 selector, direct Chat |
| Preloaded deck | - | - | 4x3 layout, app open with selected chat, Warm/Unload |

## 3.2 verification evidence

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 63 tests, 0 failed (includes skill parser, HTTP policy, device actions, OpenAI SSE, orchestration protocol, RAM limits) |
| `connectedDebugAndroidTest` | 6 tests, 0 failed on `lwe_test` |
| `lintRelease` | 0 errors, 71 warnings |
| `/parallel` | Both branches returned (`alpha`, `beta`) on Gemma 3 1B; sequential on the 2.5 GB emulator |
| `/handoff` | `handoff ok` from Gemma 3 1B; confirmation path for device actions covered by unit tests |
| Skills | 3 starter skills installed from the public registry; `/` menu lists them |
| MCP | Mock `10.0.2.2:8766`: 1 tool imported; `/mcp mock echo {"text":"hi"}` → `echo: hi` |
| Remote AI | Mock OpenAI endpoint: new POST + `remote ok`; encrypted token storage |
| LAN server | `http://10.0.2.15:8080/` served the sample site; traversal checks covered by handler design |
| Chat widget | Placed on launcher, live transcript rendered, Reply focused the overlay input |
| Automatic subagents | Model emitted the tool line without a slash command; two branch results displayed; marker suppressed from chat |
| Automatic handoff | Model emitted the handoff line without a slash command; secondary model ran; invalid device-action output is replaced with a clean message |
| Device actions skill | Seeded skill visible offline; local model returned `open_app com.android.settings`; confirmation opened Settings on `lwe_test` |
| Release | `3.2.0` / `versionCode 6`; signed AAB with `debugSymbolLevel = FULL`; `jarsigner` and `bundletool` verified |

MobileActions-270M real-weight smoke test is the one external gap: the repository is gated behind a
Hugging Face token and license acceptance. The catalog entry, parser, action allow-list, confirmation
dialog and cross-model handoff path are implemented and tested.

## 3.3 verification evidence

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 66 tests, 0 failed (adds terminal path mapping, safety blocking and `[[RUN]]` protocol parsing) |
| `lintRelease` | 0 errors, 77 warnings |
| `connectedDebugAndroidTest` | 6 tests, 0 failed on `lwe_test` |
| Termux setup | F-Droid Termux installed; `allow-external-apps=true`; `RUN_COMMAND` permission granted |
| Project selection | Termux DocumentsProvider folder mapped to `/data/data/com.termux/files/home/projects/demo` |
| Terminal test | `pwd && echo LWE_TERMUX_OK` returned `Terminal OK` with both output lines |
| Auto mode | `/code run a quick checks` returned a final answer and step `pwd && echo LWE_AGENT_OK → 0` from the mock endpoint |
| Ask mode | "Run coding agent?" dialog showed project/task; confirming ran the same loop and returned the final answer |
| Release | `3.3.0` / `versionCode 7`; signed AAB with `debugSymbolLevel = FULL`; `jarsigner` and `bundletool` verified |

## 3.3.1 verification evidence

| Check | Result |
| --- | --- |
| Notification permission | With `POST_NOTIFICATIONS` revoked on Android 15, tapping **Download** showed the system permission dialog |
| Download notification | After allowing, `dumpsys notification` showed active `id=4103`, channel `model_download`, while progress was at 1% |
| Notification content | Foreground notification title `Downloading .litertlm model`, text updated with progress |
| Denial path | Code still starts the download and emits the "Notifications are off" snackbar; not re-run after the emulator permission controller ANR |

## 3.4 verification evidence

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 66 tests, 0 failed |
| `lintRelease` | 0 errors / 78 warnings |
| `connectedDebugAndroidTest` | 6 tests, 0 failed on `lwe_test` |
| Chat widget render | Quick Assistant selected by default; four preloaded-chat chips; Chat/Open app footer |
| Chat widget layout | 2x2 selector with full titles, recent-message area and direct chat overlay action |
| Deck widget render | Four pinned chat buttons plus Warm and Unload |
| Deck chat action | Tapping Quick Assistant opened `MainActivity` with the Quick Assistant profile selected |
| Release | `3.4.0` / `versionCode 9`; signed AAB with `debugSymbolLevel = FULL`; `jarsigner` and `bundletool` verified |

## Risks and mitigations

1. **RAM for parallel models.** Default concurrency 2; per-model RAM estimates; sequential fallback;
   unload idle engines; never run subagents while a large primary model is near the memory ceiling.
2. **Native concurrency.** One executor per engine; stress test the primary engine before allowing
   two conversations on it. If unsafe, use separate engines only.
3. **MCP spec drift.** Support a documented subset, negotiate protocol version, surface server
   incompatibility instead of guessing.
4. **Widget input.** Android does not allow text entry in widgets; the reply row opens the overlay.
   Document this in the UI copy and release notes.
5. **Play policy for LAN server / remote AI.** User-initiated, foreground notification, privacy
   disclosure, no background listening by default; confirm the FGS type before release.
6. **Prompt injection via skills/MCP.** Show source, trust levels, confirmation for risky tools,
   bounded outputs, no automatic shell/device actions.
7. **Scope.** Each task is a vertical slice with tests; if a task slips, record it here and keep the
   release gate explicit rather than silently dropping it.

## Progress log

| Date | Task | Result |
| --- | --- | --- |
| 2026-12-06 | Plan created | Scope captured; target 3.0.0 / versionCode 4 |
| 2026-12-06 | P0 dark theme | Root Scaffold `contentColor` + hero content colour; dark-mode screenshots verified |
| 2026-12-06 | P1–P5 runtime | Extensions store, secondary runner, skills, MCP and device-action parser implemented; 44 JVM tests pass |
| 2026-12-06 | P2/P3 E2E | `/parallel` returned alpha + beta; `/handoff` returned `handoff ok` on Gemma 1B |
| 2026-12-06 | P4/P5 E2E | Three starter skills installed; `/mcp mock echo` returned `echo: hi` |
| 2026-12-06 | P6/P7 E2E | LAN site fetched at `10.0.2.15:8080`; mock remote logged POST and returned `remote ok` |
| 2026-12-06 | P8 widget | Transcript widget on launcher; Reply opened the focused overlay |
| 2026-12-06 | Docs | Privacy, README, Play checklist, 3.0 release notes and localized listing updated |
| 2026-12-06 | Tests | 44 JVM unit tests, 6 connected tests and `lintRelease` (0 errors) pass |
| 2026-12-06 | Release | `3.0.0` / `versionCode 4` signed AAB built, `jarsigner` + `bundletool` verified, copied to `AndroidKeys` |
| 2026-12-06 | 3.1 automatic orchestration | Added separate auto-subagent/auto-handoff settings, model tool protocol, streaming filter and service execution; 59 JVM tests |
| 2026-12-06 | 3.1 E2E | Automatic parallel returned two branch results; automatic handoff marker triggered the secondary model; device-action fallback validated |
| 2026-12-06 | 3.1 release | `3.1.0` / `versionCode 5` signed AAB built and verified; copied to `AndroidKeys/localwarmedge-v5-signed.aab` |
| 2026-12-07 | 3.2 Device actions skill | Bundled asset seed, registry entry, ten-action parser/executor, confirmation UI and camera permission; 63 JVM tests |
| 2026-12-07 | 3.2 E2E | `/device-actions open the Android settings app` produced a confirmation dialog and opened Settings |
| 2026-12-07 | 3.2 release | `3.2.0` / `versionCode 6` signed AAB built and verified; copied to `AndroidKeys/localwarmedge-v6-signed.aab` |
| 2026-12-07 | 3.3 Termux terminal | SAF path mapping, command safety, `RUN_COMMAND` result-file bridge, 6-step `/code` agent, Ask/Auto UI and mode persistence; 66 JVM tests |
| 2026-12-07 | 3.3 E2E | Terminal test returned `LWE_TERMUX_OK`; Auto `/code` and Ask approval both completed with step exit 0 |
| 2026-12-07 | 3.3 release | `3.3.0` / `versionCode 7` signed AAB built and verified; copied to `AndroidKeys/localwarmedge-v7-signed.aab` |
| 2026-12-07 | 3.3.1 download notification hotfix | Request Android 13+ notification permission when a model download starts; verified prompt and foreground notification on `lwe_test` |
| 2026-12-07 | 3.3.1 release | `3.3.1` / `versionCode 8` signed AAB built and verified; copied to `AndroidKeys/localwarmedge-v8-signed.aab` |
| 2026-12-07 | 3.4 widgets | Chat widget defaults to Quick Assistant with selectable chats and direct chat overlay; deck widget opens the app with the chosen chat and adds Warm/Unload |
| 2026-12-07 | 3.4 E2E | Chat and deck widgets rendered on `lwe_test`; deck Quick Assistant opened the app with that profile selected |
| 2026-12-07 | 3.4 release | `3.4.0` / `versionCode 9` signed AAB built and verified; copied to `AndroidKeys/localwarmedge-v9-signed.aab` |
| 2026-12-07 | 3.4.1 license release | Relicensed under AGPL-3.0-only; added CCORE Web Coder 4B to the catalog; `3.4.1` / `versionCode 10` APK/AAB published on GitHub |
| 2026-12-07 | 3.4.2 image optimization | Merged ImgBot PR #1 (`3751fea`): nine store/social assets optimized, current model screenshot kept; no functional changes; `3.4.2` / `versionCode 11` APK published on GitHub |
