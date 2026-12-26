# Python-Tests (pytest)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4

`com.codeforge.plugin.python-tests.code`

Erkennt pytest-Tests (test_*-Funktionen, Test*-Klassen) in test_*.py und *_test.py, zeigt Start-Knöpfe an jeder Testzeile und meldet bestandene/fehlgeschlagene Tests.

Kategorien: `testing/python`, `languages/python`  
Schlagwörter: python, pytest, testing

## Bedienung


Aktiv bei: `onLanguage:python`.

## Voraussetzungen

Fehlende Programme installiert die App nach dem Plugin automatisch (Termux-Paket bzw. passende Ubuntu-Quelle); ein roter Punkt in der Plugin-Verwaltung zeigt, was noch fehlt.

* `pytest` über `pip` (geprüft über `pytest`)

## Berechtigungen

* `run` – Programme mit Ausgabe im Ausführen-Panel starten
* `shell` – Programme im Terminal-Umfeld ausführen (Termux/Ubuntu)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Python-Tests (pytest)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:python-tests:packagePlugin` → `code-plugins/out/python-tests/`.
