# Kotlin Language Server (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.2.0 · API 2

`com.codeforge.plugin.kotlin-language-server.lsp`

Bindet Kotlin Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download server.zip 1.3.15 (Android Code Studio) von GitHub, JDK 21).

## Bedienung

* Sprachserver **Kotlin Language Server** für kotlin (Start: `${deps}/kotlin-language-server/server/bin/kotlin-language-server`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `kotlin-language-server` über `download` (geprüft über `server/bin/kotlin-language-server`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Kotlin Language Server (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.kotlin-language-server.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
