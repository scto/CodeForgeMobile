# CodeForge Mobile – Entwicklerhandbuch

> Anwender: [Anwenderhandbuch](../user/Anwenderhandbuch.md) · Stand: [status.md](status.md) · Modulgraph:
> [module-graph.md](module-graph.md) · API-Referenz (Dokka): Abschnitt 9

## 1. Voraussetzungen

| Komponente | Version |
|---|---|
| JDK | 21 (Bytecode-Ziel 17) |
| Gradle | 9.9.4 (Wrapper) |
| AGP / Kotlin / KSP | 9.5.3 / 2.2.21 / 2.3.15 |
| Compose BOM / Hilt | 2026.08.00 / 2.59.2 |
| `compileSdk` / `minSdk` / `targetSdk` | 37 / 26 / 28 (`targetSdk 28`, damit Termux-Binaries ausführbar bleiben) |

Android-SDK-Plattform 37 und `local.properties` (`sdk.dir=…`) müssen vorhanden sein. Alle Versionen stehen im
Versionskatalog `gradle/libs.versions.toml`, die Build-Logik in `build-logic/convention` (Convention-Plugins
`codeforge.*`, siehe [build-logic.md](build-logic.md)). Neue KMP-/Kotlin-Bibliotheken wählt man über klibs.io
(`AGENTS.md`).

## 2. Repository

```text
app/                 Einstieg, Navigation (CodeForgeNavHost), Arbeitsbereich, Hilt-Wurzel
core/                common, domain, data, datastore, designsystem, ui, resources, navigation, testing
feature/             26 Feature-Module (je ein Bereich mit Screens und ViewModels)
libs/                31 Bibliotheken ohne Screens (Engines, Plugin-System, Editor, Termux …)
plugins/             alle Plugin-Quellen (siehe Abschnitt 6)
store-site/          Store-Katalog, Web-Store, publish.py, Prüfskripte für Einreichungen
tools/apt/           Bauskripte, Konfiguration und Prüfskripte des APT-Repos (build_codeforge_repo.sh, apt-stages.conf …)
tools/spikes/        abgeschlossene Machbarkeitsversuche (nicht Teil des Builds)
scripts/             Prüf- und Generatorskripte (Strings, Regex, Plugin-READMEs, Plugin-SDK, Modulgraph)
config/detekt/       detekt-Regeln und Baselines je Modul
docs/                Website (MkDocs) und Dokumentation; docs/toDelete/old und docs/unnecesary sind Ablage
third_party/         übernommene Quellen mit eigener Lizenz
.claude/skills/      Arbeitsanweisungen je Bereich (für Menschen und KI-Agenten lesbar)
```

## 3. Architektur

Clean Architecture: **UI (feature) → Domain (core:domain) ← Data (core:data / libs)**. UI-Zustände sind
unveränderliche Datenklassen (`@Immutable`), ViewModels liefern `StateFlow`; MVI mit `UiState`/`UiEvent`/`UiEffect`
(bzw. `Intent`). Hilt für DI. Feature-Module kennen sich nicht; die App verdrahtet sie über Routen und Brücken in
`:core:navigation` (`OpenFileRequestBridge`, `FileSyncBridge`, …).

```mermaid
flowchart TD
    subgraph UI
        APP[":app"] --> FEAT["feature:* (26 Module)"]
    end
    subgraph Domain
        DOM[":core:domain<br/>Modelle, Repository-Interfaces, Use-Cases"]
    end
    subgraph Data
        DATA[":core:data"] --- LIBS["libs:* (LSP, Terminal, Plugins, Editor, KI …)"]
    end
    FEAT --> DOM
    DATA --> DOM
    APP --> DATA
    FEAT --> CORE[":core:ui · designsystem · resources · navigation"]
```

| Gruppe | Inhalt |
|---|---|
| `:app` | Einstieg, Navigation, Arbeitsbereich (Rail, Panels, Editor-Tabs, unteres Panel, Meldungsleiste) |
| `:core:*` | `domain` (Modelle, Interfaces, Parser), `data` (Git, Formatierer, Werkzeuge), `datastore` (Proto: AppSettings, ThemeConfig, UpdatesConfig …), `designsystem`, `ui`, `resources` (alle Texte in en/de/da/fr/it/zh), `navigation`, `common` (IO, Kataloge) |
| `:feature:*` | editor, filetree, terminal, git, agent, search, build, debug, sdkmanager, projectwizard, settings (inkl. Store und Updates), plugins, themebuilder, layoutdesigner, assetstudio, composepreview, modulemaker, signing, j2k, x2c … |
| `:libs:*` | `lsp-client`, `terminal-engine` (`codeforge-env`, SDK/Pakete), `termux-*` (übernommen, GPLv3), `plugin-api/-impl/-sandbox/-ui-api`, `ui3-kit`, `xedit-editor`/`xedit-piecetable`, `theme-kit`, `agent`, `ai-client`, `mcp`, `indexing-*`, `gradle-tooling-bridge`, `debug-client`, `template-engine` … |
| `:plugins:*` | `:plugins:code:<name>` (Code-Plugins), `:plugins:templates:code-plugin`, `:plugins:examples:guide-commit-notes` |

