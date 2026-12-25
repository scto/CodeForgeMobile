# Workspace-Konzept: Referenz VS Code, Helix, Zed und CodeForgeMobile

Stand: 2026-12-19. Zweck: Vergleich der Begriffe, damit der Workspace-Umbau in CodeForgeMobile auf einer klaren
Vorlage aufbaut. Verifiziert sind die VS-Code-Angaben zum Marktplatz-Manifest; Helix- und Zed-Angaben beschreiben das
übliche Verhalten und sollten vor der Umsetzung gegen die offizielle Dokumentation geprüft werden.

## 1. Was ein „Workspace“ ist

Ein Workspace ist die Arbeitseinheit eines Editors: die offenen Ordner (Projektwurzeln), die Dateien, die Konfiguration
und die Werkzeuge, die für genau diese Arbeit gelten. Die Editoren unterscheiden drei Ebenen:

| Ebene | Gilt für | Beispiel |
|---|---|---|
| Benutzer (global) | alle Projekte | Theme, Schriftgröße, Standard-Formatierer |
| Workspace / Projekt | nur ein Projekt | Einrückung, Sprachserver-Pfad, Build-Aufgaben |
| Ordner (in Multi-Root) | ein Unterordner | abweichende Sprache in einem Teilprojekt |

Die spezifischere Ebene überschreibt die allgemeinere.

## 2. VS Code

- **Workspace**: ein Ordner, eine `.code-workspace`-Datei (mehrere Ordner) oder nur der geöffnete Ordner.
- **Einstellungen**: Benutzer-Einstellungen (global) und `.vscode/settings.json` (Workspace). Rangfolge: Standard <
  Benutzer < Workspace < Ordner.
- **Erweiterungen**: werden global oder pro Profil installiert, nicht pro Projekt. `.vscode/extensions.json` empfiehlt
  Erweiterungen für ein Projekt, installiert sie aber nicht.
- **Erweiterungs-Manifest** (`package.json` der Erweiterung): enthält `contributes` (Befehle, Einstellungen,
  Sprachen), `categories`, `keywords`, `description`.
- **Marktplatz-Einordnung**: `categories` sind eine feste Liste aus 17 Werten, z. B. Programming Languages, Snippets,
  Linters, Themes, Debuggers, Formatters, Keymaps, SCM Providers, Other, Extension Packs, Language Packs, Data
  Science, Machine Learning, Visualization, Notebooks, Education, Testing. `keywords` sind freie Schlagwörter, bis zu
  30 Stück; der Marktplatz zeigt sie als zusätzliche Tags.
- **Beschreibungen**: `description` im Manifest ist die Kurzbeschreibung und wird auch für die Textsuche in VS Code
  genutzt. Die ausführliche Seite im Marktplatz kommt aus der `README.md` der Erweiterung im Paket.

## 3. Helix

- **Kein Workspace-Objekt im engeren Sinn.** Die Projektwurzel wird aus Markern erkannt (z. B. `.git`, `.hg`,
  `.svn`, `.helix`, Sprach-Dateien wie `Cargo.toml`).
- **Konfiguration**: `config.toml` (global, unter dem Helix-Konfigurationsordner) und `languages.toml` für Sprachen,
  Sprachserver und Formatierer. Eine projektlokale Datei `.helix/languages.toml` überschreibt die globale.
- **Plugins**: Helix hat (Stand dieser Notiz) kein Erweiterungssystem wie VS Code. Funktionen kommen über die
  eingebauten Sprachserver-Anbindungen und Konfiguration.

## 4. Zed

- **Workspace** = die geöffneten Ordner eines Fensters. Projektlokale Einstellungen liegen in `.zed/settings.json`
  (und `.zed/tasks.json`), globale in der Benutzer-`settings.json`.
- **Erweiterungen** (Sprachen, Sprachserver, Themes, Befehle) werden global installiert. Sie liefern Metadaten im
  eigenen Manifest und können Einstellungs-Schemata mitbringen.
- **Rangfolge**: Standard < Benutzer < Projekt.

## 5. Zusammenhang der Dateien in CodeForgeMobile (Ist-Zustand)

CodeForgeMobile hat keine `plugins.json`. Die Plugin-Einstellungen liegen in `settings.json` unter `plugins.<id>`.

| Datei | Ort | Inhalt | Gilt für |
|---|---|---|---|
| `settings.json` | `~/.codeforge/` | Plugins (`plugins.<id>`), Werkzeug-Pfade, Editor | alle Projekte |
| `lsp.json` | `~/.codeforge/` | Sprachserver (Befehl, Argumente, Umgebung, Einstellungen) | alle Projekte |
| `workspace.json` | `<Projekt>/.codeforge/` | Projektweite Überschreibungen, `lsp`-Abschnitt, Plugin-Einstellungen | ein Projekt |

