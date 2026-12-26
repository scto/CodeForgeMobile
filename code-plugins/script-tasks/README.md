# Projekt-Skripte (npm, Make, Cargo, Go, just)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4

`com.codeforge.plugin.script-tasks.code`

Findet Aufgaben im geöffneten Projekt – npm/pnpm/yarn-Skripte aus package.json, Makefile-Ziele, Cargo, Go-Module und justfile-Rezepte – und bietet sie unter „Ausführen: …“ in der Befehlspalette an.

Kategorien: `build/tasks`, `languages/web`, `languages/systems/rust`, `languages/go`  
Schlagwörter: npm, make, cargo, go, just, tasks, run

## Bedienung


Aktiv bei: `onProject:package.json`, `onProject:Makefile`, `onProject:Cargo.toml`, `onProject:go.mod`, `onProject:justfile`.

## Berechtigungen

* `run` – Programme mit Ausgabe im Ausführen-Panel starten
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `project` – Projektmodell (Module, Abhängigkeiten) lesen
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Projekt-Skripte (npm, Make, Cargo, Go, just)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:script-tasks:packagePlugin` → `code-plugins/out/script-tasks/`.
