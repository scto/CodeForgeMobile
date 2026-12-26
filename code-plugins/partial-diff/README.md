# Teilvergleich

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.15.9

`com.codeforge.plugin.partial-diff.code`

Nach dem Vorbild von Partial Diff: vergleicht zwei Textstellen statt ganzer Dateien – eine gemerkte Auswahl mit der aktuellen Auswahl (auch aus einer anderen Datei), eine Auswahl mit der Zwischenablage oder zwei frei eingefügte Texte. Zeigt einen zeilenweisen Diff mit Zeilennummern, Zählern für hinzugefügte und entfernte Zeilen und wahlweise ohne Leerzeichen-Unterschiede. Über die Befehlspalette und als Aktionen auf markiertem Text.

Kategorien: `editors/compare`  
Schlagwörter: diff, compare, selection, clipboard, partial-diff

## Bedienung

* **Vollbild-Ansicht „Teilvergleich“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Auswahl für Vergleich merken | Befehlspalette | – |
| Auswahl mit gemerkter Auswahl vergleichen | Befehlspalette | – |
| Auswahl mit Zwischenablage vergleichen | Befehlspalette | – |
| Teilvergleich öffnen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Teilvergleich“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:partial-diff:packagePlugin` → `code-plugins/out/partial-diff/`.
