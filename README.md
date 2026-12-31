<div align="center">

<img src="docs/assets/basti.gif" alt="Basti, a pixel-art Golden Retriever wagging his tail" width="96" height="96">

# CodeForge Mobile

### A complete Android IDE on your phone: editor, terminal, Git, language servers, build, debugger, design tools and plugins

[![Version](https://img.shields.io/badge/Version-3.15.36-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![AGP](https://img.shields.io/badge/AGP-9.5.3-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Plugin API](https://img.shields.io/badge/Plugin_API-11-F97316.svg?style=for-the-badge)](docs/plugins/api-referenz.md)
[![Design](https://img.shields.io/badge/Design-UI3-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![License](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](LICENSE)

[Download](https://github.com/scto/CodeForgeMobile/releases) • [Website](https://scto.github.io/CodeForgeMobile/) • [Plugin store](https://scto.github.io/codeforge-store/) • [User guide](docs/user/UserGuide.md) • [🇩🇪 Deutsch](README_DE.md)

</div>

CodeForge Mobile is a native Android IDE written in Kotlin and Jetpack Compose. It brings the tools of a desktop IDE
to phones, tablets and foldables – without a PC: two code editors (Sora and xedit) with TextMate and Tree-sitter
highlighting, a real Termux shell (optionally Ubuntu via PRoot) with JDK, Android SDK, NDK and Gradle, Git, language
servers, a debugger, Compose preview, layout designer, Asset Studio, theme builder, an AI agent and a plugin system
modelled on VS Code with its own store.

*Dedicated to Basti, my Golden Retriever – [meet him](https://scto.github.io/CodeForgeMobile/basti/) (in the app:
Settings → About Basti).*

> **Status:** active development. Releases appear as pre-releases on
> [GitHub Releases](https://github.com/scto/CodeForgeMobile/releases); every push to `main` builds and checks a debug
> APK in CI. Device tests are run by the maintainer ([checklist](docs/dev/geraetetest-checkliste.md)).

---

## 📸 Screenshots

| Start | New project | Setup |
|:---:|:---:|:---:|
| <img src="docs/screenshots/welcome-dark.png" width="230" alt="Start screen with recent projects and workspaces"> | <img src="docs/screenshots/project-wizard-light.png" width="230" alt="Project wizard with template groups"> | <img src="docs/screenshots/toolchain-dark.png" width="230" alt="Setup: choose JDK, SDK and NDK"> |
| *Recent projects, workspaces, terminal* | *Compose, Views, Flutter, Kotlin/JVM, plugins* | *JDK, SDK, build tools and NDK in one step* |

| Editor | Problems | AI agent |
|:---:|:---:|:---:|
| <img src="docs/screenshots/editor-tabs-dark.png" width="230" alt="Editor with tabs"> | <img src="docs/screenshots/build-problems-dark.png" width="230" alt="Bottom panel with build problems"> | <img src="docs/screenshots/agent-light.png" width="230" alt="AI agent with tool calls and plan"> |
| *Tabs, unsaved marker, folding* | *Clickable errors with filters* | *Reads and edits files, plans, asks before acting* |

| Asset Studio | Theme builder | Debugger |
|:---:|:---:|:---:|
| <img src="docs/screenshots/asset-studio-dark.png" width="230" alt="Asset Studio with launcher icon layers and mask preview"> | <img src="docs/screenshots/theme-builder-dark.png" width="230" alt="Theme builder for Material 3 themes"> | <img src="docs/screenshots/debug-dark.png" width="230" alt="Debug panel"> |
| *Adaptive icons: layers, masks, export* | *Material 3 themes like MaterialKolor* | *Call stack, variables, breakpoints* |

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
| <img src="docs/screenshots/asset-studio-light.png" width="200" alt="Asset Studio (light)"> | <img src="docs/screenshots/asset-studio-dark.png" width="200" alt="Asset Studio (dark)"> |
| <img src="docs/screenshots/theme-builder-light.png" width="200" alt="Theme builder (light)"> | <img src="docs/screenshots/theme-builder-dark.png" width="200" alt="Theme builder (dark)"> |
| <img src="docs/screenshots/appearance-light.png" width="200" alt="Appearance (light)"> | <img src="docs/screenshots/appearance-dark.png" width="200" alt="Appearance (dark)"> |
| <img src="docs/screenshots/about-light.png" width="200" alt="About (light)"> | <img src="docs/screenshots/about-dark.png" width="200" alt="About (dark)"> |
| <img src="docs/screenshots/about-basti-light.png" width="200" alt="About Basti (light)"> | <img src="docs/screenshots/about-basti-dark.png" width="200" alt="About Basti (dark)"> |

</details>

The screenshots come from Compose screenshot tests (Roborazzi + Robolectric, sample data, English locale):
`./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'`. Fonts and system bars differ slightly from a
real device.

---

## ✨ Features

**Editors** – Sora (own fork with code folding) and xedit (own editor with minimap, sticky scroll, rainbow
brackets, colour swatches, line spacing and folding from the language server). TextMate grammars and themes come
from plugins, Tree-sitter for precise highlighting; tabs, find and replace across files and workspace folders,
snippets, formatter (language server → ktlint/google-java-format → built-in), outline and symbol keys above the
keyboard.

**Language servers** – completion, hover, signature help, diagnostics, quick fixes, rename with preview, go to
definition, references, call hierarchy, inlay hints, semantic tokens, code lens and document links; several servers
per language. Servers for Kotlin (kmp-lsp, JetBrains Kotlin LSP), Java, XML, Python, TypeScript, Rust, Go, C/C++,
Dart and more come as store plugins and install their programs automatically. Own servers in Rust for AIDL,
`.properties`, logs and Smali (`plugins/lsp/`).

**Terminal and toolchain** – a real Termux shell (`com.codeforge.app` prefix) and optionally Ubuntu 24.04 via
PRoot for builds, language servers and plugins. `codeforge-env` installs JDK 17/21/25, SDK platforms, build tools,
NDK, CMake and Gradle; SDK manager and package manager are graphical front ends that follow the chosen environment.

**Build, run and debug** – Gradle builds on the device with live output, a problems tab that jumps to the line,
one-tap APK install and launch, Logcat with crash grouping, keystore management and APK signing, debugger with
breakpoints, call stack, variables and expression evaluation.

**Git** – JGit panel with staging per hunk, commit, push/pull, branches, stash, tags, rebase, cherry-pick, blame,
conflict editor, GitHub login and repository choice in multi-root workspaces.

**Workspaces** – modelled on VS Code: `.cfm-workspace` files with several folders, settings per
user/workspace/folder (`settings.json`, `lsp.json`, `workspace.json`), tasks, launch configurations, profiles and
workspace trust.

**AI agent** – chat with tool calls that read, search and edit project files, plans with to-dos, approval modes
(ask/auto/plan), MCP servers and skills from Git repositories, marketplaces or ZIP archives. Plugins can use the
app's AI provider through Plugin API 11 (`ide.ai`).

**Design tools** – Compose preview, visual layout designer, **Asset Studio** (import foreground/background/
monochrome as vector XML, SVG or PNG; edit layers, preview all launcher masks, export into the project, as ZIP or
folder), **theme builder** (Material 3 themes from a seed colour or image, contrast, AMOLED, neutral variant;
export as Compose, XML, JSON or MaterialKolor code directly into the project), module maker. Store plugins add
**SVG Studio** (preview, graphical editor, AI-generated SVGs, Vector Drawable/ImageVector/PNG export) and
**Design Studio** (Figma-like frames, import, preview, source view and SVG/PDF/HTML/PNG export).

**Updates** – the app checks `update.json` and installs new versions itself; pre-releases (beta) can be switched
on under Settings → Updates.

**Design** – the whole app follows the [UI3 design system](docs/design/UI3-DESIGNSYSTEM.md) (`:libs:ui3-kit`):
compact 48 dp bars, hairlines instead of shadows, CodeForge colours, light/dark, dynamic colour and colour schemes
from the store.

---

## 🧩 Plugins

The plugin system is modelled on VS Code: declarative plugins (colour schemes, icon themes, grammars, snippets,
language servers, formatters, tools, project templates, bundles) and code plugins in Kotlin with their own Compose
UI (sidebar views, tool windows, editor views, status bar, commands, menus, key bindings, settings pages). Code
plugins run in the app process or, with `"sandbox": true`, in an isolated process. The store
([web](https://scto.github.io/codeforge-store/)) lists more than 330 packages.

All plugin sources live under [`plugins/`](plugins/README.md):

| Folder | Content | Count |
|---|---|---:|
| `plugins/code/` | Code plugins (Kotlin, Compose; Gradle `:plugins:code:<name>`) – SVG Studio, Design Studio, Git Graph, GitLens, Error Lens, REST client … | 60 |
| `plugins/tools/` | Language servers, formatters, tools and language suites | 60 |
| `plugins/themes/`, `plugins/textmate/`, `plugins/styles/` | App colour schemes, editor themes and grammars, workbench styles | 33 |
| `plugins/terminal/` | Terminal colour schemes | 11 |
| `plugins/icons/`, `plugins/content/` | Generators for icon themes, grammars, language packs and snippets | – |
| `plugins/project-templates/` | Project templates (Compose, multi-module, Flutter, plugin templates) | 39 |
| `plugins/lsp/` | Own language servers in Rust (AIDL, `.properties`, logs, Smali) | 4 |
| `plugins/templates/`, `plugins/examples/` | Templates for plugin authors and examples from the guide | – |

Every plugin has its own README (generated from `plugin.json` with `python3 scripts/generate_plugin_readmes.py`),
which the store shows as the long description. For developers: [plugin system](docs/plugins/plugin-system.md),
[developer guide](docs/plugins/entwickler-leitfaden.md), [API reference](docs/plugins/api-referenz.md),
[UI3 for plugins](docs/plugins/oberflaechen-ui3.md), [catalogue](docs/plugins/katalog.md).

**Composable Map** maps every `@Composable` of a project and exports the overview as SVG or PNG
([README](plugins/code/composable-map/README.md)). Example for `feature/git` of this repository:

<img src="docs/screenshots/composable-map-feature-git.svg" alt="Composable Map of feature/git: columns from screens to small building blocks, one curve per call" width="100%">

---

## 🏗️ Architecture

Clean Architecture (UI → Domain → Data), MVI per screen with immutable UI states, coroutines and Flow, Hilt, Proto
DataStore and Gradle convention plugins. About 130 Gradle modules:

```text
app/            entry point, navigation, workspace (rail, panels, editor tabs, bottom panel)
core/           domain, data, datastore, designsystem, ui, resources (strings in 6 languages), navigation, common
feature/        26 features: editor, filetree, terminal, git, agent, search, build, debug, sdkmanager,
                projectwizard, settings (incl. store), plugins, themebuilder, layoutdesigner, assetstudio …
libs/           31 engines without screens: terminal-engine, lsp-client, plugin-api/-impl/-sandbox, ui3-kit,
                xedit-editor, theme-kit, agent, ai-client, gradle-tooling-bridge, termux-* (vendored, GPLv3) …
plugins/        all plugin sources (see above)
store-site/     plugin store: catalogue, web store, publishing
tools/apt/      build scripts of the APT repository (terminal-packages-codeforge)
scripts/        checks and generators (strings, plugin READMEs, SDK, module graph)
docs/           website and documentation (MkDocs)
```

| Category | Technology | Version |
|---|---|---|
| Language | Kotlin | 2.2.21 |
| Build | Gradle / AGP / KSP | 9.9.4 / 9.5.3 / 2.3.15 |
| UI | Jetpack Compose, Material 3, `:libs:ui3-kit` | BOM 2026.08.00 |
| DI | Hilt | 2.59.2 |
| Editors | Sora fork `codeforgemobile-sora-editor`, xedit | 0.24.7-cfm.1 |
| Git | Eclipse JGit | 6.10.0 |
| SDK | minSdk / targetSdk / compileSdk | 26 / 28 (Termux exec) / 37 |
| Quality | detekt, binary-compatibility validator, Roborazzi | – |

Details: [developer guide](docs/dev/DeveloperGuide.md), [module graph](docs/dev/module-graph.md),
[architecture decisions](docs/dev/architektur-entscheidungen.md).

---

## 🚀 Getting started

**Use the app:** download the APK from [Releases](https://github.com/scto/CodeForgeMobile/releases), install it on
Android 8.0 or newer and follow the setup (permissions → environment → JDK/SDK/NDK).

**Build it yourself:**

```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug                       # debug APK
./gradlew detekt                                   # quality gate (config/detekt)
./gradlew :plugins:code:<name>:packagePlugin       # one code plugin → plugins/code/out/<name>/
./gradlew :plugins:code:packageAll                 # all code plugins
```

Requirements: JDK 21 and Android SDK platform 37. The Termux bootstrap for the `com.codeforge.app` prefix comes
from the APT repository [terminal-packages-codeforge](https://github.com/scto/terminal-packages-codeforge)
([pipeline](docs/infra/pipeline-anleitung.md), scripts in `tools/apt/`).

---

## 📚 Documentation

The [website](https://scto.github.io/CodeForgeMobile/) is built from `docs/` (MkDocs + Dokka).

* Users: [user guide](docs/user/UserGuide.md) · [Anwenderhandbuch](docs/user/Anwenderhandbuch.md) ·
  [AI agent](docs/user/Agent.md) · [APK](docs/apk/APK-Dokumentation.md)
* Development: [developer guide](docs/dev/DeveloperGuide.md) · [status](docs/dev/status.md) ·
  [configuration files](docs/dev/konfigurationsdateien.md) · [language servers](docs/dev/sprachserver.md) ·
  [Termux integration](docs/dev/termux-integration.md) · [release process](docs/dev/ReleaseProcess.md)
* Plugins: [plugin system](docs/plugins/plugin-system.md) · [API reference](docs/plugins/api-referenz.md) ·
  [manifest](docs/plugins/manifest-referenz.md) · [store](docs/store.md)
* Design: [UI3 design system](docs/design/UI3-DESIGNSYSTEM.md) · [inventory](docs/design/UI3-INVENTAR.md)
* [CHANGELOG.md](CHANGELOG.md)

---

## 📄 License

**GNU GPL v3** – see [LICENSE](LICENSE). Termux provenance and consequences: [docs/sub/NOTICE.md](docs/sub/NOTICE.md).

<div align="center"><sub>Built with ❤️ for developers who code on the go.</sub></div>