Den vollständigen Graphen erzeugt `python3 scripts/gen-module-graph.py` ([module-graph.md](module-graph.md)).

### Wichtige Teilsysteme

| Teilsystem | Module | Doku |
|---|---|---|
| Editoren (Sora-Fork, xedit), TextMate, Tree-sitter | `:feature:editor`, `:libs:xedit-*` | [sprachserver.md](sprachserver.md) |
| Sprachserver (LSP) | `:libs:lsp-client`, `:feature:settings/lsp` | [sprachserver.md](sprachserver.md) |
| Konfiguration (`settings.json`, `lsp.json`, `workspace.json`, `.cfm-workspace`) | `:core:domain/config`, `:libs:plugin-impl` | [konfigurationsdateien.md](konfigurationsdateien.md), [workspace-konzept.md](workspace-konzept.md) |
| Terminal, Termux, Ubuntu (PRoot) | `:libs:terminal-engine`, `:libs:termux-*` | [termux-integration.md](termux-integration.md), [ubuntu-proot.md](ubuntu-proot.md) |
| Projektindex, VFS, Suche | `:libs:indexing-*`, `:feature:search` | [vfs-und-projektindex.md](vfs-und-projektindex.md), [indexierung-und-updater.md](indexierung-und-updater.md) |
| Befehlspalette | `:libs:command-palette-*` | [CommandPalette.md](CommandPalette.md) |
| Compose-Vorschau, Layout-Designer | `:feature:composepreview`, `:feature:layoutdesigner` | [compose-vorschau.md](compose-vorschau.md), [layout-designer.md](layout-designer.md) |
| Projekt-Assistent | `:feature:projectwizard`, `:libs:template-engine` | [projekt-assistent.md](projekt-assistent.md) |
| App-Updates (`update.json`, Kanäle stabil/Vorabversion) | `:feature:settings/update` | [ReleaseProcess.md](ReleaseProcess.md) |

## 4. Bauen und prüfen

```bash
./gradlew :app:assembleDebug                         # Debug-APK
./gradlew detekt                                     # Qualitätsprüfung (neue Verstöße brechen den Build)
./gradlew :feature:build:testDebugUnitTest           # Tests eines Android-Moduls
./gradlew :libs:theme-kit:test                       # Tests eines JVM-Moduls
./gradlew :libs:plugin-api:apiCheck                  # öffentliche Plugin-API gegen api/*.api
./gradlew :app:recordRoborazziDebug --tests '*ScreenshotTest*'   # Bildschirmfotos → docs/screenshots
python3 scripts/check_android_regex.py               # Regex-Literale ICU-tauglich
python3 scripts/check_plugin_keep_rules.py           # R8-Regeln decken Plugin-Importe ab
```

Die CI (`.github/workflows/build-debug-apk.yml`) prüft bei jedem Push: Regex, detekt, Plugin-API, Kern-Tests
(`:core:domain`, `:libs:plugin-impl`, `:libs:lsp-client`), Debug-APK, R8-Regeln und das Plugin-SDK der Vorlagen.

Wurde `:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine`, `:libs:plugin-ui-api` oder `:libs:ui3-kit`
geändert, das Plugin-SDK (und UI-SDK der Vorlage „Code mit Oberfläche“) erneuern:

```bash
./gradlew :libs:plugin-api:bundleLibCompileToJarRelease :core:domain:bundleLibCompileToJarRelease \
  :libs:terminal-engine:bundleLibCompileToJarRelease :libs:plugin-ui-api:bundleLibCompileToJarRelease \
  :libs:ui3-kit:bundleLibCompileToJarRelease
python3 plugins/project-templates/make_plugin_templates.py
python3 scripts/build_plugin_sdk.py --check
```

## 5. Regeln für Code und Oberfläche

- Texte nur in `core/resources/src/main/res/values*/strings.xml`; Zugriff `stringRes(R.string.x)` (Compose) bzw.
  `Res.string(…)`. Neue Texte in Englisch und Deutsch, die übrigen Sprachen fallen auf Englisch zurück.
- **UI3-Design** (Figma-UI3-Struktur mit CodeForge-Farben): neue Oberflächen nur mit `:libs:ui3-kit`
  (`CfPanelHeader`, `CfListRow`, `CfCard`, `CfTabs`, `CfChip`, `CfSearchField`, `CfDialog`, `CfEmptyState` …), Farben
  `CfColors`, Abstände `CfSpace`, Radien `CfRadius`. Vollbilder über `SettingsScaffold`. Referenz:
  [UI3-Designsystem](../design/UI3-DESIGNSYSTEM.md), Stand je Modul: [UI3-Inventar](../design/UI3-INVENTAR.md).
- Composables: `modifier: Modifier = Modifier` als erster optionaler Parameter, keine Geschäftslogik, stabile
  `key`s in Listen, abgeleitete Werte mit `remember`/`derivedStateOf`.
