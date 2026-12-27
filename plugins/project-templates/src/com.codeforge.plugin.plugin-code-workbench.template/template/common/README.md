# {{projectName}}

Plugin: Werkbank (API 9) – Kotlin-Plugin mit Werkbank-Beiträgen: Befehl mit Bedingung, Kontextmenü, Farbschema mit Schrift und Formen, Layout-Vorlage, Ereignisse (nur Sideload).

## Anpassen

* `plugin.json`: `id` ist das Package des Projekts (`{{packageName}}`, weltweit eindeutig halten), `name` der
  Anzeigename, `publisher` dein Name, `description` die Store-Beschreibung. Optional `categories` und `tags` (API 4).
* Registriert Beiträge an den Andockstellen aus `WorkbenchPoints` (API 9): `COMMAND` mit `isAvailable` (Palette blendet aus), `ACTION` im Editor-Kontextmenü, `THEME` mit `typography`/`shapes`, `LAYOUT` (aktiv über `"workbench": { "layout": "fokus" }` in settings.json) und `EVENTS`. Die Logik liegt in `JsonKeys` und ist ohne App testbar (`./gradlew test`). Läuft im App-Prozess – der Store nimmt nur Sandbox-Plugins an.
* Referenz aller Felder: https://github.com/scto/CodeForgeMobile/blob/main/docs/plugins/manifest-referenz.md

## Bauen und testen

* `src/main/kotlin/…` enthält den Code, `plugin.json` das Manifest. `./gradlew packagePlugin` kompiliert, dext (d8 aus den Android-Build-Tools) und schreibt `build/plugin/<id>.zip`. Im Terminal von CodeForge ist `ANDROID_HOME` bereits gesetzt; fehlen die Build-Tools, im SDK-Manager installieren. `libs/codeforge-plugin-sdk.jar` ist die Plugin-API (nur zum Kompilieren).
* Im Terminal von CodeForge: `./gradlew packagePlugin`
* Installieren: Einstellungen → Store → Installiert → „+“ → ZIP aus `build/plugin/` wählen. Nach Änderungen
  `version` erhöhen und erneut installieren.

## Veröffentlichen

Veröffentlichen: Diese Plugin-Art nimmt der Store nicht an. Weitergeben als ZIP (Sideload).
