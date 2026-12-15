# LocalWarmEdge 3.0 — next-release plan

> Current target: **3.6.4 / versionCode 21** (code-mode execution fixes: heredoc/fenced script commands, "use adb" mapped to `[[SHIZUKU]]` without `adb shell`, first-turn no-command nudge; Shizuku rish export notes now create `Download/Shizuku` first and setup defaults to it; includes 3.6.3 direct Shizuku integration and 3.6.2/3.6.1/3.6.0 features).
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
| P15 | Widget consolidation and deterministic targets | DONE | P14 | Removed 4x4; 4x2 deck and 4x1 Quick AI Bar; resolver tests; overlay no longer mutates active chat on open. |
| P16 | Collapsible reasoning UI | DONE | P14 | Shared 48 dp ReasoningBlock in chat + QuickOverlay; reasoning hidden by default. |
| P17 | Warm lifecycle settings and status vocabulary | DONE | P12, P14 | Warm on entry, unload on close, warm on input; manual Unload marker; one Cold/Warming/Warm/Error vocabulary. |
| P18 | Code-mode harness and optional Shizuku guidance | DONE | P12 | Shared `CodeHarness` prompt/capabilities; Termux + server + Android limits; Shizuku detection, link, capability note, bundled `/code-mode` skill, six quick-start task chips (incl. small bash scripts) and step-by-step Termux setup/troubleshooting (Allow restricted settings, permission path, `allow-external-apps` setup + Error Code 2 hint); 96 JVM tests pass. |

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
  `AndroidKeys/localwarmedge-v4-signed.aab`.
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
  `AndroidKeys/localwarmedge-v5-signed.aab`.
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
  `AndroidKeys/localwarmedge-v6-signed.aab`.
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
- `TermuxBridge` sends `com.termux.RUN_COMMAND` to `RunCommandService` and receives stdout, stderr,
  the exit code and Termux setup errors through a `PendingIntent` (`TermuxResultReceiver` +
  `TerminalResultFormat`). The app checks the Termux permission before starting a command.
- `CodingAgent`/`CodingProtocol` implement a bounded 6-command `[[RUN]]` loop against the configured
  OpenAI-compatible endpoint (`RemoteChatClient.complete`).
- `LocalCodingAgent` runs the same bounded loop on the selected on-device LiteRT-LM model. It loads
  one engine for the task, unloads the warm chat engine first to keep a single model copy in RAM and
  cancels the native generation when the coding job is stopped.
- Tools → Coding terminal card: mode chips, folder picker, Open Termux, Test and a Grant permission
  action, laid out with `FlowRow` so every action stays visible on narrow screens.
- `/code task` slash chip in Chat; Ask confirmation dialog; Stop cancels the coding job. `/code`
  setup failures are written to the chat instead of only showing a snackbar.
- README, privacy policy, manifest permission (`com.termux.permission.RUN_COMMAND`) and package
  query updated.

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
- 2026-12-10 follow-up: 88 JVM tests pass and `lintRelease` has 0 errors / 76 warnings after the
  PendingIntent bridge, permission preflight and on-device `/code` agent. Device verification of
  the new bridge and local loop is still pending.

### 3.3 release artifacts
- Version `3.3.0` / `versionCode 7`.
- Signed AAB: `app/build/outputs/bundle/release/app-release.aab`
  (SHA-256 `62AD90A1F891750925100A1426CF820A49327088534F2EB243B24FCDC758A589`), copied to
  `AndroidKeys/localwarmedge-v7-signed.aab`.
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
  `AndroidKeys/localwarmedge-v8-signed.aab`.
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
  `AndroidKeys/localwarmedge-v9-signed.aab`.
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
- AAB copied to `AndroidKeys/localwarmedge-v10-signed.aab`.
- APK published as GitHub release asset; AAB kept locally for Play Console (not uploaded).

### 3.4.2 release artifacts
- Version `3.4.2` / `versionCode 11`; image-optimization maintenance release, no functional changes.
- Merged ImgBot PR #1 as `3751fea`; nine optimized assets kept, current `04-models.png` preserved.
- Signed AAB SHA-256: `376DE1E252E9131D2FF8CFD69CEAC6EBEC89FC4BBB6F6EB78D694714A3CA1E09`.
- Release APK SHA-256: `A05E5B6E56B27054FD38C6E6A6DFE0CDC4FCB25FCD423B7943B3448FAE9746C0`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="11"`, `versionName="3.4.2"`.
- `testDebugUnitTest`: 67 passed; `lintRelease`: 0 errors / 78 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v11-signed.aab`.
- Localized 3.4.2 release notes: en 278, es 277, fr 282, de 280 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

### 3.5.0 release artifacts
- Version `3.5.0` / `versionCode 12`; two-widget layout, collapsible reasoning and warm-lifecycle release.
- Removed the 4x4 `ChatTranscriptWidget`; deck is 4x2 and Quick AI Bar is 4x1.
- Signed AAB SHA-256: `91F18EFCC191D3759DF9594C8A7EFBDA130ACBCC7B7D72804898B30D6E0192F3`.
- Release APK SHA-256: `F247FF67B81D00BBF0EFB2C984E697B448943CBC807F95FC959ACF3F8F0EB535`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="12"`, `versionName="3.5.0"`.
- `testDebugUnitTest`: 82 passed; `connectedDebugAndroidTest`: 6 passed; `lintRelease`: 0 errors / 77 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v12-signed.aab`.
- Localized 3.5.0 release notes: en 359, es 361, fr 368, de 381 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

### 3.5.1 release artifacts
- Version `3.5.1` / `versionCode 13`; About links for PayPal donations and LiteRT-LM Forge.
- Signed AAB SHA-256: `BA572ABD6D73F69BCA57E0D15A885CF65128A603433DAD24AE2CB1DC591695A4`.
- Release APK SHA-256: `DE241367E83B297294A6501E798138E05A4317EA3CD9046219CE5866CBA66DDA`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="13"`, `versionName="3.5.1"`.
- `testDebugUnitTest`: 82 passed; `lintRelease`: 0 errors / 77 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v13-signed.aab`.
- Localized 3.5.1 release notes: en 277, es 300, fr 337, de 320 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

### 3.5.2 release artifacts
- Version `3.5.2` / `versionCode 14`; local `/code`, reliable Termux results and terminal UI fixes.
- Signed AAB SHA-256: `657DA06F550C6F73CF9CBB519C2DF4A28AE3F458D0197C6E152568F3549EC126`.
- Release APK SHA-256: `BDF9A2D9631B482DBB4442A39D454F12BF4A53AFA4C2727B5303DA31EE4CADE4`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="14"`, `versionName="3.5.2"`.
- `testDebugUnitTest`: 88 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v14-signed.aab`.
- Localized 3.5.2 release notes: en 470, es 461, fr 476, de 425 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

### 3.5.3 release artifacts
- Version `3.5.3` / `versionCode 15`; chat opens at the newest message, stream follows the bottom,
  scroll-up pauses following, bottom navigation hides while the keyboard is open.
