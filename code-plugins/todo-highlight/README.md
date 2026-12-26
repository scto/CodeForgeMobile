# TODO Highlight

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.todo-highlight.code`

Nach dem Vorbild von TODO Highlight (wayou.vscode-todo-highlight, MIT): TODO, FIXME, BUG, HACK, XXX, NOTE und REVIEW werden im Editor farbig hinterlegt und umrahmt, samt Doppelpunkt und optionalem Namen in Klammern (TODO(anna):). Standardmäßig nur in Kommentaren; Schlüsselwörter, Farben und Groß-/Kleinschreibung einstellbar. Passt zum Plugin „TODO Tree“. Benötigt CodeForge ab 3.15.0 (Plugin-API 8).

Kategorien: `editors/appearance`  
Schlagwörter: todo, fixme, highlight, comments, annotations

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → TODO Highlight**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Schlüsselwörter hervorheben | Ja/Nein | true |
| `keywords` | Wort=Farbe, durch Komma getrennt | Text | TODO=#FFBD2A,FIXME=#F06292,BUG=#E53935,HACK=#FF7043,XXX=#AB47BC,NOTE=#42A5F5,REVIEW=#26A69A |
| `onlyComments` | Nur in Kommentaren | Ja/Nein | true |
| `caseSensitive` | Groß-/Kleinschreibung beachten | Ja/Nein | true |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „TODO Highlight“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:todo-highlight:packagePlugin` → `code-plugins/out/todo-highlight/`.
