# Gradle-Aufgaben

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4 · ab CodeForgeMobile 3.2.0

`com.codeforge.plugin.gradle-tasks.code`

Bereich mit allen Modulen des Projekts und ihren üblichen Gradle-Aufgaben (assemble, test, lint, clean, dependencies) plus freier Eingabe; zeigt die Ausgabe live und den Stand des letzten Gradle-Builds.

Kategorien: `build/gradle`, `languages/jvm/kotlin`  
Schlagwörter: gradle, android, build, tasks

## Bedienung


Aktiv bei: `onProject:settings.gradle.kts`, `onProject:settings.gradle`.

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `project` – Projektmodell (Module, Abhängigkeiten) lesen
* `build` – Gradle-Builds starten und Ergebnisse lesen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Gradle-Aufgaben“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:gradle-tasks:packagePlugin` → `code-plugins/out/gradle-tasks/`.
