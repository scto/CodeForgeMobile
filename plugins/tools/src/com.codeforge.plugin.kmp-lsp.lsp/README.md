# kmp-lsp (Kotlin/Java/Swift) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.2.0 · API 2

`com.codeforge.plugin.kmp-lsp.lsp`

Bindet kmp-lsp (Kotlin/Java/Swift) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download kmp-lsp termux-8 von GitHub (aarch64/x86_64)).

## Bedienung

* Sprachserver **kmp-lsp (Kotlin/Java/Swift)** für kotlin, java, swift (Start: `${deps}/kmp-lsp/kmp-lsp`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `kmp-lsp` über `download` (geprüft über `kmp-lsp`)
* `kmp-lsp` über `download` (geprüft über `kmp-lsp`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „kmp-lsp (Kotlin/Java/Swift) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.kmp-lsp.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
