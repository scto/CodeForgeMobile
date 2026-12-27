# Flutter SDK

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.flutter-sdk.tool`

Installiert Flutter 3.47.8 mit Dart für Android-arm64 (nullij/flutter-sdk-android-arm64, gespiegelt in scto/codeforge-tools, rund 340 MB) samt git und trägt das Android-SDK ein. Der grüne Start-Knopf baut Flutter-Projekte dann mit `flutter build apk`. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **flutter doctor** – Installation prüfen
* **flutter pub get** – Abhängigkeiten laden
* **flutter pub upgrade** – Abhängigkeiten aktualisieren
* **flutter analyze** – Statische Analyse
* **flutter test** – Tests ausführen
* **Android-Ordner anlegen** – flutter create --platforms=android . (fehlende Dateien ergänzen)
* **flutter build apk** – Release-APK bauen
* **flutter clean** – Build-Ordner löschen

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `flutter` über `pkg` (geprüft über `flutter`)
* `git` über `pkg` (geprüft über `git`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Flutter SDK“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.flutter-sdk.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
