# Projekt bereinigen (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.project-clean.tool`

Löscht Build-Artefakte (build/, .gradle/, .kotlin/, .cxx/, captures/, *.iml) und zeigt die freigegebene Größe. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Build-Artefakte löschen** – Bericht oder Löschen (Prüfen/Anwenden)
  * `check`: Prüfen – nur Bericht, nichts ändern
  * `apply`: Anwenden – Änderungen durchführen

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Projekt bereinigen (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.project-clean.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
