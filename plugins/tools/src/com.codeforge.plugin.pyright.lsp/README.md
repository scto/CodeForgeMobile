# Pyright (Python) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.1 · API 2

`com.codeforge.plugin.pyright.lsp`

Bindet Pyright (Python) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g pyright).

## Bedienung

* Sprachserver **Pyright (Python)** für python (Start: `pyright-langserver --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `python` über `pkg` (geprüft über `python3`)
* `nodejs` über `pkg` (geprüft über `node`)
* `pyright` über `npm` (geprüft über `pyright-langserver`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Pyright (Python) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.pyright.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
