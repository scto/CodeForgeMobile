# Module (Module Maker) – UI3-Spezifikation

Vorschau: `screenshots/ui3_modulemaker_light.png` · Modul `:feature:modulemaker` · Stufe 2.

1. `CfPanelHeader("Neues Modul")`.
2. `CfGroup("TYP")`: `CfSegmentedControl` Android-Library · Kotlin/JVM (· Compose-Feature optional).
3. `CfGroup("ANGABEN")`: `CfField` „Gradle-Pfad*“ (Mono, Hinweis „wie in settings.gradle.kts, z. B. :feature:login“,
   Fehler „existiert bereits“), `CfField` „Package (optional)“, `CfSwitchRow` „Compose aktivieren“.
4. `CfGroup("WIRD ANGELEGT")`: Mono-Liste der Dateien (build.gradle.kts, AndroidManifest.xml, src/…), neue Zeilen
   `success`, Eintrag in settings.gradle.kts als Zeile mit Badge „+include“.
5. Unten fixiert: `CfPrimaryButton("Modul erstellen")` volle Breite 40 dp.
6. Ergebnis-`CfCard` mit Häkchen-Liste und Hinweis „Gradle-Sync nötig“ + Button „Sync“.
