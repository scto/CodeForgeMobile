<div align="center">

<img src="docs/assets/basti.gif" alt="Basti, ein Golden Retriever in Pixel-Art, der mit dem Schwanz wedelt" width="96" height="96">

# CodeForge Mobile

### Eine vollständige Android-IDE auf dem Smartphone: Editor, Terminal, Git, Sprachserver, Build, Debugger, Design-Werkzeuge und Plugins

[![Version](https://img.shields.io/badge/Version-3.15.36-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![AGP](https://img.shields.io/badge/AGP-9.5.3-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Plugin-API](https://img.shields.io/badge/Plugin--API-11-F97316.svg?style=for-the-badge)](docs/plugins/api-referenz.md)
[![Design](https://img.shields.io/badge/Design-UI3-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![Lizenz](https://img.shields.io/badge/Lizenz-GPLv3-blue.svg?style=for-the-badge)](LICENSE)

[Download](https://github.com/scto/CodeForgeMobile/releases) • [Website](https://scto.github.io/CodeForgeMobile/) • [Plugin-Store](https://scto.github.io/codeforge-store/) • [Anwenderhandbuch](docs/user/Anwenderhandbuch.md) • [🇬🇧 English](README.md)

</div>

CodeForge Mobile ist eine native Android-IDE in Kotlin und Jetpack Compose. Sie bringt die Werkzeuge einer
Desktop-IDE auf Smartphones, Tablets und Foldables – ganz ohne PC: zwei Code-Editoren (Sora und xedit) mit
TextMate- und Tree-sitter-Hervorhebung, eine echte Termux-Shell (wahlweise Ubuntu per PRoot) mit JDK, Android-SDK,
NDK und Gradle, Git, Sprachserver, Debugger, Compose-Vorschau, Layout-Designer, Asset Studio, Theme-Builder, einen
KI-Agenten und ein Plugin-System nach dem Vorbild von VS Code mit eigenem Store.

*Gewidmet Basti, meinem Golden Retriever – [lerne ihn kennen](https://scto.github.io/CodeForgeMobile/basti/) (in der
App: Einstellungen → Über Basti).*

> **Stand:** aktive Entwicklung. Releases erscheinen als Vorabversionen unter
> [GitHub Releases](https://github.com/scto/CodeForgeMobile/releases); jeder Push auf `main` baut und prüft in der CI
> eine Debug-APK. Gerätetests macht der Inhaber ([Checkliste](docs/dev/geraetetest-checkliste.md)).

---

## 📸 Bildschirmfotos

| Start | Neues Projekt | Einrichtung |
|:---:|:---:|:---:|
| <img src="docs/screenshots/welcome-dark.png" width="230" alt="Startbildschirm mit letzten Projekten und Workspaces"> | <img src="docs/screenshots/project-wizard-light.png" width="230" alt="Projekt-Assistent mit Vorlagengruppen"> | <img src="docs/screenshots/toolchain-dark.png" width="230" alt="Einrichtung: JDK, SDK und NDK wählen"> |
| *Letzte Projekte, Workspaces, Terminal* | *Compose, Views, Flutter, Kotlin/JVM, Plugins* | *JDK, SDK, Build-Tools und NDK in einem Schritt* |

| Editor | Probleme | KI-Agent |
|:---:|:---:|:---:|
| <img src="docs/screenshots/editor-tabs-dark.png" width="230" alt="Editor mit Tabs"> | <img src="docs/screenshots/build-problems-dark.png" width="230" alt="Unteres Panel mit Build-Problemen"> | <img src="docs/screenshots/agent-light.png" width="230" alt="KI-Agent mit Werkzeugaufrufen und Plan"> |
| *Tabs, ungespeichert-Markierung, Faltung* | *Anklickbare Fehler mit Filtern* | *Liest und ändert Dateien, plant, fragt vorher* |

| Asset Studio | Theme-Builder | Debugger |
|:---:|:---:|:---:|
| <img src="docs/screenshots/asset-studio-dark.png" width="230" alt="Asset Studio mit Ebenen des Launcher-Icons und Masken-Vorschau"> | <img src="docs/screenshots/theme-builder-dark.png" width="230" alt="Theme-Builder für Material-3-Themes"> | <img src="docs/screenshots/debug-dark.png" width="230" alt="Debug-Panel"> |
| *Adaptive Icons: Ebenen, Masken, Export* | *Material-3-Themes wie MaterialKolor* | *Aufrufstapel, Variablen, Haltepunkte* |

<details>
<summary>Helle und dunkle Variante aller Bildschirme</summary>

| Hell | Dunkel |
|:---:|:---:|
| <img src="docs/screenshots/welcome-light.png" width="200" alt="Start (hell)"> | <img src="docs/screenshots/welcome-dark.png" width="200" alt="Start (dunkel)"> |
| <img src="docs/screenshots/welcome-empty-light.png" width="200" alt="Erster Start (hell)"> | <img src="docs/screenshots/welcome-empty-dark.png" width="200" alt="Erster Start (dunkel)"> |
| <img src="docs/screenshots/project-wizard-light.png" width="200" alt="Projekt-Assistent (hell)"> | <img src="docs/screenshots/project-wizard-dark.png" width="200" alt="Projekt-Assistent (dunkel)"> |
| <img src="docs/screenshots/toolchain-light.png" width="200" alt="Einrichtung (hell)"> | <img src="docs/screenshots/toolchain-dark.png" width="200" alt="Einrichtung (dunkel)"> |
| <img src="docs/screenshots/editor-tabs-light.png" width="200" alt="Editor (hell)"> | <img src="docs/screenshots/editor-tabs-dark.png" width="200" alt="Editor (dunkel)"> |
| | <img src="docs/screenshots/editor-folding-dark.png" width="200" alt="Code-Faltung"> |
| <img src="docs/screenshots/build-problems-light.png" width="200" alt="Probleme (hell)"> | <img src="docs/screenshots/build-problems-dark.png" width="200" alt="Probleme (dunkel)"> |
| <img src="docs/screenshots/agent-light.png" width="200" alt="KI-Agent (hell)"> | <img src="docs/screenshots/agent-dark.png" width="200" alt="KI-Agent (dunkel)"> |
| <img src="docs/screenshots/debug-light.png" width="200" alt="Debugger (hell)"> | <img src="docs/screenshots/debug-dark.png" width="200" alt="Debugger (dunkel)"> |
| <img src="docs/screenshots/asset-studio-light.png" width="200" alt="Asset Studio (hell)"> | <img src="docs/screenshots/asset-studio-dark.png" width="200" alt="Asset Studio (dunkel)"> |
| <img src="docs/screenshots/theme-builder-light.png" width="200" alt="Theme-Builder (hell)"> | <img src="docs/screenshots/theme-builder-dark.png" width="200" alt="Theme-Builder (dunkel)"> |
| <img src="docs/screenshots/appearance-light.png" width="200" alt="Darstellung (hell)"> | <img src="docs/screenshots/appearance-dark.png" width="200" alt="Darstellung (dunkel)"> |
| <img src="docs/screenshots/about-light.png" width="200" alt="Über (hell)"> | <img src="docs/screenshots/about-dark.png" width="200" alt="Über (dunkel)"> |
| <img src="docs/screenshots/about-basti-light.png" width="200" alt="Über Basti (hell)"> | <img src="docs/screenshots/about-basti-dark.png" width="200" alt="Über Basti (dunkel)"> |

</details>

Die Bilder stammen aus Compose-Screenshot-Tests (Roborazzi + Robolectric, Beispieldaten, englische Oberfläche):
`./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'`. Schriften und Systemleisten weichen leicht von
einem echten Gerät ab.

---

## ✨ Funktionen

**Editoren** – Sora (eigener Fork mit Code-Faltung) und xedit (eigener Editor mit Minimap, Sticky Scroll,
Regenbogen-Klammern, Farbmustern, Zeilenabstand und Faltung vom Sprachserver). TextMate-Grammatiken und -Themes
kommen aus Plugins, Tree-sitter für genaue Hervorhebung; Tabs, Suchen und Ersetzen über Dateien und
Workspace-Ordner, Snippets, Formatierer (Sprachserver → ktlint/google-java-format → eingebaut), Gliederung und
Symboltasten über der Tastatur.

**Sprachserver** – Vervollständigung, Hover, Signaturhilfe, Diagnosen, Quick-Fixes, Umbenennen mit Vorschau,
Definition, Verwendungen, Aufrufhierarchie, Inlay-Hinweise, Semantic Tokens, Code Lens und Dokument-Links; mehrere
Server je Sprache. Server für Kotlin (kmp-lsp, JetBrains Kotlin LSP), Java, XML, Python, TypeScript, Rust, Go,
C/C++, Dart u. v. m. kommen als Store-Plugins und installieren ihre Programme selbst. Eigene Server in Rust für AIDL,
`.properties`, Logs und Smali (`plugins/lsp/`).

**Terminal und Toolchain** – echte Termux-Shell (Präfix `com.codeforge.app`) und wahlweise Ubuntu 24.04 per PRoot
für Builds, Sprachserver und Plugins. `codeforge-env` installiert JDK 17/21/25, SDK-Plattformen, Build-Tools, NDK,
CMake und Gradle; SDK-Manager und Paketmanager sind grafische Oberflächen dafür und folgen der gewählten Umgebung.

**Bauen, Starten, Debuggen** – Gradle-Builds auf dem Gerät mit Live-Ausgabe, Probleme-Reiter mit Sprung zur Zeile,
APK mit einem Tipp installieren und starten, Logcat mit gruppierten Abstürzen, Keystore-Verwaltung und
APK-Signierung, Debugger mit Haltepunkten, Aufrufstapel, Variablen und Ausdrücken.

**Git** – JGit-Panel mit Staging je Hunk, Commit, Push/Pull, Branches, Stash, Tags, Rebase, Cherry-Pick, Blame,
Konflikt-Editor, GitHub-Anmeldung und Repository-Auswahl in Workspaces mit mehreren Ordnern.

**Workspaces** – nach dem Vorbild von VS Code: `.cfm-workspace`-Dateien mit mehreren Ordnern, Einstellungen je
Nutzer/Workspace/Ordner (`settings.json`, `lsp.json`, `workspace.json`), Aufgaben, Start-Konfigurationen, Profile
und Workspace-Vertrauen.

**KI-Agent** – Chat mit Werkzeugaufrufen, die Projektdateien lesen, durchsuchen und ändern, Pläne mit To-dos,
Freigabe-Modi (fragen/automatisch/planen), MCP-Server und Skills aus Git-Repositorys, Marketplaces oder ZIP-Archiven.
Plugins nutzen den KI-Anbieter der App über Plugin-API 11 (`ide.ai`).

**Design-Werkzeuge** – Compose-Vorschau, visueller Layout-Designer, **Asset Studio** (Vordergrund/Hintergrund/
Monochrom als Vektor-XML, SVG oder PNG importieren; Ebenen bearbeiten, alle Launcher-Masken ansehen, ins Projekt,
als ZIP oder Ordner exportieren), **Theme-Builder** (Material-3-Themes aus Grundfarbe oder Bild, Kontrast, AMOLED,
Neutral-Variante; Export als Compose, XML, JSON oder MaterialKolor-Code direkt ins Projekt), Module Maker. Aus dem
Store kommen **SVG-Studio** (Vorschau, grafischer Editor, SVG per KI, Export als Vector Drawable/ImageVector/PNG) und
**Design-Studio** (Frames wie in Figma, Import, Vorschau, Quellcode, Export als SVG/PDF/HTML/PNG).

**Updates** – die App prüft `update.json` und installiert neue Versionen selbst; Vorabversionen (Beta) lassen sich
unter Einstellungen → Updates einschalten.

**Design** – die ganze App folgt dem [UI3-Designsystem](docs/design/UI3-DESIGNSYSTEM.md) (`:libs:ui3-kit`):
kompakte 48-dp-Leisten, Haarlinien statt Schatten, CodeForge-Farben, hell/dunkel, dynamische Farben und
Farbschemata aus dem Store.

---

## 🧩 Plugins

Das Plugin-System folgt VS Code: deklarative Plugins (Farbschemata, Icon-Themes, Grammatiken, Snippets,
Sprachserver, Formatierer, Werkzeuge, Projektvorlagen, Bündel) und Code-Plugins in Kotlin mit eigener
Compose-Oberfläche (Seitenleisten-Ansichten, Werkzeugfenster, Editor-Ansichten, Statusleiste, Befehle, Menüs,
Tastenkürzel, Einstellungsseiten). Code-Plugins laufen im App-Prozess oder mit `"sandbox": true` in einem eigenen
Prozess. Der Store ([Web](https://scto.github.io/codeforge-store/)) führt über 330 Pakete.

Alle Plugin-Quellen liegen unter [`plugins/`](plugins/README.md):

| Ordner | Inhalt | Anzahl |
|---|---|---:|
| `plugins/code/` | Code-Plugins (Kotlin, Compose; Gradle `:plugins:code:<name>`) – SVG-Studio, Design-Studio, Git Graph, GitLens, Error Lens, REST-Client … | 60 |
| `plugins/tools/` | Sprachserver, Formatierer, Werkzeuge und Sprach-Suiten | 60 |
| `plugins/themes/`, `plugins/textmate/`, `plugins/styles/` | App-Farbschemata, Editor-Themes und Grammatiken, Werkbank-Stile | 33 |
| `plugins/terminal/` | Terminal-Farbschemata | 11 |
| `plugins/icons/`, `plugins/content/` | Generatoren für Icon-Themes, Grammatiken, Sprachpakete und Snippets | – |
| `plugins/project-templates/` | Projektvorlagen (Compose, Multi-Modul, Flutter, Plugin-Vorlagen) | 39 |
| `plugins/lsp/` | Eigene Sprachserver in Rust (AIDL, `.properties`, Logs, Smali) | 4 |
| `plugins/templates/`, `plugins/examples/` | Vorlagen für Plugin-Autoren und Beispiele aus dem Leitfaden | – |

Jedes Plugin hat eine eigene README (aus `plugin.json` erzeugt mit `python3 scripts/generate_plugin_readmes.py`), die
der Store als Langbeschreibung zeigt. Für Entwickler: [Plugin-System](docs/plugins/plugin-system.md),
[Entwickler-Leitfaden](docs/plugins/entwickler-leitfaden.md), [API-Referenz](docs/plugins/api-referenz.md),
[UI3 für Plugins](docs/plugins/oberflaechen-ui3.md), [Katalog](docs/plugins/katalog.md).

**Composable Map** erfasst alle `@Composable` eines Projekts und exportiert die Übersicht als SVG oder PNG
([README](plugins/code/composable-map/README.md)). Beispiel für `feature/git` dieses Repositorys:

<img src="docs/screenshots/composable-map-feature-git.svg" alt="Composable Map von feature/git: Spalten von Screens bis zu kleinen Bausteinen, eine Kurve je Aufruf" width="100%">

---

## 🏗️ Architektur

Clean Architecture (UI → Domain → Data), MVI je Bildschirm mit unveränderlichen UI-Zuständen, Coroutines und Flow,
Hilt, Proto-DataStore und Gradle-Convention-Plugins. Rund 130 Gradle-Module:

```text
app/            Einstieg, Navigation, Arbeitsbereich (Rail, Panels, Editor-Tabs, unteres Panel)
core/           domain, data, datastore, designsystem, ui, resources (Texte in 6 Sprachen), navigation, common
feature/        26 Features: editor, filetree, terminal, git, agent, search, build, debug, sdkmanager,
                projectwizard, settings (inkl. Store), plugins, themebuilder, layoutdesigner, assetstudio …
libs/           31 Bibliotheken ohne Screens: terminal-engine, lsp-client, plugin-api/-impl/-sandbox, ui3-kit,
                xedit-editor, theme-kit, agent, ai-client, gradle-tooling-bridge, termux-* (übernommen, GPLv3) …
plugins/        alle Plugin-Quellen (siehe oben)
store-site/     Plugin-Store: Katalog, Web-Store, Veröffentlichung
tools/apt/      Bauskripte des APT-Repos (terminal-packages-codeforge)
scripts/        Prüf- und Generatorskripte (Strings, Plugin-READMEs, SDK, Modulgraph)
docs/           Website und Dokumentation (MkDocs)
```

| Bereich | Technik | Version |
|---|---|---|
| Sprache | Kotlin | 2.2.21 |
| Build | Gradle / AGP / KSP | 9.9.4 / 9.5.3 / 2.3.15 |
| UI | Jetpack Compose, Material 3, `:libs:ui3-kit` | BOM 2026.08.00 |
| DI | Hilt | 2.59.2 |
| Editoren | Sora-Fork `codeforgemobile-sora-editor`, xedit | 0.24.7-cfm.1 |
| Git | Eclipse JGit | 6.10.0 |
| SDK | minSdk / targetSdk / compileSdk | 26 / 28 (Termux-Ausführung) / 37 |
| Qualität | detekt, Binary-Compatibility-Validator, Roborazzi | – |

Mehr dazu: [Entwicklerhandbuch](docs/dev/DeveloperGuide.md), [Modulgraph](docs/dev/module-graph.md),
[Architektur-Entscheidungen](docs/dev/architektur-entscheidungen.md).

---

## 🚀 Loslegen

**App nutzen:** APK aus den [Releases](https://github.com/scto/CodeForgeMobile/releases) laden, auf Android 8.0 oder
neuer installieren und der Einrichtung folgen (Berechtigungen → Umgebung → JDK/SDK/NDK).

**Selbst bauen:**

```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug                       # Debug-APK
./gradlew detekt                                   # Qualitätsprüfung (config/detekt)
./gradlew :plugins:code:<name>:packagePlugin       # ein Code-Plugin → plugins/code/out/<name>/
./gradlew :plugins:code:packageAll                 # alle Code-Plugins
```

Voraussetzungen: JDK 21 und Android-SDK-Plattform 37. Der Termux-Bootstrap für das Präfix `com.codeforge.app` kommt
aus dem APT-Repo [terminal-packages-codeforge](https://github.com/scto/terminal-packages-codeforge)
([Pipeline](docs/infra/pipeline-anleitung.md), Skripte in `tools/apt/`).

---

## 📚 Dokumentation

Die [Website](https://scto.github.io/CodeForgeMobile/) entsteht aus `docs/` (MkDocs + Dokka).

* Anwender: [Anwenderhandbuch](docs/user/Anwenderhandbuch.md) · [User Guide](docs/user/UserGuide.md) ·
  [KI-Agent](docs/user/Agent.md) · [APK](docs/apk/APK-Dokumentation.md)
* Entwicklung: [Entwicklerhandbuch](docs/dev/DeveloperGuide.md) · [Stand](docs/dev/status.md) ·
  [Konfigurationsdateien](docs/dev/konfigurationsdateien.md) · [Sprachserver](docs/dev/sprachserver.md) ·
  [Termux-Integration](docs/dev/termux-integration.md) · [Release-Ablauf](docs/dev/ReleaseProcess.md)
* Plugins: [Plugin-System](docs/plugins/plugin-system.md) · [API-Referenz](docs/plugins/api-referenz.md) ·
  [Manifest](docs/plugins/manifest-referenz.md) · [Store](docs/store.md)
* Design: [UI3-Designsystem](docs/design/UI3-DESIGNSYSTEM.md) · [Inventar](docs/design/UI3-INVENTAR.md)
* [CHANGELOG.md](CHANGELOG.md)

---

## 📄 Lizenz

**GNU GPL v3** – siehe [LICENSE](LICENSE). Herkunft aus Termux und Folgen: [docs/sub/NOTICE.md](docs/sub/NOTICE.md).

<div align="center"><sub>Mit ❤️ gebaut für alle, die unterwegs programmieren.</sub></div>
