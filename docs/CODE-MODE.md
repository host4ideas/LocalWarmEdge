# Code mode — Android coding harness

LocalWarmEdge lets a user build small projects on an Android phone with `/code <task>`. The AI model
plans the work and runs shell commands inside **Termux**, in a project folder the user picks in
**Tools → Coding terminal**. The *code-mode harness* is the small framework that teaches every model
used by `/code` how that environment works, what it cannot do, and when to suggest **Shizuku** for
ADB-level Android commands.

## Why a harness

Small on-device models (270M–4B) and remote endpoints do not know they are driving a Termux shell
on Android. Without a contract they ask questions, emit interactive commands, try `sudo`, start a
web server that blocks until timeout, or claim they can install APKs. The harness fixes that with
one shared, testable prompt and capability catalog instead of per-agent prompt strings.

## Layers

| Layer | File | Role |
| --- | --- | --- |
| Harness | `core/CodeHarness.kt` | Single source of truth for the prompt contract, capability catalog, Shizuku link and capability notes. Pure Kotlin so it is unit-tested on the JVM. |
| Protocol | `core/CodingAgent.kt` (`CodingProtocol`) | `[[RUN]] <command>` wire format, marker parsing, result formatting, 6-step limit. Delegates both prompts to `CodeHarness`. |
| Agent loop | `core/LocalCodingAgent.kt`, `CodingAgent` | Runs the model → one command → Termux → result → model loop on the on-device model or a remote endpoint. |
| Execution | `core/TermuxBridge.kt`, `core/TermuxResults.kt` | Sends `com.termux.RUN_COMMAND` to Termux and receives stdout, stderr, exit code and setup errors through a `PendingIntent`. |
| Safety | `core/TerminalProject.kt` (`TerminalSafety`) | Blocks root, `pm uninstall`, raw block-device writes, `mkfs`, `reboot`, `mount`, `rm -rf /` before Termux starts. |
| Shizuku awareness | `core/ShizukuBridge.kt`, `CodeHarness` | Detects the Shizuku package, opens the app or its website, and feeds Shizuku status into the prompt. Does **not** embed the Shizuku API or start Shizuku. |
| UI | `ui/screens/ExtensionsScreen.kt` | Coding terminal card: Termux setup, modes, project folder, harness note and the optional Shizuku block with link and capabilities. |
| Skill | `assets/skills/code-mode.md`, `docs/skills/code-mode.md` | Bundled `/code-mode` chat skill so normal chat also knows the workflow and when to suggest Shizuku. |

## What every `/code` model is told

`CodeHarness.systemPrompt(CodeHarnessContext(project, localModel, shizukuInstalled))` builds one of
two prompts. Remote endpoints get the full version; on-device models get a compact version with the
`[[RUN]]` contract first to protect small context windows. Both contain:

1. **Shell protocol** — project path, exactly one `[[RUN]] <command>` line per reply, one fresh
   bash shell per command (`&&`/`cd` in the same command), step limit, timeout, output truncation,
   inspect-before-edit and verify-after-change guidance.
2. **Termux runtime on Android** — Linux userland inside Termux's app sandbox, no root/`sudo`/`su`;
   check tools with `command -v`; install missing Termux packages with `pkg install -y <name>`;
   Termux home `/data/data/com.termux/files/home` vs shared storage `~/storage/shared`
   (`/storage/emulated/0/...`); non-interactive flags; blocked command list.
3. **Web servers and previews** — commands that keep running time out, so start servers detached
   (`nohup python3 -m http.server 8765 --bind 127.0.0.1 >server.log 2>&1 &`) and check them with
   `curl` in the next reply; use ports 8000–8999; stop test servers with `pkill`; prefer the
   built-in read-only LAN preview server (**Tools → Local web server**) for static sites.
4. **Optional Shizuku** — what Termux cannot do on Android, the official link
   <https://shizuku.rikka.app/>, how `rish -c '<command>'` exposes ADB-level commands from Termux,
   the capability list and limits, plus the current detection status passed in by the app.
5. **Finishing** — short summary of what was built, how to run or preview it, and any optional
   Shizuku next step.

## Optional Shizuku escalation

Termux runs as its own Android app. It cannot install APKs into Android, change system settings, or
run `pm`, `am`, `settings` or `cmd` as the ADB shell user. When the user asks for advanced Android
functionality on top of code mode, the model suggests **Shizuku** and links to:

**<https://shizuku.rikka.app/>**

Shizuku is an optional, user-managed app. The user installs it and starts it via wireless debugging
(Android 11+) or ADB from a computer (or root); on non-rooted phones it must be started again after
each reboot. It exposes ADB-level access (shell user, UID 2000), not root.

