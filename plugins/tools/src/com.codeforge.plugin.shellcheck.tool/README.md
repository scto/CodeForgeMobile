# ShellCheck

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Werkzeug-Plugin** · Version 1.0.0 · API 2 · ab CodeForgeMobile 3.6.3

`com.codeforge.plugin.shellcheck.tool`

Prüft alle Shell-Skripte des Projekts (*.sh, *.bash, *.ksh, gradlew) mit ShellCheck und meldet Fehler und Warnungen mit Zeile und Code (SC1234). Der Bash Language Server nutzt ShellCheck automatisch für Diagnosen im Editor, sobald es installiert ist. Befehle im PT-Menü des Dateibaums (Berechtigung shell).

## Bedienung

Werkzeuge erscheinen im **PT-Menü** im Kopf des Dateibaums; die Ausgabe läuft live mit.

* **ShellCheck: Projekt prüfen** – Alle Shell-Skripte prüfen (Stil, Warnungen, Fehler)
* **ShellCheck: nur Fehler** – Nur Fehler melden (-S error)

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `shellcheck` über `pkg` (geprüft über `shellcheck`)

## Berechtigungen

* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „ShellCheck“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* **Sideload:** Ordner `plugins/tools/src/com.codeforge.plugin.shellcheck.tool` als ZIP packen und in der Plugin-Verwaltung mit „+“ installieren.
