# 📊 Übersicht aller agy-Tasks & offene Punkte

**Stand:** 2026-10-26 (Repo `ac897c5`) · **Projekt:** CodeForge Mobile

| Task | Datei | Status | Beschreibung / offene Punkte |
|---|---|---|---|
| **01** | `01-textmate-grammars-themes.md` | ✅ `52e4c9b` | TextMate-Grammatiken, Themes |
| **02** | `02-treesitter-native-libs.md` | ✅ `2d66ecc` (+ Task 20) | Tree-sitter Core, 6 Sprachen per Maven |
| **03** | `03-termux-bootstrap-ui-wiring.md` | ✅ überholt | Onboarding startet Bootstrap |
| **04** | `04-termux-bootstrap-package-build.md` | ✅ `a2edcaf` | Release `bootstrap-2026.10.11` (aarch64, arm) |
| **05** | `05-termux-sdk-path-visibility.md` | ✅ überholt | PRoot entfällt, SDK unter `$PREFIX/opt/android-sdk` |
| **06** | `06-optional-full-termux-ui.md` | ⚠️ ersetzt durch 24.4 | volle Termux-Multi-Session-UI (in Task 24.4 als Standard umgesetzt) |
| **07** | `07-bonsai-sora-app-followups.md` | ✅ `0dbce28` | `CMakeLists.txt`-Erkennung |
| **08** | `08-verify-indexing-updater-overlays.md` | ✅ `3051341` | Indexierung, Updater, Overlays |
| **09** | `09-verify-project-wizard-template-engine.md` | ✅ `f1dd5ce` | Wizard, Template-Engine |
| **10** | `10-verify-editor-git-drawer.md` | ✅ `0ea8b78` | Editor-Werkzeuge, Git-Panel, Drawer |
| **11** | `11-verify-termux-sdk-script.md` | ✅ `26bc869` | `codeforge-env`, `targetSdk = 28` |
| **12** | `12-verify-build-logic.md` | ✅ `4826199` | build-logic, AGP 8.13.2 |
| **13** | `13-verify-resources.md` | ✅ `a8771ba` | `:core:resources` |
| **14** | `14-verify-adaptive-expressive.md` | ✅ `0c0715a` | Adaptive/Edge-to-Edge, stabiles `MaterialTheme` |
| **15** | `15-verify-layout-designer.md` | ✅ `42924e2` | Layout-Designer |
| **16** | `16-port-local-experiment-features.md` | ✅ Alle Punkte 1–6 (`f498c47`) | Editor, Dateibaum, Theme Studio, Hintergrundbefehle, Fluent 2; Extensions-Manager repariert (Task 23) |
| **17** | `17-externalize-hardcoded-strings.md` | 🔁 wiederkehrend | harte UI-Texte nach `:core:resources` (zweisprachig); letzter Lauf 0 Funde |
| **18** | `18-translate-strings-en-de.md` | ✅ `6bcf72f` | Englisch Standard, Deutsch in `values-de` (825 Strings) |
| **19** | `19-restore-lost-editor-features.md` | ✅ `8383ade` | `EditorSymbolBar`; Rest ersetzt/geprüft |
| **20** | `20-treesitter-remaining-native-langs.md` | ✅ `a689aed` | Bash, CMake, TOML, YAML (16 `.so`, SHA-256 geprüft) |
| **21** | `21-verify-apt-stages-pipeline.md` | ✅ `73bb2af` | Skripte geprüft, 12 Etappen gegen den Fork abgeglichen; Rezepte nur im Fork |
| **22** | `22-verification-followups.md` | ✅ `adb101f` | Ordnerwahl im Wizard, Expressive-Entscheidung, Gradle-/ktlint-Bericht, Gerätetest-Checkliste |
| **23** | `23-fix-extensions-manager.md` | ✅ `baa1e07` | Katalog-Prüfsummen/Archivtypen/Plattform korrigieren, LSP-Anbindung, Repo aufräumen (`docs/extensions-manager-fix-report.md`) |
| **24** | `24-onboarding-permissions-icon-termux-ui.md` | ✅ `2aa0cc6` | Onboarding-Surface/Previews, Rechte (`MANAGE_EXTERNAL_STORAGE`, Pakete installieren/löschen), Original-Launcher-Icon (`de2caf0`), volle Termux-UI (`TermuxActivity`), sichtbare Fehler in `codeforge-env`, Second-Stage-Fix (`docs/task-24-report.md`) |
| **25** | `25-large-packages-release-assets.md` | ✅ `ae1824f` | Große Pakete (> 95 MiB) über Release-Asset `large-packages` & `large-packages.txt` (+ `.asc`) in `codeforge-env` (`install_repo_pkg` / `pkg_install`), Mock-Tests (`docs/task-25-report.md`) |
| **26** | `26-compose-preview-compiler-runtime.md` | ✅ `9e09f84` | Compose-Preview: Gradle-Task `packCompilerRuntime` (30 JARs ohne Plugin, 21.80 MiB unpacked / 20.22 MiB ZIP), CI-Workflow `build-compiler-runtime.yml`, `CompilerRuntimeProviderImpl` mit SHA-256/Zip-Slip/Versions-Check, Classpath-Trennung & Android-SDK-Einbindung, JVM-Unit-Tests (`docs/compose-preview-runtime-report.md`) |
| **27a** | `27a-compose-preview-kotlinc-in-termux.md` | ✅ `3029076` | Compose-Preview: Kotlin-Compiler als Termux-Prozess (`$PREFIX/opt/kotlin/bin/kotlinc`), Spike auf Gerät (4–6 s, `javap` verifiziert), Entfernung embeddable (-4,67 MB APK), `KotlincProcessCompiler` & `KotlincOutputParser`, JVM-Tests (`docs/compose-preview-kotlinc-report.md`) |
| **27b** | `27b-compose-preview-offscreen-render.md` | ✅ `43c55b7` | Compose-Preview: Offscreen-Rendering mit GraphicsLayer, Frame-Synchronisation via `withFrameNanos`, 5s-Timeout, Fehlerisolation/Host-Schutz, Signaturvalidierung `(Composer, Int)`, dynamische Größe, androidTest kompiliert (`assembleDebugAndroidTest`) (`docs/compose-preview-render-report.md`) |
| **28** | `28-gradle-build-output-problems.md` | ✅ `3399403` | Gradle-Build-Ausgabe und Problemfenster: Entscheidung 28.0 (Option A Termux-Prozess), Domain-Modelle `BuildProblem` & `BuildSession`, reiner Kotlin-Parser `GradleOutputParser` mit 5 Fixtures, `CircularLineBuffer` (20.000 Zeilen), `ProcessGradleBuildRepository`, `BuildForegroundService`, UI-Modul `:feature:build` mit MVI/Hilt, `OutputTab`, `ProblemsTab` mit Klick-Navigation via `OpenFileRequestBridge`, Integration in `ProjectWorkspaceRoute` (`docs/gradle-build-output-problems-report.md`) |
| **29** | `29-install-and-run-apk.md` | ✅ `a35aee7` | APK installieren und starten: `ApkMetadataParser`, `PackageInstaller`-Session, Statuscode-Mapping, Selbstaktualisierungs-Schutz, „Bauen & Starten“-Ablauf (`docs/install-and-run-apk-report.md`) |
| **30** | `30-logcat-viewer.md` | ✅ `293fdc6` | Logcat-Ansicht: Filter nach Level, Paket & Tag, Erkennung von Abstürzen mit Klick-Navigation zum Stacktrace im Sora Editor, 3 Quellen (`OWN_PROCESS`, `READ_LOGS_PERMISSION`, `ADB_LOOPBACK`), 50k Ringpuffer (`docs/logcat-viewer-report.md`) |
| **31** | `31-lsp-code-actions-rename.md` | ✅ `25af384` | LSP Code-Aktionen, Umbenennen (atomar, Multi-File), Struktur-Ansicht (Outline mit Fallback), Definition & Referenzen, Beantwortung von `workspace/applyEdit` (`docs/lsp-code-actions-rename-report.md`) |
| **32** | `32-unified-formatter.md` | ✅ `ff4ff41` | Einheitlicher „Formatieren“-Befehl mit 3-Stufen-Fallback (LSP → CLI-Prozess `ktlint`/`google-java-format` → Built-in `CodeFormatter`), `.editorconfig`, Format-on-Save, Cursor-/Scroll-Erhalt (`docs/unified-formatter-report.md`) |
| **33** | `33-snippets-live-templates.md` | ✅ `36745de` | Code-Snippets & Live-Templates: Vorlagen mit Tabstopps ($1, $0), Navigation via Tab/Shift+Tab/Esc in sora-editor 0.23.4, dynamische Variablen ($PACKAGE, $CLASSNAME, etc.), reiner Kotlin-Parser mit Zeilen-/Spaltenvalidierung, VS-Code JSON Import/Export & Einstellungs-UI (`docs/snippets-live-templates-report.md`) |
| **34** | `34-signing-keystore-manager.md` | ✅ `6749b2a` | Signatur-Verwaltung & Release-Signierung: Keystores im privaten Speicher (`filesDir/keystores/`), Passwörter in `SecretStorage` (AES-256-GCM), argument-leak-freie Ausführung von `keytool`/`apksigner`, PKCS12, RSA 4096 / EC, V1–V4 Schemas, Gradle-Build-Integration (`docs/signing-keystore-manager-report.md`) |
| **35** | `35-apk-analyzer.md` | ✅ `ba0fb74` | APK-Analyse: Größe nach Bereichen, Berechtigungen, Min-/Ziel-SDK, Signatur, Vergleich zweier APKs. Analyse in reinem Kotlin/JVM; keine harte Abhängigkeit (`docs/apk-analyzer-report.md`) |
| **36** | `36-test-runner.md` | ✅ `2f04ba5` | Test-Läufer mit Ergebnisbaum (Status, Dauer, klickbarer Fehlerort) aus JUnit-XML. Abhängigkeit: Task 28 (`docs/test-runner-report.md`) |
| **37a** | `37a-debugger-spike-and-session-core.md` | ✅ `5edd695` | Debugger: Machbarkeitsspike (JDI/JDWP in Termux) erfolgreich durchgeführt; UI-freier Sitzungskern (`:libs:debug-client`), DAP-Framing, State-Machine und Unit-Tests grün (`docs/debugger-spike-and-session-core-report.md`) |
| **37b** | `37b-debugger-editor-ui.md` | ✅ `27750f5` | Debugger: Editor-Gutter Breakpoints, Dialoge, Zeilennachführung, neues Modul `:feature:debug` (Toolbar, Call-Stack, Variablenbaum, Auswerten), Tests grün (`docs/debugger-editor-ui-report.md`) |
| **37c** | `37c-debugger-attach-android-app.md` | ✅ `03533b9` | Debugger: Android-App anhängen via ADB/JDWP (`am start -D`, `adb forward tcp:port jdwp:pid`), `SourceToClassMapper` für Kotlin/Java (`@file:JvmName`, Facades, verschachtelte Klassen), sauberes Cleanup (`adb forward --remove`), UI-Dialog & Auto-Erkennung (`docs/debugger-attach-android-app-report.md`) |
| **38** | `38-ai-assistant-editor.md` | ✅ `bfd4366` | KI-Assistent im Editor (Chat, Fehler erklären, Änderungsvorschläge mit Diff, nur nach Bestätigung); Anbieter-Abstraktion, API-Schlüssel im `SecretStorage`, Datenschutzhinweis (`docs/38-ai-assistant-editor-report.md`) |
| **39** | `39-git-conflict-ui-extend.md` | ✅ `13beaa3` | Git-Konfliktoberfläche ausgebaut: Multi-File- und Block-Navigation, Rebase-Schrittanzeige, Inline-Freitexteditor, 3-Way Diff3, Word-Level-Diffs, Binärdateien & Deleted-vs-Modified Behandlung, Undo-Historie und Marker-Schutz (`docs/39-git-conflict-ui-extend-report.md`) |
| **40** | `40-dependency-graph.md` | ✅ `202ca14` | Abhängigkeitsgraph: iterativer Stack-Parser (`dependencies` & `dependencyInsight`), Konflikt- & Duplikaterkennung, Prüfsummen-Cache, UI-Modul `:feature:dependencies` mit Suche/Filtern/Detail-Sheet & Export (`docs/40-dependency-graph-report.md`) |
| **41** | `41-layout-designer-drag-drop-and-features.md` | ✅ `3cb5e59` | Layout-Designer ausbauen: Drag & Drop, Zoom/Pan, ConstraintLayout/RelativeLayout echt darstellen, Linter & QuickFixes, Ressourcen-Auflösung, Vorlagen, Varianten, 500-Knoten-Benchmark, 117 Tests (`docs/layout-designer-extended-report.md`) |
| **42** | `42-hardcoded-strings-module.md` | ✅ `ad00997` | Modul `:libs:hardcoded-strings` + `:feature:hardcodedstrings`: harte Texte in **Nutzerprojekten** finden, nach `res/values/strings.xml` auslagern und im Code ersetzen (Vorschau, Sicherung, Rückgängig). Abgrenzung: Task 17 prüft nur das CodeForge-Repo (`docs/hardcoded-strings-module-report.md`) |
| **43** | `43-lsp-extensions-xml-yaml-toml-bash.md` | ✅ `cf24ff3` | LSP-Erweiterungen: XML (LemMinX), YAML, TOML (`taplo`), Bash; Groovy-Gradle bewusst ausgenommen. Offen: Abhängigkeiten der npm-Tarballs, `taplo lsp`-Feature, `taplo` im APT-Repo (`docs/lsp-extensions-xml-yaml-toml-bash-report.md`) |
| **44** | `44-lsp-multi-session.md` | ✅ `46fe905` | LSP: mehrere Server gleichzeitig (eine Sitzung pro Server und Workspace), Begrenzung und Leerlauf-Timeout, Wiederanmelden offener Dateien. Sinnvoll zusammen mit oder vor Task 43 (`docs/lsp-multi-session-report.md`) |
| **45** | `45-bootstrap-consistency.md` | ✅ `dd50537` | Bootstrap/APT-Konsistenz: Prüfskript `scripts/check-apt-consistency.py` (Bootstrap-ZIP und Repo-Abhängigkeiten, vor dem Veröffentlichen), Lösung für `dpkg-perl → clang`, `codeforge-env repair`, Download-Fortschritt/Zeitgrenze im Setup. Auslöser: Gerät des Inhabers 2026-10-21 (`pkg install` scheiterte an `dpkg-perl`) (`docs/bootstrap-consistency-report.md`) |
| **46** | `46-viewmodel-init-order-crash.md` | ✅ `dd50537` | **Absturz beim Öffnen des Editors:** `EditorViewModel` liest `projectRoot` im `init`, bevor es initialisiert ist (NPE, Gerät 2026-10-21). Fix = Felder vor `init`, Regressionstest, Durchsicht aller ViewModels/Singletons auf dasselbe Muster. Patch liegt vor, nicht im Repo geprüft (`docs/viewmodel-init-order-report.md`) |
| **47** | `47-settings-editor-welcome-project-keys.md` | ✅ `952f324` | Fünf Teile: 47.1 Zurück-Pfeil/Navigation in den Einstellungen · 47.2 Editor-Einstellungen vollständig und wirksam (Theme-Dropdown, Schrift, Snippets, Dateikopf je Dateityp) · 47.3 Willkommensbildschirm neu gestalten · 47.4 Projekteinstellungen (neues Modul `:feature:projectsettings`: Minify, Shrink, PNG-Crunch, Signierung) · 47.5 Schlüsselverwaltung: Zuweisung Projekt↔Schlüssel, bequemer Import/Export (`docs/settings-overhaul-report.md`) |
| **48** | `48-openssh-prefix-gate.md` | ✅ `fd43404` / `aed406a` | **openssh fehlt im Repo:** `com.termux` in `var/service/ssh-agent/run` (Kommentar) → Prefix-neutralisiert im Fork (`fd43404`); Prefix-Check zeigt bis zu 10 Treffer, `failed-packages.txt` / Annotation / `fail_on_skipped` im Workflow (`docs/openssh-prefix-report.md`) |
| **49** | `49-group-chain-order-and-prefix-exceptions.md` | ✅ `b70bceb` | **Gruppenkette:** Reihenfolge nach Abhängigkeiten (B→E→C→D→F→A), `stop_on_error: true` als Standard, ELF-Ausnahmeliste `prefix-exceptions.conf` (taplo, shellcheck), Retry bei Netzwerkfehlern, Prüfskripte `check-group-order.py` und `test_prefix_exceptions.sh` (`docs/group-chain-report.md`) |
| **50** | `50-j2k-java-to-kotlin-migration.md` | ✅ `964073a` | **Modul `j2k` (Java → Kotlin):** Reines JVM-Modul `:libs:j2k` (Scanner, Backup, Journal, JavaToKotlinConverter, GradleDslConverter, VersionCatalogMigrator), UI-Modul `:feature:j2k` (Material 3 Dialog, Progress- und Result-Screens, `J2kViewModel`, `OpenFileRequestBridge`), ZIP-Backup mit Verifikation, vollständiges atomares Journal und Rückgängig, Unit-Tests in beiden Modulen bestanden (`docs/j2k-report.md`) |
| **51** | `51-consistency-check-large-packages.md` | ✅ umgesetzt | **Große Pakete in der Zusammenbau-Prüfung:** Manifeste (`BASE_REPO_DIR/large-packages.txt` + `BIG_NEW_FILE` `big-new.txt`) an `check-apt-consistency.py` übergeben (`--large-packages` mehrfach, spätere Einträge gewinnen), 15 Tests grün, Salsa Varnish PoW Challenge analysiert (`docs/large-packages-check-report.md`) |
| **52** | `52-xml-layouts-to-compose-migration.md` | ✅ umgesetzt | **Modul `x2c` (XML → Compose):** Dialog nach Import/`git clone` bei Projekten mit Layouts und ohne aktives Compose (nie parallel zum Task-50-Dialog), Layoutauswahl mit Einstufung, ZIP-Backup `Backup/<projekt>-xml-<ts>.zip`, Compose im Build ergänzen (Compiler-Plugin je Kotlin-Version, BOM, `minSdk`-Prüfung, optional Versionskatalog), Generator (LinearLayout/ConstraintLayout/TextView/Button/EditText/RecyclerView-Gerüst u. a., Unbekanntes als `TODO(x2c)`), Stufe 2 optional: einfache Activities/Fragments auf `setContent`, Theme aus XML, XML nur entfernen wenn nirgends verwendet, Journal und Rückgängig, Build-Prüfung (Task 28), Bericht. **Verhalten (Listener, Adapter, Data Binding) wird nicht umgeschrieben**, nur gemeldet. Gemeinsame Infrastruktur mit Task 50; Generator auch für Task 41.11 |
| **53** | `53-apt-pool-size-large-threshold.md` | ✅ `b6f4982` | **APT-Pool unter Pages-Limit:** Grenze auf 30 MiB gesenkt (`apt-limits.conf`), `scripts/rehome-large-packages.sh` & Workflow `rehome-large-packages.yml` implementiert (5 Dateien, Ersparnis 317 MiB), Größenwächter (Warnung 800 MB, Abbruch 950 MB) im Assemble, Tests & Bericht (`docs/apt-pool-size-report.md`) |
| **54** | `54-editor-tabrow-empty-crash.md` | ✅ `be3c65f` | **Absturz im Editor:** `ScrollableTabRow` ohne Tabs (`IndexOutOfBoundsException`, TabRow.kt:503) bei leerer `openFiles`-Liste; Tab-Zeile nur bei Dateien, Leerzustand, `selectedTabIndex` begrenzen, Regressionstest, Bericht `docs/editor-tabrow-crash-report.md` |
| **55** | `55-projects-root-cfm-workspace.md` | ✅ `f73401b` | **Projekt-Stammverzeichnis extern + `.cfm/`:** `CodeForgeMobileProjects/` im externen Speicher (Rückfall `getExternalFilesDir`), `.cfm/log/` (14 Tage Rotation, 10 MiB) und `.cfm/crash/` (synchroner Crash-Handler, Header, FileProvider), `<Projekt>/.cfm/cfm.json` (Dateien, offene und geänderte Dateien, atomares Schreiben, Git-Exclude), Dialog „Speichern beim Schließen“ (Save, Discard, Cancel), Migration des Bestands mit ZIP-Backup und Byte-Prüfung, Bericht `docs/projects-root-cfm-report.md` |
| **56** | `56-compiler-runtime-icons-extended-check.md` | ⬜ offen | **Compiler-Runtime schlank halten:** prüfen, ob `material-icons-core` statt `material-icons-extended` (≈ 35,7 MiB von 53,8 MiB) reicht; Messungen (Icon-Anzahl, Projekt-Scan, Download/Kompilierzeit), Entscheidung A/B/C (optionales Icons-Zusatzpaket), Bericht `docs/compiler-runtime-icons-report.md` |
| **57** | `57-compose-preview-project-sources.md` | ✅ erledigt | **Compose-Vorschau mit Projektquellen:** Quellauswahl (Theme-Kette), mehrdateiige Aufbereitung mit `package`, `PreviewCompiling` mit Dateiliste, dateibezogene Fehler, Rückfall auf Standard-Theme, Bericht `docs/compose-preview-project-sources-report.md` |
| **58** | `58-verify-52-12-and-sheet-ai-ndk.md` | ✅ erledigt | **Gradle-Verifikation x2c (52.12), Build-Sheet, KI, NDK:** `:app:assembleDebug` erfolgreich, alle Unit-Tests grün, NDK-Legacy-Symlink entfernt, Build-Sheet Textaktionen, KI-Key-Wiederherstellung, Checkliste aktualisiert |
| **99** | `99-docs-mermaid-dokka.md` | ⬜ offen (Dauer-Task / Prompt fehlt) | Dokumentation: Anwendungsdoku mit Mermaid (`docs/app/`, generierte Blöcke), API-Doku mit Dokka (`:libs:plugin-api`, `:core:domain`-Schnittstellen), `./gradlew docsGenerate`/`docsCheck`, Fakten-Drift-Prüfung, CI-Wochenlauf. Wird nach größeren Task-Blöcken **wiederholt** (Runbook 99.7) · **+ 99.8 Betriebshandbuch** für Einsteiger (GPG-Schlüssel erzeugen/sichern, GitHub-Token, Pflege nach Auslöser, „neuer Schlüssel = Bootstrap `full` + alle Stages“). *Hinweis: Markdown-Datei existiert noch nicht im Ordner .agents/agy/.* |

