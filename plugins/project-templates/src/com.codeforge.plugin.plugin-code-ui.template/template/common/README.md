# {{projectName}}

Plugin: Code mit Oberfläche (UI3) – Kotlin-Plugin mit Compose-Oberfläche im UI3-Stil: Seitenleisten-Ansicht „TODOs“ mit Kopf, Suche, Zeilen, Badges und Leerzustand, Befehl zum Öffnen (nur Sideload).

## Anpassen

* `plugin.json`: `id` ist das Package des Projekts (`{{packageName}}`, weltweit eindeutig halten), `name` der
  Anzeigename, `publisher` dein Name, `description` die Store-Beschreibung. Optional `categories` und `tags` (API 4).
* Android-Bibliothek mit Compose. `libs/codeforge-plugin-ui-sdk.jar` bringt `:libs:plugin-ui-api` und die UI3-Bausteine (`CfPanelHeader`, `CfSearchField`, `CfListRow`, `CfBadge`, `CfEmptyState`, `CfColors`, `CfSpace` …), Compose selbst kommt per `compileOnly` aus Google Maven – zur Laufzeit stellt die App alles bereit. Farben nur aus `CfColors`, Abstände aus `CfSpace`, Arbeit (Dateien lesen) in `LaunchedEffect` auf `Dispatchers.IO`. Die Suche steckt in `TodoScanner` (ohne Android testbar, siehe `src/test`). Leitfaden: docs/plugins/oberflaechen-ui3.md.
* Referenz aller Felder: https://github.com/scto/CodeForgeMobile/blob/main/docs/plugins/manifest-referenz.md

## Bauen und testen

* `src/main/kotlin/…` enthält den Code, `plugin.json` das Manifest. `./gradlew packagePlugin` kompiliert (Android-Bibliothek mit Compose), dext (d8) und schreibt `build/plugin/<id>.zip`. Nötig: Android-SDK-Plattform 37 und Build-Tools (Einrichtung bzw. SDK-Manager), beim ersten Bau Internet für Gradle-Plugins und Compose aus Google Maven. `libs/codeforge-plugin-sdk.jar` (Plugin-API) und `libs/codeforge-plugin-ui-sdk.jar` (Oberflächen-API und UI3-Bausteine) sind nur zum Kompilieren.
* Im Terminal von CodeForge: `./gradlew packagePlugin`
* Installieren: Einstellungen → Store → Installiert → „+“ → ZIP aus `build/plugin/` wählen. Nach Änderungen
  `version` erhöhen und erneut installieren.

## Veröffentlichen

Veröffentlichen: Diese Plugin-Art nimmt der Store nicht an. Weitergeben als ZIP (Sideload).
