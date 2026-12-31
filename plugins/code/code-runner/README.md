# Code Runner

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.code-runner.code`

Nach dem Vorbild von Code Runner (formulahendry.code-runner): führt die aktive Datei mit einem Tipp im Terminal aus – Python, JavaScript, TypeScript, Kotlin-Skript, Kotlin, Java, C, C++, Go, Rust, Dart, Bash, Lua, PHP, Ruby, Perl, R, Swift und mehr. Vorher wird gespeichert; Befehle je Endung lassen sich in den Einstellungen überschreiben (Platzhalter $file, $dir, $name, $nameNoExt).

Kategorien: `tools/run`  
Schlagwörter: run, runner, execute, script, terminal

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Code ausführen | Editor-Kontextmenü, Befehlspalette | `ctrl+alt+n` |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Code Runner**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `saveFirst` | Vor dem Ausführen speichern | Ja/Nein | true |
| `overrides` | Eigene Befehle (endung=befehl; …) | Text | – |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Code Runner“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:code-runner:packagePlugin` → `plugins/code/out/code-runner/`.
