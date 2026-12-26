# GitLens

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.gitlens.code`

Nach dem Vorbild von GitLens (eamodio.gitlens): zeigt am Ende der Cursorzeile, wer sie wann mit welchem Commit geändert hat („Autor, vor 3 Tagen • Nachricht“), mit vollständiger Commit-Nachricht als Hover. Geänderte Zeilen gegenüber HEAD werden farbig hinterlegt – hinzugefügt grün, geändert blau, gelöscht rot – auch bevor die Datei gespeichert ist. Die Seitenleiste zeigt den Commit der Zeile, den Verlauf genau dieser Zeile (git log -L) und den Dateiverlauf; jeder Commit öffnet seinen Diff oder den Vergleich mit dem aktuellen Stand.

Kategorien: `git/history`, `editors/annotations`  
Schlagwörter: git, blame, history, diff, gitlens, annotations, inline

## Bedienung

* **Seitenleiste „GitLens“** – erscheint nach dem Aktivieren des Plugins.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → GitLens**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `currentLine` | Blame der Cursorzeile anzeigen | Ja/Nein | true |
| `format` | Vorlage des Zeilenhinweises | Text | $author, $date • $summary |
| `relativeDate` | Relative Zeit (vor 3 Tagen) | Ja/Nein | true |
| `showUncommitted` | Auch für noch nicht committete Zeilen | Ja/Nein | true |
| `hover` | Commit-Details als Hover | Ja/Nein | true |
| `changes` | Geänderte Zeilen gegenüber HEAD hinterlegen | Ja/Nein | true |
| `maxCommits` | Höchstens so viele Commits im Verlauf (10–1000) | Text | 100 |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „GitLens“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:gitlens:packagePlugin` → `code-plugins/out/gitlens/`.
