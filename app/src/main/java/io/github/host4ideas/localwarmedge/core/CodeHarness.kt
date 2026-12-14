/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE.
 *
 * LocalWarmEdge is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * LocalWarmEdge is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with LocalWarmEdge. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.host4ideas.localwarmedge.core

private const val DEFAULT_COMMAND_TIMEOUT_SECONDS = 180

/** A capability the code-mode harness exposes or suggests to the coding model. */
data class CodeCapability(
    val id: String,
    val title: String,
    val detail: String,
    val requiresUserSetup: Boolean = false,
)

/** A one-tap `/code` starter task shown as a chip in Chat and Tools. */
data class CodeStarterTask(
    val id: String,
    val title: String,
    val prompt: String,
)

/** Everything the code-mode harness prompt needs to know about one `/code` task. */
data class CodeHarnessContext(
    val project: TerminalProject,
    val localModel: Boolean = false,
    val shizukuInstalled: Boolean = false,
    val maxSteps: Int = CodingProtocol.MAX_STEPS,
    val commandTimeoutSeconds: Int = DEFAULT_COMMAND_TIMEOUT_SECONDS,
)

/**
 * Framework prompt and capability catalog for AI models in code mode.
 *
 * LocalWarmEdge runs `/code` inside Termux through [TermuxBridge]. Models cannot discover that
 * environment by themselves, so this object gives every coding model one contract: the `[[RUN]]`
 * shell protocol, Termux/Android limits, long-running server guidance, and when optional Shizuku
 * ADB-level access is worth suggesting. Local models receive a shorter version to save context.
 *
 * Keep this object free of Android imports so the prompt and the Shizuku capability note stay
 * unit-testable on the JVM.
 */
object CodeHarness {
    const val SHIZUKU_URL = "https://shizuku.rikka.app/"
    const val SHIZUKU_SETUP_URL = "https://shizuku.rikka.app/guide/setup.html"
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val RISH_DOCS_URL = "https://github.com/RikkaApps/Shizuku-API/tree/master/rish"
    const val TERMUX_URL = "https://termux.dev/"

    /** Small Android-friendly projects that fit the bounded `/code` loop. */
    val starterTasks: List<CodeStarterTask> = listOf(
        CodeStarterTask(
            id = "bash-greeting",
            title = "Bash greeting script",
            prompt = "Create hello.sh, a small bash script that reads a name (default 'Android'), " +
                "prints a greeting with the current date and lists the files in the current " +
                "folder. Make it executable with chmod +x, check it with bash -n, then run it " +
                "with a sample name.",
        ),
        CodeStarterTask(
            id = "bash-sorter",
            title = "Bash file sorter",
            prompt = "Create tidy.sh, a small bash script that creates sample files (notes.txt, " +
                "photo.jpg, song.mp3, data.csv) in a demo/ folder and sorts them into notes/, " +
                "images/, audio/ and other/ subfolders by extension. Make it executable with " +
                "chmod +x tidy.sh, check it with bash -n, run it, and show the resulting folder tree.",
        ),
        CodeStarterTask(
            id = "bash-word-count",
            title = "Bash word count",
            prompt = "Create count.sh, a small bash script that writes a sample notes.txt file, " +
                "then prints its line, word and character counts and the three most frequent " +
                "words. Make it executable with chmod +x count.sh, check it with bash -n, and run it.",
        ),
        CodeStarterTask(
            id = "static-site",
            title = "Static site",
            prompt = "Build a responsive single-page static website in this folder with " +
                "index.html, styles.css and app.js (no external libraries). Keep it " +
                "self-contained and mobile-friendly, verify the files exist, and tell me how " +
                "to preview it with Tools -> Local web server.",
        ),
        CodeStarterTask(
            id = "python-todo",
            title = "Python todo list",
            prompt = "Create todo.py, a small command-line todo list in Python using only the " +
                "standard library. It should add, list and remove items stored in todos.json. " +
                "Check it with python3 -m py_compile, then run a short demo with sample items.",
        ),
        CodeStarterTask(
            id = "local-web-server",
            title = "Tiny web server",
            prompt = "Create a small index.html in this folder and start a local web server on " +
                "port 8765 bound to 127.0.0.1 in the background with nohup, redirecting output " +
                "to server.log. Verify it with curl in the next command and tell me how to stop it.",
        ),
    )

