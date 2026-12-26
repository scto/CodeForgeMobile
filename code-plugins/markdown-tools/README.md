# Markdown-Werkzeuge

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.markdown-tools.code`

Nach dem Vorbild von Markdown All in One: erzeugt und aktualisiert ein Inhaltsverzeichnis mit GitHub-Ankern zwischen <!-- toc --> und <!-- tocstop -->, richtet Tabellen spaltenweise aus (auch mit :--- / :---: / ---:), nummeriert geordnete Listen neu, schaltet Aufgaben (- [ ] / - [x]) und Listenpunkte um und setzt Fett, Kursiv, Code oder Links um die Auswahl. Alles als Aktionen im Editor für .md-Dateien und über die Befehlspalette.

Kategorien: `languages/markdown`, `editors/productivity`  
Schlagwörter: markdown, toc, table, format, checklist, all-in-one

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Inhaltsverzeichnis erzeugen/aktualisieren | Befehlspalette | – |
| Alle Tabellen ausrichten | Befehlspalette | – |
| Geordnete Listen neu nummerieren | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Markdown-Werkzeuge**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `tocLevels` | Überschriften-Ebenen im Inhaltsverzeichnis (z. B. 2-3) | Text | 2-3 |
| `tocOnSave` | Vorhandenes Inhaltsverzeichnis beim Speichern aktualisieren | Ja/Nein | false |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Markdown-Werkzeuge“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:markdown-tools:packagePlugin` → `code-plugins/out/markdown-tools/`.