---

## 🧭 Status aller Tasks 01–51 & 99

Tasks **01 bis 51** sind **vollständig umgesetzt und verifiziert** (Commits bis Task 51).

### Noch nicht ausgeführte / offene Tasks im Backlog

Weitere offene Punkte außerhalb der Tasks (APT-Repo, Gerätetests) stehen unten unter „Außerhalb der Tasks".

1. **Task 52 (`52-xml-layouts-to-compose-migration.md`) – ✅ erledigt:** 52.0–52.12 fertig, in `:app` integriert, `:app:assembleDebug` und alle Unit-Tests grün (`docs/x2c-report.md`).

2. **Task 56 (`56-compiler-runtime-icons-extended-check.md`) – ⬜ offen:** Messungen 56.1–56.2 durch den Agenten, Gerätetest 56.3 durch den Inhaber.

3. **Task 99 (`99-docs-mermaid-dokka.md`) – ⬜ Offen (Dauer-Task / Prompt fehlt):**
   - **Thema:** Anwendungsdokumentation (Mermaid-Diagramme, Runbooks), API-Dokumentation (Dokka) und Betriebshandbuch (99.8).
   - **Status:** ⬜ Dauer-Task; Datei muss noch formuliert/erstellt werden.

4. **Laufende Pflege (Task 17)**:
   - `17-externalize-hardcoded-strings.md` bleibt ein wiederkehrender Prüfschritt vor Commits/Releases (aktuell 0 unübertragene Strings, 1571 Lokalisierungseinträge synchron).

