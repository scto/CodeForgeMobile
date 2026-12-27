# neocmakelsp (CMake) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.neocmakelsp.lsp`

Bindet neocmakelsp (CMake) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install neocmakelsp).

## Bedienung

* Sprachserver **neocmakelsp (CMake)** für cmake (Start: `neocmakelsp stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `neocmakelsp` über `pkg`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „neocmakelsp (CMake) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.neocmakelsp.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
