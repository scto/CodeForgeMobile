<div align="center">

<img src="docs/assets/basti.gif" alt="Basti, ein Golden Retriever im Pixel-Stil, wedelt mit der Rute" width="96" height="96">

# CodeForge Mobile

### Eine vollständige Android-IDE fürs Smartphone – Editor, Terminal, Git, Sprachserver, Build und Plugins

[![Version](https://img.shields.io/badge/Version-3.15.34-blueviolet.svg?style=for-the-badge)](CHANGELOG.md)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.21-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/AGP-9.5.3-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Compose_BOM-2026.08.00-4285F4.svg?style=for-the-badge&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Design](https://img.shields.io/badge/Design-UI3-6366F1.svg?style=for-the-badge)](docs/design/UI3-DESIGNSYSTEM.md)
[![Lizenz](https://img.shields.io/badge/Lizenz-GPLv3-blue.svg?style=for-the-badge)](LICENSE)

[Download](https://github.com/scto/CodeForgeMobile/releases) • [Website](https://scto.github.io/CodeForgeMobile/) • [Plugin-Store](https://scto.github.io/codeforge-store/) • [Anwenderhandbuch](docs/user/Anwenderhandbuch.md) • [🇬🇧 English](README.md)

</div>

CodeForge Mobile ist eine native Android-IDE in Kotlin und Jetpack Compose. Sie bringt die Werkzeuge einer
Desktop-IDE auf Telefon, Tablet und Foldable: den Sora-Editor mit TextMate-Hervorhebung, eine echte Termux-Shell mit
JDK, Android-SDK, NDK und Gradle, Git, Sprachserver, einen Debugger, Compose-Vorschau, einen Layout-Designer, einen
KI-Agenten und ein Plugin-System nach dem Vorbild von VS Code – alles auf dem Gerät, ohne PC.

*Gewidmet Basti, meinem Golden Retriever – [lerne ihn kennen](https://scto.github.io/CodeForgeMobile/basti/) (in
der App: Einstellungen → Über Basti).*

> **Stand:** in aktiver Entwicklung. Releases erscheinen als Vorabversionen unter
> [GitHub Releases](https://github.com/scto/CodeForgeMobile/releases); jeder Push auf `main` baut in der CI eine
> Debug-APK.

---

## 📸 Screenshots

| Start | Neues Projekt | Einrichtung |
|:---:|:---:|:---:|
| <img src="docs/screenshots/welcome-dark.png" width="230" alt="Startseite mit zuletzt geöffneten Projekten"> | <img src="docs/screenshots/project-wizard-light.png" width="230" alt="Projekt-Assistent mit Vorlagengruppen"> | <img src="docs/screenshots/toolchain-dark.png" width="230" alt="Einrichtung: JDK, SDK und NDK wählen"> |
| *Zuletzt geöffnet, Workspaces, Terminal* | *Vorlagen für Compose, Views, Flutter, Kotlin/JVM* | *JDK, SDK, Build-Tools und NDK in einem Schritt* |

| Editor | Probleme | KI-Agent |
|:---:|:---:|:---:|
| <img src="docs/screenshots/editor-tabs-dark.png" width="230" alt="Editor mit Tabs"> | <img src="docs/screenshots/build-problems-dark.png" width="230" alt="Unteres Panel mit Build-Problemen"> | <img src="docs/screenshots/agent-light.png" width="230" alt="KI-Agent mit Werkzeugaufrufen und Plan"> |
| *Tabs, Markierung für Ungespeichertes, Faltung* | *Anklickbare Fehler mit Filtern* | *Liest und ändert Dateien, plant, fragt vorher* |

| Debugger | Darstellung | Theme-Builder |
|:---:|:---:|:---:|
| <img src="docs/screenshots/debug-dark.png" width="230" alt="Debug-Panel"> | <img src="docs/screenshots/appearance-light.png" width="230" alt="Darstellung mit Farbschemata"> | <img src="docs/screenshots/theme-builder-dark.png" width="230" alt="Theme-Builder für eigene Projekte"> |
| *Aufrufstapel, Variablen, Haltepunkte* | *App-Farbschemata aus dem Store* | *Material-3-Themes für eigene Apps* |

<details>
<summary>Helle und dunkle Variante jedes Bildschirms</summary>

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
| <img src="docs/screenshots/appearance-light.png" width="200" alt="Darstellung (hell)"> | <img src="docs/screenshots/appearance-dark.png" width="200" alt="Darstellung (dunkel)"> |
| <img src="docs/screenshots/theme-builder-light.png" width="200" alt="Theme-Builder (hell)"> | <img src="docs/screenshots/theme-builder-dark.png" width="200" alt="Theme-Builder (dunkel)"> |
| <img src="docs/screenshots/about-light.png" width="200" alt="Über (hell)"> | <img src="docs/screenshots/about-dark.png" width="200" alt="Über (dunkel)"> |
| <img src="docs/screenshots/about-basti-light.png" width="200" alt="Über Basti (hell)"> | <img src="docs/screenshots/about-basti-dark.png" width="200" alt="Über Basti (dunkel)"> |

</details>

Erzeugt mit Compose-Screenshot-Tests (Roborazzi + Robolectric, Beispieldaten, englische Oberfläche):
`./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'`. Schriften und Systemleisten weichen leicht vom
echten Gerät ab.

---

## ✨ Funktionen

**Editor** – Sora-Editor (eigener Fork mit Code-Faltung), TextMate-Grammatiken und -Themes aus Plugins, Tabs, Suchen
und Ersetzen über Dateien und Workspace-Ordner, Snippets und Live-Templates, Formatierer (Sprachserver →
ktlint/google-java-format → eingebaut), Gliederung, Lupe, Sticky Scroll, Symboltasten über der Tastatur.

**Sprachserver** – Vervollständigung, Hover, Diagnosen, Quick-Fixes, Umbenennen über Dateien mit Vorschau,
Definition, Referenzen und Gliederung. Server für Kotlin, Java, XML, Python, TypeScript, Rust, Go, C/C++, Dart und
viele mehr kommen als Store-Plugins und installieren ihre Programme selbst.

**Terminal und Werkzeuge** – eine echte Termux-Shell (Prefix `com.codeforge.app`) und optional Ubuntu über PRoot.
`codeforge-env` installiert JDK 17/21/25, Android-SDK-Plattformen, Build-Tools, NDK, CMake und Gradle; SDK-Manager
und Paketmanager sind grafische Oberflächen dafür und folgen der gewählten Umgebung.

**Bauen, Starten, Debuggen** – Gradle-Builds auf dem Gerät mit Live-Ausgabe, Probleme-Tab mit Sprung zur Zeile,
APK-Installation und Start mit einem Tipp, Logcat mit Crash-Gruppierung, Keystore-Verwaltung und APK-Signatur sowie
ein Debugger mit Haltepunkten, Aufrufstapel, Variablen und Ausdrucksauswertung.

**Git** – JGit-Panel mit Staging je Hunk, Commit, Push/Pull, Branches, Stash, Tags, Rebase, Cherry-Pick, Blame,
Konflikt-Editor, GitHub-Anmeldung und Repository-Auswahl in Multi-Root-Workspaces.

**Workspaces** – nach dem Vorbild von VS Code: Workspace-Dateien mit mehreren Ordnern, Einstellungen je
Benutzer/Workspace/Ordner, Tasks und Start-Konfigurationen, Profile, Workspace-Vertrauen und Editor-Einstellungen je
Ordner.

**KI-Agent** – Chat mit Werkzeugaufrufen, die Projektdateien lesen, durchsuchen und ändern, Pläne mit Aufgaben,
Freigabe-Modi (fragen/automatisch/planen), MCP-Server und Skills (installierbar aus Git-Repositorys, Marketplaces oder
ZIP-Archiven).

**Design-Werkzeuge** – Compose-Vorschau, visueller Layout-Designer für XML-Layouts, Asset Studio (Icons und
Drawables), Theme-Builder für Material-3-Themes (Grundfarbe oder Bild, Ausgabe für Compose und XML), Modul-Assistent.

**Gestaltung** – die ganze App folgt dem [UI3-Designsystem](docs/design/UI3-DESIGNSYSTEM.md) (`:libs:ui3-kit`):
kompakte 48-dp-Leisten, Haarlinien statt Schatten, CodeForge-Farben, hell/dunkel, dynamische Farben und Farbschemata
aus dem Store. Vorschläge für einen ruhigeren Arbeitsbereich: [docs/design/UI-AUFRAEUMEN.md](docs/design/UI-AUFRAEUMEN.md).

---

## 🧩 Plugins

Das Plugin-System folgt VS Code: deklarative Plugins (Farbschemata, Grammatiken, Snippets, Sprachserver,
Formatierer, Werkzeuge, Projektvorlagen) und Code-Plugins in Kotlin mit eigener Compose-Oberfläche
(Seitenleisten-Ansichten, Werkzeugfenster, Editor-Ansichten, Statusleiste, Befehle, Menüs, Tastenkürzel,
Einstellungsseiten). Code-Plugins laufen im App-Prozess oder mit `"sandbox": true` in einem isolierten Prozess.

| Art | Im Repo | Beispiele |
|---|---:|---|
| Code-Plugins (`plugins/code/`) | 59 | Git Graph, GitLens, Error Lens, Todo Tree, REST-Client, Hex-Editor, Composable Map |
| Werkzeug-, Sprachserver- und Formatierer-Plugins (`plugins/tools/`) | 60 | AGP-9-Migration, Sprachserver für Kotlin/Java/Python/Rust, ktlint |
| Farbschemata (`plugins/themes/`, `plugins/textmate/`) | 31 | Dracula, Catppuccin, Ayu, One Dark |
| Terminal-Farbschemata (`plugins/terminal/`) | 11 | Solarized, Gruvbox |
| Projektvorlagen (`plugins/project-templates/`) | 39 | Compose, Multi-Modul, Flutter, Plugin-Vorlagen |

Jedes Plugin hat eine eigene README mit Funktionen, Bedienung, Einstellungen, Voraussetzungen und Berechtigungen –
erzeugt aus seiner `plugin.json` mit `python3 scripts/generate_plugin_readmes.py` und im Store als Langbeschreibung
zu sehen. Für Entwickler: [Plugin-System](docs/plugins/plugin-system.md),
[Entwickler-Leitfaden](docs/plugins/entwickler-leitfaden.md), [UI3 für Plugins](docs/plugins/oberflaechen-ui3.md),
[Katalog](docs/plugins/katalog.md).

**Neu: Composable Map** – zeigt alle `@Composable` eines Projekts als Baum und exportiert die Übersicht als SVG und
PNG ([README](plugins/code/composable-map/README.md)). Beispiel für `feature/git` dieses Repositorys:

<img src="docs/screenshots/composable-map-feature-git.svg" alt="Composable Map von feature/git: Spalten von den Screens bis zu kleinen Bausteinen, eine Kurve je Aufruf" width="100%">

---

## 🏗️ Architektur

Clean Architecture (UI → Domain → Data), MVI je Bildschirm mit unveränderlichen UI-Zuständen, Kotlin-Coroutines und
Flow, Hilt, Proto-DataStore und Gradle-Konventions-Plugins. Rund 130 Gradle-Module:

```text
app/                 Einstieg, Navigation, Arbeitsbereich (Rail, Panels, Editor-Tabs, unteres Panel)
core/                domain, data, datastore, designsystem, ui, resources (Texte in 6 Sprachen), navigation
feature/             26 Bereiche: editor, filetree, terminal, git, agent, search, build, debug, sdkmanager,
                     projectwizard, settings (mit Store), plugins, themebuilder, layoutdesigner, assetstudio …
libs/                31 Bausteine ohne Bildschirme: terminal-engine, lsp-client, plugin-api/-impl/-sandbox,
                     ui3-kit, agent, gradle-tooling-bridge, code-tools, termux-* (übernommen, GPLv3) …
plugins/code/        mitgelieferte Code-Plugins (Kotlin, Compose)
plugins/tools/ plugins/themes/ plugins/textmate/ plugins/terminal/ plugins/project-templates/   deklarative Plugins
plugins/lsp/         eigene Sprachserver in Rust (AIDL, .properties, Logs, Smali)
store-site/          Plugin-Store (Katalog, Web-Store, Veröffentlichung)
```

| Bereich | Technik | Version |
|---|---|---|
| Sprache | Kotlin | 2.2.21 |
| Build | Gradle / AGP / KSP | 9.9.4 / 9.5.3 / 2.3.15 |
| UI | Jetpack Compose BOM, Material 3 | 2026.08.00 |
| DI | Hilt | 2.59.2 |
| Editor | Sora Editor (Fork `codeforgemobile-sora-editor`) | 0.24.7-cfm.1 |
| Git | Eclipse JGit | 6.10.0 |
| SDK | minSdk / targetSdk / compileSdk | 26 / 28 (Termux-exec) / 37 |
| Qualität | detekt / ktlint / Roborazzi | 2.0.0-alpha.5 / 14.2.0 / 1.81.0 |

---

## 🚀 Loslegen

**App nutzen:** APK unter [Releases](https://github.com/scto/CodeForgeMobile/releases) laden, auf Android 8.0 oder
neuer installieren und der Einrichtung folgen (Berechtigungen → Umgebung → JDK/SDK/NDK wählen). Updates holt die App
selbst über `update.json`.

**Selbst bauen:**

```bash
git clone https://github.com/scto/CodeForgeMobile.git
cd CodeForgeMobile
./gradlew :app:assembleDebug
./gradlew detekt                                   # Qualitäts-Gate (config/detekt)
./gradlew :plugins:code:<name>:packagePlugin       # Code-Plugin bauen → plugins/code/out/<name>/
```

Voraussetzungen: JDK 21, Android-SDK-Plattform 37. Der Termux-Bootstrap für den Prefix `com.codeforge.app` kommt aus
dem APT-Repo [terminal-packages-codeforge](https://github.com/scto/terminal-packages-codeforge)
([Anleitung](build_codeforge_repo.md)).

---

## 📚 Dokumentation

* [Anwenderhandbuch](docs/user/Anwenderhandbuch.md) und [Website](https://scto.github.io/CodeForgeMobile/)
* [CHANGELOG.md](CHANGELOG.md) · [STATUS.md](STATUS.md)
* Design: [UI3-Designsystem](docs/design/UI3-DESIGNSYSTEM.md), [Migrationsplan](docs/design/UI3-MIGRATIONSPLAN.md),
  [Vorschläge für eine aufgeräumte Oberfläche](docs/design/UI-AUFRAEUMEN.md)
* Entwicklung: [Architekturentscheidungen](docs/dev/architektur-entscheidungen.md),
  [Konfigurationsdateien](docs/dev/konfigurationsdateien.md), [Workspace-Konzept](docs/dev/workspace-konzept.md),
  [Sprachserver](docs/dev/sprachserver.md), [Termux-Integration](docs/dev/termux-integration.md)
* Plugins: [Plugin-System](docs/plugins/plugin-system.md), [API-Referenz](docs/plugins/api-referenz.md),
  [Store](docs/store.md)

---

## 📄 Lizenz

**GNU GPL v3** – siehe [LICENSE](LICENSE). Herkunft der Termux-Teile und Folgen: [docs/sub/NOTICE.md](docs/sub/NOTICE.md).

<div align="center"><sub>Mit ❤️ gebaut für alle, die unterwegs programmieren.</sub></div>
