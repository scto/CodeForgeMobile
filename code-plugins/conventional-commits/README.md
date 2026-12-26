# Conventional Commits

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.conventional-commits.code`

Nach dem Vorbild von Conventional Commits (vivaxy.vscode-conventional-commits): Commit-Nachrichten per Formular – Typ (feat, fix, docs, refactor …), Bereich, Breaking Change, Zusammenfassung, Text und Fußzeilen (Closes #12). Vorschau mit Längenprüfung, Commit direkt (wahlweise mit allen Änderungen) oder Nachricht kopieren.

Kategorien: `tools/vcs`  
Schlagwörter: git, commit, conventional-commits, changelog, semver

## Bedienung

* **Vollbild-Ansicht „Conventional Commit“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Conventional Commit erstellen | Befehlspalette | – |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Conventional Commits“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:conventional-commits:packagePlugin` → `code-plugins/out/conventional-commits/`.
