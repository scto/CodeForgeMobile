# clangd (C/C++) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.clangd.lsp`

Bindet clangd (C/C++) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install clang).

## Bedienung

* Sprachserver **clangd (C/C++)** für c, cpp (Start: `clangd --background-index`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `clang` über `pkg` (geprüft über `clangd`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „clangd (C/C++) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.clangd.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
