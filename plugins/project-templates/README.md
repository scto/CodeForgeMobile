# Projektvorlagen als Plugins (`contributes.projectTemplates`)

| Plugin | Vorlage | Sprachen / DSL |
|---|---|---|
| `com.codeforge.plugin.compose-clean.template` | Compose · Clean Architecture: `:app`, `:core:domain` (reines Kotlin), `:core:data`, `:core:resources`, `:feature:home`; MVI mit StateFlow, Hilt, Material 3, Unit-Test | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.compose-drawer.template` | Compose · Navigationsmenü: `ModalNavigationDrawer` mit Start (Übersicht), Notizen (Liste, Hinzufügen-Dialog, Löschen) und Einstellungen (Hell/Dunkel/System, dynamische Farben – wirken sofort); `:app`, `:core:domain`, `:core:data`, `:core:resources`, `:feature:home/notes/settings`; MVI, Hilt, typsichere Navigation, Unit-Tests | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.compose-bottomnav.template` | Compose · Untere Navigationsleiste: `NavigationBar` mit Heute (Fortschrittsring, Tagesziel), Aufgaben (Filter-Chips, Abhaken, Hinzufügen, Löschen) und Profil (Name, Tagesziel, Statistik); Abzeichen mit offenen Aufgaben; `:app`, `:core:domain`, `:core:data`, `:core:resources`, `:feature:today/tasks/profile`; MVI, Hilt, typsichere Navigation, Unit-Tests | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.compose-notes.template` | Compose · Notizen-App mit eigenem Designsystem (`:core:designsystem`: Theme hell/dunkel, Akzentfarben, Formen, Verläufe, Komponenten): Übersicht mit Suche und Raster, Editor mit Notizfarben und Anheften, Einstellungen mit Theme-Vorschau; `:app`, `:core:domain/data/resources/designsystem`, `:feature:notes/editor/settings`; MVI, Hilt, typsichere Navigation, Unit-Tests | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.compose-podcast.template` | Compose · Podcast-App mit demselben Designsystem: Entdecken (Kategorien, Empfehlung, Trends), Bibliothek, Podcast-Seite mit Abo, Vollbild-Player mit animiertem Cover, Mini-Player (simulierte Wiedergabe), Einstellungen; `:app`, `:core:domain/data/resources/designsystem`, `:feature:discover/library/player/settings`; MVI, Hilt, typsichere Navigation, Unit-Tests | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.compose-empty.template` | Compose · Leere Activity: wie „Empty Activity“ in Android Studio – ein Modul `:app`, Compose-BOM 2026.09 (Compose 1.12; neuere verlangen compileSdk 37.1), Material 3, Edge-to-Edge, `Scaffold`, `AppTheme` mit dynamischen Farben, Version Catalog, AGP 9 mit eingebautem Kotlin, Unit- und Compose-UI-Test | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.kmp-compose-app.template` | Kotlin Multiplatform · Compose: Aufbau wie der KMP-Assistent von Android Studio (AGP 9) – `:shared` (gemeinsame Compose-Oberfläche, `HomeViewModel`, `expect fun getPlatform()`; Ziele Android über `com.android.kotlin.multiplatform.library`, JVM, iOS, JS, Wasm), `:androidApp`, `:desktopApp` (Hot Reload), `:webApp` (JS/Wasm), `iosApp` (SwiftUI, Xcode-Projekt auf macOS); Compose Multiplatform 1.12 (1.13 verlangt compileSdk 37.1) | Kotlin / KTS, minSdk ≥ 24 |
| `com.codeforge.plugin.android-*.template` (9) | Mitgelieferte Android-Vorlagen (Views/Compose): Keine Activity, Leere Activity, Native C++, Basic Activity, Navigation Drawer, Bottom Navigation, Tabs, Ohne AndroidX, Jetpack Compose. Die App packt sie beim Build in ihre Assets (`:libs:template-engine:packBuiltinTemplates`) und installiert sie beim Start vor (`BuiltinTemplateInstaller`); Liste in `BuiltinTemplates.IDS`. Bei Änderungen `version` in `plugin.json` erhöhen, sonst bleibt die installierte Fassung | Kotlin, Java / KTS, Groovy (Compose: Kotlin) |
| `com.codeforge.plugin.plugin-*.template` (13) | Für Plugin-Autoren, je Plugin-Art ein eigenständiges Projekt: Farbschema, Icon-Theme, Sprachpaket, Grammatik, Snippets, Sprachserver, Formatierer, Werkzeug, Bundle, Projektvorlage, Agent-Werkzeug, Code (Sandbox), Code (voll). Plugin-ID = Package, Name = Projektname; `./gradlew packagePlugin` prüft und packt nach `build/plugin/`, eingereicht wird über das Issue-Formular „Plugin einreichen“ im Store-Repo. Erzeugt aus `templates/<art>/` mit `python3 plugins/project-templates/make_plugin_templates.py`; Code-Vorlagen bringen `libs/codeforge-plugin-sdk.jar` mit (`scripts/build_plugin_sdk.py`, bei Änderungen an `:libs:plugin-api` neu erzeugen) | Kotlin / KTS, ohne Mindest-SDK |
| `com.codeforge.plugin.jvm-cli.template` | Konsolenprogramm für die JVM (`./gradlew run`), JUnit-Test; `build-logic` mit Convention-Plugin, bei Kotlin detekt und ktlint | Kotlin, Java / KTS, Groovy |

