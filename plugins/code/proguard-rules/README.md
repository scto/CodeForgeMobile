# ProGuard/R8-Regeln

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.proguard-rules.code`

Zeigt die Regeln aller proguard-rules.pro, consumer-rules.pro und weiteren *.pro-Dateien nach Gruppen (Behalten, Mitglieder, Namen, -if, Warnungen, Annahmen, Attribute, Optionen) mit Erklärung, was jede Regel bewirkt, und ob R8 noch verkleinert, umbenennt und optimiert. Hinweise auf zu breite Keep-Regeln, doppelte Regeln, -dontobfuscate/-dontshrink und -ignorewarnings. Regeln per Schalter aus- und einschalten (auskommentieren), Antippen springt in die Datei. Fertige Vorlagen auswählen und einfügen: lesbare Stacktraces, Gson, Retrofit, OkHttp, kotlinx.serialization, Parcelable, Serializable, Enums, JNI, WebView-Schnittstelle, eigene Views, Log entfernen, Room.

Kategorien: `tools/build`, `languages/config`  
Schlagwörter: proguard, r8, keep, obfuscation, shrinking, minify, rules

## Bedienung

* **Ansicht „R8-Regeln“** als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an) – nur bei `gradleProject`.
* **Vollbild-Ansicht „R8-Regeln: Vorlagen“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| R8-Regeln neu laden | Befehlspalette | – |
| R8-Regeln: Vorlagen einfügen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ProGuard/R8-Regeln“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:proguard-rules:packagePlugin` → `plugins/code/out/proguard-rules/`.