Rangfolge der Plugin-Einstellungen heute: Plugin-Seite < `settings.json` < `workspace.json`. Sprachserver-Auflösung:
Manifest < App-Einstellung < `lsp.json` < `workspace.json → lsp`.

Die Suite-Einträge (Sprach-Suiten) werden von `SuiteConfigSync` in alle drei Dateien eingetragen und beim
Deinstallieren wieder entfernt (siehe `docs/dev/konfigurationsdateien.md`).

### Lücken gegenüber VS Code, Helix und Zed

1. Es gibt keinen Begriff „Workspace-Profil“: Ein Projekt kann nicht als eigene Sammlung aus Werkzeugen, Layout und
   Einstellungen gespeichert und wieder geöffnet werden.
2. Projektverwaltung (Anlegen, Umbenennen, Löschen eines Workspace) ist nicht als eigener Vorgang modelliert.
3. Plugins sind global. Es gibt keine Empfehlungsliste pro Projekt, die beim Öffnen angeboten wird.

## 6. Ziel für CodeForgeMobile

- Workspace als eigene Entität mit Kennung, Name, Wurzelordnern und einem Verzeichnis `.codeforge/` im Projekt.
- Drei Ebenen wie in VS Code: global, Workspace, Ordner. Die Rangfolge bleibt wie heute.
- Erweiterungen bleiben global installiert. Ein Workspace aktiviert oder empfiehlt sie (`.codeforge/extensions.json`).
- Anlegen, Umbenennen, Duplizieren und Löschen eines Workspace als Aktionen mit Bestätigung.

## 7. Umsetzungsstand

| Ziel | Stand |
|---|---|
| Anlegen (Vorlage, Import, Klonen), Löschen mit Bestätigung | ✅ vorher schon vorhanden |
| Umbenennen und Duplizieren (Startbildschirm, ⋮ an der Projektkarte) | ✅ `feature/welcome/.../ProjectOperations.kt`; Duplizieren ohne `build`, `.gradle`, `.cxx`, `node_modules`; `safe.directory` wird für den neuen Pfad gesetzt |
| Empfehlungen `.codeforge/extensions.json` | ✅ `WorkspaceExtensions` (core:domain), Abschnitt „Empfohlen für dieses Projekt“ in der Plugins-Seitenleiste, Menüeintrag „Für dieses Projekt empfehlen“ |
| Workspace-Profil: Layout der Rail je Projekt | ✅ `workspace.json → workbench` (Reihenfolge, ausgeblendete Ansichten, Layout-Vorlage); global in `settings.json` |
| Workspace als eigene Entität mit gespeicherten offenen Editoren und aktiven Werkzeugen | ✅ Profile in `.codeforge/profiles.json` (`WorkspaceProfiles`, core:domain): offene Dateien, aktive Datei, Werkbank (Layout, Rail, ausgeblendete Ansichten). zusätzlich die sichtbare Ansicht der Seitenleiste (`activeView`, über `IdeNavigator.activeView`/`IdeNavTarget.SidebarView`). Befehle `cfm.workspace.profile.save|switch|delete|list` und Menü am Projektnamen im Kopf des Arbeitsbereichs (`WorkspaceProfileTitle`); der Wechsel speichert offene Dateien, schließt die übrigen, öffnet die des Profils und schreibt `workbench` in die `workspace.json` |
| Ordner-Ebene (Multi-Root) | ✅ `workspace.json → folders` (relativ oder absolut): weitere Wurzeln im Dateibaum und als `workspaceFolders` an die Sprachserver; Befehle `cfm.workspace.folder.add|remove|list`. Ordner-Einstellungen: `<ordner>/.codeforge/workspace.json` überschreibt für Dateien darin (`IdeConfigRepository.configFor`): Sprachserver-Auswahl, Werkzeugläufe (`tools.paths`/`tools.env` nach Arbeitsordner) und Inlay-Hinweise (`editor.inlayHints.*`); Befehl `cfm.workspace.folder.settings`. Editor-Darstellung (Schrift, Umbruch) bleibt global |
| VS-Code-`.code-workspace` übernehmen | ✅ `VsCodeWorkspace` (core:domain), Befehl `cfm.workspace.importVsCode`: `folders` → `folders`, `settings` → `editor`/`tools`/`lsp` der workspace.json (Sicherung `.bak`) |
