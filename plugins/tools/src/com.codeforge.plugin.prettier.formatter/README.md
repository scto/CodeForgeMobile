# Prettier (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.0 · API 2

`com.codeforge.plugin.prettier.formatter`

Formatiert js, jsx, mjs, cjs, ts, tsx … mit Prettier. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g prettier).

## Bedienung

* Formatierer **Prettier** für `js, jsx, mjs, cjs, ts, tsx, json, css, scss, less, html, md, yaml, yml, vue` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `prettier` über `npm`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Prettier (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.prettier.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