| Gruppe | Tasks | Status / Hinweise |
|---|---|---|
| Sofort startbar, unabhängig | 35, 36, 39, 40, 41, 42 | ✅ Alle umgesetzt (35–40, 41 `3cb5e59`, 42 `ad00997`). 41 Layout-Designer vollständig ausgebaut |
| LSP | 43, 44 | ✅ Alle umgesetzt (43 `cf24ff3`, 44 `46fe905`). Multi-Session und Spracherweiterungen aktiv |
| Einstellungen/UI | 47 | ✅ Vollständig umgesetzt (`952f324`). Navigation, Editor-Settings, WelcomeScreen, ProjectSettings, Signing |
| Absturz-Fix | 46 | ✅ Umgesetzt (`dd50537`). ViewModel-Init-Reihenfolge korrigiert |
| Bootstrap/APT | 45 | ✅ Umgesetzt (`dd50537`). Konsistenzprüfung und Reparaturroutinen implementiert |
| Migration Java → Kotlin | 50 | ✅ Umgesetzt (`964073a`). Modul `:libs:j2k` & `:feature:j2k` mit DSL- & Versionskatalog-Migration |
| Migration XML → Compose | 52 | Nutzt Backup/Journal/Build-Prüfung aus Task 50 (gemeinsames Modul prüfen, 52.0) und Task 28; Generator wird auch von Task 41.11 („Als Compose kopieren“) gebraucht: 41 und 52 abstimmen. Task 50 und 52 fragen nie gleichzeitig; Reihenfolge der Dialoge im Bericht |
| APT-Gruppenkette | 48 → 49 → 51 | ✅ 48 (`fd43404` / `aed406a`), 49 (`b70bceb`) und 51 (`68b79a1`) umgesetzt. |
| APT-Pool-Größe | 51 → 53 | ✅ 53 umgesetzt (`apt-limits.conf`, `rehome-large-packages.sh`, Größenwächter im Assemble; Bericht `docs/apt-pool-size-report.md`). Ausführung auf GitHub wartet auf Inhaber-Auftrag |
| Debugger | 37a → 37b → 37c | ✅ Alle umgesetzt (37a `5edd695`, 37b `27750f5`, 37c `03533b9`). DAP, UI und Android-Attach aktiv |
| KI | 38 | ✅ Umgesetzt (`bfd4366`). KI-Assistent mit Provider-Abstraktion und SecretStorage |

