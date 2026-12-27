# rust-analyzer (Rust) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.1 · API 2

`com.codeforge.plugin.rust-analyzer.lsp`

Bindet rust-analyzer (Rust) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: codeforge-env install rust;1.99.1).

## Bedienung

* Sprachserver **rust-analyzer (Rust)** für rust (Start: `rust-analyzer`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `rust` über `pkg` (geprüft über `rust-analyzer`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „rust-analyzer (Rust) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.rust-analyzer.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
