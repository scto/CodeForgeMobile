# GitHub Actions

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.2 · API 9 · ab CodeForgeMobile 3.15.18

`com.codeforge.plugin.github-actions.code`

Nach dem Vorbild von GitHub Actions (GitHub.vscode-github-actions, MIT): zeigt die Workflow-Läufe des Repositorys (aus dem Git-Remote „origin“) mit Status, Branch und Auslöser, die Jobs und Schritte eines Laufs und das Log eines Jobs; Läufe neu starten (alle oder nur fehlgeschlagene Jobs) oder abbrechen. Braucht ein GitHub-Token (Einstellungen) mit Leserecht für Actions, für Neustart/Abbruch Schreibrecht.

Kategorien: `git/github`, `build/ci`  
Schlagwörter: github, actions, ci, workflow, runs, logs

## Bedienung

* **Ansicht „Actions“** als Reiter im Git-Panel – nur bei `gitRepository`.
* **Vollbild-Ansicht „Workflow-Lauf“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| GitHub Actions öffnen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → GitHub Actions**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `token` | GitHub-Token (leer = Token aus den App-Einstellungen) | Text | – |
| `repository` | Repository (owner/name, leer = aus origin) | Text | – |
| `apiUrl` | API-Adresse (für github.com so lassen) | Text | https://api.github.com |
| `perPage` | Läufe pro Abruf | Zahl 5–100 | 30 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `git.credentials` – gespeicherte Git-Zugangsdaten verwenden

## Installation

* **Store:** in der App unter **Plugins → Store** nach „GitHub Actions“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:github-actions:packagePlugin` → `code-plugins/out/github-actions/`.