- Signed AAB SHA-256: `6B4D08FF9D2F92997F8E9362A6CC98E3A32F0E220180AC38254A45F2AE163D84`.
- Release APK SHA-256: `8358DDD60389C9C18B6E618EF769000951B00DAA2ADEFB9A60373B358397832B`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="15"`, `versionName="3.5.3"`.
- `testDebugUnitTest`: 88 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v15-signed.aab`.
- Localized 3.5.3 release notes: en 396, es 410, fr 415, de 394 characters.
- GitHub release assets: APK and APK-only `SHA256SUMS.txt`.

### 3.5.4 release artifacts
- Version `3.5.4` / `versionCode 16`; pins `androidx.fragment:fragment` 1.9.1 (from the stale
  transitive 1.1.0) and lifecycle 2.10.0, clearing the Play "outdated SDK" warning for `fragment`.
  No functional changes; chat, models, widgets and `/code` behave as in 3.5.3.
- Signed AAB SHA-256: `F0950BC0A5A03CF2F53E9C0500FF278C286C78215F2107BF60C7D48D5FB4C4A9`.
- Release APK SHA-256: `318F61704F75B76EE52ADC7592D6A8DF9DF952C202EFAC65A89712653F639C0C`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="16"`, `versionName="3.5.4"`;
  `bundletool validate`: passed.
- `testDebugUnitTest`: 88 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v16-signed.aab`.
- Localized 3.5.4 release notes: en 272, es 335, fr 340, de 315 characters.
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.5.4> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256.

### 3.6.0 release artifacts

- Version `3.6.0` / `versionCode 17`; code-mode harness for local and remote `/code` models, six
  quick-start task chips (including three small bash scripts), optional Shizuku detection/link/
  capability note, step-by-step Termux setup and copyable Error Code 2 fix note.
- Signed AAB SHA-256: `43075091DEFA8BE2A78E97BA54E58E7102A3C24792453973BA7D29DA2B2557B8`.
- Release APK SHA-256: `0491C7EAAC3E5C500E85F6424A43D6022FAB9096978D68F727266B216EE96D96`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="17"`, `versionName="3.6.0"`;
  `bundletool validate`: passed. `apksigner`: verified with v2 scheme, upload certificate SHA-1
  `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6`.
- `testDebugUnitTest`: 96 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v17-signed.aab`.
- Localized 3.6.0 release notes: XML-tag blocks in order en-US 472, de-DE 488, es-ES 475, fr-FR 487
  characters (all under 500).
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.6.0> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256
  (`sha256:0491c7eaac3e5c500e85f6424a43d6022fab9096978d68f727266b216ee96d96`).

### 3.6.1 release artifacts

- Version `3.6.1` / `versionCode 18`; Apache-2.0 license with NOTICE attribution, R8 keep rule for
  Play's edge-to-edge DEX scan, plus 3.6.0 code-mode harness, quick-start chips, optional Shizuku
  guidance and Termux setup flow.
- Signed AAB SHA-256: `C008F60BFD008C3A30ECCF68B8E3381EBE6EFAF250107C77412AACD15D3A35E1`.
- Release APK SHA-256: `984A9A3A521E2F004951454607C710C52E3D6BBC07E8BA8DA9074511A1B42549`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="18"`, `versionName="3.6.1"`;
  `bundletool validate`: passed. `apksigner`: verified with v2 scheme, upload certificate SHA-1
  `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6`. Release mapping keeps
  `androidx.activity.EdgeToEdge`, `ComponentActivity` and `SystemBarStyle` names for Play's
  edge-to-edge scan.
- `testDebugUnitTest`: 96 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v18-signed.aab`.
- Localized 3.6.1 release notes: XML-tag blocks in order en-US 374, de-DE 406, es-ES 423, fr-FR 434
  characters (all under 500).
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.6.1> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256
  (`sha256:984a9a3a521e2f004951454607c710c52e3d6bbc07e8ba8da9074511a1b42549`).

### 3.6.2 release artifacts

- Version `3.6.2` / `versionCode 19`; working Shizuku/rish setup (copyable Termux command, numbered
  steps, Test rish button + diagnostics, updated prompts/skill/docs) plus 3.6.1 Apache-2.0 license
  and edge-to-edge R8 keep rule and 3.6.0 code-mode features.
- Signed AAB SHA-256: `39DEA49C1E3A2A87BD062942F07F38ACCBEC446DA56BD6B9777425FC6A6F1F4A`.
- Release APK SHA-256: `49FF150A23DCF4F858EDE181518361612F1CAA430C33CCA8AF0A43799719D966`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="19"`, `versionName="3.6.2"`;
  `bundletool validate`: passed. `apksigner`: verified with v2 scheme, upload certificate SHA-1
  `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6`. Release mapping keeps
  `androidx.activity.EdgeToEdge`, `ComponentActivity` and `SystemBarStyle` names for Play's
  edge-to-edge scan.
- `testDebugUnitTest`: 98 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v19-signed.aab`.
- Localized 3.6.2 release notes: XML-tag blocks in order en-US 423, de-DE 428, es-ES 453, fr-FR 475
  characters (all under 500).
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.6.2> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256
  (`sha256:49ff150a23dcf4f858ede181518361612f1caa430c33cca8af0a43799719d966`).

### 3.6.3 release artifacts

- Version `3.6.3` / `versionCode 20`; direct Shizuku integration (ShizukuProvider, ShizukuShellService
  UserService + AIDL, `[[SHIZUKU]] <command>` in local/remote agents, Tools state chip + Grant/Test
  Shizuku) and fixed rish setup (rm old read-only files, PKG, MANAGER_APPLICATION_ID, battery
  optimization); includes 3.6.2/3.6.1/3.6.0 features.
- Signed AAB SHA-256: `E35460194693BB96EF849262EBC4AE9ED3D9F075E427C02DFE1CECD80FB9819F`.
- Release APK SHA-256: `B658F609D82C6F46281FADEC66B262B8093E400A669601C5EC1F07DA711E3581`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="20"`, `versionName="3.6.3"`;
  `bundletool validate`: passed. `apksigner`: verified with v2 scheme, upload certificate SHA-1
  `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6`. Release mapping keeps
  `androidx.activity.EdgeToEdge`, `ComponentActivity`, `SystemBarStyle`, `ShizukuShellService` and
  `IShizukuShellService`; release DEX also contains `ShizukuProvider` and `[[SHIZUKU]]`. AAB has
  no model weights or keystores.
- `testDebugUnitTest`: 101 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v20-signed.aab` (SHA-256 matches the built AAB).
- Localized 3.6.3 release notes: XML-tag blocks in order en-US 451, de-DE 473, es-ES 484, fr-FR 490
  characters (all under 500).
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.6.3> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256
  (`sha256:b658f609d82c6f46281fadec66b262b8093e400a669601c5ec1f07da711e3581`).

### 3.6.4 release artifacts

- Version `3.6.4` / `versionCode 21`; code-mode execution fixes (script heredocs/fenced blocks,
  "use adb"/ADB requests mapped to `[[SHIZUKU]]` without `adb shell`, first-turn no-command nudge,
  local output budget 1024 tokens) and rish export notes with `Download/Shizuku` folder + setup
  command path; includes 3.6.3/3.6.2/3.6.1/3.6.0 features.
