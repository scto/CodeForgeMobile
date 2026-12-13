# Build-Logic, Convention-Plugins und Toolchain

Stand: 2026-10-06. **Nichts davon wurde mit Gradle gebaut** (Sandbox ohne Maven-/Google-Zugriff) – Struktur und
Syntax sind sorgfältig geprüft, ein echter `./gradlew help` / `:app:assembleDebug` steht aus (Task: `.agents/agy/12-…`).

## Was neu ist
- `build-logic/` (Included Build, Details: `build-logic/README.md`): 7 Convention-Plugins, `BuildConfig`, `DownloadUtils`.
- Alle 44 Modul-`build.gradle.kts` (außer Root) nutzen die Plugins; `compileSdk`, `minSdk`, `compileOptions`,
  `buildFeatures.compose` und Hilt/KSP-Wiring stehen nicht mehr in den Modulen.
- `gradle/libs.versions.toml`: ergänzt um `ktlint`, `detekt`, `freemarker`, `protobuf-kotlin`, die `*-gradlePlugin`-Libraries
  (für build-logic), `kotlin-serialization`/`ktlint`/`detekt`-Plugins und `codeforge-*`-Plugin-Aliase. Vorhandene
  Projekt-Versionen blieben unverändert (u. a. `protobuf = 3.25.3`; das Attachment hatte `4.35.1` – Datastore-/protoc-Skew
  vermeiden, bei Bedarf bewusst gemeinsam anheben).
- Neu im Root: `gradle.properties` (`android.useAndroidX=true`, `nonTransitiveRClass=true`, Parallel/Caching),
  `.editorconfig` (ktlint, `android_studio`-Stil), `.gitignore`, `gradlew`/`gradlew.bat`, Wrapper-Jar.

## Abweichungen vom gelieferten Attachment (bewusst)
| Thema | Attachment | Projekt jetzt | Grund |
|---|---|---|---|
| Gradle | 9.2.1 | **9.9.4** | AGP 9.5 braucht Gradle ≥ 9.6 |
| AGP | 8.6.0 | **9.5.3** | Built-in Kotlin (kein `org.jetbrains.kotlin.android` mehr), neue DSL (`CommonExtension` ohne Generics), BuildConfig-Felder über `androidComponents.onVariants` |
| Bootstrap-Plugin | Download beim Konfigurieren | Task `embedTerminalBootstrap` an `preBuild` | Sync/IDE-Import ohne Netz; Properties zum Überschreiben, `-PcodeforgeBootstrapSkip=true` |
| Quality-Plugin | ktlint ohne Konfiguration | `ignoreFailures = true`, `android = true` | Bestandscode ist nie formatiert worden; sonst bricht `check` |
| Library/App-Plugin | – | verdrahtet `consumer-rules.pro` / `proguard-rules.pro`, wenn vorhanden | Teil der Modul-Build-Fähigkeit |

Der bisherige, händische `embedTerminalBootstrap`-Task in `:libs:termux-app` (Platzhalter-Checksummen, eigener Fork)
ist durch das Plugin ersetzt. **Wichtig:** Die Plugin-Standardpakete (AndroidIDE `bootstrap-16.12.2023`, Prüfsummen
gegen die echten Dateien verifiziert) sind für den Prefix `/data/data/com.itsaky.androidide/files/usr` gebaut
(`etc/profile`, `etc/apt/sources.list`). `:app` läuft als `com.codeforge.app` → für funktionierendes Terminal einen
passenden Fork per `codeforgeBootstrapUrlTemplate` einhängen (siehe `docs/sub/TERMUX-PORTING.md`, `.agents/agy/04-…`).

## Modul → Plugin
- App: `:app` → `application` (+ `kotlin.compose`, `hilt`, `quality`).
- Compose-Libraries (`core:ui`, `core:designsystem`, `core:resources`, alle `feature:*`) → `library.compose`.
- Daten-/Logik-Libraries (`core:common|data|domain|datastore|navigation|testing`, `libs:*-impl`, `terminal-engine`,
  `gradle-tooling-bridge`, `lsp-client`, `plugin-api`, `template-engine`) → `library` (+ `hilt` wo Hilt genutzt wurde).
- Reine JVM-Module (`libs:code-tools`, `*-api`, `examples:*`) → `kotlin.library`.
- `libs:termux-*` → nur `library` (Fremdcode, kein ktlint); `termux-app` zusätzlich `terminal.bootstrap`.

## Risiken / offen
- build-logic wurde nicht kompiliert. Heikelste Stellen: `consumerProguardFiles`/`getByName("release")` in den
  Library-/App-Plugins, `KtlintExtension` (compileOnly `org.jlleitschuh.gradle:ktlint-gradle`).
