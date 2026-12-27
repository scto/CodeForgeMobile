# LemMinX (XML) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.1 · API 2

`com.codeforge.plugin.lemminx.lsp`

Bindet LemMinX (XML) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download lemminx-uber.jar 0.31.2 von eclipse.org, JDK 21).

## Bedienung

* Sprachserver **LemMinX (XML)** für xml (Start: `java ${jvmArg} -jar ${deps}/lemminx/org.eclipse.lemminx-uber.jar`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `lemminx` über `download` (geprüft über `org.eclipse.lemminx-uber.jar`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „LemMinX (XML) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.lemminx.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
