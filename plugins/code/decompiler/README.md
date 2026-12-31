# Decompiler

Java-Bytecode und Android-DEX zurück in Quelltext – vollständig auf dem Gerät.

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
