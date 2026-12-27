# rustfmt (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.1 · API 2

`com.codeforge.plugin.rustfmt.formatter`

Formatiert rs mit rustfmt. Fehlende Programme installiert die App nach Bestätigung (sonst: codeforge-env install rust;1.99.1).

## Bedienung

* Formatierer **rustfmt** für `rs` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `rust` über `pkg` (geprüft über `rustfmt`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „rustfmt (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.rustfmt.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
