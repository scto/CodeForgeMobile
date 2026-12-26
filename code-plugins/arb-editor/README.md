# ARB-Editor (Flutter-Übersetzungen)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.arb-editor.code`

Nach dem Vorbild von Flutter Intl / ARB Editor: alle .arb-Dateien des Projekts (arb-dir aus l10n.yaml, sonst lib/l10n) als Tabelle Schlüssel × Sprache – fehlende und leere Übersetzungen markiert, Platzhalter-Prüfung ({name} in allen Sprachen), Zellen bearbeiten, Schlüssel hinzufügen und umbenennen, Speichern mit erhaltener Reihenfolge und @-Metadaten.

Kategorien: `languages/dart`, `tools/i18n`  
Schlagwörter: flutter, arb, l10n, i18n, translation, intl

## Bedienung

* **Vollbild-Ansicht „ARB-Editor“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| ARB-Editor öffnen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ARB-Editor (Flutter-Übersetzungen)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:arb-editor:packagePlugin` → `code-plugins/out/arb-editor/`.