---

## 🔍 Arbeitsliste & Detailberichte umgesetzter Tasks

### Task 51 – Konsistenzprüfung für große Pakete & texinfo (✅ erledigt)
1. **Befund (51.1)**: Im Assemble-Job (`build-bootstrap-repo.yml`) werden große Pakete (> 95 MiB wie `openjdk-21`) nach `big-debs/` verschoben und in `big-new.txt` verzeichnet. Die Konsistenzprüfung in Schritt 8 von `build_codeforge_repo.sh` sah das große Paket nicht im Pool und scheiterte bei `openjdk-21-x`. Zweiter Befund (texinfo arm): Salsa.debian.org serviert bei wiederholten automatisierten curl-Anfragen sporadisch eine HTML-PoW-Challenge (`Varnish PoW`), was zum Checksummenfehler führte.
2. **Mehrfache Manifeste (51.2)**: `scripts/check-apt-consistency.py` unterstützt `--large-packages` mehrfach (`action="append"`). `build_codeforge_repo.sh` übergibt `BASE_REPO_DIR/large-packages.txt` und `BIG_NEW_FILE` (`big-new.txt`), jeweils nur bei nicht-leeren Dateien. Aufruf erfolgt mit `python3 -I`.
3. **texinfo-Lösung & Optionen (51.3)**: PoW-Verhalten dokumentiert; Rerun empfohlen; Fallback-Optionen (Debian Snapshot Archive bzw. codeforge-tools Mirror) dokumentiert.
4. **Verifikation (51.4)**: 15 Unit-Tests grün (`test_check_apt_consistency.py`, inkl. Multi-Manifest- und Architektur-Mismatch-Tests); `shellcheck` und `actionlint` sauber. Bericht in `docs/large-packages-check-report.md`.

### Task 50 – Java-zu-Kotlin-Migration (✅ erledigt)
1. **Modul `:libs:j2k` (50.1)**: Reines JVM-Modul ohne Android-Abhängigkeiten. `J2kScanner` für Java-Quellen und Kotlin-Zielkollisionen. `ZipBackupManager` mit automatischer SHA-256-Prüfung unter `Backup/` vor jeder Änderung. `J2kJournalManager` mit atomarem Transaktions-Journal und vollständigem Rollback (`undo()`).
2. **Konverter (50.2)**: `JavaToKotlinConverter` (Regex/AST-Regeln für Syntax, Nullability, Properties, Statics, Dataklassen), `GradleDslConverter` (Groovy nach Kotlin DSL für `plugins`, `android`, `dependencies`), `VersionCatalogMigrator` (Erzeugung/Erweiterung von `gradle/libs.versions.toml`).
3. **UI-Modul `:feature:j2k` (50.3)**: MVI-Architektur, Startdialog bei Java-Dateien / nach Import / Clone, Fortschrittsanzeige mit Abbruchoption, Ergebnisanzeige mit Diff-Übersicht und Build-Prüfung (`assembleDebug`).
4. **Verifikation (50.4)**: Unit-Tests in `:libs:j2k` und `:feature:j2k`; Bericht in `docs/j2k-report.md`.

### Task 49 – Gruppenkette, Abbruch und ELF-Präfix-Ausnahmen (✅ erledigt)
1. **Reihenfolge (49.1)**: Build-Reihenfolge nach Abhängigkeiten (B → E → C → D → F → A), JDK-Gruppen vor Gruppe A.
2. **Fehlerbehandlung (49.2)**: `stop_on_error: true` als Standard in Workflows verhindert Weiterbau bei fehlerhafter Zusammenbauprüfung.
3. **Präfix-Ausnahmeliste (49.3)**: `prefix-exceptions.conf` für dokumentierte Fremdpfade in ELF-Binaries (taplo, shellcheck); Validierungsskripte `check-group-order.py` und `test_prefix_exceptions.sh`. Bericht in `docs/group-chain-report.md`.

### Task 48 – openssh-Prefix und verworfene Pakete sichtbar (✅ erledigt)
1. **openssh-Fix (48.1)**: Prefix-Korrektur in `var/service/ssh-agent/run` im Fork (`fd43404`).
2. **Präfix-Gate & Transparenz (48.2)**: Bis zu 10 Treffer sichtbar in CI-Logs, Erzeugung von `failed-packages.txt`, GitHub-Annotationen und `fail_on_skipped: true`. Bericht in `docs/openssh-prefix-report.md`.

