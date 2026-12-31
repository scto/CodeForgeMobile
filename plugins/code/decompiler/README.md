# Decompiler

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.15.36

`com.codeforge.plugin.decompiler.code`

Java-Bytecode und Android-DEX zurück in Quelltext: .class, .jar (CFR), .dex, .apk, .aar, .aab (JADX). Läuft vollständig auf dem Gerät, Ergebnis als Ordner neben der Datei; Dateien direkt im Editor öffnen. Engines und Ablauf nach dem Decompile-Modul von ZeroStudio.

Kategorien: `tools/android`, `tools/debug`  
Schlagwörter: decompiler, jadx, cfr, dex, apk, jar, class, reverse-engineering

## Bedienung

* **Vollbild-Ansicht „Decompiler“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Dekompilieren | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Engines und Hinweise


| Eingabe | Engine (automatisch) | Alternativ |
|---|---|---|
| `.class`, `.jar` | CFR 0.152 | JADX |
| `.dex`, `.apk`, `.aab`, `.apks`, `.xapk` | JADX 1.5.3 | – |
| `.aar` | JADX | – |

Aufruf: Dateibaum oder Editor → **Dekompilieren** (auch Befehlspalette). Das Ergebnis landet in einem neuen Ordner
`<name>-quellen` neben der Datei; die Liste ist durchsuchbar, Antippen öffnet die Klasse im Editor.

Hinweise:

- Die Art wird am Inhalt erkannt (`dex\n`, `CAFEBABE`, Zip-Inhalt), nicht nur an der Endung. CFR bekommt nie DEX.
- JADX braucht bei großen APKs viel Speicher und Zeit (2 Threads, nur Quellen, keine Ressourcen).
- Benötigt CodeForge 3.15.36 oder neuer (lädt mitgelieferte Bibliotheken aus `libs/runtime.jar`).
- Aufbau (API + Engines, Standard-Engine je Eingabe) nach dem Decompile-Modul von ZeroStudio. CFR steht unter der
  MIT-Lizenz, JADX unter Apache-2.0.
- Nur für Code, den du untersuchen darfst (eigene Builds, Bibliotheken mit passender Lizenz, Sicherheitsprüfung).

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Decompiler“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:decompiler:packagePlugin` → `plugins/code/out/decompiler/`.
