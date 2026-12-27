# ktfmt (Formatierer)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Formatierer** · Version 1.0.2 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.ktfmt.formatter`

Formatiert Kotlin mit ktfmt 0.65 (Kotlinlang-, Google- oder Meta-Stil). Einstellungsseite für Stil, Importe, .editorconfig (Breite/Einzüge) und Speicher.

## Bedienung

* Formatierer **ktfmt** für `kt, kts` – Editor-Menü → „Formatieren“ bzw. beim Speichern, wenn „Beim Speichern formatieren“ an ist.

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → ktfmt**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `style` | Stil | Auswahl: `kotlinlang` (Kotlinlang (4 Leerzeichen)), `google` (Google (2 Leerzeichen)), `meta` (Meta (2 Leerzeichen)) | kotlinlang |
| `removeUnused` | Unbenutzte Importe entfernen | Ja/Nein | true |
| `editorconfig` | .editorconfig beachten | Ja/Nein | true |
| `heapMb` | JVM-Heap (MB) | Zahl 128–2048 | 512 |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openjdk-21` über `pkg` (geprüft über `java`)
* `ktfmt` über `download` (geprüft über `ktfmt.jar`)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ktfmt (Formatierer)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.ktfmt.formatter` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