### Task 47 – Einstellungen, Willkommensbildschirm, Projekteinstellungen & Zuweisung (✅ erledigt)
1. **Navigation (47.1)**: Durchgängiger Zurück-Pfeil `SettingsTopBar`, `navigateBackOrStart()` in `CodeForgeNavHost.kt`.
2. **Editor-Einstellungen (47.2)**: Einheitliche `applyDisplaySettings`, `TextMateThemeCatalog` (6 Bundled Themes + installierte Themes + Auto-Theme), Schriftgrößen-Slider mit Live-Vorschau, Schriftarten-Dropdown, anpassbare Dateiköpfe je Dateityp mit `FileHeaderRenderer` im Dateibaum.
3. **Willkommensbildschirm (47.3)**: Überarbeitung nach Vorlage `2aa0cc6`: App-Icon, Version-Chip, Aktionskarten (Neu, Import, Klonen) + Schnellzugriffe (Terminal, Einstellungen), Recent-Projects mit Initialen-Badge, relativer Zeit, Modulanzahl und Drei-Punkte-Menü. Zweispaltiges Layout für Tablets.
4. **Projekteinstellungen (47.4)**: Neues Modul `:feature:projectsettings` mit reinem Kotlin-Domainmodell `ProjectBuildSettings`, Persistierung nach `<projectRoot>/.codeforge/project-settings.json`, Gradle-Init-Script-Generator für Minify/Shrink/PNG-Crunch, MVI-Screen mit Validierung.
5. **Projekt-Schlüssel-Zuweisung (47.5)**: `ProjectSigningAssignment` im `SigningRepository`, Persistierung in `filesDir/keystores/project-signing-assignments.json`, Zuordnungsdialog im `SigningScreen` und Kaskaden-Löschschutz. Bericht in `docs/settings-overhaul-report.md`.

### Task 41 – Layout-Designer erweitern (✅ erledigt)
1. **Drag & Drop & Canvas (41.1–41.3)**: Drag & Drop von Widgets, Zoom/Pan, Selektions-Rahmen.
2. **Layout-Manager (41.4–41.6)**: ConstraintLayout- & RelativeLayout-Vorschau, XML-Zweiwege-Synchronisation.
3. **Linter & Performance (41.7–41.10)**: Integrierter XML-Layout-Linter mit QuickFixes, Ressourcenauflösung, 500-Knoten-Benchmark, 117 Tests grün. Bericht in `docs/layout-designer-extended-report.md`.

### Task 34 – Signatur-Verwaltung und Release-Signierung (✅ erledigt)
1. **Sicherheitsarchitektur & Passwortspeicher (34.1)**: Keystore-Dateien strikt in `filesDir/keystores/`; `SecretStorage` & `SecretStorageImpl` mit AES-256-GCM über Android Keystore (`KeystoreSecretBox`) und `SharedPreferencesStore`. Passwörter niemals in Argumentlisten oder Logs (nur über Child-Process-Env `CF_STORE_PASS`, `CF_KEY_PASS`).
2. **Domain-Modelle & Parser (34.2)**: `KeyAlgorithm` (RSA 2048/4096, EC secp256r1/secp384r1), `DistinguishedName`, `CreateKeystoreRequest`, `KeystoreInfo`, `KeystoreEntryInfo`, `SignApkRequest`, `ApkSignResult`, `ApkVerificationResult`, `PasswordStrengthEvaluator`. Reiner Kotlin-Parser `KeytoolOutputParser` (unterstützt English & Deutsch, Multi-Alias, Ketten) und `ApksignerOutputParser`.
3. **Repository & Prozessausführung (34.3)**: `SigningRepository` & `SigningRepositoryImpl` führen `keytool` und `apksigner` aus; Übergabe von Passwörtern ausschließlich via `-storepass:env` und `--ks-pass env:`. Export mit Bestätigungswarnung, Löschen mit Bereinigung des Tresors.
4. **Gradle-Build-Integration (34.4)**: `GradleBuildRepository` erweitert um `setExtraEnvironment`; `ProcessGradleBuildRepository` injiziert `CODEFORGE_KEYSTORE_*` in Termux `./gradlew`-Builds. UI bietet kopierfertigen `signingConfigs`-Snippet für `build.gradle.kts`.
5. **UI-Modul `:feature:signing` (34.5)**: Eigenständiges Modul mit MVI/Hilt, 3 Tabs (Keystores, APK signieren, Gradle-Konfiguration), Dialoge für Keystore-Erstellung (mit Passwortstärkemeter), Import, Details (kopierbare SHA-1/SHA-256 Fingerabdrücke), Export (mit Verlust-Warnung), Löschen und APK-Signieren (Schema-Wahl v1–v4 mit automatischer Verifikation). Verlinkung in `SettingsHubScreen`.
6. **Tests & Lokalisierung (34.6)**: 12 Tests in `:feature:signing` (`SigningProcessSecurityTest`, `SigningRepositoryImplTest`, `SigningViewModelTest`), Tests in `:core:domain`, `:core:data`, `:libs:gradle-tooling-bridge`; 37 zweisprachige Strings (1085 gesamt, 0 Fehler); Bericht in `docs/signing-keystore-manager-report.md`.

### Task 33 – Code-Snippets und Live-Templates (✅ erledigt)
1. **Domain-Modelle & Parser (33.1)**: `Snippet`, `SnippetValidationResult`, `SnippetParser` (reiner Kotlin-Parser für Tabstopps, Placeholders, Choices, Escapes und Variablen mit Zeilen-/Spaltenangabe ohne Android-Abhängigkeiten), `SnippetVariableResolver`, `VsCodeSnippetJsonSerializer` für VS-Code-Snippet-JSON.
2. **Repository & Datenhaltung (33.2)**: `SnippetRepository` mit `observeSnippets()`, `saveSnippet()`, `deleteSnippet()`, `resetToDefaults()`, `importSnippets()`, `exportSnippets()`. `SnippetRepositoryImpl` lädt Built-ins aus Assets (`builtin_snippets.json` für Kotlin, Compose, Java, XML) mit Fallback und speichert User-Snippets in `snippets_user.json` reentrancy-sicher.
3. **Editor-Integration (33.3)**: `LspCompletionProvider` liefert Snippets für die aktive Sprache; `LspAwareLanguage` integriert `SimpleSnippetCompletionItem` mit `SnippetDescription`; `SoraCodeEditor` konfiguriert `fileVariableResolver` & `workspaceVariableResolver` und fängt `Tab`, `Shift+Tab` und `Esc` ab, wenn `snippetController.isInSnippet()` aktiv ist.
4. **Settings-UI (33.4)**: Einstellungs-UI unter **Einstellungen > Editor > Snippets & Live-Templates** mit Sprachfilter, Suche, Erstellen/Bearbeiten mit Live-Validierung, Löschschutz für Built-ins, Reset auf Defaults, Import und Export von VS-Code-Snippet-JSON.
5. **Tests & Lokalisierung (33.5)**: Unit-Tests in `:core:domain`, `:core:data`, `:feature:settings`, instrumentierter Editor-Test in `:feature:editor`; 29 zweisprachige Strings (1011 Strings gesamt, 0 Fehler); `assembleDebug` verifiziert; Bericht in `docs/snippets-live-templates-report.md`.

