# Sitzungsstatistik (Sandbox)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin (Sandbox)** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.5.3

`com.codeforge.plugin.session-stats.code`

Zählt in der Statusleiste, wie oft du in dieser Sitzung gespeichert, Dateien geöffnet, gebaut und committet hast. Beispiel für API 5 in der Sandbox: eigene Befehle, Ereignisse, Statusleiste, Menüs (Editor, Dateibaum, Palette), Tastenkürzel, when-Bedingungen und Einstellungen. Läuft im isolierten Prozess ohne Zugriff auf Dateien, Netz oder Programme.

Kategorien: `tools/productivity`, `samples/api`  
Schlagwörter: statistics, statusbar, commands, events, keybindings, sandbox, sample

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Sitzungsstatistik anzeigen | Editor-Kontextmenü | `ctrl+alt+i` |
| Sitzungsstatistik zurücksetzen | Befehlspalette | `ctrl+alt+shift+i` |
| Wie oft gespeichert? | Kontextmenü im Dateibaum | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Sitzungsstatistik**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `statusBar` | In der Statusleiste anzeigen | Ja/Nein | true |
| `format` | Darstellung | Auswahl: `short` (Kurz (Symbole)), `long` (Ausführlich) | short |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `events` – allgemeine IDE-Ereignisse empfangen
* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Sitzungsstatistik (Sandbox)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft in der Prozess-Sandbox und lässt sich direkt aus dem Store installieren.
* **Selbst bauen:** `./gradlew :code-plugins:session-stats:packagePlugin` → `code-plugins/out/session-stats/`.
