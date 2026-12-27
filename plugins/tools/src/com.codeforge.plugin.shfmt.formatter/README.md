# shfmt (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.0 · API 2

`com.codeforge.plugin.shfmt.formatter`

Formatiert sh, bash, zsh mit shfmt. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install shfmt).

## Bedienung

* Formatierer **shfmt** für `sh, bash, zsh` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `shfmt` über `pkg`

## Installation

* **Store:** in der App unter **Plugins → Store** nach „shfmt (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.shfmt.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