### Task 32 – Einheitlicher Formatter (✅ erledigt)
1. **Zentraler Vertrag & Kette (32.1)**: `CodeFormatterRepository` in `:core:domain`, implementiert in `:core:data` (`CodeFormatterRepositoryImpl`). 3-Stufen-Strategie: LSP (`textDocument/formatting` bzw. `textDocument/rangeFormatting`), Termux-CLI-Prozesse (`ktlint`, `google-java-format`), syntaxtoleranter Built-in-Fallback (`CodeFormatter` aus `:libs:code-tools`).
2. **Prozessausführung & Sicherheit (32.1)**: `ProcessExecutor` mit 10s-Timeout und Suchpfad-Erkennung; Syntaxprüfung vor Ersetzung; Quellcode bleibt bei Fehlern garantiert unverändert.
3. **Cursor- & Scrollposition (32.2)**: `EditorController.applyTextChange` mit Präfix/Suffix-Differenz und `mapCursorOffset`; Cursor bleibt exakt erhalten; einzelner Undo-Schritt pro Formatierung.
4. **EditorConfig & Format-on-Save (32.3)**: `EditorConfigResolver` für Einrückung und Zeilenlänge; Proto-Felder `format_on_save_kotlin`, `_java`, `_xml`, `_json` in Settings und automatische Formatierung bei `SaveActiveFile`.
5. **UI & Bereinigung (32.4)**: Redundante Buttons entfernt; ein einziger einheitlicher `AutoFixHigh`-Aktionsbutton für Dokument und Auswahl; Hinweis „Vereinfachte Formatierung (integriert)“.
6. **Tests & Doku (32.5)**: 56 Tests in `:libs:code-tools`, 7 in `EditorConfigResolverTest`, 9 in `CodeFormatterRepositoryImplTest`, 5 in `EditorControllerCursorTest`, 4 in `EditorViewModelFormatTest`; 981 zweisprachige Strings; Bericht in `docs/unified-formatter-report.md`.

### Task 31 – Code-Aktionen, Umbenennen und Struktur über LSP (✅ erledigt)
1. **Protokoll & Modelle (31.1)**: `LspCodeAction`, `LspWorkspaceEdit`, `LspTextEdit`, `LspDocumentSymbol`, `LspLocation`, `LspServerCapabilities`; Methoden `requestCodeActions`, `requestPrepareRename`, `requestRename`, `requestDocumentSymbols`, `requestDefinition`, `requestReferences`, `executeCommand` in `core:domain` & `libs:lsp-client`.
2. **Bidirektionales JSON-RPC & Capabilities (31.1)**: Beantwortung eingehender Server-Anfragen `workspace/applyEdit` mit `{ applied: true }`; Auslesen von `ServerCapabilities` aus `initializeResult` und dynamisches Ausblenden nicht unterstützter UI-Elemente.
3. **WorkspaceEdit anwenden (31.2)**: `LspWorkspaceEditApplier` mit Validierung, Puffer-Edits bei offenen Dateien, Dateisystem-Edits bei geschlossenen Dateien, Vorab-Sicherung und atomarem Rollback bei Fehlern; UTF-16 Code-Unit Offset-Umrechnung (validiert mit Emojis und Umlauten).
4. **UI im Editor (31.3)**: Glühbirnen-Symbol am Cursor/bei Diagnosen mit `QuickFixSheet`, Alt+Eingabe Shortcut; Rename-Dialog mit Namensvorschlag, Vorschau ("n Änderungen in m Dateien") und Undo-Snackbar; Struktur-Ansicht (Outline) im BottomSheet mit SymbolKind-Icons, Suchfilter und `SymbolOutlineExtractor`-Fallback für Kotlin/Java/Python/Rust/JSON; Definition & Referenzen Sheets.
5. **Tests & Doku (31.4)**: Fake JSON-RPC Server über Piped Streams (`LspFakeServerTest`), UTF-16- & Overlap-Tests (`LspJsonMapperTest`), atomare Rollback- & Undo-Tests (`LspWorkspaceEditApplierTest`), ViewModel-Tests (`EditorViewModelLspTest`); 965 Strings zweisprachig; Bericht in `docs/lsp-code-actions-rename-report.md`.

### Task 30 – Logcat-Ansicht (✅ erledigt)
1. **Spike & Quellen (30.0)**: Dokumentation der Vor-/Nachteile von `OWN_PROCESS`, `READ_LOGS_PERMISSION` und `ADB_LOOPBACK`. Permission `android.permission.READ_LOGS` im Manifest ergänzt. Transparenter Quell-Auswahldialog `LogcatSourceDialog` mit Terminal-Befehlen.
2. **Domain-Modelle & Parser (30.1)**: `LogLevel`, `LogEntry`, `StackFrame`, `LogcatFilter`, `LogcatSource`. Reiner Kotlin-Parser `LogcatParser` für `-v threadtime`, Fortsetzungszeilen, Crash-Gruppierung und Stacktrace-Regex. 4 Fixtures und Tests in `LogcatParserTest`.
3. **Ringpuffer & Repository (30.2)**: `LogcatRingBuffer` (50.000 Einträge), `LogcatRepository` & `LogcatRepositoryImpl` mit Prozess-Streaming auf `Dispatchers.IO`, Prozess-Zerstörung bei Flow-Abbruch, Fake-Tests in `LogcatRepositoryImplTest`.
4. **UI-Modul `:feature:build` (30.3)**: Neuer Tab `BuildTab.LOGCAT` neben Ausgabe & Probleme, roter Crash-Badge im Tab-Header; `LogcatFilterBar` (Paket, Level, Tag, Volltext, Nur-Abstürze), `LogcatActionBar` (Pause/Fortsetzen, Leeren, Quelle, Zähler, Kopieren, Teilen).
5. **Stacktrace-Navigation (30.4)**: Klickbare Stacktrace-Zeilen mit Sprung-Icon; automatische Dateiauflösung im Projektverzeichnis (`resolveStackFrameFile`); Sprung via `OpenFileRequestBridge.requestOpenAt(path, line, 1)` direkt in den Sora Editor.
6. **Verifikation & Tests (30.5)**: JVM-Unit-Tests in `:core:domain`, `:core:data`, `:feature:build`; 941 Strings zweisprachig verifiziert; Bericht in `docs/logcat-viewer-report.md`.

### Task 29 – APK installieren und starten (✅ erledigt)
1. **APK-Erkennung & Parser (29.1)**: `ApkMetadataParser` für `output-metadata.json` (ABI-Splits gegen `Build.SUPPORTED_ABIS`, `versionCode`, `versionName`, `outputFile`); Fallback-Scan nach `*.apk` unter `build/outputs/apk/`; Erkennung nicht signierter Release-APKs (`*-unsigned.apk`).
2. **Installation über PackageInstaller (29.2)**: `ApkInstallerRepository` & `ApkInstallerRepositoryImpl` mit `PackageInstaller`-Session (`MODE_FULL_INSTALL`), Streamen und `fsync()`; Weiterleitung des Systemdialogs bei `STATUS_PENDING_USER_ACTION`; `ApkInstallStatusMapper` mit vollständiger Statuscode- und Fehlerabbildung (Signaturkonflikt, Downgrade, Speicherplatz); `PackageManager.getPackageArchiveInfo` und Rechteprüfung (`ACTION_MANAGE_UNKNOWN_APP_SOURCES`).
3. **Starten & Selbstaktualisierungs-Schutz (29.3)**: Starten via `getLaunchIntentForPackage`; Einstellung für automatisches Starten nach Installation; Bestätigungsdialog bei Selbstaktualisierung (`packageName == context.packageName`).
4. **Ablauf-Integration in `:feature:build` (29.4)**: Neuer Button „Bauen & Starten“ (`StartBuildAndRun`); `@Immutable`-Zustände (`Idle`, `Building`, `ReadyToInstall`, `Installing`, `NeedsUserAction`, `NeedsPermission`, `Installed`, `Failed`); kein Installationsversuch bei Build-Fehlern; Dialog für Signaturkonflikte mit Option „Deinstallieren & neu installieren“.
5. **Wireless ADB Spike (29.5)**: Erreichbarkeit von `adb` in Termux (`android-tools 37.0.0p1-1`) und Serverstart verifiziert; Koppelungs- und Verbindungsablauf für Task 30 in `docs/install-and-run-apk-report.md` dokumentiert.
6. **Tests & Doku (29.6)**: JVM-Tests in `ApkMetadataParserTest`, `ApkInstallStatusMapperTest`, `BuildViewModelTest`; String-Check grün; Bericht in `docs/install-and-run-apk-report.md`.

