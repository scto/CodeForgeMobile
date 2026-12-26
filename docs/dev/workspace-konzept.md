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

## 7. Eigenständiges Workspace-Modell (Stand 2026-12-25)

CodeForgeMobile hat ein eigenes Workspace-Modell nach dem Vorbild von VS Code. Der VS-Code-Import (`settings.json`,
`.code-workspace`) bleibt nur als Umstiegshilfe.

### Zwei Arten von Workspaces

| Art | Öffnen | Workspace-Einstellungen | Weitere Ordner |
|---|---|---|---|
| Ordner | Startseite → Projekt, „Projekt importieren“, Assistent, Klonen | `<ordner>/.codeforge/workspace.json` | `workspace.json → folders` |
| Workspace-Datei | Startseite → „Neuer Workspace“ / „Workspace öffnen“, Palette „Workspace: Workspace-Datei öffnen“ | die Datei `*.cfm-workspace` selbst | `folders` der Datei (alle Ordner gleichrangig, der erste ist der Hauptordner) |

Workspace-Dateien liegen standardmäßig in `~/.codeforge/workspaces/`, können aber überall liegen (relative Ordner
beziehen sich auf den Ordner der Datei). Format: wie `workspace.json` (Abschnitte `editor`, `tools`, `lsp`,
`plugins`, `workbench`), dazu `folders`, `tasks` und `launch`.

```jsonc
{
  "folders": [{ "path": "../app" }, { "path": "../shared-lib", "name": "Gemeinsam" }],
  "editor": { "tabSize": 2 },
  "tasks": [{ "label": "Alles bauen", "type": "gradle", "task": "assemble", "group": "build" }],
  "launch": [{ "name": "App installieren", "type": "gradle", "task": ":app:installDebug", "preLaunchTask": "Alles bauen" }]
}
```

### Einstellungs-Ebenen

Benutzer (`~/.codeforge/settings.json`, `lsp.json`) < Workspace (Workspace-Datei bzw. `workspace.json` des Ordners)
< Ordner (`<wurzelordner>/.codeforge/workspace.json` bei einer Workspace-Datei, dazu verschachtelte
`.codeforge/workspace.json` in Unterordnern). Die grafische Konfiguration (Einstellungen → Konfiguration) hat die
Reiter Benutzer · Sprachserver · Workspace · Ordner; der Reiter „Ordner“ erscheint bei einer Workspace-Datei und
wählt den Wurzelordner über Chips.

### Workspace-Zustand

Offene Editoren, aktive Datei, geänderte Dateien und die Ansicht der Seitenleiste werden automatisch gespeichert und
beim Öffnen wiederhergestellt: bei einem Ordner in `<ordner>/.cfm/cfm.json`, bei einer Workspace-Datei im App-Speicher
`~/.codeforge/workspaceStorage/<hash>/cfm.json` (wie VS Code `workspaceStorage`), damit zwei Workspaces mit
demselben Hauptordner getrennt bleiben. Dateien aus weiteren Wurzelordnern stehen mit absolutem Pfad darin. Benannte
Zustände (Profile) speichert `.codeforge/profiles.json` (Menü am Projektnamen).

### Aufgaben und Start-Konfigurationen

`tasks`/`launch` der Workspace-Ebene und je Ordner `.codeforge/tasks.json` (`{ "tasks": [...] }`) bzw.
`.codeforge/launch.json` (`{ "configurations": [...] }`). `type`: `shell` (Terminal) oder `gradle` (Build-Panel).
Felder: `label`/`name`, `command`, `task`, `cwd`, `env`, `group` (`build`, `test` …), `preLaunchTask`. Platzhalter
`${workspaceFolder}`, `${primaryFolder}`, `${file}`. Befehle: „Aufgabe ausführen“, „Standard-Build-/Test-Aufgabe“,
„Aufgaben konfigurieren“, „Start-Konfiguration ausführen“, „Start-Konfigurationen bearbeiten“.

### Mehrere Ordner in allen Werkzeugen

- Dateibaum: weitere Ordner als eigene Wurzeln; Kontextmenü eines Ordners: „Terminal hier öffnen“, „Ordner zum
  Workspace hinzufügen“ bzw. „Ordner aus dem Workspace entfernen“.
