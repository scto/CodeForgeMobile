# Auto Rename Tag

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.auto-rename-tag.code`

Nach dem Vorbild von Auto Rename Tag (formulahendry.auto-rename-tag, MIT): ändert man den Namen eines öffnenden oder schließenden Tags, zieht der Partner automatisch nach – in HTML, XML (Android-Layouts, Manifest), Vue, Svelte, JSX/TSX, PHP, Markdown und Astro. Selbstschließende Tags, void-Elemente (br, img …), Kommentare und CDATA werden übersprungen. Sprachen einstellbar.

Kategorien: `editors/refactoring`, `languages/markup`  
Schlagwörter: html, xml, tag, rename, jsx, layout

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Auto Rename Tag**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Partner-Tag automatisch umbenennen | Ja/Nein | true |
| `languages` | Sprachen (Sprach-IDs, durch Komma getrennt) | Text | html,xml,vue,svelte,javascriptreact,typescriptreact,php,markdown,astro |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Auto Rename Tag“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:auto-rename-tag:packagePlugin` → `code-plugins/out/auto-rename-tag/`.