### Task 28 – Gradle-Build-Ausgabe und Problemfenster (✅ erledigt)
1. **Entscheidung 28.0**: Option A (Termux-Prozess `./gradlew <task> --console=plain`) gewählt; bisherige Tooling-API-Bridge als `@Deprecated` markiert.
2. **Domain-Modelle & Schnittstelle (28.1)**: `BuildProblem`, `BuildSession`, `BuildStatus`, `BuildEvent.Problem` in `:core:domain`; `GradleBuildRepository` mit `currentSession` aktualisiert.
3. **Parser & Fixtures (28.2)**: `GradleOutputParser` mit ANSI-Stripping, Kotlin-, Java-javac-, AAPT2- und Gradle-Execution-Erkennung. 5 Fixtures unter `core/domain/src/test/resources/fixtures/` und JVM-Tests in `GradleOutputParserTest`.
4. **Prozessausführung & Ringpuffer (28.3)**: `CircularLineBuffer` (20.000 Zeilen Obergrenze), `ProcessGradleBuildRepository` mit Mehrfachstartschutz und Abbruch via `cancelBuild()`, `BuildForegroundService` für Hintergrundausführung mit Statusbar-Benachrichtigung und Abbruchaktion.
5. **UI-Modul `:feature:build` (28.4)**: `BuildViewModel`, `BuildContract`, `BuildScreen` / `BuildBottomSheet` mit Reiter „Ausgabe“ (Auto-Scroll, Monospace, Suche, Kopieren, Löschen, Syntax-Farben) und „Probleme“ (Dateigruppierung, Schweregrad-Filter, Navigation via `OpenFileRequestBridge.requestOpenAt`), `TaskSelectorDialog`.
6. **Integration in `:app` & Verifikation (28.5)**: Bauen-Button und Fehler-Snackbar in `ProjectWorkspaceRoute.kt`; alle Modul-Tests und `:app:assembleDebug` erfolgreich.

### Task 26 – Compose-Preview: Jar-Bundle für den On-Device-Compiler bereitstellen (✅ erledigt)
1. **Gradle-Task `packCompilerRuntime` (26.1)**: Compose BOM 2025.09.00 + Kotlin 2.1.21 Artefakte aufgelöst, AARs entpackt (`classes.jar`), alle 31 JARs geprüft (`unzip -t`), `manifest.json`, ZIP (`compiler-runtime-2025.09.00-k2.1.21.zip`) und `.sha256` erzeugt. Optional `-PwithExtendedIcons`.
2. **Release-Workflow (26.2)**: `.github/workflows/build-compiler-runtime.yml` erstellt, via `workflow_dispatch` triggerbar, Upload zu Release `compiler-runtime-<bom>-k<kotlin>` in `scto/codeforge-tools`. `actionlint` fehlerfrei.
3. **`CompilerRuntimeProvider` (26.3)**: Interface in `:core:domain`, Implementierung in `:feature:composepreview`. Integritätsprüfung gegen `manifest.json`, Download von GitHub-Release-Asset, SHA-256-Validierung, Zip-Slip-Schutz, atomarer Austausch des Verzeichnisses. UI-Zustand `PreparingRuntime(progress)` und Wiederholen-Button bei `Failed`.
4. **Classpath & Platform (26.4)**: `kotlin-compose-compiler-plugin-embeddable.jar` aus User-Classpath exkludiert (nur in `pluginClasspaths`), höchstes `platforms;android-N` via `SdkRepository` ermittelt und `android.jar` angehängt. Lokalisierte Fehlermeldung bei fehlender Plattform.
5. **Strings (26.5)**: `composepreview_compose_compiler_plugin_jar_fehlt` korrigiert (de/en), `composepreview_android_plattform_fehlt` und `composepreview_laufzeit_wird_vorbereitet` zweisprachig ergänzt.
6. **Tests & Report (26.6 / 26.7)**: JVM-Unit-Tests für Manifest-Parser, SHA-Mismatch, Zip-Slip, Versions-Mismatch, erzeugtes `manifest.json` gegen Build-JARs und Classpath-Exklusion. Doku-Bericht in `docs/compose-preview-runtime-report.md`.

### Task 27a – Compose-Preview: Kotlin-Compiler als Prozess in Termux (✅ erledigt)
1. **Spike auf Gerät (27a.0)**: `scripts/compose-preview-spike.sh` in `plain` (4 s) und `compose` (5–6 s) erfolgreich; synthetische `@Composable`-Signatur mit `Composer`-Parameter via `javap` bestätigt; Kompatibilität von Termux `kotlinc` 2.4.21 mit Compose BOM `2025.09.00` nachgewiesen.
2. **Compiler-Prozess (27a.1)**: `PreviewCompiling` Interface, `KotlincProcessCompiler` ruft `$PREFIX/opt/kotlin/bin/kotlinc` mit `TermuxEnvironment.environment()`, `JAVA_OPTS=-Xmx768m`, 120 s Timeout und `destroyForcibly()`.
3. **Ausgabefilterung & Entkoppelung (27a.1)**: `KotlincOutputParser` parst Fehlerausgaben und filtert `libc.so.6`-Jansi-Warnungen aus. `kotlin-compiler-embeddable` und Plugin entfernt (-4,67 MB APK-Größe). Task 26 Bundle auf 30 JARs ohne Plugin angepasst.
4. **UI & Strings (27a.2)**: `composepreview_kompilierung_laeuft` (*„Kompiliere Compose-Vorschau …“*) mit `CircularProgressIndicator` im `Rendering`-Status.
5. **Tests & Report (27a.3)**: JVM-Unit-Tests in `KotlincProcessCompilerTest`. Ausführlicher Bericht in `docs/compose-preview-kotlinc-report.md`.

### Task 27b – Compose-Preview: Offscreen-Rendering (✅ erledigt)
1. **Reproduktion (27b.0)**: Analyse und instrumentierter Test belegen, dass die synchrone Ausführung von `measure/layout/draw` auf einer unangehängten `ComposeView` unmittelbar nach `setContent` ein leeres (0 % nicht-transparente Pixel) Bitmap lieferte, da der Recomposer noch nicht getaktet hatte.
2. **Aufnahme mit `rememberGraphicsLayer` (27b.1)**: Aufnahme innerhalb einer echten Komposition (`Modifier.drawWithContent { graphicsLayer.record { drawContent() } }`) und Konvertierung über `layer.toImageBitmap()`.
3. **Frame-Synchronisation & Timeout (27b.1)**: Warten auf den Frame via `withFrameNanos` im `LaunchedEffect` und Absicherung gegen Hängen durch 5-Sekunden-Timeout (`composepreview_zeitlimit_ueberschritten`).
4. **Fehlerisolation (27b.1)**: Eigene `ComposeView` entkoppelt die Vorschau von der Host-UI; `ReflectiveComposableHost` fängt `InvocationTargetException` ab, verhindert Abstürze der Activity und schaltet die UI in `PreviewRenderState.Failed(message)`.
5. **Signaturvalidierung (27b.1)**: Parameterlose Funktionen `(Composer, Int)` werden validiert; Funktionen mit Parametern werden gezielt abgewiesen (`composepreview_funktion_hat_parameter`).
6. **Dynamische Größe (27b.1)**: `ComposePreviewSizeResolver` nutzt Gerätemetriken, Seitenverhältnis und `MeasureSpec.AT_MOST` statt fixer 1080×1920.
7. **Tests & Report (27b.2)**: Instrumentierte Tests in `feature/composepreview/src/androidTest` (`ComposePreviewRenderTest.kt`, `Sample.kt`) kompilieren (`assembleDebugAndroidTest`); Bericht in `docs/compose-preview-render-report.md`.

