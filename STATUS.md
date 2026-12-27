# 📊 Aktueller Status

**Version:** 3.15.34 (`versionCode 31534`) · **Stand:** 2026-12-06 · **Gradle-Module:** 78 · **Kotlin-Dateien:** ~1 550 · **Strings:** 3 158 (Englisch Standard, Deutsch `values-de`)

> ✅ **Build:** CI baut bei jedem Push die Debug-APK (Detekt, Unit-Tests) und die Doku-Website (MkDocs + Dokka).
> ⚠️ **Gerätetests** laufen durch den Inhaber; offene Fälle in `docs/dev/geraetetest-checkliste.md`.
> 🎨 **Design:** UI3 (Figma-UI3-Struktur, CodeForge-Farben) in App, Terminal und Web – Stand je Modul in
> `docs/design/UI3-INVENTAR.md`.

Legende: ✅ umgesetzt · 🧪 zusätzlich JVM-getestet · 🟡 teilweise · ⬜ offen

## ✅ Umgesetzt

### Plattform & Build
| Bereich | Status | Doku |
|---|---|---|
| Multi-Modul (78 Module: `app`, 9 `core`, 26 `feature`, 29 `libs`, Code-Plugins), Version-Catalog, Gradle 9.9.4, AGP 9.5.3, Kotlin 2.2.21 | ✅ | `docs/dev/build-logic.md`, `docs/dev/module-graph.md` |
| build-logic mit Convention-Plugins, Detekt, Binary-Compatibility-Validator für die Plugin-API | ✅ | `docs/dev/build-logic.md` |
| Zentrale Strings `:core:resources` (EN/DE), Prüfskript `scripts/check_string_locales.py` | ✅ 🧪 | `docs/dev/strings-und-ressourcen.md` |
| UI3-Designsystem `:libs:ui3-kit`, Dichte Kompakt/Standard, Edge-to-Edge, adaptive Layouts | ✅ | `docs/design/UI3-DESIGNSYSTEM.md` |
| Bootstrap- und APT-Pipeline (`scto/terminal-packages-codeforge`), Toolchain-Spiegel `codeforge-tools` | ✅ | `docs/infra/` |
| Release-Ablauf (Bump-Workflow, signierte Release-APK, `update.json`) | ✅ | `docs/dev/ReleaseProcess.md` |

### Terminal & Umgebung
| Bereich | Status | Doku |
|---|---|---|
| Termux-Terminal (Multi-Session, Sitzungs-Tabs, Extra-Tasten-Kacheln, folgt dem App-Theme), kompakter Compose-Fallback | ✅ | `docs/dev/termux-integration.md`, `docs/design/UI3-SCHRITT2.md` |
| `codeforge-env` (JDK 17/21/25, Android-SDK, NDK, CMake, große Pakete, Lizenzen), aapt2-Auflösung für Gradle-Builds | ✅ | `libs/terminal-engine/BOOTSTRAP.md` |
| Onboarding mit Auswahl der Entwicklungsumgebung, SDK-Manager mit Installationskette | ✅ | `docs/user/Anwenderhandbuch.md` |

### Editor & Werkzeuge
| Bereich | Status | Doku |
|---|---|---|
| Sora-Editor (Fork mit Code-Folding), TextMate + Tree-sitter, Tabs, Symbolleiste, Minimap, Sticky Scroll | ✅ | `docs/dev/editor-sora-bonsai.md` |
| Sprachserver (LSP: Vervollständigung, Hover, Diagnosen, Quick-Fixes, Umbenennen, Gliederung, mehrere Server je Sprache) | ✅ 🧪 | `docs/dev/sprachserver.md` |
| VFS und inkrementeller Projektindex, Schnell öffnen, Suche & Ersetzen | ✅ 🧪 | `docs/dev/vfs-und-projektindex.md` |
| Git (JGit: Diff, Commit, Push/Pull, Graph, Stash, Tags, Rebase, Cherry-Pick, Blame, Konflikt-Editor) | ✅ 🧪 | `docs/dev/editor-werkzeuge-git.md` |
| Build-Panel (Ausgabe, Probleme, Logcat, Tests), APK installieren/starten, Signierung mit Standard-Debug-Key | ✅ | `docs/apk/APK-Dokumentation.md`, `docs/dev/Signing.md` |
| Debugger (JDWP, Haltepunkte, Variablen, Auswerten) | ✅ | `docs/user/Anwenderhandbuch.md` |
| Compose-Vorschau, Layout-Designer, Asset Studio, Theme-Builder, Module Maker, J2K, X2C | ✅ | `docs/dev/compose-vorschau.md`, `docs/dev/layout-designer.md` |
| KI-Assistent und Agent (mehrere Anbieter) | ✅ | `docs/user/Agent.md` |

### Plugins & Store
| Bereich | Status | Doku |
|---|---|---|
| Plugin-API 6 (deklarativ, Sandbox, App-Prozess; Toolchains, Tree-sitter-Grammatiken, eingeordnete Einstellungen), Compose-Oberflächen, Signaturen | ✅ 🧪 | `docs/plugins/plugin-system.md` |
| Store in der App (Vollansicht, Seitenleiste) und Web-Store, Einreichung per Issue-Formular | ✅ | `store-site/README.md` |
| 11 mitgelieferte Code-Plugins, Vorlagen je Plugin-Art | ✅ | `plugins/code/README.md`, `plugins/templates/README.md` |
| Konfigurationsdateien `settings.json`, `lsp.json`, `workspace.json` | ✅ | `docs/dev/konfigurationsdateien.md` |

## ⬜ Offen

1. **Gerätetests** der neuen UI3-Oberflächen, besonders Terminal (Sitzungs-Tabs, Extra-Tasten, Hardware-Tastatur) –
   `docs/dev/geraetetest-checkliste.md`.
2. **Plugin-SDK mit UI3-Bausteinen** (API 6, Vorlage „Plugin · Code mit Oberfläche“) – zurückgestellt, siehe
   `docs/design/UI3-MIGRATIONSPLAN.md`.
3. **Store-Publish** der geänderten Plugins (Sprachserver, Themes, Code-Plugins) – nur auf Auftrag.
4. Play Store nicht möglich wegen `targetSdk = 28` (nötig für Termux-Binaries); Verteilung über GitHub/Sideload.

## ⚠️ Risiken

* `targetSdk = 28` ist Voraussetzung für die Termux-Binaries (W^X), schließt aber den Play Store aus.
* Code-Plugins im App-Prozess laufen mit den Rechten der App – nur aus vertrauenswürdiger Quelle.
* Private Schlüssel (GPG für das APT-Repo, Release-Keystore) liegen nur in GitHub-Secrets, nie im Repo.
