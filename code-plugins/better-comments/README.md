# Better Comments

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.better-comments.code`

Nach dem Vorbild von Better Comments (aaron-bond.better-comments, MIT): Kommentare werden nach ihrem Kennzeichen farbig hinterlegt – `!` Warnung (rot), `?` Frage (blau), `//` auskommentierter Code (grau), `TODO` (orange) und `*` Hervorhebung (grün). Funktioniert in Zeilen- und Blockkommentaren (auch Javadoc/KDoc) für C-artige Sprachen, Kotlin, Python, Shell, YAML, SQL, Lua, Haskell, XML/HTML und mehr. Kennzeichen, Farben und Deckkraft einstellbar. Benötigt CodeForge ab 3.15.0 (Plugin-API 8); gefärbt wird der Hintergrund, die Schriftfarbe bleibt die des Themes.

Kategorien: `editors/appearance`  
Schlagwörter: comments, highlight, todo, annotations, colors

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Better Comments**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Kommentare hervorheben | Ja/Nein | true |
| `tags` | Kennzeichen=Farbe, durch Komma getrennt | Text | !=#FF2D00,?=#3498DB,//=#9E9E9E,todo=#FF8C00,*=#98C379 |
| `opacity` | Deckkraft in Prozent (5–80) | Text | 22 |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Better Comments“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:better-comments:packagePlugin` → `code-plugins/out/better-comments/`.
