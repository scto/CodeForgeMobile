# Git Blame

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.git-blame.code`

Nach dem Vorbild von Git Blame (waderyan.gitblame, MIT) und der Blame-Zeile von GitLens: zeigt am Ende der Cursorzeile, wer sie zuletzt geändert hat, wann und mit welchem Commit – auch für ungespeicherte Änderungen (git blame --contents). Format und Datumsangabe einstellbar.

Kategorien: `git/history`, `editors/annotations`  
Schlagwörter: git, blame, history, author, gitlens, inline

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Git Blame**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `format` | Inhalt | Auswahl: `full` (Autor, Zeit und Commit-Nachricht), `author` (Autor und Zeit), `hash` (Kurz-Hash, Autor und Zeit) | full |
| `relativeDate` | Zeit relativ (vor 3 Tagen) | Ja/Nein | true |
| `showUncommitted` | Nicht committete Zeilen markieren | Ja/Nein | true |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Git Blame“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:git-blame:packagePlugin` → `code-plugins/out/git-blame/`.
