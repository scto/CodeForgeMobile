# java-language-server (Java) (Language Server)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Sprachserver** · Version 1.0.1 · API 2

`com.codeforge.plugin.java-language-server.lsp`

Bindet java-language-server (Java) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download java-language-server 0.2.49 aus scto/codeforge-tools, JDK 21).

## Bedienung

* Sprachserver **java-language-server (Java)** für java (Start: `java ${jvmArg} --add-exports jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.model=ALL-UNNAMED --add-exports jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED --add-opens jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED -cp ${deps}/java-language-server/classpath/* org.javacs.Main`) – startet automatisch beim Öffnen einer passenden Datei. Pfad, Argumente und Umgebung lassen sich in `~/.codeforge/lsp.json` überschreiben.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `java-language-server` über `download` (geprüft über `classpath/java-language-server.jar`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „java-language-server (Java) (Language Server)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.java-language-server.lsp` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
