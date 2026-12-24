# Ubuntu 24.04 per PRoot (Ergänzung zur Termux-Umgebung)

Im Onboarding wählt der Nutzer **Termux** oder **Ubuntu**; installiert wird nur die gewählte Umgebung. Die Wahl steht
in `files/.cfm-linux` (`TERMUX`/`UBUNTU`) und gilt für jeden Prozessstart der App.

## Aufbau (`files/ubuntu/`)

| Ordner | Inhalt |
|---|---|
| `proot/` | `bin/proot`, `lib/libtalloc.so.2`, `lib/libandroid-shmem.so`, `libexec/proot/loader{,32}` aus Termux-Paketen |
| `rootfs/` | Ubuntu Base 24.04.x (cdimage.ubuntu.com), Marke `.cf-installed` |
| `tmp/` | `PROOT_TMP_DIR` |
| `proc/` | Ersatz für `/proc/stat` usw., falls Android sie nicht lesen lässt |

## Einrichtung (`UbuntuInstaller`)

1. PRoot-Pakete aus dem APT-Index: zuerst `scto.github.io/terminal-packages-codeforge`, sonst
   `packages-cf.termux.dev/apt/termux-main`; SHA-256 aus dem Index. `.deb` = ar → `data.tar.xz`, nur `…/files/usr/`.
   Die Termux-Binaries haben `RUNPATH /data/data/com.termux/…`; `LD_LIBRARY_PATH`, `PROOT_LOADER` und
   `PROOT_TMP_DIR` zeigen stattdessen auf `files/ubuntu/…`.
2. Neueste `ubuntu-base-24.04.x-base-<arch>.tar.gz` laut `SHA256SUMS` (arm64, armhf, amd64), Download mit Prozent,
   Geschwindigkeit und Restzeit, SHA-256 prüfen.
3. Entpacken in Kotlin (commons-compress): Symlinks per `Os.symlink`, Hardlinks als Kopie, Rechte, keine Geräte.
   Löschen nur mit `deleteTree` (folgt keinen Symlinks – `deleteRecursively()` würde z. B. nach `/sdcard` greifen).
4. `resolv.conf`, `hosts`, `apt.conf.d/99codeforge` (`APT::Sandbox::User "root"`), `profile.d/codeforge.sh`,
   `policy-rc.d`, `/tmp` 1777.
5. Probelauf (`echo cf-ok`), dann `apt-get install ca-certificates curl xz-utils unzip zip jq git file`.
6. `codeforge-env` nach `/usr/local/bin` (Platzhalter `@TERMUX_PREFIX@` → `/usr`).

## Prozesse

`TermuxEnvironment.launchSpec`/`shellScriptSpec` wickeln Befehle bei aktivem Ubuntu in
`proot --kill-on-exit --link2symlink -0 --rootfs=… --cwd=… --bind=… /usr/bin/env -u LD_LIBRARY_PATH … <befehl>` ein
(`UbuntuEnvironment.launchSpec`). Eingebunden: `/dev`, `/proc`, `/sys`, `/storage`, `/sdcard`, `/system`, `/apex`
und der App-Ordner – Projektpfade sind innen und außen gleich. Das Termux-Home wird zu `/root`.

Terminal: `UbuntuShellProvider` (registriert in `CodeForgeApplication`) liefert `TermuxSession.shellProvider`; die
Termux-Activity startet dann die Ubuntu-Shell und installiert kein Termux-Bootstrap.

## codeforge-env im Ubuntu-Modus

Erkennung über `/etc/os-release` (`ID=ubuntu`): `PREFIX=/usr`, SDK `/opt/android-sdk`, JDK
`/usr/lib/jvm/java-N-openjdk-<arch>` aus `openjdk-N-jdk-headless`, Gradle (services.gradle.org, SHA-256) und Kotlin
(JetBrains-Release) unter `/opt/codeforge`, sonst `apt-get install`. Build-/Platform-Tools, NDK und CMake kommen
unverändert aus dem Mirror – die Binaries sind statisch gelinkt und laufen in beiden Umgebungen.

Geprüft (Arbeitsumgebung, amd64): Ubuntu Base in PRoot, apt, `codeforge-env list`, `install gradle|kotlin|jdk;21`.

## Werkzeug-Prozesse (Phase B)

- `CfLinuxEnvironment` (termux-shared, Java) liest die Wahl (`files/.cfm-linux`) und den Marker
  `rootfs/.cf-installed`. `TermuxDevEnvironment` nutzt ihn: Prefix, JDK-Ordner (`java-N-openjdk-<arch>`), SDK-Root
  (`rootfs/opt/android-sdk`) und Plugin-PATH sind im Ubuntu-Modus Host-Pfade im Rootfs. `TermuxEnvironment.prefix`,
  `bashPath`, `termuxAapt2`, `kotlinHome` folgen.
- Weil `files/` in PRoot unter demselben Pfad eingebunden ist, sind diese Pfade außen (Dateiprüfungen) und innen
  (Prozesse) gültig. Gradle liegt in Ubuntu unter `/opt/codeforge/gradle`; `codeforge-env` legt zusätzlich den
  relativen Link `/usr/opt/gradle` an, damit `LocalGradle.installedHome(prefix)` ihn findet.
- `LinuxProcess` (core:domain) ist der zentrale Prozessstart: `LinuxProcess.builder(command, env, dir)`. Die App
  registriert `UbuntuProcessWrapper` (terminal-engine); solange Ubuntu aktiv ist, wird jeder Start in PRoot
  eingewickelt (`UbuntuEnvironment.wrap`): Programme im Rootfs werden zu Gast-Pfaden, `$PREFIX/bin/x` zu
  `/usr/bin/x`, die Umgebung der Aufrufer geht ohne `LD_*`, `PROOT_*`, `PREFIX` in den Gast. `/system/…` und
  `/apex/…` laufen immer direkt. `LinuxProcess.which` sucht Programme zusätzlich in den Linux-Verzeichnissen des
  Rootfs.
- Angebunden: Gradle-Builds, Signierung, Sprachserver, ProcessExecutor (Formatter u. a.), Plugin-Werkzeuge,
  Compose-Vorschau (Daemon, kotlinc, d8, Warmup), Debug-Adapter, MCP-Server, alle `TermuxEnvironment.launchSpec`-Aufrufer.
- Plugin-Downloads (`opt/plugin-deps`) bleiben im Termux-Prefix und werden in beiden Umgebungen genutzt.
- Umschalten: Einstellungen → Terminal → Linux-Umgebung (Termux/Ubuntu, Ubuntu installieren).

## Offen

- `PreviewGlibc` (glibc-Laufzeit der Vorschau unter Termux) ist in Ubuntu überflüssig, wird aber noch geladen.
- x2c-Prüfer (`ProcessX2cBuildChecker`) startet `gradlew` noch direkt.
- APT-Repo `terminal-packages-codeforge`: `proot`, `libtalloc`, `libandroid-shmem` sind noch nicht enthalten; der
  Installer fällt auf `packages-cf.termux.dev` zurück. Aufnahme in `build_codeforge_repo.sh` (Paketliste) beim
  nächsten Repo-Build.
