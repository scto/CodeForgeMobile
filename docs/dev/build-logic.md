# Build-Logic, Convention-Plugins und Toolchain

Stand: 2026-12-27. Die Build-Logik ist die Grundlage jedes CI-Builds (Debug-APK, detekt, Tests, Plugin-API-Prüfung).

## Aufbau

- `build-logic/convention` ist ein eingebundener Build (`includeBuild("build-logic")` in `settings.gradle.kts`) mit
  den Convention-Plugins. Module wenden sie über Aliase aus dem Versionskatalog an
  (`alias(libs.plugins.codeforge.android.library)`).
- Alle Versionen stehen in `gradle/libs.versions.toml`; gemeinsame Konstanten in
  `com.codeforge.buildlogic.BuildConfig`.

| Konstante | Wert |
|---|---|
| `compileSdk` / Build-Tools | 37 / 37.0.0 |
| `minSdk` / `targetSdk` | 26 / 28 (28 hebt die W^X-Sperre für Termux-Binaries im Datenordner auf) |
| NDK | 29.0.14206865 |
| Java-/Kotlin-Ziel | 17 (JDK 21 zum Bauen) |

## Convention-Plugins

| ID | Klasse | Zweck |
|---|---|---|
| `codeforge.android.application` | `AndroidApplicationConventionPlugin` | App-Modul: SDK-Stände, Kotlin-Optionen, Compose |
| `codeforge.android.library` | `AndroidLibraryConventionPlugin` | Android-Bibliothek ohne Compose |
| `codeforge.android.library.compose` | `AndroidLibraryComposeConventionPlugin` | Android-Bibliothek mit Compose (Features, UI-Bibliotheken, Code-Plugins) |
| `codeforge.android.hilt` | `AndroidHiltConventionPlugin` | Hilt + KSP |
| `codeforge.kotlin.library` | `KotlinLibraryConventionPlugin` | reine JVM-Module (z. B. `:libs:theme-kit`; Tests mit `:<modul>:test`) |
| `codeforge.android.signing` | `AndroidSigningConventionPlugin` | Release-Signatur aus `keystore.properties` bzw. `CODEFORGE_*`-Umgebung ([Signing.md](Signing.md)) |
| `codeforge.quality` | `QualityConventionPlugin` | ktlint (berichtet, bricht nicht) + detekt |
| `codeforge.detekt` | `DetektConventionPlugin` | detekt scharf mit Baseline je Modul |
| `codeforge.terminal.bootstrap` | `TerminalBootstrapPackagesPlugin` | lädt die Bootstrap-Pakete und bettet sie per `.incbin` ein (`embedTerminalBootstrap`) |

## detekt

- Regeln: `config/detekt/detekt.yml` (eine Datei für alle Module), `buildUponDefaultConfig = true`.
- Neue Verstöße lassen `./gradlew detekt` scheitern; Bestand steht in `config/detekt/baseline/<modulpfad>.xml`
  (Modulpfad mit `-` statt `:`, z. B. `plugins-examples-guide-commit-notes.xml`).
- Bestand abbauen: Verstoß beheben, dann `./gradlew :<modul>:detektBaseline`.

## Weitere Prüfungen

| Prüfung | Befehl |
|---|---|
| Öffentliche Plugin-API (Binary-Compatibility-Validator) | `./gradlew :libs:plugin-api:apiCheck :libs:plugin-ui-api:apiCheck`; bei gewollter Änderung `apiDump` und `.api`-Dateien committen |
| Regex-Literale ICU-tauglich | `python3 scripts/check_android_regex.py` |
| R8-Regeln für Plugin-Importe | `python3 scripts/check_plugin_keep_rules.py` |
| Plugin-SDK der Vorlagen | `python3 scripts/build_plugin_sdk.py --check` |
| Texte in allen Sprachen | `python3 scripts/check_string_locales.py` |

## Code-Plugins

`gradle/code-plugin.gradle.kts` packt Code-Plugins (`plugins/code/*`, Vorlage, Beispiele): `packagePlugin` erzeugt
mit d8 ein `classes.dex`, legt `plugin.json`, README und `build-info.json` dazu und schreibt das ZIP nach
`plugins/code/out/<modul>/`. `:plugins:code:packageAll` baut alle.
