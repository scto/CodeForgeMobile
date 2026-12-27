# google-java-format (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.2 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.google-java-format.formatter`

Formatiert Java mit google-java-format 1.37.0 (Google- oder AOSP-Stil). Einstellungsseite für alle Optionen der Kommandozeile.

## Bedienung

* Formatierer **google-java-format** für `java` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → google-java-format**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `style` | Stil | Auswahl: `google` (Google Java Style), `aosp` (AOSP (Android)) | google |
| `maxLineLength` | Maximale Zeilenlänge | Zahl 40–400 | 100 |
| `sortImports` | Importe sortieren | Ja/Nein | true |
| `removeUnused` | Unbenutzte Importe entfernen | Ja/Nein | true |
| `reflowStrings` | Lange Strings umbrechen | Ja/Nein | true |
| `formatJavadoc` | Javadoc formatieren | Ja/Nein | true |
| `reorderModifiers` | Modifier ordnen | Ja/Nein | true |
| `importsOnly` | Nur Importe korrigieren | Ja/Nein | false |
| `heapMb` | JVM-Heap (MB) | Zahl 128–2048 | 256 |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `google-java-format` über `download` (geprüft über `google-java-format.jar`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „google-java-format (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.google-java-format.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
