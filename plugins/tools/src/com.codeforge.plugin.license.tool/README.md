# LICENSE-Generator (Tool)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2

`com.codeforge.plugin.license.tool`

Schreibt eine LICENSE-Datei (MIT, BSD-2, BSD-3, ISC, GPL-2.0, GPL-3.0, Unlicense) – Auswahl per Dropdown. Der GPL-Volltext wird von gnu.org geladen (Internet nötig). Apache-2.0 ist nicht enthalten. Erscheint im PT-Menü des Dateibaums. Führt Skripte aus (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **LICENSE schreiben** – Lizenz im Dropdown wählen und Namen des Urhebers eintragen
  * `mit`: MIT
  * `bsd2`: BSD 2-Clause
  * `bsd3`: BSD 3-Clause
  * `isc`: ISC
  * `gpl`: GPL-2.0 (GNU General Public License v2)
  * `gplv3`: GPL-3.0 (GNU General Public License v3)
  * `unlicense`: Unlicense (Public Domain)
  * Eingabe: Name des Urhebers
  * Hinweis: Eine vorhandene LICENSE-Datei wird überschrieben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „LICENSE-Generator (Tool)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.license.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
