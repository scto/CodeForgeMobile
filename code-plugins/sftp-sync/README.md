# SFTP-Sync

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.sftp-sync.code`

Nach dem Vorbild von SFTP (Natizyskunk): lädt die aktuelle Datei, ihren Ordner oder das ganze Projekt per SSH auf einen Server hoch und holt sie zurück – mit rsync (nur Änderungen, Ausschlüsse wie build/ und .git/) oder scp, wenn rsync fehlt. Ziel, Benutzer, Port und Schlüssel stehen in den Einstellungen oder je Projekt in .codeforge/sftp.json. Die Übertragung läuft im Terminal, damit Fortschritt, Host-Bestätigung und Schlüssel-Passphrase sichtbar sind. Optional automatisch hochladen beim Speichern.

Kategorien: `tools/deployment`  
Schlagwörter: sftp, ssh, scp, rsync, upload, deploy, remote

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Aktuelle Datei hochladen | Befehlspalette | – |
| Ordner der aktuellen Datei hochladen | Befehlspalette | – |
| Projekt hochladen (synchronisieren) | Befehlspalette | – |
| Aktuelle Datei vom Server holen | Befehlspalette | – |
| Projekt vom Server holen | Befehlspalette | – |
| Verbindung testen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → SFTP-Sync**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `host` | Server (Host oder IP) | Text | – |
| `user` | Benutzer | Text | – |
| `port` | Port | Text | 22 |
| `remotePath` | Zielordner auf dem Server (absolut) | Text | – |
| `identity` | Privater Schlüssel (leer = ~/.ssh/id_ed25519 bzw. Standard von ssh) | Text | – |
| `exclude` | Ausschlüsse, durch Komma getrennt | Text | .git,build,.gradle,.idea,node_modules,.dart_tool |
| `deleteRemote` | Beim Projekt-Upload auf dem Server gelöschte Dateien entfernen (rsync --delete) | Ja/Nein | false |
| `uploadOnSave` | Beim Speichern automatisch hochladen | Ja/Nein | false |

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `openssh` über `pkg` (geprüft über `ssh`)

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „SFTP-Sync“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:sftp-sync:packagePlugin` → `code-plugins/out/sftp-sync/`.
