# 🛠️ CodeForge Mobile

<div align="center">

# 🚀 CodeForge Mobile IDE
### *Native Entwicklungsumgebung für Android – mit Termux-Shell im Gerät*

Eine native Android-IDE mit **Sora Editor**, **Termux-basierter Shell** (JDK, Android SDK, NDK per `codeforge-env`), **Git (JGit)**, **Language Server Protocol**, **Compose-Live-Preview**, **visuellem Layout-Designer**, **Plugin-Store** und dem **UI3-Design** (Figma-UI3-Struktur in CodeForge-Farben).

[![Version](https://img.shields.io/badge/Version-3.8.1-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-AGP_8.13.2-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-BOM_2025.09.00-4285F4.svg?style=for-the-badge&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Design](https://img.shields.io/badge/Design-UI3_(Material_3)-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![License](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](LICENSE)
[![Build](https://img.shields.io/badge/Build-ungepr%C3%BCft-orange.svg?style=for-the-badge)](STATUS.md)

[Über das Projekt](#-über-das-projekt) • [Features](#-hauptmerkmale) • [Architektur](#-systemarchitektur) • [Tech Stack](#-tech-stack--bibliotheken) • [Erste Schritte](#-erste-schritte) • [Dokumentation](#-dokumentation--referenzen) • [🇬🇧 English Version](README.md)

</div>

**Website:** [scto.github.io/CodeForgeMobile](https://scto.github.io/CodeForgeMobile/) – App, Store, APT-Repo und Dokumentation an einem Ort.

**Widmung:** CodeForge Mobile ist Basti gewidmet, einem Golden-Retriever-Rüden – [hier lernst du ihn kennen](https://scto.github.io/CodeForgeMobile/basti/) (oder in der App: Einstellungen → Über Basti).

---

> ⚠️ **Entwicklungsstand:** Der Code wurde ohne Android-SDK/Gradle-Lauf geschrieben. Es gibt noch **keinen verifizierten Build**; nur reine JVM-Logik (Git, Code-Tools, Layout-Modell) ist getestet. Details in [STATUS.md](STATUS.md).

## 📌 Über das Projekt

**CodeForge Mobile** ist eine hochgradig modularisierte integrierte Entwicklungsumgebung (IDE) für Android-Smartphones, Tablets und Falt-Geräte. Das Projekt folgt **Clean Architecture** (UI → Domain → Data), MVI/MVVM, Kotlin Coroutines/Flow und Jetpack Compose mit Material 3 im **UI3-Design** (`:libs:ui3-kit`). Die Oberfläche ist adaptiv (Compact/Medium/Expanded) und Edge-to-Edge.

Die Entwicklungsumgebung (Shell, JDK, Android SDK, NDK) läuft in einem **Termux-Prefix** unter `/data/data/com.codeforge.app/files/usr`; PRoot, Rootfs und Multi-Distro gibt es nicht mehr. Wegen der eingebundenen Termux-Module ist das Projekt **GPLv3**.

---

## 📸 Screenshots

| Hell | Dunkel |
|:---:|:---:|
| <img src="docs/screenshots/welcome-light.png" width="260" alt="Startseite mit zuletzt geöffneten Projekten (Hell)"> | <img src="docs/screenshots/welcome-dark.png" width="260" alt="Startseite mit zuletzt geöffneten Projekten (Dunkel)"> |
| *Startseite mit zuletzt geöffneten Projekten* | *Startseite mit zuletzt geöffneten Projekten* |
| <img src="docs/screenshots/welcome-empty-light.png" width="260" alt="Startseite ohne Projekte (Hell)"> | <img src="docs/screenshots/welcome-empty-dark.png" width="260" alt="Startseite ohne Projekte (Dunkel)"> |
| *Startseite ohne Projekte* | *Startseite ohne Projekte* |
| <img src="docs/screenshots/about-light.png" width="260" alt="Über CodeForge Mobile (Hell)"> | <img src="docs/screenshots/about-dark.png" width="260" alt="Über CodeForge Mobile (Dunkel)"> |
| *Über CodeForge Mobile* | *Über CodeForge Mobile* |
| <img src="docs/screenshots/theme-builder-light.png" width="260" alt="Theme-Builder (Vorschau hell)"> | <img src="docs/screenshots/theme-builder-dark.png" width="260" alt="Theme-Builder (Vorschau dunkel)"> |
| *Theme-Builder (Projekt-Werkzeug)* | *Theme-Builder (Projekt-Werkzeug)* |
| <img src="docs/screenshots/appearance-light.png" width="260" alt="Erscheinungsbild (Hell)"> | <img src="docs/screenshots/appearance-dark.png" width="260" alt="Erscheinungsbild (Dunkel)"> |
| *Einstellungen → Erscheinungsbild* | *Einstellungen → Erscheinungsbild* |
| <img src="docs/screenshots/editor-folding-dark.png" width="260" alt="Editor mit Faltmarken"> | |
| *Editor: Code-Faltung (Faltmarken in der Randspalte)* | |
| <img src="docs/screenshots/editor-tabs-light.png" width="260" alt="Editor-Tabs (UI3): ✕ am aktiven Tab, Punkt bei ungespeicherten Dateien (Hell)"> | <img src="docs/screenshots/editor-tabs-dark.png" width="260" alt="Editor-Tabs (UI3): ✕ am aktiven Tab, Punkt bei ungespeicherten Dateien (Dunkel)"> |
| *Editor-Tabs (UI3): ✕ am aktiven Tab, Punkt bei ungespeicherten Dateien* | *Editor-Tabs (UI3): ✕ am aktiven Tab, Punkt bei ungespeicherten Dateien* |
| <img src="docs/screenshots/build-problems-light.png" width="260" alt="Unteres Panel: Probleme mit Zählern und Filter-Chips (Hell)"> | <img src="docs/screenshots/build-problems-dark.png" width="260" alt="Unteres Panel: Probleme mit Zählern und Filter-Chips (Dunkel)"> |
| *Unteres Panel: Probleme mit Zählern und Filter-Chips* | *Unteres Panel: Probleme mit Zählern und Filter-Chips* |
| <img src="docs/screenshots/debug-light.png" width="260" alt="Debug-Panel: Aufrufliste, Variablen, Auswerten, Haltepunkte (Hell)"> | <img src="docs/screenshots/debug-dark.png" width="260" alt="Debug-Panel: Aufrufliste, Variablen, Auswerten, Haltepunkte (Dunkel)"> |
| *Debug-Panel: Aufrufliste, Variablen, Auswerten, Haltepunkte* | *Debug-Panel: Aufrufliste, Variablen, Auswerten, Haltepunkte* |
| <img src="docs/screenshots/toolchain-light.png" width="260" alt="Einrichtung: SDK, JDK und NDK wählen (Hell)"> | <img src="docs/screenshots/toolchain-dark.png" width="260" alt="Einrichtung: SDK, JDK und NDK wählen (Dunkel)"> |
| *Einrichtung: SDK, JDK und NDK wählen* | *Einrichtung: SDK, JDK und NDK wählen* |

> Erzeugt mit Compose-Screenshot-Tests (Roborazzi + Robolectric, Beispieldaten): `./gradlew :app:recordRoborazziDebug`. Schriften und Systemleisten können vom echten Gerät abweichen.

## ✨ Hauptmerkmale

Legende: ✅ umgesetzt (ungebaut) · 🧪 Logik JVM-getestet · 🟡 teilweise

### ⚡ 1. Sora Code Editor (`:feature:editor`) 🟡
* 🔍 Sora-Editor-Wrapper für Compose mit Magnifier, Sticky Scroll, Zeilenumbruch und LSP-Anbindung (Decorator `LspAwareLanguage`).
* 🌈 TextMate- und Tree-Sitter-Gerüst; **Grammars und Native-Libs müssen noch beschafft werden** (`.agents/agy/01`, `02`).
* 🧩 Overlays: Versions-Hinweis (`4.0.1 → 4.0.3`) in TOML-Katalogen mit Update/Update-All, Farb-Kästchen neben Farbwerten.
* 🔎 Suchen & Ersetzen (Datei und Projekt, Regex/Case/Wort) 🧪, Formatter/Highlighter-Logik 🧪 (`:libs:code-tools`).
* 🧹 **Einheitlicher Code-Formatter** 🧪: Zentraler Befehl für Dokument- und Auswahlformatierung für Kotlin, Java, XML und JSON mit 3-Stufen-Strategie (LSP → CLI-Prozesse `ktlint`/`google-java-format` mit 10s Timeout & Syntax-Prüfung → integrierter `CodeFormatter`-Fallback), `.editorconfig`-Auflösung, Format-on-Save je Sprache und Erhalt der Cursor-/Scrollposition (siehe [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).
* ⚡ **Code-Snippets & Live-Templates** 🧪: Tastatur-Kürzel (`fun`, `composable`, `fori`, `linearlayout` etc.) in der Autovervollständigung, Tabstopp-Navigation (`Tab`/`Shift+Tab`/`Esc`), dynamische Variablen (`$TM_FILENAME`, `$PACKAGE`, `$CLASSNAME`, etc.), reiner Kotlin-Validator mit Zeilen-/Spaltenangabe, VS-Code-JSON-Import/Export und Snippet-Verwaltungs-UI in den Einstellungen (siehe [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).

### 💻 2. Terminal & Umgebung (`:feature:terminal`, `:libs:terminal-engine`, `:libs:termux-*`) ✅
* 🐚 Echte Termux-Shell (vendort aus `scto/AndroidIDE`, Paket `com.codeforge`).
* 🧰 **`codeforge-env`**: installiert JDK 17/21, Android SDK (`$PREFIX/opt/android-sdk`), cmdline-tools, platform-tools, CMake und NDK; der SDK-Manager ist eine GUI darüber.
* 🚀 Onboarding: Intro → Berechtigungen → Bootstrap → Setup-Skript im Terminal.

### 🎨 3. Compose-Preview & Layout-Designer (`:feature:composepreview`, `:feature:layoutdesigner`)
* 👁️ Compose-Live-Preview für `@Composable`-Funktionen 🟡 (Kompilierung über Termux-`kotlinc`-Prozess, Runtime-Paket via `packCompilerRuntime` als GitHub-Release-Asset, Offscreen-Frame-Aufnahme via `GraphicsLayer`, siehe [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md), [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md) und [docs/dev/compose-vorschau.md](docs/dev/compose-vorschau.md)).
* ✏️ **Layout-Designer** ✅🧪: visueller Editor für Android-Layout-XML mit Palette, Vorschau (4 Gerätegrößen), Struktur-Baum, Eigenschaften, XML-Tab, Undo/Redo und Drawer-Bereich „Layouts“. Näherungsvorschau, kein Drag-and-Drop – siehe [docs/dev/layout-designer.md](docs/dev/layout-designer.md).

### 🚀 4. Projekt-Wizard & Template-Engine (`:feature:projectwizard`, `:libs:template-engine`) ✅
* 🧙 2-Schritt-Assistent mit 9 Vorlagen (u. a. Compose-App, Empty Activity, Multi-Modul), typisierte Validierung, SAF-Import; `git init` bei Projekterstellung.

### 🌿 5. Git (`:feature:git`, `:feature:settings`) ✅🧪
* 🐙 JGit-Panel: Diff, Merge, Commit, Push/Pull, Graph, Stash, Tags, Rebase, Cherry-Pick, Revert, Reset, Amend, Blame, Hunk-weises Stage, Konflikt-Editor; Settings für Name/E-Mail/Token.

### 🔌 6. Language Server & Plugins (`:libs:lsp-client`, `:libs:plugin-api`) ✅🧪
* 🔌 LSP-Client (JSON-RPC) mit Code-Vervollständigung, Hover, Formatierung, Diagnosen, Quick-Fixes/Code-Aktionen, atomarem dateiübergreifendem Umbenennen mit Vorschau & Undo, Dokumentstruktur (Outline) mit Fallback, Definition & Referenzen sowie Beantwortung von `workspace/applyEdit`. Siehe [docs/dev/sprachserver.md](docs/dev/sprachserver.md).
* 🧩 Plugin-API 6 (geteilte Toolchains, Tree-sitter-Grammatiken aus Plugins, eingeordnete Einstellungsseiten, Befehls-Suchbegriffe) auf Basis von API 5 (IDE-Zugriff über `context.ide()`: Befehle, Ereignisbus, Einstellungen, Editor, Dateien, Git, Navigation, Statusleiste; Compose-Oberflächen in UI3; dazu aus API 4 Projekt-/Build-Dienst, Vorschauen, Dienste zwischen Plugins, Aktivierungsereignisse, Signaturen) mit acht Code-Plugins à la VS Code in `code-plugins/` (Markdown, CSV/JSON, SQLite, REST-Client, Projekt-Skripte, Gradle-Aufgaben, pytest, Textwerkzeuge). Code-Plugins mit `"sandbox": true` laufen im isolierten Prozess ohne Rechte und sind aus dem Store installierbar. Deklarative Plugins (Themes, LSP, Formatierer, Grammatiken, Snippets, Sprachpakete) im Store mit Kategorienbaum, Tags, Bewertungen und Downloads; VS-Code-Extensions per Konverter (`tool-plugins/scripts/vscode_import.py`). Liste: [Plugin-Liste](docs/plugins/katalog.md). Doku: [Plugin-System](docs/plugins/plugin-system.md), [Entwickler-Leitfaden](docs/plugins/entwickler-leitfaden.md).

### 📐 7. Indexierung & Dependency-Updater (`:libs:indexing-*`, `:libs:dependency-updater-*`) ✅
* 🔄 Projektindexierung und Versions-Check (TOML-Katalog bzw. `build.gradle(.kts)` aller Module) mit Dialog Dismiss / Ask later / Update.

### 🎭 8. Theme & Design (`:core:designsystem`, `:feature:themebuilder`) ✅
* 🎨 **UI3-Design** in App, Terminal und Web (kompakte 48-dp-Leisten, Haarlinien statt Schatten, `:libs:ui3-kit`; Sitzungs-Tabs und Tasten-Kacheln im Terminal folgen dem App-Theme), eigene CodeForge-Farbgebung (Indigo/Cyan aus dem Icon), Dynamic Color, weitere Farbschemata aus dem Store (folgen Hell/Dunkel); **Theme-Builder** für eigene Projekte wie materialkolor.com (Grundfarbe oder Bild, 9 Palettenstile, Kontrast, Live-Vorschau, Übernahme in Compose `ui/theme` und XML `themes.xml`, auch als App-Farbschema installierbar); adaptive Layouts und Edge-to-Edge. Der Fluent-2-Leitfaden ([FLUENT2_JETPACK_COMPOSE_GUIDE.md](FLUENT2_JETPACK_COMPOSE_GUIDE.md)) ist bisher nur Designrichtung, nicht umgesetzt.

### 🌍 9. Zentrale Strings (`:core:resources`) ✅🧪
* 📝 Alle sichtbaren Texte in einer `strings.xml` (~880 Einträge), Zugriff über `Res`/`stringRes`; `TestRes` für JVM-Tests.

### 🔨 10. Gradle-Build, Probleme, APK-Installation & Logcat (`:feature:build`, `:core:data`, `:core:domain`) ✅🧪
* 📦 Gradle-Builds auf dem Gerät via Termux-Prozess (`./gradlew <task> --console=plain`) und Android Foreground Service.
* 📜 Live gestreamte Konsolenausgabe mit 20.000-Zeilen-Ringpuffer (`CircularLineBuffer`), Auto-Scroll, Suche, Kopieren, Löschen und Syntax-Einfärbung.
* 🚨 Klickbarer Reiter „Probleme“ (`BuildProblem`) für Kotlin-, Java-javac-Mehrzeiler-, AAPT2- und Gradle-Fehler; direkter Sprung zu `line:column` im Sora-Editor via `OpenFileRequestBridge`.
* 📲 1-Tipp-APK-Installation via Android `PackageInstaller`-Session und direkter App-Start; „Bauen & Starten“-Ablauf (`StartBuildAndRun`), Auto-Start-Option, ABI-Split-Auswahl, Selbstaktualisierungs-Schutz und Signaturkonflikt-Behandlung (siehe [docs/apk/APK-Dokumentation.md](docs/apk/APK-Dokumentation.md)).
* 📋 Integrierter Logcat-Viewer mit Filterung nach Log-Level, Paket, Tag und Volltext; Gruppierung von Abstürzen und anklickbare Stacktraces mit direktem Sprung in den Sora Editor; Unterstützung für 3 Log-Quellen (`OWN_PROCESS`, `READ_LOGS_PERMISSION` und `ADB_LOOPBACK`) mit transparenter Rechtevergabe-Anleitung (siehe [docs/user/Anwenderhandbuch.md](docs/user/Anwenderhandbuch.md)).

### 🔐 11. Signatur-Verwaltung & Release-Signierung (`:feature:signing`, `:core:domain`, `:core:data`) ✅🧪
* 🔑 Verwaltung von Keystores sicher im privaten App-Speicher (`filesDir/keystores/`), verschlüsselte Passwörter in `SecretStorage` via AES-256-GCM.
* 🛡️ Strikte Prozesssicherheit: Passwörter werden nie als Befehlsargumente übergeben (kein Leak über `ps`), sondern ausschließlich via Umgebungsvariablen (`-storepass:env`, `--ks-pass env:`).
* 🛠️ Erstellung über `keytool -genkeypair` (PKCS12, RSA 4096 / EC) mit Live-Passwortstärkemesser, Import mit Vorab-Passwortprüfung via `keytool -list` und Export mit Verlustwarnung.
* ✍️ APK-Signierung via `apksigner sign` (v1–v4 Schemas) und automatische Verifikation (`apksigner verify --print-certs`), Fingerabdruck-Kopieren (SHA-1/SHA-256), Debug-Schlüssel-Erkennung.
* 📦 Gradle-Build-Signierung per Knopfdruck über isolierte `CODEFORGE_KEYSTORE_*`-Variablen und kopierfertigen `signingConfigs`-Block. Siehe [docs/dev/Signing.md](docs/dev/Signing.md).

---

## 🏗️ Systemarchitektur

44 Gradle-Module mit klarer Abhängigkeitsrichtung (`:feature:*` → nur `:core:*`/`:libs:*-api`; Feature-Module kennen einander nicht, Kommunikation über Bridges in `:core:navigation`):

```text
CodeForgeMobile/
├── app/                          # Einstieg, Hilt, Navigation, Workspace/Drawer
├── build-logic/                  # Convention-Plugins
├── core/
│   ├── common/ data/ datastore/  # Utilities · Repositories · Proto-DataStore
│   ├── designsystem/ ui/         # Theme (M3 Expressive) · WidthClass/Compose-Helfer
│   ├── domain/ navigation/       # UseCases/Modelle · Bridges
│   ├── resources/ testing/       # Zentrale Strings · Test-Helfer
├── feature/
│   ├── build/ composepreview/ dependencyupdates/ editor/ filetree/ git/
│   ├── layoutdesigner/ modulemaker/ onboarding/ plugins/ projectwizard/
│   └── sdkmanager/ search/ settings/ terminal/ themebuilder/ welcome/
├── libs/
│   ├── code-tools/               # Format, Suche, Modul-Maker (reine JVM)
│   ├── indexing-api|impl/ dependency-updater-api|impl/
│   ├── lsp-client/ plugin-api/ gradle-tooling-bridge/ template-engine/
│   ├── terminal-engine/          # Termux-Anbindung, `codeforge-env`
│   └── termux-emulator|view|shared|app/   # Vendort, GPLv3
├── .agents/agy/                    # Aufträge für den KI-Coding-Agenten agy
├── docs/                         # Architektur, Features, `sub/` mit Termux-/Lizenzdokumenten
├── code-plugins/                 # Code-Plugins (API 4, Sideload)
└── examples/                     # Beispiel-Plugins des Leitfadens
```

---

## 🛠️ Tech Stack & Bibliotheken

| Kategorie | Technologie | Version |
| :--- | :--- | :--- |
| Sprache | Kotlin | `2.1.21` |
| Build | Gradle / AGP / KSP | `8.14.3` / `8.13.2` / `2.1.21-2.0.1` |
| UI | Jetpack Compose BOM / Material 3 Adaptive | `2025.09.00` / `1.1.0` |
| DI | Dagger Hilt | `2.56.2` |
| Persistenz | Proto DataStore / Protobuf | `1.1.1` / `3.25.3` |
| Editor | Rosemoe Sora-Editor (`editor`, `language-textmate`, `language-treesitter`) | `0.23.4` |
| Git | Eclipse JGit | `6.10.0` |
| LSP | Eclipse LSP4J | `0.24.0` |
| Dateibaum | Bonsai | `1.2.0` |
| SDK | minSdk / targetSdk / compileSdk | `26` / `35` / `36` |
| Quality | ktlint plugin / detekt | `14.2.0` / `2.0.0-alpha.5` |

> Die Versionen stammen aus `gradle/libs.versions.toml` und sind teilweise **nicht gegen Maven/Google verifiziert** (siehe [STATUS.md](STATUS.md)).

---

## 🚀 Erste Schritte

### Voraussetzungen
* **Android Studio** (aktuell) mit Android-SDK-Plattform 36
* **JDK 17** oder 21
* Gerät/Emulator ab Android 8.0 (API 26)

### Bauen
```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug     # noch nie ausgeführt – Fehler sind zu erwarten
./gradlew ktlintCheck
```

### Termux-Bootstrap & Große Pakete (`> 30 MiB`)
Die App braucht einen Bootstrap für `com.codeforge.app`. Bauen und veröffentlichen mit `build_codeforge_repo.sh` ([Anleitung](build_codeforge_repo.md)); die GPG-Passphrase kommt aus der Umgebungsvariable `CODEFORGE_GPG_PASSPHRASE`.

Pakete über der Grenze aus `apt-limits.conf` (`> 30 MiB`, z. B. `gradle`, `openjdk-*`, `*-source`, `libllvm`) werden im Workflow `.github/workflows/build-bootstrap-repo.yml` automatisch in das GitHub-Release `large-packages` ausgelagert, um das 1-GB-Limit von GitHub Pages einzuhalten, und in `<apt-url>/large-packages.txt` (samt detachter Signatur `large-packages.txt.asc`) verzeichnet. Auf dem Gerät lädt `codeforge-env` (`install_repo_pkg` / `pkg_install`, z. B. `codeforge-env pkg openjdk-17` oder `codeforge-env setup --gradle`) diese `.deb`-Assets von `https://github.com/`, prüft die SHA-256-Prüfsumme und installiert sie per `apt install -y`. Details siehe [docs/infra/bootstrap-workflow.md](docs/infra/bootstrap-workflow.md#große-pakete--30-mib--release-assets--seitenlimit).

---

## 📚 Dokumentation & Referenzen

* 📊 [STATUS.md](STATUS.md) – implementierte und offene Features
* 📜 [CHANGELOG.md](CHANGELOG.md) – Änderungsprotokoll
* 🤖 [.agents/agy/README.md](.agents/agy/README.md) – Prüf- und Umsetzungsaufträge (01–16)
* 🏛️ [docs/dev/architektur-entscheidungen.md](docs/dev/architektur-entscheidungen.md), [docs/dev/termux-integration.md](docs/dev/termux-integration.md)
* 🧱 [docs/dev/build-logic.md](docs/dev/build-logic.md), [docs/dev/strings-und-ressourcen.md](docs/dev/strings-und-ressourcen.md), [docs/dev/modul-pflichtdateien.md](docs/dev/modul-pflichtdateien.md)
* 📱 [docs/dev/adaptive-layouts.md](docs/dev/adaptive-layouts.md), [docs/dev/layout-designer.md](docs/dev/layout-designer.md)
* ✍️ [docs/dev/editor-werkzeuge-git.md](docs/dev/editor-werkzeuge-git.md), [docs/dev/editor-sora-bonsai.md](docs/dev/editor-sora-bonsai.md), [docs/dev/indexierung-und-updater.md](docs/dev/indexierung-und-updater.md), [docs/dev/projekt-assistent.md](docs/dev/projekt-assistent.md)
* 🐧 [docs/sub/TERMUX-PORTING.md](docs/sub/TERMUX-PORTING.md), [libs/terminal-engine/BOOTSTRAP.md](libs/terminal-engine/BOOTSTRAP.md), [docs/sub/NOTICE.md](docs/sub/NOTICE.md)
* 🎨 [FLUENT2_JETPACK_COMPOSE_GUIDE.md](FLUENT2_JETPACK_COMPOSE_GUIDE.md), [Flutter.md](Flutter.md) (Flutter-Setup unter Termux, Notizen)

---

## 📄 Lizenz

**GNU GPL v3** – siehe [LICENSE](LICENSE); Termux-Herkunft und Folgen in [docs/sub/NOTICE.md](docs/sub/NOTICE.md) und [docs/sub/LICENSE.termux](docs/sub/LICENSE.termux).

---

<div align="center">
  <sub>Erstellt mit ❤️ für die mobile Entwickler-Community.</sub>
</div>
