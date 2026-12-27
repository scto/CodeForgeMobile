# CodeForge Mobile – Entwicklerhandbuch

> Anwender: [../user/Anwenderhandbuch.md](../user/Anwenderhandbuch.md) · APK: [../apk/APK-Dokumentation.md](../apk/APK-Dokumentation.md) · Modulgraph: [module-graph.md](module-graph.md) · API-Referenz (Dokka): siehe Abschnitt 8

## 1. Voraussetzungen

| Komponente | Version |
|---|---|
| JDK | 21 (Bytecode-Ziel 17) |
| Gradle | 9.9.4 (Wrapper) |
| AGP / Kotlin / KSP | 9.5.3 / 2.2.21 / 2.3.15 |
| Compose BOM | 2025.09.00 |
| `compileSdk` / `minSdk` / `targetSdk` | 36 / 26 / 28 (`targetSdk 28`, damit Termux-Binaries ausführbar bleiben) |

Android-SDK-Plattform 36 und `local.properties` (`sdk.dir=…`) vorhanden. Versionen stehen zentral in `gradle/libs.versions.toml` (Version-Katalog); Build-Logik in `build-logic/convention` (Convention-Plugins `codeforge.*`).

## 2. Architektur

Clean Architecture: **UI (feature) → Domain (core:domain) ← Data (core:data / libs)**. Zustände sind unveränderliche Datenklassen (`@Immutable`), ViewModels liefern `StateFlow`; MVI-Muster mit `UiState`/`UiIntent`/`UiEffect` (z. B. `BuildContract`). Hilt für DI; Feature-Module kennen sich nicht, die App verdrahtet sie über Brücken in `:core:navigation` (`OpenFileRequestBridge`, `FileSyncBridge`, …).

```mermaid
flowchart TD
    subgraph UI
        APP[":app"] --> FEAT["feature:* (25 Module)"]
    end
    subgraph Domain
        DOM[":core:domain<br/>Modelle, Repository-Interfaces, Use-Cases"]
    end
    subgraph Data
        DATA[":core:data"] --- LIBS["libs:* (LSP, Terminal, Git-Tools, KI …)"]
    end
    FEAT --> DOM
    DATA --> DOM
    APP --> DATA
    FEAT --> CORE[":core:ui · designsystem · resources · navigation"]
```

Vollständiger Graph: [module-graph.md](module-graph.md) (erzeugt mit `python3 scripts/gen-module-graph.py`).

### Modulgruppen

| Gruppe | Inhalt |
|---|---|
| `:app` | Einstieg, Navigation (`CodeForgeNavHost`), Workspace-Drawer, Hilt-Wurzel |
| `:core:*` | `common`, `domain`, `data`, `datastore`, `designsystem`, `ui`, `resources` (alle Texte), `navigation`, `testing` |
| `:feature:*` | je ein Bildschirm-/Funktionsbereich (editor, build, git, settings, terminal, plugins, layoutdesigner …) |
| `:libs:*` | technische Bausteine: `lsp-client`, `terminal-engine`, `termux-*` (vendored), `plugin-api/-impl`, `ai-client`, `indexing-*`, `template-engine`, … |
| `:plugins:examples:*` | LSP-Beispiel-Plugins (Code-Plugins, Sideload) |

## 3. Bauen und testen

```bash
./gradlew :app:assembleDebug                 # Debug-APK
./gradlew testDebugUnitTest                  # alle Unit-Tests
./gradlew :feature:build:testDebugUnitTest   # ein Modul
./gradlew ktlintCheck                        # Stil (ignoreFailures = true)
```

Bekannte, umgebungsabhängige Tests: `LspFakeServerTest` (Zeitüberschreitung bei knappen Ressourcen). Gradle-Läufe nach längerer Zeit im Hintergrund starten und das Log abfragen.

CI: `.github/workflows/build-debug-apk.yml` (Artefakt) und `release-debug-apk.yml` (getaggtes Pre-release, Tags `debug-*`).

## 4. Strings und UI-Regeln

- Alle sichtbaren Texte in `core/resources/src/main/res/values{,-de}/strings.xml`; Zugriff `stringRes(R.string.x)` (Compose) bzw. `Res.string(…)` (Nicht-UI). Kein Hartcodieren; neue Strings immer in beiden Sprachen, `&` als `&amp;`.
- **Design: UI3** (Figma-UI3-Struktur mit CodeForge-Farben Indigo/Cyan). Neue Oberflächen nur mit `:libs:ui3-kit`
  (`CfPanelHeader`, `CfListRow`, `CfCard`, `CfTabs`, `CfChip`, `CfSearchField`, `CfDialog`, `CfEmptyState` …), Farben über
  `CfColors`, Abstände `CfSpace`, Radien `CfRadius`, Größen `CfSize`. Vollbilder über `SettingsScaffold` (`:core:ui`).
  Referenz: [UI3-Designsystem](../design/UI3-DESIGNSYSTEM.md), Stand je Modul: [UI3-Inventar](../design/UI3-INVENTAR.md).
