# Aktueller Stand

**Version:** 3.15.36 (`versionCode 31536`) · **Stand:** 2026-12-27 · **Gradle-Module:** ~130 (1 `app`, 9 `core`,
26 `feature`, 31 `libs`, Plugins) · **Kotlin-Dateien:** ~2 240 · **Texte:** ~3 900 je Sprache (en, de, da, fr, it,
zh) · **Plugin-API:** 11

> ✅ **Build:** Die CI baut bei jedem Push die Debug-APK und prüft Regex, detekt, Plugin-API, Kern-Tests, R8-Regeln
> und das Plugin-SDK; die Website (MkDocs + Dokka) entsteht bei Änderungen an `docs/`.
> ⚠️ **Gerätetests** macht der Inhaber; offene Fälle in [geraetetest-checkliste.md](geraetetest-checkliste.md).
> 🎨 **Design:** UI3 (Figma-UI3-Struktur, CodeForge-Farben) in App, Terminal und Web – Stand je Modul im
> [UI3-Inventar](../design/UI3-INVENTAR.md).

Legende: ✅ umgesetzt · 🧪 zusätzlich mit Tests abgedeckt · 🟡 teilweise · ⬜ offen

## Plattform und Build

| Bereich | Stand | Doku |
|---|---|---|
| Multi-Modul, Versionskatalog, Gradle 9.9.4, AGP 9.5.3, Kotlin 2.2.21, Convention-Plugins | ✅ | [build-logic.md](build-logic.md), [module-graph.md](module-graph.md) |
| detekt mit Baselines je Modul, Binary-Compatibility-Validator für die Plugin-API | ✅ | [build-logic.md](build-logic.md) |
| Zentrale Texte `:core:resources` (6 Sprachen) | ✅ 🧪 | [strings-und-ressourcen.md](strings-und-ressourcen.md) |
| UI3-Designsystem `:libs:ui3-kit`, Dichte Kompakt/Standard, Edge-to-Edge, adaptive Layouts | ✅ | [UI3-Designsystem](../design/UI3-DESIGNSYSTEM.md), [adaptive-layouts.md](adaptive-layouts.md) |
| Bootstrap- und APT-Pipeline (`tools/apt/`, `scto/terminal-packages-codeforge`), Toolchain-Spiegel `codeforge-tools` | ✅ | [Pipeline](../infra/pipeline-anleitung.md) |
| Release-Ablauf (Bump-Workflow, signierte Release-APK, `update.json` mit Kanal für Vorabversionen) | ✅ | [ReleaseProcess.md](ReleaseProcess.md) |

## Terminal und Umgebung

| Bereich | Stand | Doku |
|---|---|---|
| Termux-Terminal (Sitzungs-Tabs, Extra-Tasten, folgt dem App-Theme) | ✅ | [termux-integration.md](termux-integration.md) |
| Ubuntu 24.04 per PRoot für Builds, Sprachserver, Vorschau und Plugins | ✅ | [ubuntu-proot.md](ubuntu-proot.md) |
| `codeforge-env` (JDK 17/21/25, SDK, NDK, CMake, große Pakete, Lizenzen), aapt2 für Gradle | ✅ | `libs/terminal-engine/BOOTSTRAP.md` |
| Onboarding mit Wahl der Umgebung, SDK-Manager, Paketmanager | ✅ | [Anwenderhandbuch](../user/Anwenderhandbuch.md) |

## Editor und Werkzeuge

