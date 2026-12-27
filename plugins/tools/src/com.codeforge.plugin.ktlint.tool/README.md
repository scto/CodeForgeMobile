# ktlint

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.1.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.ktlint.tool`

Prüft Kotlin-Quellen und Gradle-Skripte (*.kt, *.kts) des Projekts mit ktlint (offizieller Kotlin-Stil, Einstellungen aus .editorconfig) und formatiert auf Wunsch automatisch. ktlint kommt als JAR von Maven Central (SHA-256 geprüft) und läuft mit OpenJDK 21. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **ktlint: Projekt prüfen** – Alle .kt- und .kts-Dateien prüfen
* **ktlint: formatieren** – Automatisch behebbare Verstöße korrigieren (-F)
  * Hinweis: Ändert Kotlin-Dateien im Projekt. Vorher committen.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `ktlint` über `download` (geprüft über `ktlint-cli-1.8.0-all.jar`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ktlint“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.ktlint.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
