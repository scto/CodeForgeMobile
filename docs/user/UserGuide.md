# CodeForge Mobile – User Guide

> Deutsche Version: [Anwenderhandbuch.md](Anwenderhandbuch.md) · Developer docs (German): [../dev/DeveloperGuide.md](../dev/DeveloperGuide.md) · APK: [../apk/APK-Dokumentation.md](../apk/APK-Dokumentation.md)

CodeForge Mobile is a development environment for Android phones and tablets: two code editors, a terminal with Java and the Android SDK (Termux or Ubuntu), Git, Gradle builds, language servers (LSP), debugger, Compose preview, layout designer, Asset Studio, theme builder, AI agent and plugins from the store in one app.

## 1. Installation and first start

1. Install the APK (see the [APK documentation](../apk/APK-Dokumentation.md)); allow "install unknown apps" for the installing app.
2. The **onboarding** guides you through: intro → permissions (storage, notifications) → Linux environment (Termux or Ubuntu 24.04 via PRoot) → terminal bootstrap → setup.
3. The setup (`codeforge-env`) installs the chosen JDK (17/21/25), the Android SDK (`$PREFIX/opt/android-sdk`), build tools, platform-tools, CMake and the NDK. It needs an internet connection and several minutes. You can switch the environment later under Settings → Terminal → Linux environment.

```mermaid
flowchart LR
    A[Launch app] --> B[Intro]
    B --> C[Permissions]
    C --> D[Unpack bootstrap]
    D --> E["codeforge-env: JDK, SDK, NDK"]
    E --> F[Welcome screen]
```

## 2. Projects

- **New project:** wizard with template groups (Compose, Views, multi-module, Kotlin/JVM, Flutter, plugin projects); more templates come as store plugins. `git init` runs on creation.
- **Workspaces:** several folders in one `.cfm-workspace` file (start screen → New workspace / Open workspace); settings, tasks and launch configurations apply to all folders, `.codeforge/settings.json` per folder.
- **Import:** via the file picker (SAF); the project is copied once into a local folder.
- **Git clone:** clone a repository by URL.
- Default folder: `/storage/emulated/0/CodeForgeMobileProjects/`. IDE data (logs, crash reports, workspace) lives in `.cfm/` inside the project.

## 3. Editor

- Two editors are available (Settings → Editor): **Sora** (default: highlighting, folding, magnifier, sticky scroll) and **xedit** (preview; adds a minimap, rainbow brackets, colour swatches and adjustable line spacing). Both colour with TextMate, Tree-sitter and the language server's semantic tokens. Files open in tabs: the active tab has a ✕, unsaved files a dot before the name, long-press offers "Close / Close others / Close all". Closing with unsaved changes asks to save or discard.
- The **symbol bar** above the keyboard shows characters and actions as tiles; configure it under Settings → Symbol bar.
- **Find & replace** in file and project (regex, case, whole word).
- **Format:** one command for Kotlin, Java, XML and JSON (LSP → `ktlint`/`google-java-format` → built-in formatter), optionally on save.
- **Snippets / live templates:** abbreviations such as `fun`, `fori` in completion, tab stops with `Tab`/`Shift+Tab`; custom snippets in settings.
- **TOML version-catalog hints:** newer versions are shown (`4.0.1 → 4.0.3`) and can be updated one by one or all at once; colour values show a swatch.

### Language servers (LSP)

Completion, hover, signature help, diagnostics, quick fixes, multi-file rename (with preview and undo), outline, definition, references, call hierarchy, inlay hints and folding come from language servers installed as **plugins** from the store – easiest through a language suite (e.g. Kotlin, Java, XML, Python, Dart). The app installs the required programs (e.g. `clang`, `taplo`, npm/pip packages) itself. Which server handles which feature is set per language under Settings → Language servers; the `lsp` section of `~/.codeforge/settings.json` (user) and `<project>/.codeforge/settings.json` (workspace) overrides it – one settings.json per level, as in VS Code.

If a server does not run, check Logcat with the tag `CF-LSP` (start, stderr, exit code).

## 4. Terminal

A real Termux terminal: `pkg install …`, `git`, `gradle`, `codeforge-env`. `codeforge-env pkg <name>` installs large packages (e.g. `clang`) including their dependencies.

- **Sessions:** the bar at the top shows each session as a tab. Tap to switch, long-press to rename, ✕ on the active tab ends the session, "+" opens a new one. The side drawer list remains for many sessions.
- **Extra keys:** ESC, TAB, CTRL, ALT, arrows etc. as tiles above the keyboard; swipe up for the secondary key. Active CTRL/ALT is shown in the accent colour.
- The terminal follows the app's colour scheme (including custom themes); terminal text colours are set under Settings → Terminal.

**Package sources:** Besides the main repository there are the CodeForge repositories **Extras** (terminal and Git tools such as lazygit, gitui, tig, delta, fzf, bat, eza, zoxide, starship) and **Extras2** (Ruby, Lua, Zig, Erlang/Elixir, Scala, Groovy, texlab). Settings → Package manager → "Package sources" icon: add a preset, then "Refresh package lists". Own repositories can be added, edited, enabled/disabled and deleted there ([APT repo](../apt.md)).

## 5. Build, problems and Logcat

