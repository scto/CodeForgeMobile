# AndroidX-Migration (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.androidx-migrate.tool`

Ersetzt android.support.* / android.arch.* durch AndroidX (Imports, Layout-XML, Gradle) und setzt useAndroidX/Jetifier. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Nach AndroidX migrieren** – Bericht oder Umstellung der Quellen und Gradle-Dateien
  * `check`: Prüfen – nur Bericht, nichts ändern
  * `apply`: Anwenden – Änderungen durchführen
  * Hinweis: Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „AndroidX-Migration (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.androidx-migrate.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