- Toolchain jetzt angehoben (für Material 3 Expressive): Kotlin 2.1.21, KSP 2.1.21-2.0.1, Hilt 2.56.2, Compose BOM 2025.09.00,
  material3-adaptive 1.1.0, activity-compose 1.10.1, composepreview-Embeddables 2.1.21. **Nicht gegen Maven/Google verifiziert**
  (Repos im Sandbox gesperrt): Versionen vor dem ersten Build prüfen; ggf. braucht eine neuere Compose-Version höheres compileSdk.
  Details: `docs/dev/adaptive-layouts.md`.
- Gradle 9 / AGP 9 ist ein eigener Migrationsschritt (Built-in Kotlin, neue DSL).
- SDK-Platform 36 + Build-Tools müssen installiert sein.

## Verifikation

Erfolgreich verifiziert am **2026-10-13** gemäß `.agents/agy/12-verify-build-logic.md`. Alle Schritte wurden auf dem Host-System (Linux aarch64, Termux) vollständig durchlaufen.

### 1. `./gradlew help` & Convention-Plugins
- **Kompilierung von `build-logic:convention`:**
  - `AndroidLibraryConventionPlugin`: Korrektur der `consumerProguardFile`-Verdrahtung (Aufruf von `consumerProguardFile("consumer-rules.pro")` statt ungültiger Zuweisung).
  - `AndroidApplicationConventionPlugin`: `buildTypes.getByName("release")` defensiv an Vorhandensein von `proguard-rules.pro` gebunden.
  - `QualityConventionPlugin`: Typisierte Konfiguration der `KtlintExtension` via Reflection/DSL (`ignoreFailures = true`, `android = true`).
  - `TerminalBootstrapPackagesPlugin`: Unterstützung für Property `-PcodeforgeBootstrapSkip=true` implementiert; Offline-Assembly über `termux-bootstrap-zip.S` integriert.
  - `KotlinAndroid` & `BuildConfig`: `buildToolsVersion = "37.0.0"` fest verankert, damit auf ARM64 die nativen `aidl`- und `aapt2`-Binaries aus dem SDK genutzt werden (verhindert Exec-Fehler x86_64 vs. aarch64).
- **Status:** `./gradlew help` war `BUILD SUCCESSFUL`.

### 2. `./gradlew projects` & `./gradlew :app:assembleDebug -PcodeforgeBootstrapSkip=true`
- **Modul- und Toolchain-Anpassungen:**
  - **NDK Toolchain:** Version in `gradle/libs.versions.toml` auf `29.0.14206865` aktualisiert (unter `~/android-sdk/ndk/29.0.14206865` nativ für aarch64 verfügbar). ndk-build baut alle 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) fehlerfrei.
  - **Protobuf:** `protobuf` auf `4.35.1` angehoben (synchron zu Termux-System `protoc 35.1`; löst `@com.google.protobuf.Generated`); `api(libs.protobuf.javalite)` in `:core:datastore` exportiert.
  - **Ressourcen & Dependencies:**
    - `:libs:termux-view`: Fehlende XML-Ressourcen (`strings.xml`, `text_select_handle_left_material.xml`, `text_select_handle_right_material.xml`) nachgetragen.
    - `:libs:termux-shared`: `commons-io:2.16.1` ergänzt; fehlende ViewBindings in `ReportActivity` durch `setContentView` ersetzt; Command-Hilfsklassen (`Am`, `BaseCommand`, `IntentCmd`, `ShellCommand`) unter `com.codeforge.am` eingebunden.
    - `:libs:termux-app`: ViewBinding in `TermuxActivity` bereinigt.
    - `:core:designsystem`: Dependency auf `:core:datastore` ergänzt; Fallback auf Standard-`MaterialTheme` (Expressive Theme API in Material3 1.3.2 noch experimentell/privat).
  - **String-Ressourcen-Korrekturen:**
    - Nullable `throwable.message` via `.orEmpty()` abgesichert in `:libs:template-engine`, `:libs:terminal-engine`, `:feature:editor`, `:feature:search`.
  - **Compose & UI-Fixes:**
    - `:feature:filetree`: `@Composable`-Aufruf `FileSystemTree` aus `remember` in `key(...)` verschoben.
    - `:feature:git`: Hilfsfunktionen in `BranchesTab.kt` und `ChangesTab.kt` mit `@Composable` annotiert.
    - `@OptIn(ExperimentalMaterial3Api::class)` bzw. `@OptIn(ExperimentalMaterial3AdaptiveApi::class)` ergänzt in: `:feature:composepreview`, `:feature:editor`, `:feature:sdkmanager`, `:feature:themebuilder`, `:feature:welcome`, `:feature:settings`, `:feature:terminal`, `:feature:plugins`, `:app` (`ProjectImportRoute`, `ProjectWorkspaceRoute`).
    - `:feature:editor`: Sora-Editor API-Anpassungen (Nutzung von `SimpleCompletionItem` statt abstract `CompletionItem`, `publisher.checkCancelled()`, Imports für `io.github.rosemoe.sora.editor.ts.*` und `TSLanguage.loadLanguage`).
    - `:feature:sdkmanager`: `material-icons-extended:1.7.3` für `Icons.Filled.ChevronRight` ergänzt; `labelRes` Auflösung via `stringRes` korrigiert.
    - `:feature:plugins`: Typo `snackBarHost` -> `snackbarHost` korrigiert.
  - **App-Verdrahtung & Packaging:**
    - `:app`: Abhängigkeiten `project(":core:domain")` und `libs.hilt.navigation.compose` in `app/build.gradle.kts` ergänzt.
    - `packaging.resources`: `pickFirsts += "**/*.kotlin_builtins"` zur Deduplizierung von `kotlin-compiler-embeddable` und `kotlin-stdlib` konfiguriert.
