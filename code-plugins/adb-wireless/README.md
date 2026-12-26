# ADB über WLAN

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.adb-wireless.code`

Nach dem Vorbild von Android ADB over WLAN (HanWang.android-adb-wlan, MIT): koppelt ADB über „Kabelloses Debugging“ (Android 11+) – auch mit dem eigenen Handy über 127.0.0.1 – verbindet, zeigt Geräte, installiert die gebaute APK, startet die App und öffnet Logcat im Terminal. Ports aus der mDNS-Suche werden übernommen. Neu: gespeicherte Logcat-Filter (App per PID, Tag, Mindeststufe, Suchtext/RegEx) mit Start im Terminal.

Kategorien: `tools/android`, `debugging/devices`  
Schlagwörter: adb, wireless debugging, wifi, pairing, install, android, logcat

## Bedienung

* **Vollbild-Ansicht „ADB über WLAN“** – erscheint nach dem Aktivieren des Plugins.
* **Ansicht „ADB“** als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an).

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| ADB über WLAN öffnen | Befehlspalette | – |
| Neueste APK installieren und starten | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → ADB über WLAN**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `host` | Host (eigenes Handy: 127.0.0.1) | Text | 127.0.0.1 |
| `reinstall` | Beim Installieren Daten behalten (-r) | Ja/Nein | true |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `android-tools` über `pkg` (geprüft über `adb`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ADB über WLAN“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:adb-wireless:packagePlugin` → `code-plugins/out/adb-wireless/`.
