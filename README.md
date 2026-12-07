# 🛠️ CodeForge Mobile

<div align="center">

# 🚀 CodeForge Mobile IDE
### *Native development environment for Android – with an on-device Termux shell*

A native Android IDE featuring **Sora Editor**, a **Termux-based shell** (JDK, Android SDK, NDK via `codeforge-env`), **Git (JGit)**, **Language Server Protocol**, **Compose live preview**, a **visual layout designer**, a **plugin store**, and the **UI3 design** (Figma UI3 structure in CodeForge colours).

[![Version](https://img.shields.io/badge/Version-3.7.2-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-AGP_8.13.2-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-BOM_2025.09.00-4285F4.svg?style=for-the-badge&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Design](https://img.shields.io/badge/Design-UI3_(Material_3)-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![License](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](LICENSE)
[![Build](https://img.shields.io/badge/Build-unverified-orange.svg?style=for-the-badge)](STATUS.md)

[About](#-about-the-project) • [Features](#-key-features) • [Architecture](#-system-architecture) • [Tech Stack](#-tech-stack--libraries) • [Getting Started](#-getting-started) • [Documentation](#-documentation--references) • [🇩🇪 Deutsche Version](README_DE.md)

</div>

**Website:** [scto.github.io/CodeForgeMobile](https://scto.github.io/CodeForgeMobile/) – App, Store, APT-Repo and documentation in one place.

**Dedication:** CodeForge Mobile is dedicated to Basti, a male Golden Retriever – [meet him](https://scto.github.io/CodeForgeMobile/basti/) (or in the app: Settings → About Basti).

---

> ⚠️ **Development status:** The code was written without an Android SDK/Gradle run. There is **no verified build yet**; only pure JVM logic (Git, code tools, layout model) is tested. See [STATUS.md](STATUS.md) for details.

## 📌 About the Project

**CodeForge Mobile** is a highly modular integrated development environment (IDE) for Android phones, tablets, and foldables. It follows **Clean Architecture** (UI → Domain → Data), MVI/MVVM, Kotlin coroutines/Flow, and Jetpack Compose with Material 3 in the **UI3 design** (`:libs:ui3-kit`). The UI is adaptive (compact/medium/expanded) and edge-to-edge.

The development environment (shell, JDK, Android SDK, NDK) runs inside a **Termux prefix** at `/data/data/com.codeforge.app/files/usr`; PRoot, rootfs, and multi-distro support have been removed. Because of the bundled Termux modules the project is **GPLv3**.

---

## 📸 Screenshots

| Light | Dark |
|:---:|:---:|
| <img src="docs/screenshots/welcome-light.png" width="260" alt="Welcome screen with recent projects (Light)"> | <img src="docs/screenshots/welcome-dark.png" width="260" alt="Welcome screen with recent projects (Dark)"> |
| *Welcome screen with recent projects* | *Welcome screen with recent projects* |
| <img src="docs/screenshots/welcome-empty-light.png" width="260" alt="Welcome screen without projects (Light)"> | <img src="docs/screenshots/welcome-empty-dark.png" width="260" alt="Welcome screen without projects (Dark)"> |
| *Welcome screen without projects* | *Welcome screen without projects* |
| <img src="docs/screenshots/about-light.png" width="260" alt="About CodeForge Mobile (Light)"> | <img src="docs/screenshots/about-dark.png" width="260" alt="About CodeForge Mobile (Dark)"> |
| *About CodeForge Mobile* | *About CodeForge Mobile* |
| <img src="docs/screenshots/theme-builder-light.png" width="260" alt="Theme builder (light preview)"> | <img src="docs/screenshots/theme-builder-dark.png" width="260" alt="Theme builder (dark preview)"> |
| *Theme builder (project tool)* | *Theme builder (project tool)* |
| <img src="docs/screenshots/appearance-light.png" width="260" alt="Appearance settings (Light)"> | <img src="docs/screenshots/appearance-dark.png" width="260" alt="Appearance settings (Dark)"> |
| *Settings → Appearance* | *Settings → Appearance* |
| <img src="docs/screenshots/editor-folding-dark.png" width="260" alt="Editor with fold markers"> | |
| *Editor: code folding (fold markers in the gutter)* | |
| <img src="docs/screenshots/editor-tabs-light.png" width="260" alt="Editor tabs (UI3): ✕ on the active tab, dot for unsaved files (Light)"> | <img src="docs/screenshots/editor-tabs-dark.png" width="260" alt="Editor tabs (UI3): ✕ on the active tab, dot for unsaved files (Dark)"> |
| *Editor tabs (UI3): ✕ on the active tab, dot for unsaved files* | *Editor tabs (UI3): ✕ on the active tab, dot for unsaved files* |
| <img src="docs/screenshots/build-problems-light.png" width="260" alt="Bottom panel: Problems with counters and filter chips (Light)"> | <img src="docs/screenshots/build-problems-dark.png" width="260" alt="Bottom panel: Problems with counters and filter chips (Dark)"> |
| *Bottom panel: Problems with counters and filter chips* | *Bottom panel: Problems with counters and filter chips* |
| <img src="docs/screenshots/debug-light.png" width="260" alt="Debug panel: call stack, variables, evaluate, breakpoints (Light)"> | <img src="docs/screenshots/debug-dark.png" width="260" alt="Debug panel: call stack, variables, evaluate, breakpoints (Dark)"> |
| *Debug panel: call stack, variables, evaluate, breakpoints* | *Debug panel: call stack, variables, evaluate, breakpoints* |
| <img src="docs/screenshots/toolchain-light.png" width="260" alt="Setup: choose SDK, JDK and NDK (Light)"> | <img src="docs/screenshots/toolchain-dark.png" width="260" alt="Setup: choose SDK, JDK and NDK (Dark)"> |
| *Setup: choose SDK, JDK and NDK* | *Setup: choose SDK, JDK and NDK* |

> Generated with Compose screenshot tests (Roborazzi + Robolectric, sample data): `./gradlew :app:recordRoborazziDebug`. Fonts and system bars may differ from a real device.

## ✨ Key Features

Legend: ✅ implemented (unbuilt) · 🧪 logic JVM-tested · 🟡 partial

### ⚡ 1. Sora Code Editor (`:feature:editor`) 🟡
* 🔍 Sora editor wrapper for Compose with magnifier, sticky scroll, word wrap, and LSP integration (decorator `LspAwareLanguage`).
* 🌈 TextMate and Tree-Sitter scaffolding; **grammars and native libs still need to be sourced** (`.agents/agy/01`, `02`).
* 🧩 Overlays: version hints (`4.0.1 → 4.0.3`) in TOML catalogs with Update/Update All, color swatches next to color values.
* 🔎 Find & replace (file and project, regex/case/word) 🧪, formatter/highlighter logic 🧪 (`:libs:code-tools`).
* 🧹 **Unified Code Formatter** 🧪: Single action for document & range formatting across Kotlin, Java, XML, and JSON with 3-tier strategy (LSP → CLI `ktlint`/`google-java-format` with 10s timeout & syntax guard → built-in `CodeFormatter` fallback), `.editorconfig` resolution, format-on-save per language, and cursor/scroll position preservation (see [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).
* ⚡ **Code Snippets & Live-Templates** 🧪: Keyboard shortcuts (`fun`, `composable`, `fori`, `linearlayout` etc.) in autocompletion, tabstop navigation (`Tab`/`Shift+Tab`/`Esc`), dynamic variable resolution (`$TM_FILENAME`, `$PACKAGE`, `$CLASSNAME`, etc.), pure Kotlin validator with line/column tracking, VS Code JSON import/export, and snippet management UI in Settings (see [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).

### 💻 2. Terminal & Environment (`:feature:terminal`, `:libs:terminal-engine`, `:libs:termux-*`) ✅
* 🐚 A real Termux shell (vendored from `scto/AndroidIDE`, package `com.codeforge`).
* 🧰 **`codeforge-env`**: installs JDK 17/21, the Android SDK (`$PREFIX/opt/android-sdk`), cmdline-tools, platform-tools, CMake, and the NDK; the SDK manager is a GUI on top of it.
* 🚀 Onboarding: intro → permissions → bootstrap → setup script in the terminal.

### 🎨 3. Compose Preview & Layout Designer (`:feature:composepreview`, `:feature:layoutdesigner`)
* 👁️ Compose live preview for `@Composable` functions 🟡 (Compilation via Termux `kotlinc` process, runtime package via `packCompilerRuntime` as GitHub Release asset, offscreen frame recording via `GraphicsLayer`, see [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md), [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md), and [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md)).
* ✏️ **Layout designer** ✅🧪: visual editor for Android layout XML with palette, preview (4 device sizes), structure tree, properties, XML tab, undo/redo, and a “Layouts” drawer section. Approximate preview, no drag-and-drop – see [docs/dev/layout-designer.md](docs/dev/layout-designer.md).

### 🚀 4. Project Wizard, Workspace & Template Engine (`:feature:projectwizard`, `:libs:template-engine`, `:core:domain`, `:core:data`) ✅
* 🧙 2-step wizard with 9 templates (Compose app, empty activity, multi-module, …), typed validation, SAF import; `git init` on project creation.
* 📁 Standard projects directory on external storage (`/storage/emulated/0/CodeForgeMobileProjects/`), `.cfm/` IDE directory for rotating logs (`cfm-YYYY-MM-DD.log`) & synchronous crash logs (`crash/`), and `<project>/.cfm/cfm.json` workspace persistence with Save-on-Close dialog (see [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).

### 🌿 5. Git (`:feature:git`, `:feature:settings`) ✅🧪
* 🐙 JGit panel: diff, merge, commit, push/pull, graph, stash, tags, rebase, cherry-pick, revert, reset, amend, blame, hunk-wise staging, conflict editor; settings for name/email/token.

### 🔌 6. Language Server & Plugins (`:libs:lsp-client`, `:libs:plugin-api`) ✅🧪
* 🔌 LSP client (JSON-RPC) with code completion, hover, formatting, diagnostics, Quick-Fixes/Code Actions, atomic multi-file rename with preview & undo, document outline with fallback, definition & references, and `workspace/applyEdit` response support. See [docs/dev/sprachserver.md](docs/dev/sprachserver.md).
* 🧩 Plugin API 6 (shared toolchains, tree-sitter grammars from plugins, grouped settings pages, command keywords) on top of API 5 (IDE access via `context.ide()`: commands, event bus, settings, editor, files, Git, navigation, status bar; Compose UIs in UI3; plus API 4 project/build services, previews, activation events, signatures) with eleven VS Code-style code plugins in `code-plugins/` (Markdown, CSV/JSON, SQLite, REST client, project scripts, Gradle tasks, pytest, text tools, session stats, string editor, IDE showcase). Docs: [plugin system](docs/plugins/plugin-system.md), [developer guide](docs/plugins/entwickler-leitfaden.md). Code plugins with `"sandbox": true` run in an isolated process without permissions and can be installed from the store. Declarative plugins (themes, LSP, formatters, grammars, snippets, language packs) in the store with a category tree, tags, ratings and downloads; VS Code extensions via converter (`tool-plugins/scripts/vscode_import.py`). List: [plugin list](docs/plugins/katalog.md).

### 📐 7. Indexing & Dependency Updater (`:libs:indexing-*`, `:libs:dependency-updater-*`) ✅
* 🔄 Project indexing and version check (TOML catalog or `build.gradle(.kts)` of all modules) with a Dismiss / Ask later / Update dialog.

### 🎭 8. Theme & Design (`:core:designsystem`, `:feature:themebuilder`) ✅
* 🎨 **UI3 design** across app, terminal and web (compact 48 dp bars, hairlines instead of shadows, `:libs:ui3-kit`; terminal session tabs and key tiles follow the app theme), CodeForge's own color scheme (indigo/cyan from the icon), dynamic color, more color schemes from the store (follow light/dark); **theme builder** for your projects like materialkolor.com (seed color or image, 9 palette styles, contrast, live preview, applies to Compose `ui/theme` and XML `themes.xml`, can also be installed as app color scheme); adaptive layouts and edge-to-edge. The Fluent 2 guide ([FLUENT2_JETPACK_COMPOSE_GUIDE.md](FLUENT2_JETPACK_COMPOSE_GUIDE.md)) is a design direction only and not yet implemented.

### 🌍 9. Centralized Strings (`:core:resources`) ✅🧪
* 📝 All visible texts in one `strings.xml` (~880 entries), accessed via `Res`/`stringRes`; `TestRes` for JVM tests.

### 🔨 10. Gradle Build, Problems, APK Install & Logcat (`:feature:build`, `:core:data`, `:core:domain`) ✅🧪
* 📦 On-device Gradle build execution via Termux process (`./gradlew <task> --console=plain`) and Android Foreground Service.
* 📜 Live streaming console output with 20,000-line ring buffer (`CircularLineBuffer`), auto-scroll, search, copy, clear, and colored syntax.
* 🚨 Clickable "Problems" tab (`BuildProblem`) parsing Kotlin, Java javac multi-line, AAPT2, and Gradle execution errors; direct jump to `line:column` in the editor via `OpenFileRequestBridge`.
* 📲 One-tap APK installation via Android `PackageInstaller` session and direct app launching; "Build & Run" (`StartBuildAndRun`), auto-launch option, ABI-split matching, self-update protection, and signing conflict resolution (see [docs/apk/APK-Dokumentation.md](docs/apk/APK-Dokumentation.md)).
* 📋 Integrated Logcat viewer with filtering by log level, package, tag, and query; crash grouping and clickable stack traces navigating straight into Sora Editor; support for 3 log sources (`OWN_PROCESS`, `READ_LOGS_PERMISSION`, and `ADB_LOOPBACK`) with clear permission instructions (see [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).

### 🔐 11. Keystore Management & Release Signing (`:feature:signing`, `:core:domain`, `:core:data`) ✅🧪
* 🔑 Manage keystores stored securely in private app storage (`filesDir/keystores/`), encrypted passwords in `SecretStorage` via AES-256-GCM.
* 🛡️ Zero argument leakage: passwords passed exclusively via child process environment variables (`-storepass:env`, `--ks-pass env:`).
* 🛠️ Creation via `keytool -genkeypair` (PKCS12, RSA 4096 / EC) with live password strength meter, import with pre-validation via `keytool -list`, and export with loss warning.
* ✍️ APK signing via `apksigner sign` (v1–v4 schemes) and automatic verification (`apksigner verify --print-certs`), SHA-1/SHA-256 fingerprint copying, debug key detection.
* 📦 Gradle build signing integration setting temporary `CODEFORGE_KEYSTORE_*` variables and copy-ready `signingConfigs` block. See [docs/dev/Signing.md](docs/dev/Signing.md).

---

## 🏗️ System Architecture

44 Gradle modules with a strict dependency direction (`:feature:*` → only `:core:*`/`:libs:*-api`; feature modules do not know each other, communication goes through bridges in `:core:navigation`):

```text
CodeForgeMobile/
├── app/                          # Entry point, Hilt, navigation, workspace/drawer
├── build-logic/                  # Convention plugins
├── core/
│   ├── common/ data/ datastore/  # Utilities · repositories · Proto DataStore
│   ├── designsystem/ ui/         # Theme (Material 3 + UI3) · WidthClass/Compose helpers
│   ├── domain/ navigation/       # UseCases/models · bridges
│   ├── resources/ testing/       # Central strings · test helpers
├── feature/
│   ├── build/ composepreview/ dependencyupdates/ editor/ filetree/ git/
│   ├── layoutdesigner/ modulemaker/ onboarding/ plugins/ projectwizard/
│   └── sdkmanager/ search/ settings/ terminal/ themebuilder/ welcome/
├── libs/
│   ├── code-tools/               # Format, search, module maker (pure JVM)
│   ├── indexing-api|impl/ dependency-updater-api|impl/
│   ├── lsp-client/ plugin-api/ gradle-tooling-bridge/ template-engine/
│   ├── terminal-engine/          # Termux integration, `codeforge-env`
│   └── termux-emulator|view|shared|app/   # Vendored, GPLv3
├── .agents/agy/                    # Tasks for the AI coding agent agy
├── docs/                         # Architecture, features, `sub/` with Termux/license documents
├── code-plugins/                 # Code plugins (API 4, sideload)
└── examples/                     # Example plugins of the guide
```

---

## 🛠️ Tech Stack & Libraries

| Category | Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | `2.1.21` |
| Build | Gradle / AGP / KSP | `8.14.3` / `8.13.2` / `2.1.21-2.0.1` |
| UI | Jetpack Compose BOM / Material 3 Adaptive | `2025.09.00` / `1.1.0` |
| DI | Dagger Hilt | `2.56.2` |
| Persistence | Proto DataStore / Protobuf | `1.1.1` / `3.25.3` |
| Editor | Rosemoe Sora-Editor (`editor`, `language-textmate`, `language-treesitter`) | `0.23.4` |
| Git | Eclipse JGit | `6.10.0` |
| LSP | Eclipse LSP4J | `0.24.0` |
| File tree | Bonsai | `1.2.0` |
| SDK | minSdk / targetSdk / compileSdk | `26` / `35` / `36` |
| Quality | ktlint plugin / detekt | `14.2.0` / `2.0.0-alpha.5` |

> Versions come from `gradle/libs.versions.toml`; some are **not yet verified against Maven/Google** (see [STATUS.md](STATUS.md)).

---

## 🚀 Getting Started

### Prerequisites
* **Android Studio** (current) with Android SDK platform 36
* **JDK 17** or 21
* Device/emulator running Android 8.0 (API 26) or newer

### Build
```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug     # never run so far – expect errors
./gradlew ktlintCheck
./gradlew detekt                 # Gate: neue Verstöße brechen ab; Regeln config/detekt/detekt.yml, Bestand config/detekt/baseline/
```

### Termux Bootstrap & Large Packages (`> 30 MiB`)
The app needs a bootstrap built for `com.codeforge.app`. Build and publish it with `build_codeforge_repo.sh` ([guide](build_codeforge_repo.md)); the GPG passphrase is read from the `CODEFORGE_GPG_PASSPHRASE` environment variable.

Packages exceeding the threshold defined in `apt-limits.conf` (`> 30 MiB`, such as `gradle`, `openjdk-*`, `*-source`, `libllvm`) are automatically split out by `.github/workflows/build-bootstrap-repo.yml` into the `large-packages` GitHub Release to stay well within GitHub Pages' 1 GB repository size limit and listed in `<apt-url>/large-packages.txt` (with detached signature `large-packages.txt.asc`). On the device, `codeforge-env` (`install_repo_pkg` / `pkg_install`, e.g. `codeforge-env pkg openjdk-17` or `codeforge-env setup --gradle`) transparently downloads these `.deb` assets from `https://github.com/`, verifies their SHA-256 checksum, and installs them via `apt install -y`. See [docs/infra/bootstrap-workflow.md](docs/infra/bootstrap-workflow.md#große-pakete--30-mib--release-assets--seitenlimit) for details.

---

## 📚 Documentation & References

* 📊 [STATUS.md](STATUS.md) – implemented and open features
* 📜 [CHANGELOG.md](CHANGELOG.md) – release history
* 🤖 [.agents/agy/README.md](.agents/agy/README.md) – verification and implementation tasks (01–16)
* 🏛️ [docs/dev/architektur-entscheidungen.md](docs/dev/architektur-entscheidungen.md), [docs/dev/termux-integration.md](docs/dev/termux-integration.md)
* 🧱 [docs/dev/build-logic.md](docs/dev/build-logic.md), [docs/dev/strings-und-ressourcen.md](docs/dev/strings-und-ressourcen.md), [docs/dev/modul-pflichtdateien.md](docs/dev/modul-pflichtdateien.md)
* 📱 [docs/dev/adaptive-layouts.md](docs/dev/adaptive-layouts.md), [docs/dev/layout-designer.md](docs/dev/layout-designer.md)
* ✍️ [docs/dev/editor-werkzeuge-git.md](docs/dev/editor-werkzeuge-git.md), [docs/dev/editor-sora-bonsai.md](docs/dev/editor-sora-bonsai.md), [docs/dev/indexierung-und-updater.md](docs/dev/indexierung-und-updater.md), [docs/dev/projekt-assistent.md](docs/dev/projekt-assistent.md)
* 🐧 [docs/sub/TERMUX-PORTING.md](docs/sub/TERMUX-PORTING.md), [libs/terminal-engine/BOOTSTRAP.md](libs/terminal-engine/BOOTSTRAP.md), [docs/sub/NOTICE.md](docs/sub/NOTICE.md)
* 🎨 [FLUENT2_JETPACK_COMPOSE_GUIDE.md](FLUENT2_JETPACK_COMPOSE_GUIDE.md), [Flutter.md](Flutter.md) (Flutter setup under Termux, notes)

---

## 📄 License

**GNU GPL v3** – see [LICENSE](LICENSE); Termux provenance and consequences in [docs/sub/NOTICE.md](docs/sub/NOTICE.md) and [docs/sub/LICENSE.termux](docs/sub/LICENSE.termux).

---

<div align="center">
  <sub>Built with ❤️ for the mobile developer community.</sub>
</div>
