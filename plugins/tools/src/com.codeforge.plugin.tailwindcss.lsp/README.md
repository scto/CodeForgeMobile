# Tailwind CSS IntelliSense (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.0 · API 2

`com.codeforge.plugin.tailwindcss.lsp`

Bindet Tailwind CSS IntelliSense ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g @tailwindcss/language-server).

## Bedienung

* Sprachserver **Tailwind CSS IntelliSense** für html, css, scss, less, javascript, typescript, typescriptreact, vue, svelte, astro, markdown (Start: `tailwindcss-language-server --stdio`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `nodejs` über `pkg` (geprüft über `node`)
* `@tailwindcss/language-server` über `npm` (geprüft über `tailwindcss-language-server`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Tailwind CSS IntelliSense (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.tailwindcss.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