- The **build icon (wrench)** opens the bottom panel with the tabs *Output*, *Problems*, *Logcat* and *Tests*; tabs show counters (problems, crashes, failed tests). Collapsed, a handle with status and error/warning counts remains.
- **Message bar:** installs, updates, plugins and language servers report in a fixed bar below the toolbar – one expandable group per tool with progress, share, copy and clear.
- **Task list:** when a Gradle project is opened, `tasks --all` runs once. The arrow next to the task name in the build bar opens a searchable list with icons, description and group; "Run" starts the selected task. The sync icon reloads the list.
- **Problems:** errors from Kotlin, javac, AAPT2 and Gradle are clickable and jump to `line:column` in the editor.
- **Install/launch APK:** after a successful build, install via PackageInstaller and launch; "Build & Run" does both.
- **Logcat:** filter by level, package, tag and text; crashes are grouped and stack-trace lines lead into the editor. Sources: own process, `READ_LOGS` (granted via `adb pm grant`) or ADB loopback.

## 6. Git

Diff, commit, push/pull, graph, stash, tags, rebase, cherry-pick, revert, reset, amend, blame, hunk-wise staging and a conflict editor. Name, email and (HTTPS) token are set under Settings → Git.

## 7. More tools

| Tool | Purpose |
|---|---|
| Compose preview | Render `@Composable` functions live (compiled via `kotlinc` in the terminal) |
| Layout designer | Edit Android layout XML visually (palette, preview, tree, properties, undo/redo) |
| Appearance (Settings) | Light/dark/system, dynamic colour, CodeForge colour scheme, colour schemes from the store |
| Theme builder (project sidebar → Theme) | Material 3 theme for the open project from a seed colour or image, palette style, contrast, spec version, AMOLED (pure black), custom palettes incl. neutral variant, live preview; export as Compose, XML, JSON or MaterialKolor code and apply to `ui/theme` or `themes.xml` of the project (backup in `.codeforge/backup/`), or install as an app colour scheme |
| Asset Studio (project sidebar) | Launcher icon from foreground, background and monochrome (vector XML, SVG or PNG; an existing adaptive XML is resolved), scale and move layers, preview all masks with safe zone, export into the project, as ZIP or folder; drawables from Material icons |
| SVG Studio (plugin) | View SVGs, edit them graphically (shapes, text, colours, gradients), generate them with AI, export as Vector Drawable, ImageVector or PNG |
| Design Studio (plugin) | Figma-like designs with frames, import images/SVG, preview, source view, export as SVG, PDF, HTML, PNG (`.cfdesign`) |
| Dependency updates | Version check for the TOML catalog and `build.gradle(.kts)` |
| Signing, SDK manager, module maker, Java→Kotlin, debugger | see the respective drawer sections |

## 8. AI assistant

Under Settings → AI you store API keys (e.g. Anthropic, OpenAI, Gemini), test the connection and load the available models. The agent reads and edits project files with your approval ([AI agent](Agent.md)); plugins such as SVG Studio use the same provider. Keys are stored on the device encrypted with AES-256-GCM (key in the Android Keystore).

## 9. Settings and About

Settings are grouped into sections:

- **Appearance & Editor:** Appearance (light/dark, dynamic colour, app colour scheme), Editor (font, display, input, gestures, language servers), Color Scheme (editor theme with preview), Code Style (reformat on save per language, indentation), **Keymap** and **Symbols & Macros**, Snippets.
- **Build & Run:** Build & Run (Gradle options, memory, caches), SDK Manager, Keystore Manager.
  **Log output** configures build output, Logcat, problems and tests: colors on/off, line numbers, date and time,
  line wrapping, colored Logcat tags, process/thread ID, dimmed Gradle details and own colors per role (error,
  warning, success, task …) with a preview.
- **Editor bookmarks:** text action menu → Code → “Toggle bookmark”, command palette or F11; Alt+F11 /
  Alt+Shift+F11 jump to the next/previous one. Stored in `.codeforge/bookmarks.json`.
- **Extensions:** Plugins (store), packages, version control, AI and **Use with Claude** (local MCP server with a token for Claude Code/Claude Desktop via `adb forward`).
- **Updates:** intervals for store, SDK manager, packages and app; "Offer pre-releases (beta)" also offers pre-releases as app updates.
- **System:** **Storage** (usage by category, clear caches, delete projects), **Privacy & Data** (no telemetry; crash reports, logs, system info, back up all projects as a zip), projects folder, terminal, logs.
- **Info:** Help, About (version, build, links), Basti.

**Editor extras:** inlay hints show parameter names and types from the language server inside the code. With a mouse or touchpad (mouse mode), right-click opens a menu with copy/paste and the IDE actions. “Re-indent on paste” adapts pasted multi-line code to the target line's indentation. A ruler at 80/100/120 columns reminds you to wrap.

**Keymap:** tap a shortcut and press the new keys; `Esc` cancels, `Backspace` removes the binding. Without a hardware keyboard, compose the chord with the Ctrl/Alt/Shift/Meta chips and a key name (e.g. `P`, `F6`, `Enter`, `/`). Chords that only type text are rejected. Optionally, pressing `Shift` twice opens the command palette.

**Symbols & Macros:** pinned entries appear in this order in the bar above the soft keyboard. Macros insert any text; `$0` places the cursor. Language-specific symbols (e.g. `#` in Python) can be appended automatically.

The app is adaptive (phone, tablet, foldable) and edge-to-edge.

## 10. Troubleshooting

| Problem | Fix |
|---|---|
| App crashes | The crash report is in `.cfm/crash/`; please report it with the version from *About* |
| No completion | Is the language-server plugin installed and active? Check Logcat tag `CF-LSP` |
| Build fails | Open the *Problems* tab; verify JDK/SDK with `codeforge-env` |
| Package not found | Run `pkg update`; large packages via `codeforge-env pkg <name>` |

> **Note:** CodeForge Mobile is under development; the feature set matches [Stand](../dev/status.md).
