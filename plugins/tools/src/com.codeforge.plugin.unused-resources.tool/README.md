# Unbenutzte Ressourcen (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.unused-resources.tool`

Findet nicht referenzierte Drawables, Layouts, Strings, Farben und mehr; löscht auf Wunsch Dateien. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Unbenutzte Ressourcen finden** – Bericht oder Löschen unbenutzter Ressourcen-Dateien
  * `check`: Prüfen – nur Bericht, nichts ändern
  * `apply`: Anwenden – Änderungen durchführen
  * Hinweis: Dynamische Zugriffe (getIdentifier) werden nicht erkannt. Vor apply bitte committen.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Unbenutzte Ressourcen (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.unused-resources.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
