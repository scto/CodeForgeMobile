# Git Graph

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.git-graph.code`

Nach dem Vorbild von Git Graph (mhutchie.git-graph): Commit-Graph des Repositorys mit farbigen Spuren für Branches und Merges, Schildchen für HEAD, Branches, Remotes und Tags, umschaltbar auf den aktuellen Branch. Antippen eines Commits zeigt Nachricht, Autor, Datum und geänderte Dateien und bietet Auschecken, Branch oder Tag erstellen, Cherry-Pick, Revert und Reset (soft, mixed, hard – mit Rückfrage).

Kategorien: `tools/vcs`  
Schlagwörter: git, graph, history, branches, commits, cherry-pick

## Bedienung

* **Seitenleiste „Git Graph“** – erscheint nach dem Aktivieren des Plugins.
* **Vollbild-Ansicht „Commit“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Git Graph aktualisieren | Befehlspalette | – |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Git Graph“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:git-graph:packagePlugin` → `code-plugins/out/git-graph/`.
