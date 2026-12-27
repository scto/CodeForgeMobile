# marksman (Markdown) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.marksman.lsp`

Bindet marksman (Markdown) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install marksman).

## Bedienung

* Sprachserver **marksman (Markdown)** für markdown (Start: `marksman server`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `marksman` über `pkg`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „marksman (Markdown) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.marksman.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