### Außerhalb der Tasks
* **APT-Repo / Bootstrap (Fork `scto/terminal-packages-codeforge`):**
  * Lauf `H1-jdk17` vom 2026-10-19 (`build-all-stages.yml`, `mode=add`, `publish=true`) war formal erfolgreich, aber `openjdk-17` wurde auf `aarch64` und `arm` **nicht** gebaut. Ursache laut Log: Abhängigkeitszyklus `pulseaudio` ↔ `libsndfile` („Dependency "sndfile" not found“). Der Zyklus lief über `packages/libmpg123/build.sh` (`BUILD_DEPENDS`) **und** `packages/libmpg123/mpg123.subpackage.sh` (`SUBPKG_DEPENDS`); `openjdk-17`, `-21` und `-25` haben dieselben `DEPENDS`. Workaround in `build_codeforge_repo.sh` (Commits `8b03ab9`, `1d7b688`).
  * **Stand 2026-10-21 laut Paketliste der Repo-Seite (Screenshot des Inhabers):** `openjdk-17` 17.0.20 (91,6 MB), `openjdk-21` 21.0.12 (100,9 MB, „groß“ = Release-Asset) und `openjdk-25` 25.0.4 (111,3 MB, „groß“) sind für `aarch64` und `arm` gelistet, dazu `-x` (X11) und `-source`; außerdem u. a. `nodejs` 26.4.0-1, `npm` 11.20.0, `ninja`, `neocmakelsp`, `openssh` 10.5p1. Damit ist 24.7 aus `docs/task-24-report.md` (openjdk-17 fehlt) überholt. **Nicht geprüft:** die Lauf-Logs dazu, ob die Pakete auf dem Gerät installierbar sind (`pkg install openjdk-17`; `openjdk-21`/`-25` liegen als große Pakete im Release-Asset `large-packages` und gehen über den Pfad aus Task 25) und ob `jdtls`/Kotlin-Server damit starten.
  * **Abgleich 2026-10-21** (PDF `CodeForge_APT-Repo.pdf`, 447 Pakete, Stand 10:12 UTC, gegen die 71 Pakete aus `apt-stages.conf`): 69 vorhanden, **`shellcheck` (Stage 14-ide-tools) und `taplo` (Stage 12-lsp-misc) fehlen** (Gruppe D nicht vollständig; `taplo` betrifft Task 43). Ein Neubau der Gruppe D (`gopls,taplo,ruff,neocmakelsp,esbuild,pnpm,shellcheck`, `keep_going`) lief am 2026-10-21 an; Ergebnis nicht geprüft. Bei `openjdk-21`, `openjdk-25` und `libjansi` fand die Auswertung kein `arm` (Parser unsicher, große Pakete liegen im Release `large-packages`); **nicht geprüft**. Für `openssh` (Stage `06-dev-core`, Gruppe `B-leicht-dev`) wurde ein fehlgeschlagener Lauf gemeldet, obwohl das Paket im Repo liegt; Log steht aus. Die Auswertung prüft nur die Top-Level-Pakete, **nicht deren Abhängigkeiten** (siehe Task 45).
  * **Gerät des Inhabers (Pixel 9 Pro XL, 2026-10-21):** `codeforge-env setup` scheiterte bei `pkg install jq`/`openjdk-17`, weil `dpkg-perl 1.22.6-5` laut Repo-Paket `Depends: clang` hat, `clang` aber nicht installiert war; dadurch lehnte apt jede Installation ab („not going to be installed“). Behoben von Hand mit `dpkg --remove --force-depends dpkg-perl dpkg-scanpackages`; danach lief `pkg install jq`, und `openjdk-17` lud (ohne Fortschrittsanzeige im Setup). Dauerhafte Lösung: Task 45. Abhängigkeiten wie `clang`, `libllvm`, `oniguruma`, `libjpeg-turbo`, `littlecms` liegen im Repo.
  * **Läufe 2026-10-22/23 (Logs des Inhabers, ausgewertet):**
    * *Bootstrap* (`build-bootstrap-repo.yml`, `mode=full`, Tag `bootstrap-2026.10.22`): Bau lief für aarch64, arm und x86_64 durch, Verifikation (Step 6) meldete 159 Pakete und 13 Pakete auf der Verbotsliste (swig, xsltproc, dpkg-perl, dpkg-scanpackages, apt-transport-tor, docbook-xml/-xsl, doxygen, unbound, pyunbound, python-tkinter, tor, ca-certificates-java); nichts wurde veröffentlicht. Ursache: `scripts/build-bootstraps.sh` extrahiert **jedes** `.deb` aus `output/`, also auch Build-Abhängigkeiten und Subpackages. Lösung: `fix_bootstrap_closure` in `build_codeforge_repo.sh` (nur Abhängigkeitshülle der Bootstrap-Liste); **nicht in einem echten Lauf getestet**.
    * *Gruppen A–F* (`build-all-stages.yml`, `preset=light`, `mode=add`, `publish=true`, `archs=aarch64,arm`): B–F gebaut, zusammengebaut und veröffentlicht (gh-pages, 679 Pakete im Pool). Gruppe A (12 neue Pakete, nur aarch64 gebaut) scheiterte im Zusammenbau an der Konsistenzprüfung (19 Fehler: `openjdk-17`/`-21`, `m4`, `jq`, `nodejs`, `libjansi` für arm) und ist **nicht** im Repo. `m4` wurde inzwischen in Gruppe A eingetragen. Die Kette lief nach dem Fehler weiter; Task 49.
    * *Verworfene Pakete bei grünen Jobs* (`keep_going`, Prefix-Prüfung `com.termux`): `openssh` (B, aarch64+arm; Kommentar in `var/service/ssh-agent/run`, Task 48), `taplo` (D, aarch64+arm; Zertifikatspfade im Binary), `shellcheck` (D aarch64: eingebaute GHC-Pfade; D arm: Hackage-Mirror HTTP 403). Damit ist der offene Punkt „Log steht aus“ zu `openssh` oben erledigt. Task 49.
    * *Gruppe H2-jdk21* (`build-all-stages.yml`, `stop_on_error=false`, Lauf 2026-10-23/24): `openjdk-21` aarch64 gebaut (100 MiB, als großes Paket abgetrennt); arm scheiterte an `Wrong checksum` für `texinfo-debian-7.3-1.tar.gz` (salsa.debian.org; aarch64 lud dieselbe Datei fehlerfrei, vermutlich unstabiles Archiv). Der Zusammenbau brach ab, weil die Konsistenzprüfung große Pakete nicht kennt (`openjdk-21-x` → `openjdk-21 (= 21.0.12)` „nicht erfüllbar“); **nichts veröffentlicht**, gh-pages unverändert. Task 51.
  * Mehrere Gruppen in einem Lauf: `build-bootstrap-repo.yml` nimmt genau eine Etappe; mehrere Gruppen gehen über `build-all-stages.yml` (Feld `only`, kommagetrennt).
  * Nach einem Wechsel des GPG-Schlüssels gelten die Schritte aus `docs/infra/bootstrap-workflow.md` (`mode=full`, neuer `release_tag`, `gradle.properties`, Auffüllen per `add`). Prüfen, ob das für den Schlüssel vom 2026-10-19 abgeschlossen ist.
* Artefakte `gradle` (APT-Repo) und Release `compiler-runtime-2025.09.00-k2.1.21` (`scto/codeforge-tools`) existieren laut Inhaber (2026-10-21). Nicht geprüft: SHA-256 der Runtime gegen `CompilerRuntimeProviderImpl`/`manifest.json`, Installation auf dem Gerät.
* Gerätetests: `docs/dev/geraetetest-checkliste.md` auf einem physischen Android-Gerät mit ADB ausführen; zusätzlich LSP-Start mit den nun verfügbaren JDKs (`jdtls`, Kotlin-Server).
* Erweiterungssystem (Phasen 1–7) umgesetzt, nur per Unit-Test/Kompilierung geprüft; Geräteprüfung: `.agents/agy/61-erweiterungssystem-geraetepruefung.md`.
* Vorlagen `templates/` + `docs/extension-authoring.md`: Parser-/Build-Test grün, Code-Plugin kompiliert (ohne d8-Dex, ohne Gerät).
