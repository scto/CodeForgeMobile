# CodeForgeMobile – Arbeitsanweisungen für Claude

Android-IDE für das Smartphone (Kotlin, Jetpack Compose, Material 3, Hilt, Clean Architecture/MVI, Multi-Module).
Repo `scto/CodeForgeMobile`, Branch `main`. Antworten auf Deutsch, direkt, ohne Floskeln.

## Skills (`.claude/skills/`) – vor der Arbeit am jeweiligen Bereich laden

| Skill | Wann |
|---|---|
| `codeforge-architecture` | neue Features, Module, ViewModels, DI, Datenfluss |
| `codeforge-design-system` | Farben, Typografie, Abstände, Radien, Tokens, Theme |
| `codeforge-compose-ui` | Screens/Composables bauen oder umbauen, Mobil-Layout |
| `codeforge-build-quality` | Gradle, Detekt, Tests, Strings, CHANGELOG, Commit/Push |
| `codeforge-plugins-store` | Plugin-API, Plugin-Verwaltung, Store-App und Web-Store |
| `codeforge-terminal-sdk` | Terminal, `codeforge-env`, SDK-Manager, Kataloge, APT |
| `codeforge-editor-lsp` | Sora-Editor, Sprachserver, settings/lsp/workspace.json |
| `codeforge-release` | Version, Release-Build, update.json, Store-Publish |
| `codeforge-workspace-shell` | Arbeitsbereich: Rail, Panels, Editor-Tabs, unteres Panel |
| `codeforge-sidebar-tools` | Dateien, Suche, Agent, Git, Module, Layouts, Asset Studio, Plugins |
| `codeforge-terminal-ui` | Terminal-Hülle (Termux/XML), Extra-Tasten, XML-Theme (Schritt 2) |
| `codeforge-plugin-ui` | Plugin-Oberflächen, Plugin-SDK, Leitfaden für externe Entwickler |
| `codeforge-ui3-migration` | Ablauf und Prüfliste für jede Umstellung auf UI3 |
| `rust-aidl-lsp` | AIDL-Language-Server in Rust (tower-lsp-server, logos/rowan, Binder-Regeln, Smoke-Test) |
| `rust-properties-lsp` | .properties-Language-Server in Rust (Java-Properties-Semantik, Gradle/AGP-Profile, Smoke-Test) |
| `rust-log-lsp` | Log-Language-Server in Rust (Logcat, Stacktraces, Tombstones, Build-Logs; Zeilen-Index, Perf- und Smoke-Test) |
| `rust-smali-lsp` | Smali-Language-Server in Rust (Dalvik-Registermodell, Formatgrenzen, Labels, Navigation, Smoke-Test) |
| `kmp-libraries` | KMP-/Kotlin-Abhängigkeiten über klibs.io auswählen und prüfen (siehe `AGENTS.md`) |

## Design

Figma-UI3-Struktur mit CodeForge-Farben. Referenz `docs/design/UI3-DESIGNSYSTEM.md`, Plan
`docs/design/UI3-MIGRATIONSPLAN.md`, Stand `docs/design/UI3-INVENTAR.md`. Neue Oberflächen nur mit `:libs:ui3-kit`.

## Immer gültig

- Jede Änderung committen und pushen (`git pull --rebase -q --autostash origin main` vorher).
  Commit-Footer: `Co-Authored-By: …` und `Claude-Session: …` laut Session-Hinweis.
- CHANGELOG-Eintrag unter `[Unreleased]` (DE / EN).
- Releases, Version-Bumps und Store-Publish nur auf ausdrücklichen Auftrag.
- Kein GitHub-Release erstellen/ändern/löschen, keine Umgehung abgelehnter Pushes/Dispatches.
- Keine Secrets oder privaten Schlüssel ins Repo.