- Signed AAB SHA-256: `237D0E0F75DB47E536017175C8EEAE113B9618083DA15C717D6E5F4A87FA44C5`.
- Release APK SHA-256: `67E316C91FE4D42D31ED299F8695351842C245AA8ACFDFB12ACB7FC94394A21F`.
- `jarsigner -verify`: `jar verified`; `bundletool`: `versionCode="21"`, `versionName="3.6.4"`;
  `bundletool validate`: passed. `apksigner`: verified with v2 scheme, upload certificate SHA-1
  `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6`. Release mapping keeps
  `androidx.activity.EdgeToEdge`, `ComponentActivity`, `SystemBarStyle`, `ShizukuShellService` and
  `IShizukuShellService`; release DEX also contains `ShizukuProvider`, `[[SHIZUKU]]` and
  `Download/Shizuku`. AAB has no model weights or keystores.
- `testDebugUnitTest`: 104 passed; `lintRelease`: 0 errors / 76 warnings.
- AAB copied to `AndroidKeys/localwarmedge-v21-signed.aab` (SHA-256 matches the built AAB); both
  APK and AAB also copied into local `store-builds/`.
- Localized 3.6.4 release notes: XML-tag blocks in order en-US 484, de-DE 497, es-ES 493, fr-FR 496
  characters (all under 500).
- GitHub release: <https://github.com/host4ideas/LocalWarmEdge/releases/tag/v3.6.4> with APK and
  APK-only `SHA256SUMS.txt`; uploaded APK digest matches the local SHA-256
  (`sha256:67e316c91fe4d42d31ed299f8695351842c245aa8acfdfb12acb7fc94394a21f`).

## P15 - Widget consolidation and deterministic targets

**Status:** DONE — 2026-12-08

### Problem

The home-screen widget set grew to three sizes without a clear split of responsibilities:

| Widget | Size | Problem |
| --- | --- | --- |
| `ChatTranscriptWidget` | 4x4 | It cannot be a real chat because Android widgets cannot host an editable input. Its **Chat** action opens the same selected chat as the deck, so it is redundant surface area. |
| `PreloadedChatDeckWidget` | 4x3 | It is one row taller than needed. Its **Warm** and **Unload** buttons change emphasis when the model starts warming, so the action row looks different before and after load. |
| `AiControlWidget` | 4x1 | **Ask** follows the active profile. Opening **Search Docs** makes the docs chat active, so the next **Ask** reopens the docs chat. |

Root causes found in the current code:

1. `QuickOverlayActivity.onCreate` and `QuickOverlayViewModel.init` persist the requested chat with
   `settings.setActiveProfileId` and `WidgetSelection.setSelectedChatId` **as soon as the overlay
   opens**. Merely pressing **Search Docs** therefore changes the global active chat.
2. `AiControlWidget` computes `chatId` from `activeProfile` and **Ask** uses that id. On a fresh
   install `AppContainer.start()` picks `preloadedChatRepository.first()`, which is **Search My Docs**
   (`sortOrder = 0`). That is why the docs chat wins even before **Search Docs** is pressed, and again
   after it.
3. `PreloadedChatDeckWidget` uses `warmTargetId` from `WidgetSelection`/active/first pinned instead of
   `WarmSnapshot.profileId`, so **Warm/Unload** can target a different chat than the one actually
   loaded.
4. The deck renders a separate **Warm** and **Unload** button and changes which one is emphasized
   from `snapshot.isWarm || snapshot.isLoading`. The action set should be stable; only the single
   toggle label should change.

### Decision

Ship two widgets:

| Widget | Target size | Purpose |
| --- | --- | --- |
| Preloaded Chat Deck | 4x2 | Primary widget: status header, up to four pinned chat shortcuts, one **Warm/Unload** toggle. |
| Quick AI Bar | 4x1 | Slim version of the deck: status header plus **Search Docs**, **Ask** and **Warm/Unload**. |

- Remove the 4x4 `ChatTranscriptWidget` completely: class, receiver, provider XML, strings, updater
  references and documentation.
- Keep the deck as the visual reference. The 4x1 bar uses the same palette, corner radius, status dot,
  typography and button height. Drop the redundant `LocalWarmEdge` wordmark on 4x1 and use the space
  for the chat name and a compact status, both ellipsized.
- Use one `Warm/Unload` toggle on both widgets. The button label is the action; the status dot and
  status label carry the phase. Do not swap button sets or emphasis when `LOADING` starts.
- Reserve a fixed-width status slot (about 52–60 dp) and fixed-weight action buttons so
  `COLD → WARMING` and `Warm → Unload` do not reflow the widget.
- If a role has no resolved chat (empty database), open the app with a short guidance message
  instead of silently falling back to another chat.
