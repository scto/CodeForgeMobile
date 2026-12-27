# yamllint

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.yamllint.tool`

Prüft alle YAML-Dateien des Projekts (*.yml, *.yaml – Workflows, docker-compose, Konfigurationen) mit yamllint: Syntax, doppelte Schlüssel, Einrückung, Zeilenlänge, Wahrheitswerte. Konfiguration aus .yamllint im Projekt. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **yamllint: Projekt prüfen** – Alle YAML-Dateien prüfen
* **yamllint: streng** – Warnungen wie Fehler behandeln (--strict)

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)
* `yamllint` über `pip` (geprüft über `yamllint`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „yamllint“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.yamllint.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
