<div align="center">

<img src="docs/assets/basti.gif" alt="Basti, a pixel-art Golden Retriever wagging his tail" width="96" height="96">

# CodeForge Mobile

### A full Android IDE for your phone – editor, terminal, Git, language servers, build and plugins

[![Version](https://img.shields.io/badge/Version-3.15.34-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/AGP-9.5.3-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Compose_BOM-2026.08.00-4285F4.svg?style=for-the-badge&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Design](https://img.shields.io/badge/Design-UI3-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![License](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](LICENSE)

[Download](https://github.com/scto/CodeForgeMobile/releases) • [Website](https://scto.github.io/CodeForgeMobile/) • [Plugin store](https://scto.github.io/codeforge-store/) • [User guide](docs/user/Anwenderhandbuch.md) • [🇩🇪 Deutsch](README_DE.md)

</div>

CodeForge Mobile is a native Android IDE written in Kotlin and Jetpack Compose. It brings the tools of a desktop
IDE to phones, tablets and foldables: the Sora code editor with TextMate highlighting, a real Termux shell with JDK,
Android SDK, NDK and Gradle, Git, language servers, a debugger, Compose preview, a layout designer, an AI agent and a
plugin system modelled on VS Code – all on the device, no PC required.

*Dedicated to Basti, my Golden Retriever – [meet him](https://scto.github.io/CodeForgeMobile/basti/) (in the app:
Settings → About Basti).*

> **Status:** active development. Releases are published as pre-releases on
> [GitHub Releases](https://github.com/scto/CodeForgeMobile/releases); every push to `main` builds a debug APK in CI.

---

## 📸 Screenshots

| Start | New project | Setup |
|:---:|:---:|:---:|
| <img src="docs/screenshots/welcome-dark.png" width="230" alt="Start screen with recent projects"> | <img src="docs/screenshots/project-wizard-light.png" width="230" alt="Project wizard with template groups"> | <img src="docs/screenshots/toolchain-dark.png" width="230" alt="Setup: choose JDK, SDK and NDK versions"> |
| *Recent projects, workspaces, terminal* | *Templates for Compose, Views, Flutter, Kotlin/JVM* | *JDK, SDK, build tools and NDK in one step* |

| Editor | Problems | AI agent |
|:---:|:---:|:---:|
| <img src="docs/screenshots/editor-tabs-dark.png" width="230" alt="Editor with tabs"> | <img src="docs/screenshots/build-problems-dark.png" width="230" alt="Bottom panel with build problems"> | <img src="docs/screenshots/agent-light.png" width="230" alt="AI agent with tool calls and plan"> |
| *Tabs, unsaved marker, folding* | *Clickable errors with filters* | *Reads and edits files, plans, asks before acting* |

| Debugger | Appearance | Theme builder |
|:---:|:---:|:---:|
| <img src="docs/screenshots/debug-dark.png" width="230" alt="Debug panel"> | <img src="docs/screenshots/appearance-light.png" width="230" alt="Appearance settings with colour schemes"> | <img src="docs/screenshots/theme-builder-dark.png" width="230" alt="Theme builder for your own projects"> |
| *Call stack, variables, breakpoints* | *App colour schemes from the store* | *Material 3 themes for your apps* |

<details>
<summary>Light and dark variants of every screen</summary>

| Light | Dark |
|:---:|:---:|
| <img src="docs/screenshots/welcome-light.png" width="200" alt="Start (light)"> | <img src="docs/screenshots/welcome-dark.png" width="200" alt="Start (dark)"> |
| <img src="docs/screenshots/welcome-empty-light.png" width="200" alt="First start (light)"> | <img src="docs/screenshots/welcome-empty-dark.png" width="200" alt="First start (dark)"> |
| <img src="docs/screenshots/project-wizard-light.png" width="200" alt="Project wizard (light)"> | <img src="docs/screenshots/project-wizard-dark.png" width="200" alt="Project wizard (dark)"> |
| <img src="docs/screenshots/toolchain-light.png" width="200" alt="Setup (light)"> | <img src="docs/screenshots/toolchain-dark.png" width="200" alt="Setup (dark)"> |
| <img src="docs/screenshots/editor-tabs-light.png" width="200" alt="Editor (light)"> | <img src="docs/screenshots/editor-tabs-dark.png" width="200" alt="Editor (dark)"> |
| | <img src="docs/screenshots/editor-folding-dark.png" width="200" alt="Code folding"> |
| <img src="docs/screenshots/build-problems-light.png" width="200" alt="Problems (light)"> | <img src="docs/screenshots/build-problems-dark.png" width="200" alt="Problems (dark)"> |
| <img src="docs/screenshots/agent-light.png" width="200" alt="AI agent (light)"> | <img src="docs/screenshots/agent-dark.png" width="200" alt="AI agent (dark)"> |
| <img src="docs/screenshots/debug-light.png" width="200" alt="Debugger (light)"> | <img src="docs/screenshots/debug-dark.png" width="200" alt="Debugger (dark)"> |
| <img src="docs/screenshots/appearance-light.png" width="200" alt="Appearance (light)"> | <img src="docs/screenshots/appearance-dark.png" width="200" alt="Appearance (dark)"> |
| <img src="docs/screenshots/theme-builder-light.png" width="200" alt="Theme builder (light)"> | <img src="docs/screenshots/theme-builder-dark.png" width="200" alt="Theme builder (dark)"> |
| <img src="docs/screenshots/about-light.png" width="200" alt="About (light)"> | <img src="docs/screenshots/about-dark.png" width="200" alt="About (dark)"> |
| <img src="docs/screenshots/about-basti-light.png" width="200" alt="About Basti (light)"> | <img src="docs/screenshots/about-basti-dark.png" width="200" alt="About Basti (dark)"> |

</details>

Generated with Compose screenshot tests (Roborazzi + Robolectric, sample data, English locale):
`./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'`. Fonts and system bars differ slightly from a real
device.

---

## ✨ Features

**Editor** – Sora editor (own fork with code folding), TextMate grammars and themes from plugins, tabs, find and replace across files and workspace folders, snippets and live templates, formatter (language server →
ktlint/google-java-format → built-in), outline, magnifier, sticky scroll, symbol keys above the keyboard.

**Language servers** – completion, hover, diagnostics, quick fixes, rename across files with preview, definition,
references and document outline. Servers for Kotlin, Java, XML, Python, TypeScript, Rust, Go, C/C++, Dart and many
more come as store plugins and install their programs automatically.

**Terminal and toolchain** – a real Termux shell (`com.codeforge.app` prefix) and optionally Ubuntu via PRoot.
`codeforge-env` installs JDK 17/21/25, Android SDK platforms, build tools, NDK, CMake and Gradle; the SDK manager
and package manager are graphical front ends that follow the selected environment.

**Build, run and debug** – Gradle builds on the device with live output, a problems tab that jumps to the line,
one-tap APK install and launch, Logcat with crash grouping, keystore management and APK signing, and a debugger with
breakpoints, call stack, variables and expression evaluation.

**Git** – JGit panel with staging per hunk, commit, push/pull, branches, stash, tags, rebase, cherry-pick, blame,
conflict editor, GitHub login and repository selection in multi-root workspaces.

**Workspaces** – modelled on VS Code: `.code-workspace`-style workspace files with several folders, settings per
user/workspace/folder, tasks and launch configurations, profiles, workspace trust and per-folder editor settings.

**AI agent** – chat with tool calls that read, search and edit project files, plans with to-dos, approval modes
(ask/auto/plan), MCP servers and skills (installable from Git repositories, marketplaces or ZIP archives).

**Design tools** – Compose preview, visual layout designer for XML layouts, Asset Studio (icons and drawables),
theme builder for Material 3 themes (seed colour or image, Compose and XML output), module maker.

**Design** – the whole app follows the [UI3 design system](docs/design/UI3-DESIGNSYSTEM.md) (`:libs:ui3-kit`):
compact 48 dp bars, hairlines instead of shadows, CodeForge colours, light/dark, dynamic colour and store colour
schemes. Suggestions for a calmer workspace: [docs/design/UI-AUFRAEUMEN.md](docs/design/UI-AUFRAEUMEN.md).

---

## 🧩 Plugins

The plugin system is modelled on VS Code: declarative plugins (colour schemes, grammars, snippets, language servers,
formatters, tools, project templates) and code plugins in Kotlin with their own Compose UI (sidebar views, tool
windows, editor views, status bar, commands, menus, key bindings, settings pages). Code plugins either run in the app
process or, with `"sandbox": true`, in an isolated process.

| Kind | In this repo | Examples |
|---|---:|---|
| Code plugins (`plugins/code/`) | 59 | Git Graph, GitLens, Error Lens, Todo Tree, REST client, Hex editor, Composable Map |
| Tool, language server and formatter plugins (`plugins/tools/`) | 60 | AGP 9 migration, Kotlin/Java/Python/Rust language servers, ktlint |
| Colour schemes (`plugins/themes/`, `plugins/textmate/`) | 31 | Dracula, Catppuccin, Ayu, One Dark |
| Terminal colour schemes (`plugins/terminal/`) | 11 | Solarized, Gruvbox |
| Project templates (`plugins/project-templates/`) | 39 | Compose, multi-module, Flutter, plugin templates |

Every plugin has its own README with features, usage, settings, requirements and permissions – generated from its
`plugin.json` by `python3 scripts/generate_plugin_readmes.py` and shown in the store as the long description.
Developer docs: [plugin system](docs/plugins/plugin-system.md), [developer guide](docs/plugins/entwickler-leitfaden.md),
[UI3 for plugins](docs/plugins/oberflaechen-ui3.md), [catalogue](docs/plugins/katalog.md).

**New: Composable Map** – maps every `@Composable` of a project and exports the overview as SVG and PNG
([README](plugins/code/composable-map/README.md)). Example for `feature/git` of this repository:

<img src="docs/screenshots/composable-map-feature-git.svg" alt="Composable Map of feature/git: columns from screens to small building blocks, one curve per call" width="100%">

---

## 🏗️ Architecture

Clean Architecture (UI → Domain → Data), MVI per screen with immutable UI states, Kotlin coroutines and Flow, Hilt,
Proto DataStore and Gradle convention plugins. About 130 Gradle modules:

```text
app/                 entry point, navigation, workspace (rail, panels, editor tabs, bottom panel)
core/                domain, data, datastore, designsystem, ui, resources (strings in 6 languages), navigation
feature/             26 features: editor, filetree, terminal, git, agent, search, build, debug, sdkmanager,
                     projectwizard, settings (incl. store), plugins, themebuilder, layoutdesigner, assetstudio …
libs/                31 engines without screens: terminal-engine, lsp-client, plugin-api/-impl/-sandbox,
                     ui3-kit, agent, gradle-tooling-bridge, code-tools, termux-* (vendored, GPLv3) …
plugins/code/        bundled code plugins (Kotlin, Compose)
plugins/tools/ plugins/themes/ plugins/textmate/ plugins/terminal/ plugins/project-templates/   declarative plugins
plugins/lsp/         own language servers in Rust (AIDL, .properties, logs, Smali)
store-site/          plugin store (catalogue, web store, publishing)
```

| Category | Technology | Version |
|---|---|---|
| Language | Kotlin | 2.2.21 |
| Build | Gradle / AGP / KSP | 9.9.4 / 9.5.3 / 2.3.15 |
| UI | Jetpack Compose BOM, Material 3 | 2026.08.00 |
| DI | Hilt | 2.59.2 |
| Editor | Sora Editor (fork `codeforgemobile-sora-editor`) | 0.24.7-cfm.1 |
| Git | Eclipse JGit | 6.10.0 |
| SDK | minSdk / targetSdk / compileSdk | 26 / 28 (Termux exec) / 37 |
| Quality | detekt / ktlint / Roborazzi | 2.0.0-alpha.5 / 14.2.0 / 1.81.0 |

---

## 🚀 Getting started

**Use the app:** download the APK from [Releases](https://github.com/scto/CodeForgeMobile/releases), install it on
Android 8.0 or newer and follow the setup (permissions → environment → choose JDK/SDK/NDK). The app updates itself
from `update.json`.

**Build it yourself:**

```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug
./gradlew detekt                                   # quality gate (config/detekt)
./gradlew :plugins:code:<name>:packagePlugin       # build a code plugin → plugins/code/out/<name>/
```

Requirements: JDK 21, Android SDK platform 37. The Termux bootstrap for the `com.codeforge.app` prefix comes from
the APT repository [terminal-packages-codeforge](https://github.com/scto/terminal-packages-codeforge)
([guide](build_codeforge_repo.md)).

---

## 📚 Documentation

* [User guide](docs/user/Anwenderhandbuch.md) and [website](https://scto.github.io/CodeForgeMobile/)
* [CHANGELOG.md](CHANGELOG.md) · [STATUS.md](STATUS.md)
* Design: [UI3 design system](docs/design/UI3-DESIGNSYSTEM.md), [migration plan](docs/design/UI3-MIGRATIONSPLAN.md),
  [cleaner UI proposals](docs/design/UI-AUFRAEUMEN.md)
* Development: [architecture decisions](docs/dev/architektur-entscheidungen.md),
  [configuration files](docs/dev/konfigurationsdateien.md), [workspace concept](docs/dev/workspace-konzept.md),
  [language servers](docs/dev/sprachserver.md), [Termux integration](docs/dev/termux-integration.md)
* Plugins: [plugin system](docs/plugins/plugin-system.md), [API reference](docs/plugins/api-referenz.md),
  [store](docs/store.md)

---

## 📄 License

**GNU GPL v3** – see [LICENSE](LICENSE). Termux provenance and consequences: [docs/sub/NOTICE.md](docs/sub/NOTICE.md).

<div align="center"><sub>Built with ❤️ for developers who code on the go.</sub></div>
