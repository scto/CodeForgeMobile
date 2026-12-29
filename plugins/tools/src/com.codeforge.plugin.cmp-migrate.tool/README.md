# Compose-Multiplatform-Migration (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.cmp-migrate.tool`

Migriert ein Jetpack-Compose-Projekt nach Compose Multiplatform: ordnet die Kotlin-Dateien eines Android-Moduls ein (portabel oder Android-gebunden, mit Grund und Ersatz-Hinweis wie Hilt -> Koin, Retrofit -> Ktor, java.time -> kotlinx-datetime), legt ein KMP-Modul mit com.android.kotlin.multiplatform.library und Compose Multiplatform an (Ziele android, jvm, ios, wasm), verschiebt die portablen Dateien nach commonMain, stellt R.string/R.drawable auf Compose-Ressourcen (Res.*) um und kopiert strings.xml und Drawables nach composeResources; Version Catalog, Wurzel-Plugins, settings und die App-Abhängigkeit werden ergänzt. Bericht in cmp-migration-report.md. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Nach Compose Multiplatform migrieren** – Prüfen (Bericht) oder Anwenden; optional Modul, Name des neuen Moduls und Ziele
  * `check`: Prüfen – nur Bericht, nichts ändern
  * `apply`: Anwenden – Änderungen durchführen
  * Eingabe: Modul, neues Modul, Ziele (leer = App-Modul, shared, android,jvm)
  * Hinweis: Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht. AGP ab 8.12 nötig (empfohlen: zuerst AGP-9-Migration).

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Compose-Multiplatform-Migration (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.cmp-migrate.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
