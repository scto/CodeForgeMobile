# AGP-9-Migration (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.agp9-migrate.tool`

Stellt ein Android-Projekt auf Android Gradle Plugin 9.0 um: AGP-, Gradle- (9.1) und Kotlin-Version (2.2.10), eingebautes Kotlin (Plugin kotlin-android entfernen, kotlinOptions -> kotlin.compilerOptions), KSP (2.3.6) und Hilt (2.59.2), kapt -> KSP für KSP-fähige Prozessoren (sonst legacy-kapt), buildFeatures.buildConfig, entfernte bzw. Übergangs-Schalter in gradle.properties und DSL (dexOptions, CommonExtension<…>); meldet alte Variant-API, buildConfigField, Paparazzi und andere Handarbeit. Schritte nach Googles Skill agp-9-upgrade. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Auf AGP 9 migrieren** – Prüfen (Bericht) oder Anwenden; optional Zielversion, z. B. 9.0.1
  * `check`: Prüfen – nur Bericht, nichts ändern
  * `apply`: Anwenden – Änderungen durchführen
  * Eingabe: AGP-Version (leer = 9.0.1)
  * Hinweis: Vor dem Umstellen (apply) bitte committen. Mit check gibt es nur einen Bericht.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „AGP-9-Migration (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.agp9-migrate.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
