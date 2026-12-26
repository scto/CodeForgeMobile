# Log-Helfer

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.log-helper.code`

Nach dem Vorbild von Turbo Console Log: fügt für die Variable am Cursor oder die Auswahl eine Log-Zeile mit Datei, Zeile und Wert unter der aktuellen Zeile ein – Kotlin und Java mit println, Log.d oder Timber (Import wird ergänzt), Dart debugPrint, JavaScript/TypeScript console.log, Python print, Rust println!, Go fmt.Println und Swift print. Jede Zeile trägt eine Kennung (Standard CFLOG); damit lassen sich alle eingefügten Zeilen einer Datei auf einmal entfernen oder auskommentieren.

Kategorien: `editors/productivity`, `tools/debugging`  
Schlagwörter: log, debug, println, timber, console.log, debugPrint

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Log-Helfer**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `androidStyle` | Kotlin/Java | Auswahl: `PRINTLN` (println / System.out.println), `LOG` (android.util.Log.d), `TIMBER` (Timber.d) | PRINTLN |
| `marker` | Kennung in jeder Log-Zeile | Text | CFLOG |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Log-Helfer“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:log-helper:packagePlugin` → `code-plugins/out/log-helper/`.