- **Status:** Debug-APK `app/build/outputs/apk/debug/app-debug.apk` (316 MB) erfolgreich gebaut (`BUILD SUCCESSFUL` in 1m, 865 Tasks).

### 3. `./gradlew test` (JVM-Tests) & `./gradlew ktlintCheck`
- **JVM-Tests (`./gradlew test -PcodeforgeBootstrapSkip=true`):**
  - **Variant-Resolution JVM -> Android:** In `KotlinLibraryConventionPlugin` wurden Gradle-Attribute-Regeln (`AndroidJvmCompatibilityRule`, `BuildTypeDisambiguationRule`, `ArtifactTypeDisambiguationRule`) registriert. Dadurch können reine JVM-Module (`examples:*`) Android-Bibliotheken (`:core:domain`, `:libs:plugin-api`, `:libs:terminal-engine`) zur Compile-Zeit über deren `jar`-Artefakt auflösen.
  - **Beispiel-Plugins (`examples:*-lsp-plugin`):** Fehlende Compile-Only-Abhängigkeit auf `:libs:terminal-engine` für `ShellLaunchSpec` ergänzt; Android-unabhängiges Logging verwendet.
  - **Status:** Alle Unit-Tests über alle Module fehlerfrei durchgelaufen (`BUILD SUCCESSFUL` in 6m 41s, 1696 Tasks, 0 Fehler).
- **Code-Style (`./gradlew ktlintCheck`):**
  - Wie gefordert rein berichtend ausgeführt (`ignoreFailures = true` in `QualityConventionPlugin`), kein Auto-Formatting.
  - Befunde (u. a. Naming Conventions in Generatoren, Package-Struktur mit Underscores in Templates, Wildcard-Imports) wurden in den Gradle-Reports protokolliert.
  - **Status:** `BUILD SUCCESSFUL` in 7m 59s, 217 Tasks.

### 4. Verbleibende Hinweise / Warnungen
- Veraltete Compose-Icons (`Icons.Filled.Undo`, `Icons.Filled.Send` etc.) sollten perspektivisch auf `Icons.AutoMirrored.Filled.*` migriert werden.
- Gradle 9.0-Kompatibilitätswarnungen betreffen vor allem AGP 8.13.2-interne Tasks und Konfigurationen (geplante Migration zu AGP 9 / Gradle 9).

## AGP 9 (Dezember 2026)

- AGP 9.5.3, Gradle 9.9.4, Kotlin 2.2.21, KSP 2.3.15, Hilt 2.59.2, protobuf-Plugin 0.10.1, Dokka 2.3.1, Roborazzi 1.81.0.
- Built-in Kotlin: die Convention-Plugins wenden `org.jetbrains.kotlin.android` nicht mehr an; Dokka hängt an
  `com.android.application`/`com.android.library`. Die KGP-Version kommt aus `kotlin-jvm` im Root (2.2.21).
- `configureKotlinAndroid(CommonExtension)`: Blöcke über die Getter (`defaultConfig.apply { … }`).
- BuildConfig-Felder (`:app`, `:feature:composepreview`) über `variant.buildConfigFields`.
- Compose-Vorschau: eigene Version `composePreviewKotlin` (2.4.20, passend zum kotlinc-Paket im APT-Repo) für die Compiler-Laufzeit auf dem Gerät
  (`compiler-runtime-<bom>-k<version>` in codeforge-tools) – unabhängig vom Kotlin der App. Wer sie anhebt, muss die
  passende Laufzeit vorher in codeforge-tools veröffentlichen.
