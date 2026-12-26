# Version Lens

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.version-lens.code`

Nach dem Vorbild von Version Lens (pflannery.vscode-versionlens): zeigt an jeder Abhängigkeit, ob es eine neuere Version gibt – in Gradle-Versionskatalogen (libs.versions.toml, auch version.ref und Plugins), build.gradle(.kts), pubspec.yaml, Cargo.toml und package.json. Quellen: Google Maven, Maven Central, Gradle-Plugin-Portal, pub.dev, crates.io und npm; Vorabversionen nur, wenn schon eine benutzt wird. Aktualisieren per Schnellkorrektur für die Cursorzeile oder für die ganze Datei. Ergebnisse werden 6 Stunden zwischengespeichert.

Kategorien: `tools/dependencies`, `editors/annotations`  
Schlagwörter: dependencies, versions, gradle, version-catalog, pubspec, cargo, npm, updates

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Version Lens**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Neuere Versionen anzeigen | Ja/Nein | true |
| `showUpToDate` | Aktuelle Abhängigkeiten mit ✓ markieren | Ja/Nein | false |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `network` – Netzwerkzugriff

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Version Lens“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:version-lens:packagePlugin` → `code-plugins/out/version-lens/`.
