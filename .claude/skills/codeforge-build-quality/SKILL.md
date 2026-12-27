---
name: codeforge-build-quality
description: Gradle-Befehle, Detekt-Regeln, Tests, Strings, CHANGELOG und Commit-Ablauf von CodeForgeMobile. Laden vor jedem Build, Test, Commit oder wenn Detekt/CI fehlschlägt.
---

# Build & Qualität

## Gradle (in der Sandbox)

```bash
pkill -f GradleDaemon; export ANDROID_HOME=/opt/android-sdk
./gradlew --no-configuration-cache --max-workers=2 -q :modul:compileDebugKotlin :modul:detekt
./gradlew … :modul:testDebugUnitTest --tests '*Name*'
```
- App: `:app:compileDebugKotlin` statt `assembleDebug` (im Hintergrund mit Warteschleife).
- Version Catalog `gradle/libs.versions.toml`, Konventions-Plugins in `build-logic/convention`.
- Plugin-SDK-Prüfung, wenn `core:domain`, `plugin-api` oder `terminal-engine` geändert wurden:
  `bundleLibCompileToJarRelease` der drei Module → `python3 plugins/project-templates/make_plugin_templates.py` →
  `python3 scripts/build_plugin_sdk.py --check`.
- Öffentliche API des Plugin-SDK: `:libs:plugin-api:apiCheck :libs:plugin-ui-api:apiCheck` (läuft in der CI bei jedem
  Push). Beabsichtigte Änderung → `apiDump` beider Module, `.api`-Dateien committen. Entfernte Signaturen oder fehlende
  `…$DefaultImpls` brechen alte Plugins – nur additiv ändern.

## Detekt (streng)

KDoc für Öffentliches, keine KDoc über privaten Elementen (`//`) · ClassOrdering (Properties/init vor Methoden) ·
keine Funktionen in Data Classes (Erweiterungsfunktionen) · ReturnCount ≤ 2 · CognitiveComplexity ≤ 15 ·
Cyclomatic ≤ 14 · einheitliche `when`-Klammern · FunctionNameMinLength 3 · StringLiteralDuplication ·
mehrzeilige Raw-Strings mit `trimIndent` · `@param` ohne Backtick-Pfade · `Routes` max. 11 Funktionen ·
`ProjectWorkspaceRoute` Signatur/Annotationen nicht ändern (Baseline). Baselines: `config/detekt/baseline/*.xml`.

## Tests

JUnit4 in `src/test`; reine Logik immer testen (Parser, Sortierung, Migration, Formatierer). Bekannte
Sandbox-Fehler: `core:data` Git-Tests (gpg.format=ssh) – nicht relevant.

## Abschluss jeder Änderung

1. Compile + Detekt + Tests der betroffenen Module. 2. CHANGELOG `[Unreleased]` unter
`### Neu / Added`, `### Geändert / Changed`, `### Behoben / Fixed` (DE + „/ EN“).
3. `git pull --rebase -q --autostash origin main`, Commit mit Footer, Push. 4. CI „Build Debug APK“ abwarten.