Its shell integration is provided by
[`rish`](https://github.com/RikkaApps/Shizuku-API/tree/master/rish) and needs a one-time setup.
LocalWarmEdge shows these steps, a **Copy** button for the setup command and a **Test rish** button
in **Tools → Coding terminal → Shizuku (optional)**:

1. Start Shizuku.
2. In Shizuku open **Use Shizuku in terminal apps → Export files** and choose **Download**. Shizuku
   exports `rish` (a shell wrapper) and `rish_shizuku.dex`.
3. Paste the rish setup command into Termux:

   ```bash
   cp "$HOME/storage/shared/Download/rish" "$HOME/storage/shared/Download/rish_shizuku.dex" "$PREFIX/bin/" && sed -i 's/PKG/com.termux/g' "$PREFIX/bin/rish" && chmod 700 "$PREFIX/bin/rish" && chmod 400 "$PREFIX/bin/rish_shizuku.dex" && hash -r && rish -c 'id'
   ```

   It copies both files into `$PREFIX/bin`, replaces the exported `rish` placeholder
   `RISH_APPLICATION_ID="PKG"` with `com.termux`, makes `rish` executable and `rish_shizuku.dex`
   read-only (Android 14+ refuses writable DEX files), refreshes PATH and runs `rish -c 'id'`.
4. On first run Shizuku asks to authorize Termux; choose **Allow all the time**. Success prints
   `uid=2000(shell)`.
5. **Test rish** in Tools runs `command -v rish` and `rish -c 'id'` through Termux:
   - `rish is not installed in Termux PATH` → export/setup steps above were not completed.
   - `RISH_APPLICATION_ID` error → `PKG` was not replaced; re-run Copy rish setup.
   - permission/denied error → authorize Termux in Shizuku and make sure Shizuku is running.
   - `uid=2000(shell)` → rish works.

`rish` starts in `/` with `/system/bin/sh` and does not inherit Termux's PATH (under ADB,
`RISH_PRESERVE_ENV` defaults to 0), so the coding agent uses absolute paths such as
`/storage/emulated/0/...`. With rish ready it can run `rish -c '<command>'`.

Capabilities it adds (as listed in the app):

- Install APKs with `pm install` and inspect packages with `pm list packages` / `pm path`.
- Grant or revoke app permissions and app ops with `pm grant` / `appops set`.
- Start, stop and inspect apps, activities and system services with `am`, `dumpsys` and `cmd`.
- Change some Android settings with `settings put` and related ADB-level commands.
- Run commands as the ADB shell user (UID 2000) from Termux with `rish -c '<command>'`.

Limits:

- ADB-level, not root: no access to other apps' private data or system partitions.
- Must be restarted after each reboot on non-rooted phones.
- LocalWarmEdge's `TerminalSafety` still blocks `pm uninstall`, `reboot`, `mount` and other
  destructive commands even when they are wrapped in `rish -c`.
- LocalWarmEdge never installs, starts or silently drives Shizuku. It only detects the Shizuku
  package (`moe.shizuku.privileged.api`), opens the app or website from **Tools → Coding terminal →
  Shizuku (optional)**, copies the rish setup command, runs the **Test rish** probe through
  `TermuxBridge`, and passes the detected status to the model prompt. If Shizuku or rish is
  missing, the model finishes the Termux-only work and explains the next steps.

## Quick start task chips

`CodeHarness.starterTasks` defines one-tap `/code` tasks. They appear as chips in Chat above the
input bar (when the input is empty or starts with `/`) and in Tools → Coding terminal; tapping a
chip prefills `/code <prompt>` without sending automatically.

| Chip | What the agent builds | Verification step in the prompt |
| --- | --- | --- |
| Bash greeting script | `hello.sh` that reads a name (default `Android`) and prints a dated greeting plus file list | `chmod +x`, `bash -n`, sample run |
| Bash file sorter | `tidy.sh` that creates sample files in `demo/` and sorts them into `notes/`, `images/`, `audio/`, `other/` | `chmod +x`, `bash -n`, run and show tree |
| Bash word count | `count.sh` that writes `notes.txt` and prints line/word/char counts and top words | `chmod +x`, `bash -n`, run |
| Static site | `index.html`, `styles.css`, `app.js`, self-contained and mobile-friendly | file check + LAN preview hint |
| Python todo list | `todo.py` CLI storing items in `todos.json` with only the standard library | `python3 -m py_compile` + demo run |
| Tiny web server | `index.html` plus a detached `nohup` server on `127.0.0.1:8765` | `curl` check + stop instructions |

Other projects that fit the bounded loop: a small git repository, data cleanup with Unix tools or
Python, a Node script or tiny server (if Node is installed in Termux), and installing a downloaded
APK or changing a permission with `rish` **after** the user sets up Shizuku.

## Termux setup to run commands

Users must configure both Android and Termux once. The same steps appear in **Tools → Coding
terminal** and in `README.md`:

1. **Download and install the latest Termux release** from
   <https://github.com/termux/termux-app/releases> or
   <https://f-droid.org/packages/com.termux/>. Open Termux once. Do not use the Google Play Store
   build: it is outdated and does not provide the `RUN_COMMAND` API. `TermuxBridge` checks this
   with `supportsRunCommand()` and shows "Termux build lacks RUN_COMMAND" with a **Get Termux**
   button instead of offering a grant that cannot work.
