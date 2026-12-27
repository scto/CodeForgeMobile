# GraphQL Language Server (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.graphql-lsp.lsp`

Bindet GraphQL Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g graphql-language-service-cli graphql).

## Bedienung

* Sprachserver **GraphQL Language Server** für graphql (Start: `graphql-lsp server -m stream`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `graphql-language-service-cli` über `npm` (geprüft über `graphql-lsp`)
* `graphql` über `npm`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „GraphQL Language Server (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.graphql-lsp.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
