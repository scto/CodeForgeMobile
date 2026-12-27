# gofmt (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.0 · API 2

`com.codeforge.plugin.gofmt.formatter`

Formatiert go mit gofmt. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install golang).

## Bedienung

* Formatierer **gofmt** für `go` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `golang` über `pkg` (geprüft über `gofmt`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „gofmt (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.gofmt.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