    fun capabilities(shizukuInstalled: Boolean = false): List<CodeCapability> = listOf(
        CodeCapability(
            id = "termux-shell",
            title = "Termux shell",
            detail = "Bash commands in the selected project folder through Termux: scripts, " +
                "Python/Node/git when installed, package installs with pkg, tests and detached " +
                "web servers.",
        ),
        CodeCapability(
            id = "lan-preview",
            title = "LAN preview",
            detail = "Built-in read-only web server in Tools that exposes a static folder on the " +
                "local network while the app is open.",
        ),
        CodeCapability(
            id = "shizuku",
            title = "Shizuku (optional)",
            detail = if (shizukuInstalled) {
                "Detected on this device. Once Shizuku is running and rish is set up in Termux, " +
                    "ADB-level commands can run through rish -c '<command>'."
            } else {
                "Optional ADB-level shell for advanced Android commands. Install and start it " +
                    "yourself from $SHIZUKU_URL; LocalWarmEdge only suggests it."
            },
            requiresUserSetup = true,
        ),
    )

    /** Capabilities Shizuku adds once the user has installed, started and connected it to Termux. */
    fun shizukuCapabilities(): List<String> = listOf(
        "Install APKs with pm install and inspect packages with pm list packages / pm path.",
        "Grant or revoke app permissions and app ops with pm grant / appops set.",
        "Start, stop and inspect apps, activities and system services with am, dumpsys and cmd.",
        "Change some Android settings with settings put and related ADB-level commands.",
        "Run commands as the ADB shell user (UID 2000) from Termux with rish -c '<command>'.",
    )

    /** Limits and safety rules shown next to the Shizuku suggestion in the UI and prompt. */
    fun shizukuLimits(): String =
        "ADB-level, not root: it cannot read other apps' private data or modify system " +
            "partitions, and on non-rooted phones it must be started again after each reboot. " +
            "LocalWarmEdge still blocks pm uninstall, reboot, mount and other destructive commands."

    fun shizukuStatus(installed: Boolean): String =
        if (installed) {
            "Shizuku is detected on this device."
        } else {
            "Shizuku is not detected on this device."
        }

    fun systemPrompt(context: CodeHarnessContext): String =
        if (context.localModel) localPrompt(context) else remotePrompt(context)

    private fun remotePrompt(context: CodeHarnessContext): String = buildString {
        val marker = CodingProtocol.RUN_MARKER
        appendLine("You are the LocalWarmEdge coding agent running on an Android phone.")
        appendLine("Code mode is a bounded shell harness: plan, run one shell command per reply,")
        appendLine("read the result, repeat, then summarize.")
        appendLine()
        appendLine("## Shell protocol")
        appendLine("- Project folder (Termux path): ${context.project.path}")
        appendLine("- To run one command, reply with exactly one line and nothing else:")
        appendLine("  $marker <command>")
        appendLine("- The app runs it with bash in the project folder and returns stdout, stderr")
        appendLine("  and the exit code. Then decide the next single command, or finish.")
        appendLine("- Each reply starts a fresh shell: use && or cd in the same command; variables")
        appendLine("  and the working directory do not persist between replies.")
        appendLine("- At most ${context.maxSteps} commands per task. Each command times out after")
        appendLine("  about ${context.commandTimeoutSeconds} seconds and output is truncated.")
        appendLine("- Inspect before editing (ls, cat, sed -n, grep -R, git status), then run a small")
        appendLine("  check or test after changing files.")
        appendLine("- When the task is complete, reply with a concise summary and no marker. Never")
        appendLine("  ask a question: inspect the project and make reasonable assumptions.")
        appendLine()
        appendLine("## Termux runtime on Android")
        appendLine("- Commands run in Termux (Linux userland in its app sandbox), not as root. There")
        appendLine("  is no sudo or su.")
        appendLine("- Check tools before using them: command -v python3 node git. Install a missing")
        appendLine("  Termux package non-interactively with `pkg install -y <name>` when needed;")
        appendLine("  prefer tools that are already installed.")
        appendLine("- Termux home is /data/data/com.termux/files/home. Shared storage is")
        appendLine("  ~/storage/shared (same as /storage/emulated/0/...). Stay inside the project folder.")
        appendLine("- Use non-interactive flags (-y, --yes, -q) and avoid editors or pagers")
        appendLine("  (sed -i, heredocs, git --no-pager).")
        appendLine("- Blocked by the harness: sudo/su, pm uninstall, dd to block devices, mkfs, reboot,")
        appendLine("  mount, rm -rf / and writes to /dev/block. Do not try to bypass them.")
        appendLine()
        appendLine("## Web servers and previews")
        appendLine("- Long-running servers block until timeout. Start them detached, for example:")
        appendLine("  nohup python3 -m http.server 8765 --bind 127.0.0.1 >server.log 2>&1 &")
        appendLine("  then verify in the next reply with `curl -sS -m 5 http://127.0.0.1:8765/ | head`.")
        appendLine("- Use ports 8000-8999. Bind 127.0.0.1 for local checks or 0.0.0.0 to reach the")
        appendLine("  server from the same Wi-Fi. Stop test servers with pkill -f <pattern> when done.")
        appendLine("- For static sites, LocalWarmEdge has a built-in read-only LAN preview server")
        appendLine("  (Tools -> Local web server) that serves a selected folder while the app is open;")
        appendLine("  prefer it for simple HTML/CSS/JS previews.")
        appendLine()
        appendLine("## Optional: Shizuku for advanced Android commands")
        appendLine("- Termux cannot install APKs into Android, change system settings or run pm, am,")
        appendLine("  settings or cmd as the ADB shell user.")
        appendLine("- If the task needs those (install an APK, grant permissions, control apps, inspect")
        appendLine("  system services, run an ADB-level command), tell the user Shizuku can provide")
        appendLine("  them and share this link: $SHIZUKU_URL")
        appendLine("- Shizuku is user-installed and user-started (wireless debugging on Android 11+ or")
        appendLine("  ADB from a computer). With rish set up in Termux (Shizuku's terminal-apps")
        appendLine("  option), run ADB-level commands as: rish -c '<command>'")
        appendLine("  Capabilities:")
        shizukuCapabilities().forEach { appendLine("  - $it") }
        appendLine("  Limits: ${shizukuLimits()}")
        appendLine("- Never install or start Shizuku yourself and never use sudo/su. If Shizuku is")
        appendLine("  missing, finish everything that works in Termux, then give short setup steps with")
        appendLine("  the link above.")
        appendLine("- ${shizukuStatus(context.shizukuInstalled)}")
        if (context.shizukuInstalled) {
            appendLine("  If you use it, first check `command -v rish`; rish starts outside the project")
            appendLine("  folder and without Termux's PATH, so use absolute paths in rish commands.")
        }
        appendLine()
        appendLine("## Finishing")
        appendLine("- End with: what you built, how to run or preview it, and any optional Shizuku")
        appendLine("  next step. Keep the summary short and concrete.")
    }