| Bereich | Stand | Doku |
|---|---|---|
| Sora-Editor (Fork mit Code-Faltung) und xedit (Minimap, Sticky Scroll, Regenbogen-Klammern, Farbmuster, Zeilenabstand), TextMate + Tree-sitter | ✅ | [sprachserver.md](sprachserver.md) |
| Sprachserver: Vervollständigung, Hover, Diagnosen, Quick-Fixes, Umbenennen, Aufrufhierarchie, Inlay-Hinweise, Semantic Tokens, Faltung, mehrere Server je Sprache | ✅ 🧪 | [sprachserver.md](sprachserver.md) |
| Konfiguration `settings.json`, `lsp.json` (auch Zed-Schreibweise), `workspace.json`, Workspaces `.cfm-workspace` | ✅ 🧪 | [konfigurationsdateien.md](konfigurationsdateien.md), [workspace-konzept.md](workspace-konzept.md) |
| VFS, inkrementeller Projektindex, Schnell öffnen, Suchen und Ersetzen | ✅ 🧪 | [vfs-und-projektindex.md](vfs-und-projektindex.md) |
| Git (JGit: Diff, Hunk-Staging, Commit, Push/Pull, Graph, Stash, Tags, Rebase, Cherry-Pick, Blame, Konflikt-Editor) | ✅ 🧪 | [Anwenderhandbuch](../user/Anwenderhandbuch.md) |
| Build-Panel (Ausgabe, Probleme, Logcat, Tests), APK installieren/starten, Signierung | ✅ | [APK](../apk/APK-Dokumentation.md), [Signing.md](Signing.md) |
| Debugger (JDWP, Haltepunkte, Variablen, Auswerten) | ✅ | [Anwenderhandbuch](../user/Anwenderhandbuch.md) |
| Compose-Vorschau, Layout-Designer, Module Maker, J2K, X2C | ✅ | [compose-vorschau.md](compose-vorschau.md), [layout-designer.md](layout-designer.md) |
| Asset Studio (Import als XML/SVG/PNG, Ebenen, Masken-Vorschau, Export ins Projekt/ZIP/Ordner) | ✅ 🧪 | [Anwenderhandbuch](../user/Anwenderhandbuch.md) |
| Theme-Builder (Material 3, Kontrast, AMOLED, Neutral-Variante, Export Compose/XML/JSON/MaterialKolor ins Projekt) | ✅ 🧪 | [Anwenderhandbuch](../user/Anwenderhandbuch.md) |
| KI-Assistent und Agent (mehrere Anbieter, MCP, Skills) | ✅ | [Agent.md](../user/Agent.md) |
| App-Updates mit Schalter für Vorabversionen (Beta) | ✅ 🧪 | [ReleaseProcess.md](ReleaseProcess.md) |

## Plugins und Store

| Bereich | Stand | Doku |
|---|---|---|
| Plugin-API 11 (deklarativ, Sandbox, App-Prozess; Werkbank-Beiträge, Plugin-Ansichten, `ide.ai`) | ✅ 🧪 | [Plugin-System](../plugins/plugin-system.md), [API-Referenz](../plugins/api-referenz.md) |
| Store in der App (Vollansicht, Seitenleiste) und Web-Store, Einreichung per Issue-Formular | ✅ | [Store](../store.md) |
| 62 Code-Plugins (u. a. Empfehlungen, Decompiler, SVG-Studio, Design-Studio, Composable Map, Git Graph, GitLens) | ✅ | `plugins/code/README.md` |
| Sprach-Suiten und Sprachserver-Plugins, eigene Rust-Server (AIDL, `.properties`, Logs, Smali) | ✅ 🧪 | `plugins/tools/README.md`, `plugins/lsp/README.md` |
| Vorlagen je Plugin-Art, Beispiele aus dem Leitfaden | ✅ | `plugins/templates/README.md`, `plugins/examples/README.md` |

## Offen

1. **Gerätetests** der neuen Oberflächen (Terminal, Design-Studio, SVG-Studio, Asset Studio) –
   [geraetetest-checkliste.md](geraetetest-checkliste.md).
2. **Plugin-SDK mit UI3-Bausteinen** für externe Entwickler (`plugin-ui-api` + `ui3-kit` im SDK).
3. **Suite-Manifeste** melden die Fähigkeit „Semantic Tokens“ noch nicht (kommt mit dem nächsten Suite-Neubau).
4. Play Store nicht möglich wegen `targetSdk = 28` (nötig für Termux-Binaries); Verteilung über GitHub/Sideload.

## Risiken

* `targetSdk = 28` ist Voraussetzung für die Termux-Binaries (W^X), schließt aber den Play Store aus.
* Code-Plugins im App-Prozess laufen mit den Rechten der App – nur aus vertrauenswürdiger Quelle installieren.
* Private Schlüssel (GPG für das APT-Repo, Release-Keystore) liegen nur in GitHub-Secrets, nie im Repo.
