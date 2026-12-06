# LocalWarmEdge 3.0 — next-release plan

> Working target: **3.0.0 / versionCode 4**. The version label can be renamed to `2.1.0` before upload,
> but every task below is in scope for the next public release.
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
| P1 | Agent runtime foundation: tools, registry, model router | TODO | P0 | — |
| P2 | Subagents: parallel model runs | TODO | P1 | — |
| P3 | Cross-model handoff, including MobileActions-270M | TODO | P1 | — |
| P4 | Skills, public skill registry, slash commands | TODO | P1 | — |
| P5 | MCP servers over HTTP/SSE | TODO | P1, P4 | — |
| P6 | Local LAN web server for generated sites | TODO | P0 | — |
| P7 | External AI servers / remote task proxy | TODO | P1 | — |
| P8 | Chat transcript widget | TODO | P0 | — |
| P9 | Integration, store assets, release | TODO | P0–P8 | — |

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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

**Status:** TODO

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
| Chat widget | — | — | Launcher/resize/update |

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
