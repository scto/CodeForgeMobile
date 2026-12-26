# GitHub Pull Requests und Issues

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.2 · API 9 · ab CodeForgeMobile 3.15.18

`com.codeforge.plugin.github-prs.code`

Nach dem Vorbild von GitHub Pull Requests and Issues: Seitenleiste mit den offenen oder geschlossenen Pull Requests und Issues des Repositorys (aus dem Git-Remote erkannt). Antippen zeigt Beschreibung, Labels, Status der Prüfungen, Kommentare und bei Pull Requests die geänderten Dateien als Diff. Kommentieren, Issues anlegen und schließen, Pull-Request-Branch auschecken (git fetch origin pull/N/head). Braucht ein GitHub-Token (Fine-grained, Lesen/Schreiben für Issues und Pull Requests); funktioniert auch mit GitHub Enterprise über eine eigene API-Adresse.

Kategorien: `git/github`  
Schlagwörter: github, pull-request, issues, review, pr, checkout

## Bedienung

* **Ansicht „Pull Requests“** als Reiter im Git-Panel – nur bei `gitRepository`.
* **Vollbild-Ansicht „Pull Request / Issue“** – erscheint nach dem Aktivieren des Plugins.
* **Vollbild-Ansicht „Neues Issue“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Pull Requests und Issues neu laden | Befehlspalette | – |
| Neues Issue … | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → GitHub Pull Requests und Issues**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `token` | GitHub-Token (leer = Token aus den App-Einstellungen) | Text | – |
| `apiUrl` | API-Adresse (für github.com so lassen) | Text | https://api.github.com |
| `repo` | Repository owner/name (leer = aus Git-Remote „origin“) | Text | – |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff
* `files.read` – Dateien des Projekts lesen
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren
* `git.credentials` – gespeicherte Git-Zugangsdaten verwenden

## Installation

* **Store:** in der App unter **Plugins → Store** nach „GitHub Pull Requests und Issues“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:github-prs:packagePlugin` → `code-plugins/out/github-prs/`.
