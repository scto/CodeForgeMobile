# TypeScript/JavaScript Language Server (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.typescript-language-server.lsp`

Bindet TypeScript/JavaScript Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g typescript typescript-language-server).

## Bedienung

* Sprachserver **TypeScript/JavaScript Language Server** für typescript, javascript (Start: `typescript-language-server --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `typescript` über `npm` (geprüft über `tsc`)
* `typescript-language-server` über `npm`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „TypeScript/JavaScript Language Server (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.typescript-language-server.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