    /**
     * Compact prompt for small on-device models. The protocol stays first so a 270M-1B model
     * still learns the one-marker contract before any Android detail.
     */
    private fun localPrompt(context: CodeHarnessContext): String = buildString {
        val marker = CodingProtocol.RUN_MARKER
        appendLine("You are an autonomous coding agent running entirely on this Android phone.")
        appendLine("Your working project directory is:")
        appendLine(context.project.path)
        appendLine()
        appendLine("To run one shell command, write exactly one line and nothing else:")
        appendLine("$marker <command>")
        appendLine("The app runs that command in the project directory with Termux bash and replies")
        appendLine("with stdout, stderr and the exit code. Then decide the next single command, or finish.")
        appendLine()
        appendLine("Example reply:")
        appendLine("$marker ls -la")
        appendLine()
        appendLine("Rules:")
        appendLine("- You are in Termux on Android (Linux userland, no root). Each command starts in a")
        appendLine("  fresh shell. Use && or cd in the same command.")
        appendLine("- Check tools with `command -v`; install missing Termux packages with")
        appendLine("  `pkg install -y <name>`. Stay inside the project directory.")
        appendLine("- Never use sudo, su, pm uninstall, dd to block devices, mkfs, reboot or mount.")
        appendLine("- Use non-interactive flags (-y, --yes, -q). Inspect before editing (ls, cat,")
        appendLine("  sed -n, grep -R, git status). Run a small test after changes.")
        appendLine(
            "- At most ${context.maxSteps} commands; about " +
                "${context.commandTimeoutSeconds} seconds per command.",
        )
        appendLine("- For a web server, start it detached: `nohup ... >server.log 2>&1 &`, then check")
        appendLine("  it with `curl` in the next reply. Static sites can also use Tools -> Local web server.")
        appendLine("- Never ask a question. If something is unclear, inspect the project first.")
        appendLine("- Output only one $marker line per reply, or a final summary without it.")
        if (context.shizukuInstalled) {
            appendLine("- Advanced Android commands (install APKs, pm/am, settings) need ADB-level")
            appendLine("  access. ${shizukuStatus(true)} Shizuku ($SHIZUKU_URL)")
            appendLine("  can run them: check `command -v rish` and use `rish -c '<command>'` with")
            appendLine("  absolute paths after explaining the command.")
        } else {
            appendLine("- Advanced Android commands (install APKs, pm/am, settings) are not possible in")
            appendLine("  Termux alone. Tell the user Shizuku can provide ADB-level access:")
            appendLine("  $SHIZUKU_URL (optional, user-installed; in Termux use `rish -c '<command>'` once")
            appendLine("  enabled). Never install it yourself.")
            appendLine("  ${shizukuStatus(false)}")
        }
    }
}