- Suche: durchsucht und ersetzt in allen Ordnern (Treffer weiterer Ordner unter „<Ordnername>/…“); mit Modul- oder
  Art-Filter nur der Hauptordner.
- Git: Auswahl-Chips für jedes Repository der Workspace-Ordner (wie die Quellcodeverwaltung in VS Code).
- Terminal: „Workspace: Terminal in Ordner öffnen“ (Palette, Dateibaum).
- Sprachserver: alle Ordner als `workspaceFolders`.

### Workspace-Vertrauen (eingeschränkter Modus)

Enthält ein Workspace Ausführbares (eigene `tools`, Sprachserver-`command`/`args`/`env`, `tasks`, `launch`), fragt
die App beim ersten Öffnen, ob sie ihm vertrauen soll. Ohne Vertrauen gelten diese Teile der Workspace- und
Ordner-Ebene nicht, Aufgaben und Start-Konfigurationen laufen nicht, und im Kopf steht „Eingeschränkt“ (antippen →
Entscheidung ändern). Palette: „Workspace: vertrauen“, „Workspace: eingeschränkter Modus“, „Vertrauensstatus
anzeigen“. Liste: `~/.codeforge/trusted-workspaces.json`. Wer Aufgaben selbst anlegt („Aufgaben konfigurieren“),
vertraut dem Workspace damit.

### Editor-Darstellung je Ordner

`editor`-Schlüssel der Ordner-Ebene (`fontSize`, `tabSize`, `wordWrap`, `hardTabs`, `minimap`, `stickyScroll`,
`lineNumbers`, `ligatures`, `codeFolding`, `indentGuides` …) gelten für Dateien des Ordners, ohne die App-Einstellungen
zu ändern (`FolderEditorOverrides`).

### Code

| Baustein | Ort |
|---|---|
| Modell, Dateiformat | `core/domain/.../workspace/WorkspaceSession.kt` (`WorkspaceSession`, `CfmWorkspaceFile`, `WorkspaceSessionRepository`) |
| Aufgaben/Start | `core/domain/.../workspace/WorkspaceTasks.kt`, Befehle `libs/plugin-impl/.../ide/TaskCommands.kt` |
| Sitzung | `libs/plugin-impl/.../WorkspaceSessionStore.kt` |
| Konfig-Ebenen | `IdeConfigStore` (`workspaceFile()`, `configFor`), Editor `feature/settings/.../config/` |
| Zustand | `core/data/.../WorkspaceRepositoryImpl.kt`, Seitenleiste `app/.../WorkspaceDrawer.kt` |
| Startseite | `feature/welcome/.../WelcomeWorkspaces.kt`, `WorkspaceDialogs.kt` |
| Befehle | `libs/plugin-impl/.../ide/WorkspaceCommands.kt` (`cfm.workspace.*`) |

## 8. Umsetzungsstand

| Ziel | Stand |
|---|---|
| Eigenständige Workspace-Datei mit gleichrangigen Ordnern | ✅ `*.cfm-workspace` |
| Startseite: anlegen, öffnen, zuletzt, umbenennen, kopieren, löschen | ✅ |
| Ordner hinzufügen/entfernen, „Speichern unter“ | ✅ Palette `cfm.workspace.folder.add|remove|list`, `cfm.workspace.saveAs` |
| Einstellungs-Ebenen Benutzer/Workspace/Ordner mit Oberfläche | ✅ |
| Workspace-Zustand automatisch | ✅ offene Editoren, aktive Datei, Seitenleiste |
| Profile | ✅ Menü am Projektnamen |
| Aufgaben und Start-Konfigurationen | ✅ |
| Empfehlungen `.codeforge/extensions.json` | ✅ (vorher) |
| VS-Code-Import | ✅ optional (`cfm.config.importVsCode`, `cfm.workspace.importVsCode`) |
| Workspace-Vertrauen (Restricted Mode) | ✅ |
| Suche, Git, Terminal über alle Ordner | ✅ |
| Ordner im Dateibaum verwalten | ✅ |
| Editor-Darstellung je Ordner | ✅ |
