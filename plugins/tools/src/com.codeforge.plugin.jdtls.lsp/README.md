# Eclipse JDT LS (Java) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.1.0 · API 2

`com.codeforge.plugin.jdtls.lsp`

Bindet Eclipse JDT LS (Java) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download jdt-language-server 1.45.0 von eclipse.org, JDK 21, Python).

## Bedienung

* Sprachserver **Eclipse JDT LS (Java)** für java (Start: `python3 ${deps}/jdtls/bin/jdtls --jvm-arg=${jvmArg}`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `python` über `pkg` (geprüft über `python3`)
* `jdtls` über `download` (geprüft über `bin/jdtls`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Eclipse JDT LS (Java) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.jdtls.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
