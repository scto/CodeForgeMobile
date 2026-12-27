# Angular Language Service (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.angular.lsp`

Bindet Angular Language Service ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g typescript @angular/language-server).

## Bedienung

* Sprachserver **Angular Language Service** für html, typescript (Start: `ngserver --stdio --tsProbeLocations ${home}/../usr/lib/node_modules --ngProbeLocations ${home}/../usr/lib/node_modules`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `typescript` über `npm` (geprüft über `tsc`)
* `@angular/language-server` über `npm` (geprüft über `ngserver`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Angular Language Service (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.angular.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