- detekt ist streng (u. a. Funktionsnamen 3–30 Zeichen, `ClassOrdering`, kognitive Komplexität ≤ 15,
  `ReturnCount` ≤ 2). Bestand steht in `config/detekt/baseline/<modulpfad>.xml`.
- Jede Änderung bekommt einen Eintrag in `CHANGELOG.md` unter `[Unreleased]` (Deutsch / Englisch).
- Arbeitsanweisungen für KI-Agenten: `CLAUDE.md`, `AGENTS.md` und die Skills unter `.claude/skills/`.

## 6. Plugins

Aufbau, Vertrauensstufen, Beitragsarten und API-Versionen: [Plugin-System](../plugins/plugin-system.md). Eigene
Plugins: [Entwickler-Leitfaden](../plugins/entwickler-leitfaden.md), [Manifest](../plugins/manifest-referenz.md),
[API-Referenz](../plugins/api-referenz.md) (aktuell API 11), [Beispiele](../plugins/beispiele.md).

| Ordner | Inhalt | Bauen |
|---|---|---|
| `plugins/code/` | Code-Plugins (Kotlin, Compose) | `./gradlew :plugins:code:<name>:packagePlugin` → `plugins/code/out/<name>/` |
| `plugins/tools/` | Sprachserver-, Formatierer- und Werkzeug-Plugins, Sprach-Suiten (`suites/`) | `python3 plugins/tools/generate.py`, `python3 plugins/tools/suites/build_suites.py` |
| `plugins/themes/`, `plugins/textmate/`, `plugins/styles/`, `plugins/terminal/`, `plugins/icons/`, `plugins/content/` | deklarative Plugins und ihre Generatoren | `python3 plugins/<ordner>/generate.py` |
| `plugins/project-templates/` | Projektvorlagen | `python3 plugins/project-templates/generate.py` |
| `plugins/lsp/` | eigene Sprachserver in Rust | `cargo build --release`, Paketierung über `plugins/tools/suites/build_rust_lsp.sh` |
| `plugins/templates/` | Vorlagen je Plugin-Art für Autoren | `python3 plugins/templates/build.py <ordner>` |
| `plugins/examples/` | Beispiele aus dem Leitfaden | `./gradlew :plugins:examples:packageAll` |

Die README jedes Plugins erzeugt `python3 scripts/generate_plugin_readmes.py` aus `plugin.json`. Veröffentlicht
wird über `store-site/publish.py` in das Repo `scto/codeforge-store` (Ablauf: [store-site/README.md](https://github.com/scto/CodeForgeMobile/blob/main/store-site/README.md)).

## 7. Terminal, Pakete, Toolchains

Termux-Präfix `/data/data/com.codeforge.app/files/usr`. `codeforge-env` (Asset in `:libs:terminal-engine`)
installiert JDK, SDK, NDK, CMake und große APT-Pakete; die Toolchain-Spiegel liegen in `scto/codeforge-tools`
([codeforge-tools.md](../infra/codeforge-tools.md)). Das APT-Repo `scto/terminal-packages-codeforge` baut
`.github/workflows/build-bootstrap-repo.yml` mit `tools/apt/build_codeforge_repo.sh`
([Pipeline](../infra/pipeline-anleitung.md), [Workflow](../infra/bootstrap-workflow.md)).

## 8. Release

Version und Release-APK erzeugt der Workflow `bump-version.yml` → `release-release-apk.yml`; dieser schreibt auch
`update.json` (stabile Version oben, Vorabversionen unter `channels.prerelease`). Ablauf und Signatur:
[ReleaseProcess.md](ReleaseProcess.md), [Signing.md](Signing.md).

## 9. Dokumentation erzeugen

```bash
./gradlew dokkaGenerate                 # API-Referenz aller Module → build/dokka/html
python3 scripts/gen-module-graph.py     # Modulgraph neu erzeugen
python3 store-site/catalog_doc.py       # Plugin-Liste (docs/plugins/katalog.md)
pip install mkdocs-material "mkdocs<2" && mkdocs serve   # Website lokal
```

- **KDoc:** öffentliche Deklarationen dokumentieren (Zweck, `@param`, Rückgabe); Diagramme als Mermaid-Block.
- Die Website (Handbücher + API) veröffentlicht `.github/workflows/docs-pages.yml` auf GitHub Pages.
- Aufbau: `docs/user` (Anwender), `docs/dev` (Entwicklung), `docs/plugins` (Plugin-System), `docs/infra`
  (Bootstrap, APT, Toolchains), `docs/design` (UI3), `docs/release-notes`. Veraltetes liegt in
  `docs/toDelete/old`, Überflüssiges in `docs/unnecesary` (beides nicht auf der Website).

## 10. Beitragen

1. Branch von `main`, kleine Commits, Tests für reine Logik zuerst.
2. Lokal: Compile, detekt und Tests der betroffenen Module.
3. `CHANGELOG.md` unter `[Unreleased]` ergänzen; Texte mindestens Deutsch und Englisch.
4. Lizenz: GPLv3 (siehe [NOTICE](../sub/NOTICE.md)).
