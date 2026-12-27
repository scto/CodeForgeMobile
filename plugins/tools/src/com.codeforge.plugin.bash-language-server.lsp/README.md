# Bash Language Server (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.bash-language-server.lsp`

Bindet Bash Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g bash-language-server (optional: pkg install shellcheck shfmt)).

## Bedienung

* Sprachserver **Bash Language Server** für shellscript (Start: `bash-language-server start`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `bash-language-server` über `npm`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Bash Language Server (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.bash-language-server.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
