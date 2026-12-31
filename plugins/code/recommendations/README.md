# Empfehlungen

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.15.36

`com.codeforge.plugin.recommendations.code`

Wie „Empfohlene Erweiterungen“ in VS Code: schlägt für den geöffneten Workspace passende Plugins vor – aus .codeforge/extensions.json, aus .vscode/extensions.json (über 50 VS-Code-Erweiterungen auf CodeForge-Plugins abgebildet) und aus den Dateien des Projekts (Gradle/Android, Compose, Flutter, Node/TypeScript, Rust, Go, Python, CMake/C++, Java, Shell, YAML/TOML, Markdown, Mermaid, PlantUML, draw.io, HTTP, SQLite, CSV, Git …). Seitenleiste „Empfohlen“ mit Gründen, „Holen“ öffnet den Store, „Für Workspace empfehlen“ und „Ausblenden“ pflegen die extensions.json; Zähler in der Statusleiste.

Kategorien: `tools/project`, `tools/productivity`  
Schlagwörter: recommendations, extensions, workspace, store, suggestions, vscode

## Bedienung

* **Ansicht „Empfohlen“** als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an).

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Empfohlene Plugins anzeigen | Befehlspalette | – |
| Empfehlungen neu ermitteln | Befehlspalette | – |

## Woher die Vorschläge kommen

1. **Workspace** – `.codeforge/extensions.json` (`recommendations`, `unwantedRecommendations`), wie `.vscode/extensions.json`.
2. **Aus VS Code** – `.vscode/extensions.json`; bekannte Erweiterungen (Error Lens, GitLens, Draw.io Integration,
   REST Client, Todo Tree, Dart/Flutter, rust-analyzer, Pylance, Red Hat Java/YAML/XML …) werden auf das passende
   CodeForge-Plugin abgebildet.
3. **Passend zum Projekt** – Dateien im Workspace (ohne `build`, `node_modules`, versteckte Ordner): z. B.
   `build.gradle.kts` → Gradle-Aufgaben, kmp-lsp; `androidx.compose` in den Build-Dateien → Composable Map;
   `pubspec.yaml` → Dart-Server, Flutter-Generatoren; `Cargo.toml` → rust-analyzer; `*.drawio` → draw.io-Editor.
   Wird ein Sprachserver empfohlen, kommt Error Lens dazu.

**Holen** öffnet den Store mit dem Plugin (Befehl `cfm.store.open`). **Für Workspace empfehlen** schreibt die ID in
`.codeforge/extensions.json` (für alle, die das Projekt öffnen), **Ausblenden** trägt sie unter
`unwantedRecommendations` ein. Installierte Plugins erkennt die App über `cfm.plugins.installed`.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Empfehlungen**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `statusBar` | Zähler in der Statusleiste | Ja/Nein | true |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `project-events` – auf Öffnen und Schließen von Projekten reagieren
* `commands.execute` – Befehle der App und anderer Plugins ausführen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Empfehlungen“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:recommendations:packagePlugin` → `plugins/code/out/recommendations/`.
