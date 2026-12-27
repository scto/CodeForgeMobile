# markdownlint

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.markdownlint.tool`

Prüft alle Markdown-Dateien des Projekts mit markdownlint-cli2 (Regeln MD001–MD059, Konfiguration aus .markdownlint.json/.markdownlint-cli2.yaml) und korrigiert auf Wunsch automatisch behebbare Verstöße. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **markdownlint: Projekt prüfen** – Alle .md-Dateien prüfen
* **markdownlint: automatisch korrigieren** – Behebbare Verstöße in allen .md-Dateien korrigieren
  * Hinweis: Ändert Markdown-Dateien im Projekt. Vorher committen.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `markdownlint-cli2` über `npm` (geprüft über `markdownlint-cli2`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „markdownlint“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.markdownlint.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
