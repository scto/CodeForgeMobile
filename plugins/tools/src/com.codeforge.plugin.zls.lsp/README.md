# ZLS (Zig) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.4

`com.codeforge.plugin.zls.lsp`

Bindet ZLS (Zig) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download Zig 0.17.1 von ziglang.org und ZLS 0.17.0 von GitHub (aarch64/arm/x86_64)).

## Bedienung

* Sprachserver **ZLS (Zig)** für zig (Start: `${deps}/zls/zls`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `zig` über `download` (geprüft über `zig`)
* `zig` über `download` (geprüft über `zig`)
* `zig` über `download` (geprüft über `zig`)
* `zls` über `download` (geprüft über `zls`)
* `zls` über `download` (geprüft über `zls`)
* `zls` über `download` (geprüft über `zls`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ZLS (Zig) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.zls.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