* Format und Platzhalter: `docs/plugins/manifest-referenz.md` → „Projektvorlagen“. Autoren-Vorlage: `plugins/templates/project-template`.
* Bauen: `python3 plugins/project-templates/generate.py [ausgabe]`; Store: über `store-site/publish.py` (Kategorie `template`).
* Vorschaubilder: `python3 plugins/project-templates/make_icons.py` (Pillow).
* Geprüft: `ProjectTemplatePluginsTest` (`:core:domain`) und `PluginTemplateGeneratorTest` (`:libs:template-engine`,
  mit `CF_TEMPLATE_OUT=<ordner>` bleiben die erzeugten Projekte zum Bauen liegen).
* Stand Dezember 2026 (wie CodeForgeMobile): AGP 9.5.3 mit eingebautem Kotlin (kein `org.jetbrains.kotlin.android`),
  Gradle 9.9.4 (Wrapper aus `libs/template-engine/src/main/assets/gradle/`), Kotlin 2.3.21, KSP 2.3.15, neue DSL
  (`ApplicationExtension`/`LibraryExtension`, Host-Tests über `HostTestBuilder`).
* Versionen (AGP, Kotlin, KSP, Hilt) stehen im `gradle/libs.versions.toml` der jeweiligen Vorlage; bei Updates dort anpassen
  und eine erzeugte Fassung bauen. Kein `jvmToolchain`: JDK 17 oder 21 auf dem Gerät reicht.

Alle Compose-Vorlagen mit `build-logic` enthalten Convention-Plugins (`app.android.application`, `app.android.signing`, `app.android.library`,
`app.android.library.compose`, `app.android.feature`, `app.android.hilt`, `app.jvm.library`, `app.quality`), Hilt über
KSP, detekt und ktlint (`./gradlew detekt ktlintCheck`), zentrale Ressourcen in `:core:resources` und `compileSdk` 37.

**Release-Signatur (`app.android.signing`, im `:app`-Modul angewendet):** Zugangsdaten aus `keystore.properties` im
Projektstamm (Vorlage `keystore.properties.example`, in `.gitignore`) oder den Umgebungsvariablen `SIGNING_STORE_FILE`,
`SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Ohne Angaben signiert `release` mit dem
Debug-Schlüssel und warnt; mit `CI=true` oder `-Psigning.required=true` bricht ein Release-Build ab; ein unvollständiger
Satz oder ein fehlender Keystore bricht immer ab. Vorbild: `build-logic/convention/…/AndroidSigningConventionPlugin.kt`
von CodeForgeMobile.
