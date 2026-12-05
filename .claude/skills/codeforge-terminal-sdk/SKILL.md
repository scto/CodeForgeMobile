---
name: codeforge-terminal-sdk
description: Terminal-Umgebung, codeforge-env, SDK-Manager, Paketmanager, Kataloge (sdk-manager.json, packages.json), APT-Repo und codeforge-tools-Spiegel. Laden bei Arbeit an Terminal, Toolchains, SDK/NDK/JDK-Installation oder Build-Umgebung auf dem Gerät.
---

# Terminal & SDK

- Skript `libs/terminal-engine/src/main/assets/codeforge-env`: `setup` (Standard: build-tools/platform-tools 37.0.0,
  Plattform `android-37.0`, Gradle), `install "<id>"`, Spiegel aus `scto/codeforge-tools` (Releases
  `android-platform-<N>`, `msmt-platform-tools-*`, `android-sdk-*`), `fix_shebangs`, Timeouts.
- Prozesse der App bekommen `LD_PRELOAD` (termux-exec) über `TermuxEnvironment.termuxExecPreload()`.
- Flutter-Builds aus gemeinsamem Speicher laufen gespiegelt in `~/.cache/codeforge/flutter-build/<md5>`;
  `flutter build` mit `-v`, gefiltert (Tasks, Fehler, Downloads).
- SDK-Manager: Sofortansicht aus `sdk-manager.json` (codeforge-tools `scripts/build-sdk-manager-json.py`),
  Tabs Build-Tools, SDK Platforms, Platform-Tools, Commandline-Tools, JDK (17/21/25), NDK (neueste zuerst,
  `VersionComparator`), CMake.
- Paketmanager: `packages.json` aus dem APT-Repo `scto/terminal-packages-codeforge` (gh-pages, Prefix
  `com.codeforge.app`); `build_codeforge_repo.sh` läuft hier nicht (Docker/Signatur fehlen).
- Kataloge kompakt (eine Zeile JSON) sind korrekt; Reihenfolge egal, die App sortiert.
- Grenzen der Sandbox: kein Push auf gh-pages des APT-Repos, Workflows in codeforge-tools startet der Nutzer.
- **aapt2 für Gradle** (`Aapt2Resolver`, `GradleAapt2Setup` in `:libs:terminal-engine`): AGP 7+ liest
  `android.aapt2FromMavenOverride` nur als Gradle-Property (Init-Skripte kommen zu spät, um sie zu setzen). Daher:
  App-Builds `-P…` je Projekt (buildToolsVersion → compileSdk → höchste), markierte Zeile in
  `~/.gradle/gradle.properties` (höchste build-tools, auch `update_aapt2_override` in codeforge-env), Init-Skript
  `~/.gradle/init.d/codeforge-aapt2.init.gradle.kts` (Asset `gradle/…`) nur für Log, Rechte, Altversionen. Eigene
  Zeile ohne Markierung = Nutzer, nie überschreiben. Pfade nur über `TermuxEnvironment` (`gradleUserHome`,
  `gradleInitDir`, `androidUserHome`, `sdkRoot`, `termuxAapt2`).
- Nach jeder SDK-Installation: `accept_licenses` (Lizenz-Hashes + `sdkmanager --licenses`), `codeforge-env licenses`.
