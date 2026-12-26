# Pubspec Assist

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.pubspec-assist.code`

Nach dem Vorbild von Pubspec Assist (jeroen-meijer.pubspec-assist): Pakete auf pub.dev suchen (Beliebtheit, Likes, neueste Version, Beschreibung) und mit einem Tipp als ^Version unter dependencies oder dev_dependencies in pubspec.yaml eintragen – Einrückung und Reihenfolge bleiben erhalten; danach optional flutter/dart pub get im Terminal.

Kategorien: `languages/dart`, `tools/dependencies`  
Schlagwörter: flutter, dart, pub, pubspec, dependencies, packages

## Bedienung

* **Vollbild-Ansicht „Pubspec Assist“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Pubspec Assist: Paket hinzufügen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Pubspec Assist“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:pubspec-assist:packagePlugin` → `code-plugins/out/pubspec-assist/`.
