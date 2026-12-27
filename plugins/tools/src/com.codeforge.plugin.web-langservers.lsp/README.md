# HTML/CSS/JSON Language Servers (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.web-langservers.lsp`

Bindet HTML/CSS/JSON Language Servers ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g vscode-langservers-extracted).

## Bedienung

* Sprachserver **HTML/CSS/JSON Language Servers** für html (Start: `vscode-html-language-server --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.
* Sprachserver **HTML/CSS/JSON Language Servers** für css (Start: `vscode-css-language-server --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.
* Sprachserver **HTML/CSS/JSON Language Servers** für json (Start: `vscode-json-language-server --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `vscode-langservers-extracted` über `npm` (geprüft über `vscode-html-language-server`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „HTML/CSS/JSON Language Servers (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.web-langservers.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