- Fix the first-run active chat in `AppContainer.start()`: when no saved profile exists, prefer
  **Quick Assistant** (or the resolver's first non-docs chat), then the first pinned chat, then the
  first chat. A fresh install must not start on **Search My Docs** by accident.
- When the overlay opens the full app, pass `MainActivity.EXTRA_CHAT_ID` with the overlay's current
  chat. Do not mutate the global active profile just to preserve continuity.
- Add a pure `WidgetTargets` resolver in `widget/WidgetTargets.kt`:

```kotlin
data class WidgetTargets(
    val ask: PreloadedChat?,
    val docs: PreloadedChat?,
    val warm: PreloadedChat?,
)

fun resolveWidgetTargets(
    chats: List<PreloadedChat>,
    pinned: List<PreloadedChat>,
    activeId: Long,
    selectedId: Long,
    warmProfileId: Long?,
): WidgetTargets
```

Resolution rules:

| Target | Rule |
| --- | --- |
| `warm` | `warmProfileId` when `READY`, `LOADING` or `ERROR` and that chat still exists; otherwise selected chat, then active chat, then first pinned chat, then first chat. |
| `docs` | First pinned chat with `useDocumentContext`; then any chat with `useDocumentContext`; otherwise `ask` with document search forced on. |
| `ask` | Pinned chat titled **Quick Assistant**; then any pinned non-docs chat; then the active non-docs chat; then the first non-docs chat. Never the docs chat. |

- Stop `QuickOverlayActivity` and `QuickOverlayViewModel` from persisting the requested chat as the
  global active profile **on open**. Persist it only when the user sends a message or chooses
  **Open app**; those are explicit choices. `MainViewModel.selectProfile` remains the only place that
  changes the active chat from a deck card. The 4x1 **Ask** action still resolves its own target and
  never depends on the active profile.
- Pass the resolved chat id explicitly to every `WidgetIntents.quickOverlay(...)` call. Do not rely on
  `settings.activeProfileIdValue()` inside the widgets.

### Work

1. Delete `ChatTranscriptWidget.kt`, `chat_transcript_widget_info.xml`, its manifest receiver and
   `widget_chat_title` / `widget_chat_description` strings. Remove it from `WidgetUpdater`.
2. Add `WidgetTargets.kt` and unit tests covering: docs active + Ask, no docs chat, docs pinned,
   renamed Quick Assistant falls back to a pinned non-docs chat, warm profile priority, deleted active
   chat, and four pinned chats. Reuse the same non-docs preference in `AppContainer.start()` when
   choosing the first-run active profile.
3. Rework `AiControlWidget` to use `WidgetTargets`: **Search Docs** → docs, **Ask** → ask,
   **Warm/Unload** → warm. Keep the three buttons in a fixed order and fixed height. The 4x1 budget is
   8 dp top/bottom padding, 16 dp header, 4 dp gap and 32 dp buttons, so set `minHeight` to about
   70 dp and verify it on a 1-row launcher grid.
4. Change `preloaded_chat_deck_widget_info.xml` to `targetCellHeight="2"`, with a 4x2-friendly
   `minHeight`/`minResizeHeight`/`maxResizeHeight`. A 4x2 cell is roughly 130–140 dp high, so use a
   fixed 128 dp height budget: 8 dp top/bottom padding, 16 dp header, 4 dp gaps, 2×28 dp cards and a
   28 dp toggle. Set `minHeight`/`minResizeHeight` to at least 128 dp. Use title-only 9 sp cards in
   4x2; keep subtitles for 4x3. If the launcher grants less than the budget, fall back to a single
   4-across card row rather than clipping the action row.
5. Replace the deck's Warm/Unload pair with one toggle. Keep the header status dot, phase text and
   action row in fixed positions.
6. Remove the open-time active-profile/WidgetSelection writes from `QuickOverlayActivity` and
   `QuickOverlayViewModel`; persist the chat only after a send or when opening the full app, keeping
   the explicit `EXTRA_CHAT_ID` per overlay.
7. Update `README.md`, `PRIVACY.md`, store listing copy, the current widget documentation and the
   cross-cutting test matrix (replace the chat-widget rows with widget-target and warm-lifecycle
   rows). Do not delete the historical P8/P14 entries in this file; add a “superseded by P15” note.
   Remove current 4x4 references and regenerate widget screenshots.
8. Verify the upgrade path from 3.4.2 with a 4x4 widget already on the launcher. Android should drop
   the removed provider when it processes the package update. Test on the default launcher and one
   OEM launcher; if a ghost remains, document the one-time remove/re-add step in the release notes
   rather than registering a third provider again.

### Acceptance

- The widget picker offers exactly two LocalWarmEdge widgets: 4x1 Quick AI Bar and 4x2 Preloaded Chat
  Deck.
- On the 4x1 bar, **Search Docs** opens the docs chat when one exists; otherwise it opens the resolved
  Ask chat with document search forced on. **Ask** always opens Quick Assistant (or the resolved
  non-docs chat), even immediately after Search Docs. **Warm/Unload** targets the chat reported by
  `WarmSnapshot.profileId` when one is loaded.
- The 4x2 deck renders without clipping at 4x2, opens the correct preloaded chat in the app, and its
  header and action row do not move across `COLD → WARMING → WARM → COLD`. With fewer than four pinned
  chats, missing slots collapse without moving the toggle.
- A chat tap in the deck opens the full app with that chat selected; **Open app** from the overlay also
  opens that same chat via `EXTRA_CHAT_ID`. Merely opening an overlay shortcut does not change the
  global active chat; sending or opening the full app may persist it.
- If a target chat is missing, the action opens the app with guidance instead of using an unrelated
  chat.
- On a fresh install, the app and the 4x1 **Ask** action start on **Quick Assistant**, not
  **Search My Docs**.
- No 4x4 widget remains in the manifest, resources or updater; current user-facing docs describe only
  the two remaining widgets (historical P8/P14 notes are marked superseded).
- `testDebugUnitTest`, `lintRelease`, `assembleDebug` and `assembleRelease` pass.

### Verification

- JVM: resolver tests plus the existing suite (67 tests at plan time).
- Instrumented: `QuickOverlayE2ETest` still opens and closes; add assertions that opening an overlay
  with a different `EXTRA_CHAT_ID` does not change `settings.activeProfileIdValue()` and that
  **Open app** forwards `MainActivity.EXTRA_CHAT_ID`.
- Manual launcher: cold/warming/warm screenshots, Search Docs → Ask sequence, Unload → open app with
  the new warm-on-enter setting both off and on, resize to 4x2 and 4x3, rotate, verify the 4x2
  minimum-height budget on a small launcher grid, and upgrade from 3.4.2 with the 4x4 widget placed.

## P16 — Collapsible reasoning in the app and QuickOverlay

**Status:** DONE — 2026-12-08

### Problem

- `QuickOverlayActivity.QuickTurnView` always renders `turn.thinking` and
  `QuickStreamingView` always renders live thinking. The widget-launched chat has no way to hide it.
- `ChatScreen.ThinkingBlock` uses `TextButton(modifier = Modifier.height(26.dp))`. The control is
  visually cramped and below the 48 dp minimum touch target.
- The 4x4 transcript widget is being removed, so no home-screen transcript should expose reasoning.
  Any future widget preview must use the final answer only and must not render
  `ChatMessage.thinkingContent`.

### Decision

- Add one shared `ui/components/ReasoningBlock.kt` composable used by both the full app and the
  QuickOverlay.
- Default state is collapsed. The header row is at least 48 dp high, uses a chevron and a clear
  **Show reasoning** / **Hide reasoning** label, and keeps the existing code text style when open.
- Completed turns and streaming turns use the same component. Add a stable `requestId` to `QuickTurn`,
  key the QuickOverlay list items by it, and key expansion state by message id or request id so a
  streaming block stays open if the user opened it.
- While streaming with reasoning collapsed, show a subtle “Thinking…” hint so the interface does not
  look stalled before the first answer token.
- Keep reasoning out of widget-rendered text. The overlay is the only widget-launched chat surface
  after P15.

### Work

1. Create `ReasoningBlock(text, initiallyExpanded, stateKey)` with test tags
   `reasoning_toggle` and `reasoning_text`.
2. Replace the private `ThinkingBlock` in `ChatScreen.kt` and use the shared component for both saved
   messages and the live streaming bubble.
3. Add the component to `QuickTurnView` (final turns) and `QuickStreamingView` (live thinking),
   defaulting to collapsed. Add `id`/`requestId` to `QuickTurn` and change the `LazyColumn` to
   `items(turns, key = { it.id })`.
4. Remove the fixed 26 dp height and use a 48 dp minimum touch target with proper horizontal padding.
5. Ensure no widget code reads or displays `thinkingContent`; strip it from any transcript projection
   defensively.
6. Add a Compose UI test that reasoning is hidden by default, expands on tap and collapses again, that
   expansion survives a streaming update, and that the toggle is at least 48 dp.

### Acceptance

- Reasoning is hidden by default in the full chat and in the widget-launched overlay.
- Tapping **Show reasoning** expands it; **Hide reasoning** collapses it; the control is comfortable
  to hit and does not clip.
- Streaming reasoning uses the same collapsible treatment.
- No reasoning text appears in a home-screen widget.
- Unit tests, lint and the Compose UI test pass.

## P17 — Warm lifecycle settings and one status vocabulary

**Status:** DONE — 2026-12-08

### Problem

- `MainViewModel.onAppOpened()` always prewarms the active chat on first app appearance. After
  **Unload** in the widget, opening the app immediately warms the model again.
- `selectProfile`, `saveProfile`, `selectModel` and `setShareChatHistory` also call `client.prewarm`
  without a user setting.
- `QuickOverlayViewModel.onOpened()` always prewarms when the overlay opens.
- Closing a chat or the overlay only disconnects the client; it never unloads.
- Status language is inconsistent: the widget says `WARM` / `HEATING` / `COLD`, the app says
  `Warm · in RAM` / `Warming up…` / `Cold · not loaded`, and the notification says `Pre-warming`.

### Settings

Add three persisted settings in `SettingsRepository`, exposed through `MainViewModel` and shown in
**Settings → Warm behavior**:

| Setting | Key | Default | Behavior |
| --- | --- | --- | --- |
| Warm when I enter the app or chat | `warm_on_enter` | ON | Prewarm the active chat when the app enters the foreground or the Chat tab is opened, if no model is already warm/loading and no manual-Unload marker is set. Preserves 3.4.2 behavior for existing users. |
| Unload when I close the chat | `unload_on_chat_close` | OFF | Unload when the Chat tab is left or the QuickOverlay is dismissed (not when the whole app is merely backgrounded), only if no response is streaming and `WarmTtl.ALWAYS` is not selected. |
| Warm when I start typing | `warm_on_input` | ON | Prewarm once on the first non-blank change to the chat input (typing, dictation or attaching an image). Auto-focus alone does not warm. No-op if already warm/loading or no model is selected. |

`SettingsScreen` already has a **Warm behavior** section for the TTL/notification card and a separate
**Startup** section for unlock/boot prewarm. Add a new **When the model warms** card inside the Warm
behavior section with the three switches; move **Prewarm on screen unlock** and **Prewarm after
reboot** into it, or retitle Startup to **Background warm-up**. Do not leave two sections with the
same title. Add test tags `warm_on_enter_switch`, `unload_on_close_switch` and
`warm_on_input_switch`.

### Behavior rules

- Replace the one-shot `opened` gate with an idempotent `onAppEntered()` called from
  `MainActivity.onStart`. Resolve the active chat with a short timeout; prewarm only when
  `warm_on_enter` is on, the phase is `IDLE` or `ERROR`, and no manual-Unload marker is set. This
  allows returning to the app after a close-unload to warm again when the setting is on, without
  starting a second load while `LOADING`/`READY`.
- Add `onChatSurfaceOpened()` from `ChatScreen`'s `LaunchedEffect(Unit)` so returning to the Chat tab
  after a close-unload also warms when `warm_on_enter` is on. The same phase and manual-cold guards
  apply, and the service’s same-session check keeps it idempotent.
- **Manual Unload must stick:** an explicit **Unload** from a widget, the notification, the app warm
  pill or the overlay warm control sets a transient `manualCold` marker (in-memory, cleared on process
  start). `onAppEntered` skips auto-warm while it is set. Typing, sending, pressing **Warm**, or
  selecting a different chat/model clears it. This keeps Unload meaningful even though `warm_on_enter`
  defaults to ON; without this, the original complaint remains for every default install.
- Gate auto-prewarm in `selectProfile`, `saveProfile`, `selectModel` and `setShareChatHistory` behind
  `warm_on_enter`, and clear the manual marker on those explicit actions. Explicit **Warm** taps and
  `send()` always warm.
- Remove the unconditional `client.prewarm` from `QuickOverlayViewModel.onOpened()`. The overlay
  warms on the first non-blank input when `warm_on_input` is on, or on send.
- **Unload on chat close:** call a shared `onChatSurfaceClosed()` from `ChatScreen`'s `DisposableEffect`
  and from `QuickOverlayActivity.onDestroy` when `isFinishing` (not `onStop`, which also fires for the
  voice recognizer, permission dialogs and other transient stops). Skip configuration changes, the
  “open full app” transition and `PREWARM`/`UNLOAD` modes. Unload only when the phase is `READY`, no
  request is streaming, and the TTL is not **Always warm**.
- `onChatInput` prewarms only on the first non-blank change and only when the phase is `IDLE`. Do not
  automatically retry an `ERROR` state on every keystroke; require explicit **Warm** or send.
- Make widget updates deterministic: `AiWarmService.publishState` already calls `WidgetUpdater`;
  add tests that phase changes update both widgets and that the action label is derived from phase,
  not from stale local state.

### Status vocabulary

Use one shared `WarmStatusText` mapping for the app pill, widgets, notification and overlay:

| Phase | Full label | Compact label | Notification title |
| --- | --- | --- | --- |
| `IDLE` | Cold | `COLD` | LocalWarmEdge |
| `LOADING` | Warming… | `WARMING` | Warming <chat> |
| `READY` | Warm | `WARM` | Warm · <chat> |
| `ERROR` | Needs attention | `ERROR` | Warm engine needs attention |

Remove `HEATING`, `Warming up…` and `Warm · in RAM` as status labels. Keep explanatory detail text
(for example “weights in RAM” or the TTL) separate from the phase label.

### Work

1. Add settings keys, flows, setters and value accessors to `SettingsRepository`; expose collectable
   flows and setters in `MainViewModel`.
2. Add the three switches with descriptions and test tags to `SettingsScreen`.
3. Implement `onAppEntered`, `onChatSurfaceOpened`, `onChatInput`, `onChatSurfaceClosed` and the
   gating rules in `MainViewModel`; wire `MainActivity.onStart`, the ChatScreen `LaunchedEffect`/input/
   dispose callbacks and `QuickOverlayActivity.onDestroy`.
4. Wire the QuickOverlay input field to `onChatInput`; remove its open-time prewarm and forward the
   current chat id to `MainActivity` when opening the full app. In the full app, route the text-field
   change, voice-dictation result and image attach through `onChatInput`.
5. Update the cold helper copy: “warms when you type” when `warm_on_input` is on, otherwise “warms on
   send”. This replaces the current “pre-warming on send” line.
6. Add the transient `manualCold` marker in `AppContainer` (shared by widget/overlay/activity, not
   persisted across process death). Extend `WarmServiceClient.unload`, `WarmBinder.unload` and
   `ACTION_UNLOAD` with a `manual` flag so widget/notification/app-pill/overlay **Unload** sets it
   while TTL/close unload does not. Clear it on any explicit prewarm, send, chat/model selection and
   process start. Add it to the pure policy decisions.
7. Add `WarmStatusText` in the service layer and replace `warmLabel`, `shortLabel`, notification
   titles, the QuickOverlay status line and any “Heating” strings.
8. Add tests for the settings policy and status mapping:
   `WarmPolicyTest` (pure decisions, including manual cold and close-unload guards) and
   `WarmStatusTextTest` (all phases, full and compact).
9. Document the settings in `README.md`, `PRIVACY.md` (no new data collection; local preference only)
   and the settings section of the Play Store checklist. Note that close-unload is skipped when
   **Always warm** is selected.

### Edge cases

- **Widget Unload → open app:** explicit widget/notification Unload sets `manualCold`, so the app stays
  Cold on entry even with **Warm when I enter the app or chat** on. Typing, sending, pressing
  **Warm**, or choosing another chat clears it. Turning warm-on-enter off keeps every entry cold.
- **Close while streaming:** do not unload; the service keeps the request alive and the TTL handles
  the idle unload.
- **Always warm:** explicit close does not unload; the TTL setting wins. Show this in the setting’s
  helper text.
- **Screen rotation:** `onDestroy`/dispose must not unload during a configuration change.
- **Overlay → full app:** set an `openedFullApp` flag before `finish()`; do not unload while
  transitioning, and pass the chat id to the full app.
- **No model:** warm-on-input shows the existing “Import/select a model first” notice, not a crash.
- **Process death:** settings persist; `WarmStatusStore.resetForNewProcess` still reports `COLD` and
  clears the in-memory manual marker.
- **Multiple activities:** only the last chat surface close may unload; guard with the streaming and
  phase checks.

### Acceptance

- Pressing **Unload** in the widget (or the notification) and then opening the app or returning to
  the Chat tab leaves the status **Cold** even with **Warm when I enter the app or chat** on, until
  the user types (if warm-on-input is on), presses **Warm**, sends, or chooses another chat.
- With **Warm when I enter the app or chat** on and no manual Unload, reopening the app or returning
  to the Chat tab warms once and shows `Warming… → Warm`; no duplicate loads.
- With **Unload when I close the chat** on, leaving the Chat tab or dismissing the overlay unloads an
  idle model; returning to the Chat tab warms again when warm-on-enter is on and no manual Unload was
  pressed. A streaming response is never cut off.
- With **Warm when I start typing** on, the first keystroke in the app or overlay starts warming once;
  an error state waits for an explicit retry.
- **Open app** from the QuickOverlay opens the same chat that was in the overlay.
- The app, both widgets, notification and overlay all use the same `Cold/Warming/Warm/Error` words.
- Settings survive process death and are covered by unit tests.
- `testDebugUnitTest`, `lintRelease`, `assembleDebug` and `assembleRelease` pass.

### Regression map

| Reported symptom | Planned check |
| --- | --- |
| 4x4 chat widget opens the same chat as the smaller widgets | 4x4 provider removed; widget picker contains exactly two widgets; upgrade test from 3.4.2. |
| 4x3 deck buttons change when a model loads | 4x2 deck with one toggle; screenshot comparison across `COLD/WARMING/WARM`; fixed status slot. |
| 4x1 **Ask** opens the docs chat | Resolver test with active docs; manual Search Docs → Ask sequence; fresh-install default is Quick Assistant. |
| Reasoning appears in the widget chat with no hide button | QuickOverlay `ReasoningBlock` default collapsed; UI test for show/hide. |
| App **Hide reasoning** button is cramped | 48 dp minimum touch target assertion in the Compose test. |
| Widget **Unload** is undone by opening the app | `manualCold` policy test and manual Unload → open app sequence with warm-on-enter on. |
| Status says warm/heating/warming/cold inconsistently | `WarmStatusTextTest` plus a source grep gate for `HEATING` and `Warming up…` labels. |

### Plan review decisions (2026-12-08)

- Overlay shortcuts stop mutating the global active profile; **Open app** forwards `EXTRA_CHAT_ID` so
  continuity is preserved without the Search Docs → Ask side effect.
- An explicit widget/notification **Unload** sets a transient manual-cold marker, so Unload is not
  immediately undone by the default warm-on-enter behavior.
- The 4x2 deck has a fixed height budget and a 4-across fallback; the action row must never be
  clipped or reflow when the status label changes.
- Close-unload uses `onDestroy`/`isFinishing`, not `onStop`, because transient stops include voice and
  permission dialogs.
- Historical P8/P14 widget entries stay in this file as shipped history and are marked superseded;
  current docs describe only the two remaining widgets.

## P18 — Code-mode harness and optional Shizuku guidance

**Status:** DONE — 2026-12-14

### Goal

Give AI models in `/code` a shared harness that explains the Termux integration, Android limits,
web-server workflow and when to suggest optional Shizuku for advanced ADB-level commands, so people
can build simple projects with AI on Android.

### Work

- Added `core/CodeHarness.kt`: pure-Kotlin framework with `CodeHarnessContext`, `CodeCapability`
  catalog, `shizukuCapabilities()`, `shizukuLimits()`, `shizukuStatus()` and two prompts — full for
  remote endpoints, compact for on-device models. The harness teaches the `[[RUN]]` protocol, fresh
  Termux shells, project/shared-storage paths, `command -v` + `pkg install -y`, non-interactive
  commands, `TerminalSafety` blocks, detached web servers with `curl` checks, the built-in LAN
  preview server, and Shizuku escalation with <https://shizuku.rikka.app/>.
- `CodingProtocol.systemPrompt` / `localSystemPrompt` now delegate to `CodeHarness`;
  `CodingAgent` and `LocalCodingAgent` receive the detected Shizuku status from `MainViewModel`.
- Added `core/ShizukuBridge.kt`: detects the Shizuku package (`moe.shizuku.privileged.api`, declared
  in `<queries>`), opens the app or its official website, and does not embed the Shizuku API or
  start Shizuku. `AppContainer` wires it; `MainViewModel` exposes `shizukuInstalled` and
  `openShizuku()`.
- Tools → Coding terminal card now explains the harness and adds a "Shizuku (optional)" block with
  detection status, capability bullets, limits and a `Get Shizuku`/`Open Shizuku` button plus the
  clickable `https://shizuku.rikka.app/` link.
- Added bundled skill `code-mode` in `assets/skills/code-mode.md` and `docs/skills/code-mode.md`,
  listed in `docs/skills/index.json`; `ExtensionsStore` now uses a versioned bundled-skill seed so
  existing installs receive the new skill without overwriting edited ones.
- Added `docs/CODE-MODE.md`; updated README, website feature card and `CodeHarnessTest`.
- Follow-up (2026-12-14): added `CodeHarness.starterTasks` (three small bash scripts, static site,
  Python todo list, tiny web server) and quick-start chips in Chat and Tools → Coding terminal
  (prefill `/code <prompt>` via `MainScreen` draft state). Added `TermuxBridge.supportsRunCommand()`,
  `openAppSettings()`, `openInstallPage()`, `grantCommand()` and `termuxSetupCommand()`; the Tools
  card now distinguishes a missing/Play-Store Termux build from an ungranted permission, refreshes
  on `ON_RESUME`, offers Get Termux / App settings / Copy grant command / Copy Termux setup, and
  `MainViewModel` preflights RUN_COMMAND support before `/code`.
- Follow-up 2 (2026-12-14): documented the full Termux setup in README, `docs/CODE-MODE.md`, the
  bundled `code-mode` skill (v2, seeded on upgrade) and in-app Tools steps: latest GitHub/F-Droid
  Termux release → Android Settings → Apps → Termux → Allow restricted settings → Android Settings
  → Apps → LocalWarmEdge → App permissions → Additional permissions → Run commands in Termux
  environment → Allow → paste `Copy Termux setup` in Termux (`allow-external-apps=true` replacing
  old value, `termux-reload-settings`, `termux-setup-storage`). `TerminalResultFormat` now maps
  Termux's long Error Code 2 / `allow-external-apps` report to a short actionable hint; the Tools
  card keeps the last Test result visible (`MainViewModel.terminalMessage`).

### Acceptance

- `/code` models receive Termux protocol/limits, server guidance and the Shizuku link/capabilities;
  local and remote prompts share one source of truth.
- Shizuku detection/link/capability note appears in Tools → Coding terminal and opens the app or
  website.
- Quick-start chips in Chat and Tools prefill `/code` tasks; the bash starters create `hello.sh`,
  `tidy.sh` and `count.sh` with `chmod +x`, `bash -n` and a sample run.
- Tools explains why `com.termux.permission.RUN_COMMAND` may be absent (Play Store Termux lacks
  `RUN_COMMAND`; permission belongs to LocalWarmEdge under Additional/Other permissions) and
  offers ADB/Shizuku `pm grant` and Termux setup commands.
- Setup steps include Allow restricted settings, the LocalWarmEdge App permissions path and the
  `allow-external-apps=true` / `termux-reload-settings` / `termux-setup-storage` command; Error
  Code 2 surfaces as a short hint and the last Test status stays visible in Tools.
- Shizuku remains optional and user-managed: no new dependency, no auto-install, no silent root or
  privileged execution, and `TerminalSafety` still blocks destructive commands.
- `testDebugUnitTest`: 96 passed, 0 failed (adds `CodeHarnessTest` starter tasks and
  `TerminalResultFormatTest` Error Code 2 hint).

## 3.5.0 release plan

Completed 2026-12-08.

Recommended order: land the shared `WarmStatusText`, settings keys and manual-cold plumbing first (P17
foundation), then P15 widgets and P16 reasoning, then wire the lifecycle callbacks and settings UI,
and finally release.

After P15–P17:

1. Bump `versionName = "3.5.0"`, `versionCode = 12` in `app/build.gradle.kts`.
2. Update `README.md`, `PRIVACY.md`, `docs/PLAY_STORE.md`, `store-assets/README.md` and widget
   screenshots for the two-widget set.
3. Add localized 3.5.0 release notes (`en-US`, `de-DE`, `es-ES`, `fr-FR`) under 500 characters,
   covering the removed 4x4 transcript widget, the 4x2 deck and 4x1 bar, collapsible reasoning, and
   the three warm-behavior settings.
4. Run `testDebugUnitTest lintRelease bundleRelease assembleRelease`; verify `jarsigner`,
   `bundletool` and `apksigner`; copy the AAB to `AndroidKeys/localwarmedge-v12-signed.aab`.
5. Commit, tag `v3.5.0`, push `main` and the tag, publish a GitHub release with the APK and APK-only
   `SHA256SUMS.txt`, and verify CI.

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
| Widget targets | Docs/Ask/Warm resolver rules | - | Manual Search Docs → Ask sequence |
| Warm lifecycle | Policy guards, manual cold, status labels | Settings switches persist | App/chat entry, Unload → open app, close-unload |
| Reasoning UI | - | Show/Hide + 48 dp toggle | Chat and QuickOverlay screenshots |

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

## 3.5 verification evidence

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 82 tests, 0 failed (adds widget targets, warm policy and status vocabulary) |
| `connectedDebugAndroidTest` | 6 tests, 0 failed on `lwe_test` |
| `lintRelease` | 0 errors / 77 warnings |
| App launch | Release APK 3.5.0 / versionCode 12 installed; first-run opened Quick Assistant, not Search My Docs |
| Settings UI | Warm on entry / unload on close / warm on input switches rendered with the intended defaults |
| Widget providers | `dumpsys appwidget` lists exactly two LocalWarmEdge providers: Quick AI and Preloaded Chat Deck; 4x4 provider absent |
| Widget picker | Launcher shows both widget previews; the retired 4x4 widget is not listed |
| Reasoning | Shared ReasoningBlock replaces the old 26 dp button; overlay and chat use it |
| Release | Signed AAB and APK verified with `jarsigner`, `apksigner` and `bundletool` |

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
| 2026-12-08 | 3.5 widgets | Removed the 4x4 chat widget; 4x2 deck and 4x1 Quick AI Bar share Docs/Ask/Warm targets; Ask no longer follows the docs chat; first run opens Quick Assistant |
| 2026-12-08 | 3.5 reasoning | Added shared 48 dp ReasoningBlock; collapsed by default in chat and QuickOverlay |
| 2026-12-08 | 3.5 warm settings | Added warm-on-entry, unload-on-close and warm-on-input settings; manual Unload marker; unified Cold/Warming/Warm/Error labels; 82 JVM tests |
| 2026-12-08 | 3.5 release | `3.5.0` / `versionCode 12` signed APK/AAB built and verified; 6 connected tests pass; APK + APK-only checksums published |
| 2026-12-09 | 3.5.1 About links | Added `Donate with PayPal` and `Create models` (LiteRT-LM Forge) buttons to Settings → About; README support/converter links; 82 JVM tests pass |
| 2026-12-09 | 3.5.1 release | `3.5.1` / `versionCode 13` signed APK/AAB built and verified; APK + APK-only checksums published |
| 2026-12-10 | Terminal reliability + local `/code` | Termux results via `PendingIntent` and permission preflight; Tools actions wrap and include Grant; `/code` runs on the on-device model with remote fallback; 88 JVM tests, lint 0 errors |
| 2026-12-10 | 3.5.2 release | `3.5.2` / `versionCode 14` signed APK/AAB built and verified; 88 JVM tests; lint 0 errors; APK + APK-only checksums published |
| 2026-12-10 | Chat scrolling + IME | Chat opens at the newest message; streaming follows the bottom, pauses on scroll-up and resumes on send; bottom nav hides and the IME inset gap is removed |
| 2026-12-10 | 3.5.3 release | `3.5.3` / `versionCode 15` signed APK/AAB built and verified; 88 JVM tests; lint 0 errors; APK + APK-only checksums published |
| 2026-12-13 | Play SDK warning | `androidx.fragment:fragment` 1.1.0 reported outdated; pinned 1.9.1 and lifecycle 2.10.0; AAB dependency metadata now records fragment 1.9.1 |
| 2026-12-13 | 3.5.4 build | `3.5.4` / `versionCode 16` signed APK/AAB built and verified; 88 JVM tests; lint 0 errors; AAB ready for Play upload |
| 2026-12-13 | 3.5.4 release | Git tag `v3.5.4` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.5.4 AAB awaits Play upload |
| 2026-12-14 | P18 code-mode harness | Shared `CodeHarness` prompt/capabilities for local + remote `/code`; Termux/server/Android rules; Shizuku detection + link + capability note in Tools; bundled `/code-mode` skill; `docs/CODE-MODE.md`; 94 JVM tests pass |
| 2026-12-14 | P18 follow-up | Quick-start chips in Chat + Tools with three small bash scripts, static site, Python todo and tiny web server; Termux RUN_COMMAND build detection, permission guidance, copyable ADB/Shizuku `pm grant` and Termux setup commands; 95 JVM tests pass |
| 2026-12-14 | P18 follow-up 2 | Termux setup docs/notes updated (latest release, Allow restricted settings, LocalWarmEdge App permissions path, `allow-external-apps=true` + `termux-reload-settings` + `termux-setup-storage`); Error Code 2 mapped to actionable hint and last Test result shown in Tools; bundled skill v2; 96 JVM tests pass |
| 2026-12-14 | P18 follow-up 3 | Added visible copyable “Termux fix for Error Code 2 (allow-external-apps)” note in Tools → Coding terminal with the working `mkdir … allow-external-apps=true …` command and Copy button; docs updated |
| 2026-12-14 | 3.6.0 build | `3.6.0` / `versionCode 17` signed APK/AAB built and verified; 96 JVM tests; lint 0 errors / 76 warnings; XML release notes 472-488 chars; AAB copied to `AndroidKeys/localwarmedge-v17-signed.aab` |
| 2026-12-14 | 3.6.0 release | Git tag `v3.6.0` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.6.0 AAB awaits Play upload |
| 2026-12-14 | License attribution | Added AGPL-3.0-only §7(b) attribution additional term (`NOTICE`, `LICENSE-CHANGE.md`, README): preserve/display “LocalWarmEdge by host4ideas — https://github.com/host4ideas/LocalWarmEdge” in source headers, docs and About/Credits; updated all source headers, website footer, Settings About, and corrected leftover Apache-2.0 headers in `.gitignore`/website CSS/JS |
| 2026-12-14 | License → Apache-2.0 | Relicensed current tree and future releases to Apache-2.0; replaced `LICENSE` with official Apache-2.0 text, rewrote `NOTICE` attribution, updated all source headers/build files/website/app About/README/PLAY_STORE/store listing/feature graphic/THIRD_PARTY_NOTICES, documented license history in `LICENSE-CHANGE.md`; releases ≤3.6.0 keep prior terms |
| 2026-12-14 | Edge-to-edge Play warning | Investigated 3.6.0 Play Console warnings: mapped obfuscated locations to `androidx.activity.EdgeToEdge*`; added R8 keep rule for `androidx.activity.EdgeToEdge.enable*` + keepnames for `ComponentActivity`/`SystemBarStyle` so Play's DEX scan finds the `enableEdgeToEdge()` call site (confirmed in rebuilt release DEX). Deprecated-API warning is androidx.activity's internal fallback code (`setStatusBarColor`/`setNavigationBarColor`/`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`) and cannot be removed while using `enableEdgeToEdge()`; documented in `proguard-rules.pro`. MainActivity/QuickOverlayActivity already call `enableEdgeToEdge()` and Scaffold/insets handle system bars, IME and cutouts. |
| 2026-12-14 | 3.6.1 build | `3.6.1` / `versionCode 18` signed APK/AAB built and verified (Apache-2.0, edge-to-edge R8 keep rule, 3.6.0 features); 96 JVM tests; lint 0 errors / 76 warnings; XML release notes 374-434 chars; AAB copied to `AndroidKeys/localwarmedge-v18-signed.aab` |
| 2026-12-14 | 3.6.1 release | Git tag `v3.6.1` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.6.1 AAB awaits Play upload |
| 2026-12-14 | Shizuku/rish integration | Fixed non-working Shizuku guidance: documented exact rish setup from Shizuku's "Use Shizuku in terminal apps" export (`rish` + `rish_shizuku.dex`, replace `PKG` with `com.termux`, copy to `$PREFIX/bin`, chmod 700/400, authorize Termux, expect `uid=2000(shell)`); added `CodeHarness.rishSetupCommand()`, `rishSetupSteps()`, `RISH_TEST_COMMAND`, `rishTestVerdict()`, Tools Shizuku setup note with Copy button and Test rish button, updated prompts/skill v3/docs; 98 JVM tests |
| 2026-12-14 | 3.6.2 build | `3.6.2` / `versionCode 19` signed APK/AAB built and verified (Shizuku/rish setup + Test rish, Apache-2.0, edge-to-edge keep rule, 3.6.0 features); 98 JVM tests; lint 0 errors / 76 warnings; XML release notes 423-475 chars; AAB copied to `AndroidKeys/localwarmedge-v19-signed.aab` |
| 2026-12-14 | 3.6.2 release | Git tag `v3.6.2` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.6.2 AAB awaits Play upload |
| 2026-12-14 | Direct Shizuku integration | Added Canta-style direct Shizuku support (`dev.rikka.shizuku:api/provider` 13.1.5, `ShizukuProvider`, `ShizukuShellService` UserService + AIDL `IShizukuShellService`, `[[SHIZUKU]] <command>` agent marker, state chip + Grant/Test Shizuku in Tools). Fixed rish setup errors: `rm -f` before copy (Permission denied on read-only DEX), `PKG` replacement, `MANAGER_APPLICATION_ID` for stealth mode, battery-optimization timeout diagnostics; skill v4/bundled v5; 101 JVM tests |
| 2026-12-15 | 3.6.3 build | `3.6.3` / `versionCode 20` signed APK/AAB built and verified (direct Shizuku + rish fixes + 3.6.2/3.6.1/3.6.0 features); 101 JVM tests, lintRelease 0 errors / 76 warnings; AAB contains no model weights or keystores; XML release notes 451-490 chars; AAB copied to `AndroidKeys/localwarmedge-v20-signed.aab` |
| 2026-12-15 | 3.6.3 release | Git tag `v3.6.3` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.6.3 AAB awaits Play upload |
| 2026-12-15 | Code-mode/rish fixes | rish export notes now explain the folder picker cannot select Download itself: create `Download/Shizuku` first and export rish + rish_shizuku.dex there; setup command defaults to `$HOME/storage/shared/Download/Shizuku`. Agent prompts now state it can execute commands, show heredoc script creation, map "use adb"/ADB-level requests to `[[SHIZUKU]] <command>` without `adb shell`, and first-turn no-command nudge was added for local/remote agents. Parser accepts heredocs and fenced multi-line blocks; app strips/routes accidental `adb shell` prefixes to Shizuku. Skill v5 (bundled v6), README/CODE-MODE updated; 104 JVM tests |
| 2026-12-15 | 3.6.4 build | `3.6.4` / `versionCode 21` signed APK/AAB built and verified (code-mode execution + rish export notes + 3.6.3/3.6.2/3.6.1/3.6.0 features); 104 JVM tests, lintRelease 0 errors / 76 warnings; AAB contains no model weights or keystores; XML release notes 484-497 chars; AAB copied to `AndroidKeys/localwarmedge-v21-signed.aab` and local `store-builds/` |
| 2026-12-15 | 3.6.4 release | Git tag `v3.6.4` and GitHub release published with APK + APK-only checksums; uploaded APK SHA-256 verified; 3.6.4 AAB awaits Play upload |
| 2026-12-15 | Azure signing | Created Azure resource group `localwarmedge-signing-rg` + Key Vault `localwarmedge-signing-kv` (`westeurope`, RBAC; current user has Key Vault Secrets Officer) with secrets `localwarmedge-upload-keystore` (base64 JKS), `localwarmedge-upload-password`, `localwarmedge-upload-alias`; added `scripts/build-release-azure.ps1` to fetch/decode keystore + password from Key Vault and pass them to Gradle via `LWE_*` env vars; local `keystore.properties` now holds only the non-secret `azureKeyVault` pointer; docs updated; `signingReport` verified upload cert SHA-1 `9D:B4:61:65:6F:2B:38:59:A2:84:5B:58:0C:84:56:84:75:E0:00:A6` |
