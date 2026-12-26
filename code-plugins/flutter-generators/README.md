# Flutter-Generatoren (Bloc, Cubit, Riverpod)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.flutter-generators.code`

Nach dem Vorbild von bloc (FelixAngelov.bloc) und Flutter Riverpod Snippets: erzeugt Dateien für Bloc (bloc/event/state, wahlweise mit Equatable oder sealed classes), Cubit (cubit/state), Riverpod (Notifier, AsyncNotifier, Provider, mit oder ohne riverpod_generator) und ein Feature-Gerüst (data/domain/presentation). Name und Zielordner im Formular, Vorschau vor dem Schreiben, vorhandene Dateien werden nie überschrieben.

Kategorien: `languages/dart`, `tools/generators`  
Schlagwörter: flutter, dart, bloc, cubit, riverpod, generator, scaffold

## Bedienung

* **Vollbild-Ansicht „Flutter-Generator“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Flutter: Bloc/Cubit/Riverpod erzeugen | Befehlspalette, Kontextmenü im Dateibaum | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Flutter-Generatoren (Bloc, Cubit, Riverpod)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:flutter-generators:packagePlugin` → `code-plugins/out/flutter-generators/`.
