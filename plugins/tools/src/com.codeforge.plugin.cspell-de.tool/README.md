# Rechtschreibung Deutsch (cspell)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.cspell-de.tool`

Prüft Rechtschreibung in Code, Kommentaren und Texten mit cspell – Englisch plus Deutsch (Deutschland oder Schweiz, ohne ß). Erkennt camelCase und snake_case, übergeht Build-Ordner; eigene Wörter und Ausnahmen aus cspell.json im Projekt werden übernommen. Meldungen als Datei:Zeile:Spalte im Build-Panel. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **Rechtschreibung prüfen (Deutsch DE + Englisch)** – Code und Texte des Projekts prüfen
* **Rechtschreibung prüfen (Deutsch CH + Englisch)** – Wie oben, Schweizer Rechtschreibung (ss statt ß)
* **Rechtschreibung nur in Texten (DE + EN)** – Nur Markdown, Text, reStructuredText, AsciiDoc

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `cspell` über `npm` (geprüft über `cspell`)
* `@cspell/dict-de-de` über `npm` (geprüft über `cspell`)
* `@cspell/dict-de-ch` über `npm` (geprüft über `cspell`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Rechtschreibung Deutsch (cspell)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.cspell-de.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
