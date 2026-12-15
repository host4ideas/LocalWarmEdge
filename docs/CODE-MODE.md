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
| Shizuku awareness | `core/ShizukuBridge.kt`, `core/ShizukuShellService.kt`, `CodeHarness` | Detects the Shizuku package, opens the app or its website, requests authorization through the Shizuku API and runs `[[SHIZUKU]]` commands through a Shizuku `UserService` (or optional Termux `rish`), and feeds status into the prompt. Never installs or starts Shizuku. |
| UI | `ui/screens/ExtensionsScreen.kt` | Coding terminal card: Termux setup, modes, project folder, harness note and the optional Shizuku block with link and capabilities. |
| Skill | `assets/skills/code-mode.md`, `docs/skills/code-mode.md` | Bundled `/code-mode` chat skill so normal chat also knows the workflow and when to suggest Shizuku. |

## What every `/code` model is told

`CodeHarness.systemPrompt(CodeHarnessContext(project, localModel, shizukuInstalled))` builds one of
two prompts. Remote endpoints get the full version; on-device models get a compact version with the
`[[RUN]]` contract first to protect small context windows. Both contain:

1. **Shell protocol** — project path, one `[[RUN]] <command>` per reply (multi-line heredocs and
   fenced blocks are parsed too, so the agent can create scripts), explicit "you can execute
   commands" guidance, one fresh bash shell per command (`&&`/`cd` in the same command), step
   limit, timeout, output truncation, inspect-before-edit and verify-after-change guidance. Models
   are told to map "use adb" / ADB-level requests to `[[SHIZUKU]] <command>` without an `adb shell`
   prefix (and that Termux has no `adb` binary); the app also strips an accidental `adb shell`
   prefix and routes such commands through Shizuku when authorized. A model that only prints code
   on the first turn gets one reminder to actually execute via `[[RUN]]`.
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

### Direct Shizuku integration (recommended, Canta-style)

LocalWarmEdge declares `rikka.shizuku.ShizukuProvider` (with `dev.rikka.shizuku:api` and
`provider` 13.1.5) and ships a Shizuku `UserService` (`ShizukuShellService`) bound through AIDL
`IShizukuShellService`. It appears in Shizuku's authorized apps after requesting permission:

1. Install Shizuku and start its service.
2. In **Tools → Coding terminal → Shizuku (optional)** the status chip shows `NOT INSTALLED`,
   `NOT RUNNING`, `NOT AUTHORIZED` or `AUTHORIZED`. Tap **Grant Shizuku access** when
   `NOT AUTHORIZED`; approve LocalWarmEdge in Shizuku (**Authorized apps** / **App management**).
3. Tap **Test Shizuku** (`id` via Shizuku): success shows `uid=2000(shell)` (or `uid=0` if Shizuku
   was started with root).
4. `/code` can then run `[[SHIZUKU]] <command>` directly as the ADB shell user. The command is
   checked by `TerminalSafety` first and has a 90 s timeout, 120 s max, 30k char output cap. Use it
   for `pm install`, `pm grant`, `appops`, `am`, `settings`, `cmd`, `dumpsys` and similar system
   commands; keep `[[RUN]]` for project files, scripts, web servers and tests.

### Optional Termux rish fallback

If the user wants `rish -c '<command>'` inside Termux as well (or prefers not to authorize
LocalWarmEdge directly), the Shizuku terminal-apps export still works:

1. Disable battery optimization (**No restrictions**) for both Shizuku and Termux — required on
   Xiaomi/HyperOS/MIUI so binder calls do not time out.
2. Android's folder picker cannot select the **Download** folder itself. First create a subfolder
   such as `Download/Shizuku` (Files app, or `mkdir -p ~/storage/shared/Download/Shizuku` in
   Termux). Then in Shizuku open **Use Shizuku in terminal apps → Export files** and export
   `rish` (shell wrapper with `RISH_APPLICATION_ID="PKG"`) and `rish_shizuku.dex` into
   `Download/Shizuku`.
3. Paste the rish setup command into Termux (**Copy** in Tools):

   ```bash
   rm -f "$PREFIX/bin/rish" "$PREFIX/bin/rish_shizuku.dex" && cp "$HOME/storage/shared/Download/Shizuku/rish" "$HOME/storage/shared/Download/Shizuku/rish_shizuku.dex" "$PREFIX/bin/" && sed -i 's/PKG/com.termux/g' "$PREFIX/bin/rish" && sed -i '1a export MANAGER_APPLICATION_ID="${MANAGER_APPLICATION_ID:-moe.shizuku.privileged.api}"' "$PREFIX/bin/rish" && chmod 700 "$PREFIX/bin/rish" && chmod 400 "$PREFIX/bin/rish_shizuku.dex" && hash -r && rish -c 'id'
   ```

   - The command expects `$HOME/storage/shared/Download/Shizuku`; if you exported into another
     folder, change both source paths in the command.
   - `rm -f` first fixes `cp: cannot create regular file ... Permission denied` when an older
     read-only `rish_shizuku.dex` exists.
   - `sed -i 's/PKG/com.termux/g'` fixes `RISH_APPLICATION_ID is not set` / placeholder errors.
   - The `MANAGER_APPLICATION_ID` line gives stealth-mode Shizuku builds the correct package
     (default `moe.shizuku.privileged.api`; override the env var for a custom stealth package).
   - `chmod 400 rish_shizuku.dex` is required on Android 14+ (writable DEX rejected).
   - Both files must stay in the same folder; `rish` invokes `/system/bin/sh` from `/` without
     Termux's PATH (`RISH_PRESERVE_ENV=0` under ADB), so use absolute paths.
4. Approve Shizuku's prompt for Termux (**Allow all the time**); success prints `uid=2000(shell)`.
5. **Test rish** in Tools runs `command -v rish` and `rish -c 'id'` through Termux and maps errors:
   - missing rish → export/setup not completed.
   - `RISH_APPLICATION_ID` / `PKG` → re-run Copy rish setup.
   - `Request timeout` / `MANAGER_APPLICATION_ID` → disable battery optimization for Termux and
     Shizuku, keep Shizuku running, or set `MANAGER_APPLICATION_ID` for stealth mode.
   - `uid=2000(shell)` → rish works.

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
- LocalWarmEdge never installs, starts or silently drives Shizuku. It detects the Shizuku package
  (`moe.shizuku.privileged.api`), reports `NOT INSTALLED` / `NOT RUNNING` / `NOT AUTHORIZED` /
  `AUTHORIZED`, opens the app or website, requests Shizuku permission for LocalWarmEdge, runs
  **Test Shizuku** and **Test rish** probes, and copies the rish setup command. If Shizuku or rish is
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
- **Shizuku execution paths:** direct Shizuku uses `rikka.shizuku.ShizukuProvider` +
  `ShizukuShellService` UserService (`IShizukuShellService`) authorized from **Tools → Shizuku**;
  Termux `rish` remains the optional fallback. Both go through `TerminalSafety`.

## Tests

`CodeHarnessTest` covers the Termux protocol, heredoc/script and adb-to-Shizuku prompt guidance,
server guidance, Shizuku link/capabilities/status, local prompt compactness, capability catalog,
starter tasks (including small bash scripts) and delegation from `CodingProtocol`.
`TerminalResultFormatTest` covers the friendly Error Code 2 / `allow-external-apps` hint.
`TerminalProjectTest` continues to cover path mapping, blocked commands, `[[RUN]]` parsing with
heredocs/fenced blocks and `adb shell` wrapper stripping.