- Composables: `modifier: Modifier = Modifier` als erster optionaler Parameter, keine Geschäftslogik, UI-States als
  `@Immutable`-Data-Classes, MVI (`UiState`/`UiEvent`/`UiEffect`).
- XML-Views (Terminal) folgen dem App-Theme über `colors_ui3.xml` und `UiColorsBridge` ([UI3 Schritt 2](../design/UI3-SCHRITT2.md)).
- Arbeitsanweisungen für KI-Agenten: `CLAUDE.md`, `AGENTS.md`, Skills unter `.claude/skills/`, agy-Aufträge unter `.agents/agy/`.

## 5. Plugin-System

Aufbau, Vertrauensstufen, Beitragsarten, API-Versionen und Store: [Plugin-System](../plugins/plugin-system.md).
Eigene Plugins schreiben: [Entwickler-Leitfaden](../plugins/entwickler-leitfaden.md), Beispiele: [Beispiele](../plugins/beispiele.md).

- Module: `:libs:plugin-api` (öffentliche API, binär eingefroren), `:libs:plugin-impl`, `:libs:plugin-sandbox`,
  `:libs:plugin-ui-api`, `:feature:plugins`, Store in `:feature:settings/store`.
- Mitgelieferte Code-Plugins: `plugins/code/*` (`./gradlew :plugins:code:packageAll`); Vorlagen: `plugins/templates/*`.
- Sprachserver kommen deklarativ über `contributes.lspServers`; der Resolver (`LspServerResolverImpl.resolveContributed`)
  ersetzt `${home}` und `${pluginDir}`.

## 6. LSP-Client (`:libs:lsp-client`)

`LspServerSession` startet den Prozess (stdio), liest stderr (Logcat-Tag `CF-LSP`) und überwacht das Ende; `LspRpcConnection` kapselt JSON-RPC; `LspJsonMapper` wandelt JSON ↔ Domänenmodelle; `LspClientRepositoryImpl` routet je (Server, Workspace). Schreibzugriffe auf einen toten Server fängt `notifySafely` ab (Status `FAILED`). Optionale Anfragen (`foldingRange`, `inlayHint`) liefern ohne Serverunterstützung leere Listen.

## 7. Terminal und Pakete

Termux-Prefix `/data/data/com.codeforge.app/files/usr`. `codeforge-env` (Asset in `:libs:terminal-engine`) installiert JDK/SDK/NDK und große APT-Pakete (`large-packages.txt`, GitHub-Release-Assets, rekursive Abhängigkeiten). Das APT-Repo baut `build-bootstrap-repo.yml`.

## 8. Dokumentation erzeugen

```bash
./gradlew dokkaGenerate                 # API-Referenz aller Module -> build/dokka/html
./gradlew :core:domain:dokkaGeneratePublicationHtml   # ein Modul
python3 scripts/gen-module-graph.py     # Modulgraph neu erzeugen
```

- **KDoc:** öffentliche Klassen, Interfaces, Funktionen und Properties dokumentieren (Zweck, Parameter mit `@param`, Rückgabe, Fehler). Diagramme als ```` ```mermaid ````-Block im KDoc – der Dokka-Mermaid-Plugin rendert sie.
- Dokka und Mermaid stehen im Versionskatalog (`dokka`, `dokkaMermaid`).
- Die Seite (Handbücher + API) veröffentlicht `.github/workflows/docs-pages.yml` auf GitHub Pages; lokal:
  `pip install mkdocs-material "mkdocs<2" && mkdocs serve`.
- Aufbau der Doku: `docs/user` (Anwender), `docs/dev` (Entwicklung), `docs/plugins` (Plugin-System), `docs/infra`
  (Bootstrap, APT, Toolchains), `docs/design` (UI3), `docs/release-notes`.

## 9. Beitragen

1. Branch vom `main`, kleine Commits, Tests ergänzen (JVM-Logik zuerst).
2. `./gradlew testDebugUnitTest ktlintCheck` lokal.
3. `CHANGELOG.md` unter *Unreleased* ergänzen; Strings DE/EN.
4. Lizenz: GPLv3 (siehe `NOTICE.md`).