2. **Allow restricted settings for Termux**: Android Settings → Apps → Termux → ⋮ → **Allow
   restricted settings** (Android 13+ / sideloaded builds; some OEMs place it in the app-info
   menu).
3. **Grant the Termux command permission to LocalWarmEdge**: Android Settings → Apps →
   LocalWarmEdge → **App permissions / Permissions** → **Additional permissions** → **Run commands
   in Termux environment** → **Allow**. Some phones label this *Other permissions*. It is a
   dangerous permission defined by Termux (`com.termux.permission.RUN_COMMAND`), so it belongs to
   **LocalWarmEdge**, not Termux. The Tools card refreshes on `ON_RESUME` and offers **Grant
   permission** (system dialog) and **App settings** (LocalWarmEdge app details) buttons.
4. **Enable external apps in Termux**: tap **Copy Termux setup** in Tools → Coding terminal and
   paste the command into Termux once:
   ```bash
   mkdir -p ~/.termux && sed -i '/^allow-external-apps[[:space:]]*=/d' ~/.termux/termux.properties 2>/dev/null; echo 'allow-external-apps=true' >> ~/.termux/termux.properties && termux-reload-settings && termux-setup-storage
   ```
   It replaces any old `allow-external-apps` value with `true`, reloads Termux settings and
   requests shared-storage access for folders like `/storage/emulated/0/Documents/Termux_AI`.
5. Tap **Test** in Tools → Coding terminal; success shows `Terminal OK: ... LWE_TERMUX_OK`.

### Error Code 2: `allow-external-apps` is not enabled

Symptom: tapping **Test** returns Termux's long "Termux Plugin Execution Command Error (2) …
RunCommandService requires `allow-external-apps` property to be set to `true` in
`~/.termux/termux.properties` file" report.

Cause: the permission and Termux build are fine, but step 4 has not been applied (or Termux has
not reloaded its settings). Fix:

1. Run the **Copy Termux setup** command from step 4 in Termux.
2. If it still fails, restart Termux (close sessions or force-stop it), open Termux once, and tap
   **Test** again.
3. Make sure Termux has storage access (`termux-setup-storage`) for the selected folder.

`TerminalResultFormat.friendlyError()` maps this Termux error to a short actionable hint instead of
the diagnostic report, and `MainViewModel.terminalMessage` keeps the last Test result visible in
the Tools card. The Tools card also shows the full `mkdir … allow-external-apps=true …` command as
a visible copyable **“Termux fix for Error Code 2 (allow-external-apps)”** note next to a **Copy**
button.

### Permission missing from Android Settings

- Confirm Termux is the latest GitHub or F-Droid release, not the Play Store build.
- If Termux was installed after LocalWarmEdge, reinstall/update LocalWarmEdge or reboot the phone
  so Android registers the permission.
- Allow restricted settings for Termux first if Android hides or blocks the grant.
- Fallback: grant it with ADB or Shizuku:
  `pm grant ai.host4ideas.localwarmedge com.termux.permission.RUN_COMMAND` (debug builds use
  `ai.host4ideas.localwarmedge.debug`). From a PC: `adb shell pm grant ...`; on-device in Termux
  through Shizuku: `rish -c 'pm grant ...'`. The exact command is shown with a **Copy** button in
  Tools → Coding terminal.

## Extending the harness

- **New capability or note:** add it to `CodeHarness.capabilities()` and/or the relevant prompt
  section, then add assertions in `CodeHarnessTest`. Keep local prompts compact; put long
  explanations in the remote prompt or `docs/CODE-MODE.md`.
- **New user-selectable tool:** expose it through a capability entry and an explicit setting or
  confirmation. Never add hidden network calls, root escalation or automatic Shizuku installs.
- **Bundled skill updates:** keep `app/src/main/assets/skills/code-mode.md` and
  `docs/skills/code-mode.md` identical and listed in `docs/skills/index.json`. Bump
  `BUNDLED_SKILLS_VERSION` in `ExtensionsStore` if an existing install should receive a new bundled
  skill.
- **Deeper Shizuku integration** (for example binding the Shizuku API directly instead of `rish`)
  is intentionally out of scope for this slice. It would add a dependency, a provider entry and a
  separate user-consent flow; the harness is structured so that can be added as another capability
  later.

## Tests

`CodeHarnessTest` covers the Termux protocol, server guidance, Shizuku link/capabilities/status,
local prompt compactness, capability catalog, starter tasks (including small bash scripts) and
delegation from `CodingProtocol`. `TerminalResultFormatTest` covers the friendly Error Code 2 /
`allow-external-apps` hint. `TerminalProjectTest` continues to cover path mapping, blocked commands
and `[[RUN]]` parsing.
