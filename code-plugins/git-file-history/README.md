# Dateiverlauf

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.git-file-history.code`

Nach dem Vorbild von Git History und dem Dateiverlauf von GitLens: Seitenleiste mit allen Commits der aktiven Datei – auch über Umbenennungen hinweg (git log --follow) – mit Autor, Zeit und Nachricht. Antippen zeigt die Änderungen des Commits als farbigen Diff, ein Knopf vergleicht die Version mit dem aktuellen Stand, ein weiterer setzt die Datei nach Rückfrage auf diese Version zurück. Wechselt automatisch mit der aktiven Datei.

Kategorien: `git/history`  
Schlagwörter: git, history, log, diff, restore, gitlens

## Bedienung

* **Seitenleiste „Dateiverlauf“** – erscheint nach dem Aktivieren des Plugins.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Dateiverlauf**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `max` | Höchstens so viele Commits laden (10–1000) | Text | 100 |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Dateiverlauf“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:git-file-history:packagePlugin` → `code-plugins/out/git-file-history/`.
