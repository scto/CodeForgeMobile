# Plugin-API (aktuell API 11) – CodeForge Mobile vollständig ansteuern

> API 6 ändert die Code-API nicht; sie ergänzt nur das Manifest (Toolchains, Tree-sitter-Grammatiken, Einstellungen,
> Befehle). Siehe [Plugin-System](plugin-system.md#api-versionen) und [Manifest-Referenz](manifest-referenz.md).
>
> API 7 (App 3.14) ergänzt Zeilenhinweise im Editor: [Abschnitt 5a](#5a-zeilenhinweise-api-7).
>
> API 8 (App 3.15) ergänzt Textfärbungen und „Projekt öffnen“: [Abschnitt 5b](#5b-textfärbungen-und-projekt-öffnen-api-8).
>
> API 9 ergänzt die Werkbank aus Beiträgen ([5c](#5c-werkbank-aus-beiträgen-api-9-entwurf)), API 10 Orte für
> Seitenleisten-Ansichten ([5d](#5d-orte-für-seitenleisten-ansichten-api-10)), API 11 die KI der App
> ([4.9](#49-ki-der-app-ideai-api-11)).

Stand: 2026-12-27 · aktuelle Version: API 11 (App 3.15.34)

API 5 erweitert die bestehende Plugin-API (1–4) um Zugriff auf die ganze IDE:
- Befehle, Ereignisbus und App-Einstellungen
- Editor, Projektdateien, Git, Navigation und Statusleiste
- eigene Oberflächen in Compose: Werkzeugfenster, Bildschirme, Einstellungsseiten

Vorbild sind die Plugin-Schnittstellen von IntelliJ, CodeAssist (`plugins/`, GPL-3.0) und der VS-Code-API. Alles
Bisherige bleibt gültig, API 5 kommt nur dazu.

## 1. Vertrauensstufen

| Stufe | Wie installiert | Läuft | Darf |
|---|---|---|---|
| Deklarativ | Store oder Sideload | – (nur Dateien) | Themes, Grammatiken, Snippets, LSP, Formatierer, Werkzeuge |
| Sandbox-Code | Store (`"sandbox": true`) | isolierter Prozess | Editor-Beiträge (Aktionen, Vervollständigung, Hover …) |
| Code im App-Prozess | **nur Sideload**, Bestätigung beim Installieren | App-Prozess | alles aus API 1–5 je nach Berechtigung, **inkl. Compose-Oberflächen** |

Die volle API 5 gibt es nur in der dritten Stufe. Dort laufen Plugins mit den Rechten der App, deshalb nur
aus vertrauenswürdiger Quelle. Die Plugin-Ansicht zeigt dazu die Signatur (`signer`) und alle Berechtigungen an. Die
Sandbox erhält einen Teil von API 5 (Befehle, Ereignisse, Statusleiste), siehe Abschnitt 6.1.

## 2. Einstieg

```kotlin
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()                 // API 5
        ide.commands.register("hello", "Hallo sagen", IdeCommandHandler { args ->
            ide.statusBar.set("greeting", "Hallo ${args["name"] ?: "Welt"}")
            null
        })
        ide.events.subscribe("file.saved") { e -> context.logger("main").info("gespeichert: ${e.payload["path"]}") }
    }
    override fun onUnload() = Unit              // Befehle, Abos, Statuseinträge räumt der Host selbst ab
}
```

`plugin.json`:

```json
{
  "id": "com.example.hello", "name": "Hello", "version": "1.0.0", "apiVersion": 5,
  "entryPointClass": "com.example.hello.MyPlugin",
  "permissions": ["commands", "commands.execute", "events", "ui"]
}
```

## 3. Berechtigungen (neu in API 5)

| Berechtigung | Erlaubt |
|---|---|
| `commands.execute` | Befehle der IDE und anderer Plugins auflisten und ausführen |
| `events` | Ereignisbus abonnieren, eigene Ereignisse `plugin.<id>.*` veröffentlichen |
| `settings.read` / `settings.write` | freigegebene App-Einstellungen lesen / ändern |
| `files.read` / `files.write` | Dateien des geöffneten Projekts lesen / ändern (nie außerhalb des Projekts) |
| `git.read` / `git.write` | Status, Diff, Branches / stagen, committen, Branch wechseln |

Weiterhin gelten:
- `commands`: eigene Befehle anmelden
- `editor`: Editor lesen und ändern
- `ui`: Navigation, Statusleiste, Compose-Oberflächen
- `menus`, `shell`, `lsp`, `build`, `project`, `notifications` aus API 2–4

## 4. Bereiche von `context.ide()`

### 4.1 Befehle (`ide.commands`)
- `list()`: alle Befehle mit ID, Titel, Kategorie und Argumentbeschreibung
- `execute(id, args)`: führt einen Befehl aus, liefert das Ergebnis als Text
- `register(id, title, handler, category)`: meldet einen Befehl als `<pluginId>.<id>` an

IDE-Befehle beginnen mit `cfm.`. Sie stehen auch in der Befehlspalette des Editors unter „Befehle“; dort läuft ein
Befehl mit `path` = aktive Datei.

| ID | Argumente | Wirkung |
|---|---|---|
| `cfm.editor.save` / `cfm.editor.saveAll` | `path` | speichern |
| `cfm.editor.open` | `path`, `line`, `column` | Datei öffnen |
| `cfm.editor.close` | `path` | Datei schließen |
| `cfm.editor.format` | – | aktive Datei formatieren |
| `cfm.editor.insert` | `text` | Text an Cursor/Auswahl einfügen |
| `cfm.file.new` | `path`, `text` | Datei anlegen und öffnen |
| `cfm.git.stageAll` | – | alle Änderungen vormerken |
| `cfm.git.commit` | `message` | vorgemerkte Änderungen committen |
| `cfm.git.pull` / `cfm.git.push` | – | Pull / Push |
| `cfm.build.run` | `task` | Gradle-Aufgabe im Build-Panel |
| `cfm.terminal.run` | `command` | Terminal öffnen und Befehl ausführen |
| `cfm.settings.open` | `page` | Einstellungen (Seite) öffnen |
| `cfm.navigate.git` / `cfm.navigate.build` | – | Git- bzw. Build-Ansicht öffnen |
| `cfm.commands.list` | – | alle Befehle als Text |
| `<pluginId>.toolWindow.<id>` / `<pluginId>.screen.<id>` | – | Werkzeugfenster bzw. Bildschirm eines Plugins öffnen (automatisch) |

### 4.2 Ereignisbus (`ide.events`)

`subscribe(prefix, listener)` und `publish(name, payload)`. Themen in Punktschreibweise, Nutzdaten als Text:

| Thema | Nutzdaten |
|---|---|
| `file.opened`, `file.saved`, `file.closed`, `editor.activated` | `path` |
| `editor.diagnosticsChanged` | `path`, `errors`, `warnings` |
| `git.committed` | `repo`, `message` |
| `git.branchChanged` | `repo`, `branch` |
| `build.started` / `build.finished` | `task` (+ `success`) |
| `project.opened` / `project.closed` | `root` |
| `settings.changed` | `key` |
| `plugin.<id>.<name>` | frei (Plugin-zu-Plugin) |

### 4.3 App-Einstellungen (`ide.settings`)
- `keys()`: freigegebene Schlüssel mit Typ und Beschreibung
- `get(key)` / `set(key, value)`
- `onChange { key -> }`: meldet jede Änderung, auch durch den Nutzer

Freigegeben ist eine feste, geprüfte Tabelle, nicht das ganze Einstellungsobjekt:
- **Theme:** `theme.mode` (`system|light|dark`), `theme.colorScheme`, `theme.dynamicColor`, `theme.iconTheme`, `theme.density` (`compact|standard`)
- **Editor, Zahlen:** `editor.tabSize`, `editor.fontSize`, `editor.lineSpacingPercent`, `editor.rulerColumn`
- **Editor, Text:** `editor.fontFamily`
- **Editor, Schalter:** `editor.wordWrap`, `editor.showNonPrintable`, `editor.stickyScroll`, `editor.minimap`, `editor.rainbowBrackets`, `editor.hardTabs`, `editor.formatOnPaste`, `editor.formatOnSave.{kotlin,java,xml,json}`, `editor.lineNumbers`, `editor.codeFolding`, `editor.inlayHints`, `editor.indentGuides`, `editor.currentLineHighlight`, `editor.cursorBlink`, `editor.readOnlyDefault`, `editor.ligatures`, `editor.cursorAnimation`, `editor.pinLineNumbers`
- **Editor, Auswahl:** `editor.engine` (`sora|xedit`, xedit als Vorschau)
- **Sonstiges:** `terminal.fontSize`, `git.gutterMarkers`, `fileTree.showHidden`

Eigene Einstellungen eines Plugins gibt es seit API 3 (`contributes.settings` und `context.settings()`). Neu in API 5:
Jedes Plugin mit Einstellungen steht in der Einstellungsübersicht im Abschnitt **Plugin-Einstellungen**:
- Hat es eine eigene Seite (`PluginUiPoints.SETTINGS_PAGE`, Abschnitt 5), öffnet sich diese.
- Sonst führt der Eintrag zur Plugin-Ansicht mit den Einstellungen aus `contributes.settings`.
- Eine eigene Seite speichert die Werte aus `contributes.settings` mit `context.settings().set(key, value)`
  (`suspend`, `null` = Vorgabe; in der Sandbox nicht verfügbar).

### 4.4 Editor (`ide.editor`)

`snapshot()` liefert Pfad, Text, Cursor, Auswahl, ungespeichert und offene Dateien. Dazu kommen:
- `open(path, line, column)`
- `applyEdits(path, edits)` (rückgängig machbar)
- `select(start, end)`, `save(path)`, `close(path)`

Aufträge liefern `false`, wenn gerade kein Editor offen ist.

### 4.5 Dateien (`ide.files`)

`projectRoot()`, `list(dir)`, `exists`, `read`, `write`, `mkdirs`, `rename`, `delete`:
- Pfade sind absolut oder relativ zum Projekt; außerhalb des Projekts wird abgelehnt.
- Änderungen erscheinen sofort im Dateibaum und in offenen Editoren.
- Ungespeicherte Puffer werden vor dem Umbenennen gesichert.

### 4.6 Git (`ide.git`)

`status()` (Branch, ahead/behind, Änderungen, vorgemerkt), `diff(path, staged)`, `branches()`, `stage(paths)`,
`commit(message)` und `checkout(branch)`. Commit und Checkout melden die passenden Ereignisse.

### 4.7 Navigation (`ide.navigation`)

`navigate(target)` mit diesen Zielen:
- `Settings(page)`
- `Terminal(command)`
- `Git`
- `BuildPanel`
- `PluginScreen(pluginId, screenId)`
- `PluginToolWindow(pluginId, id)`

### 4.8 Statusleiste (`ide.statusBar`)

`set(id, text, tooltip, commandId, priority)` und `remove(id)`. Höchstens 5 Einträge je Plugin; Tippen führt den Befehl
aus.

### 4.9 KI der App (`ide.ai`, API 11)

Berechtigung `ai`. Nutzt den Anbieter, das Modell und den Schlüssel aus **Einstellungen → KI**; jede Anfrage zählt aufs
Tageslimit des Nutzers. Plugins sehen den Schlüssel nie.

```kotlin
val ai = context.ide().ai
if (!ai.isConfigured()) return "Bitte zuerst einen KI-Anbieter einrichten"
ai.stream("Erzeuge ein SVG-Icon: Wolke mit Blitz", system = "Antworte nur mit SVG").collect { teil -> append(teil) }
val ganz = ai.complete("Fasse zusammen: …")
```

Fehler (kein Anbieter, Tageslimit, Netz) kommen als Exception aus `stream`/`complete`. Auf Hosts vor API 11 wirft schon
der Zugriff auf `ide.ai` eine `UnsupportedOperationException`.

## 5. Oberflächen (`:libs:plugin-ui-api`, Compose)

Eigenes SDK-Modul, damit Plugins ohne Oberfläche kein Compose brauchen. Angemeldet wird mit
`context.register(PluginUiPoints.X, …)`; dafür ist die Berechtigung `ui` nötig.

| Andockstelle | Schnittstelle | Ort in der App |
|---|---|---|
| `PluginUiPoints.TOOL_WINDOW` | `PluginToolWindow { id; title; @Composable Content(scope, modifier) }` | Blatt von unten im Projekt; über die Befehlspalette oder `navigate(PluginToolWindow(...))` |
| `PluginUiPoints.SCREEN` | `PluginScreen { id; title; Content }` | Vollbild mit Kopfzeile; über die Palette oder `navigate(PluginScreen(...))` |
| `PluginUiPoints.SETTINGS_PAGE` | `PluginSettingsPage { title; summary; Content }` | Einstellungen → Plugin-Einstellungen |
| `PluginUiExtensionPoints.PANEL` (API 3) | `PluginPanel` | Bereich im Editor |
| `PluginUiExtensionPoints.PREVIEW` (API 4) | `PluginPreview` | Vorschau für Dateitypen |

`PluginUiScope` liefert die Plugin-ID und `close()`; alles Weitere holt sich die Oberfläche über das in `onLoad`
gemerkte `context.ide()`. Die Oberflächen verwenden das Material-3-Theme der App mit. Compose-Laufzeit und
-Compiler müssen zur App passen.

### 5.x Seitenleiste (`PluginUiPoints.SIDEBAR`, ab App 3.6.1)

Ein Plugin kann ein Symbol in die Leiste der Projekt-Seitenleiste setzen – neben Dateien, Git, Layouts, Themes.
Antippen zeigt die Ansicht des Plugins darunter (wie die Layout-Liste); für größere Arbeit öffnet sie einen eigenen
Bildschirm.

```kotlin
context.register(PluginUiPoints.SIDEBAR, object : PluginSidebarView {
    override val id = "strings"
    override val title = "Strings"            // kurz, steht unter dem Symbol
    override val icon = Icons.Filled.Translate // gefüllte Material-Symbole

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        // scope.projectRoot, scope.close() (Seitenleiste schließen), scope.openScreen("editor")
    }
})
```

Beispiel: `plugins/code/string-editor`. Plugins, die das nutzen, setzen `"minHostVersion": "3.6.1"`.

## 5a. Zeilenhinweise (API 7)

Hinweise am Ende einer Zeile, wie Error Lens oder die Blame-Zeile von GitLens. Anmelden mit der Berechtigung `editor`
und `"apiVersion": 7` (ältere Apps lehnen das Plugin dann ab, statt den Hinweis still zu übergehen):

```kotlin
context.register(
    PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
    LineAnnotationProvider { editor, diagnostics ->
        listOf(LineAnnotation(line = editor.cursorLine, text = "Hinweis", kind = LineAnnotation.KIND_MUTED))
    }
)
```

- Aufruf nach Änderungen am Text, an den Diagnosen und beim Wechsel der Cursorzeile (gebündelt nach 300 ms),
  Zeitlimit 1,5 s; Ausnahmen landen im Plugin-Protokoll.
- `kind`: `KIND_ERROR`, `KIND_WARNING`, `KIND_INFO`, `KIND_HINT`, `KIND_MUTED` (bestimmt die Farbe).
- Je Plugin und Zeile zählt ein Hinweis; der Text wird auf die erste Zeile und 160 Zeichen gekürzt. Hinweise mehrerer
  Plugins in derselben Zeile stehen hintereinander.
- Beispiele: `plugins/code/error-lens` (Diagnosen) und `plugins/code/git-blame` (Prozess mit `git`).

## 5b. Textfärbungen und Projekt öffnen (API 8)

Farbig hinterlegte Textbereiche wie bei Better Comments, TODO Highlight, Rainbow Brackets, Indent Rainbow oder
Blockman. Berechtigung `editor`, `"apiVersion": 8`, `"minHostVersion": "3.15.0"`:

```kotlin
context.register(
    PluginAnnotationPoints.TEXT_DECORATION_PROVIDER,
    TextDecorationProvider { editor ->
        val i = editor.text.indexOf("TODO")
        if (i < 0) emptyList() else listOf(TextDecoration(i, i + 4, background = 0x66FFBD2A, border = 0xFFFFBD2A.toInt()))
    }
)
```

- `start`/`end` sind Zeichen-Offsets im Editortext (`end` exklusiv), auch über mehrere Zeilen. `background` und
  `border` sind ARGB (`0` = keine). Halbtransparente Hintergründe (Alpha `0x20`–`0x50`) wirken in hellen und dunklen
  Themes; mehrere Bereiche an derselben Stelle überlagern sich.
- Die **Schriftfarbe** lässt sich nicht ändern (bleibt beim TextMate-Theme); auch Unterstreichen/Durchstreichen gibt es
  nicht.
- Aufruf wie bei Zeilenhinweisen: nach Text- und Cursoränderungen gebündelt (300 ms), Zeitlimit 1,5 s, höchstens
  5 000 Bereiche je Plugin; ungültige Bereiche werden verworfen. Schnell halten (kein Parser je Aufruf).
- Beispiele: `plugins/code/better-comments`, `todo-highlight`, `rainbow-brackets`, `indent-rainbow`, `blockman`.

Projekt wechseln: `ide.navigation.navigate(IdeNavTarget.OpenProject("/pfad/zum/projekt"))` öffnet den Ordner wie aus
der Projektliste (nicht vorhandene Ordner werden ignoriert). Beispiel: `plugins/code/project-manager`.

## 5c. Werkbank aus Beiträgen (API 9, Entwurf)

`libs/plugin-api/.../WorkbenchSpi.kt` legt fest, wie Befehle, Aktionen, Ansichten, Editoren, Themes und Layouts
künftig als Beiträge angemeldet werden (`context.register(WorkbenchPoints.COMMAND, …)`). Die App liest diese
Andockstellen schon für Befehle (`COMMAND`, mit `isAvailable` in der Palette), Aktionen in den Kontextmenüs von
Editor und Dateibaum sowie der Editor-Leiste (`ACTION`), Ereignisse (`EVENTS`), Farbschemata (`THEME`),
Layout-Vorlagen (`LAYOUT`) und Ansichten (`VIEW`: `RAIL` zeigt die `PluginSidebarView` mit der ID `contentId`,
`BOTTOM_PANEL` das `PluginToolWindow` mit der ID `contentId` als Reiter im unteren Panel). Editoren folgen. Beispiel: `docs/plugins/beispiel-werkbank/`. Namen und Felder können sich bis zur
Freigabe von API 9 ändern. Plan:
`docs/dev/plugin-basis-refactoring-plan.md`.

| Andockstelle | Typ | Berechtigung |
|---|---|---|
| `WorkbenchPoints.COMMAND` | `CommandContribution` | `commands` |
| `WorkbenchPoints.ACTION` | `ActionContribution` | `menus` |
| `WorkbenchPoints.VIEW` | `ViewContribution` | `ui` |
| `WorkbenchPoints.EDITOR` | `EditorProvider` | `editor` |
| `WorkbenchPoints.THEME` | `ThemeContribution` | – |
| `WorkbenchPoints.LAYOUT` | `LayoutContribution` | – |
| `WorkbenchPoints.EVENTS` | `WorkbenchEventListener` | `project-events` |

**Plugin-Editoren (API 9):** Ein `EditorProvider` mit `contentId` verweist auf eine `PluginEditorView`
(`PluginUiPoints.EDITOR_VIEW`, Plugin-UI-SDK) desselben Plugins; sie bekommt einen `PluginEditorScope` mit `path` und
der `EditorSession` aus `open`. Mit Vorrang (`priority`) ≥ 2 öffnet die App passende Dateien direkt im Plugin-Editor,
mit 1 erscheint er unter „Öffnen mit …“ im Kontextmenü des Dateibaums (neben Sora und xedit). Beispiel: Hex-Editor
(`plugins/code/hex-editor/…/HexEditorProvider.kt`).

`ThemeContribution` trägt ab API 9 neben `colors` optional `typography` (`ThemeTypography`: `fontScale`,
`fontFamily`, `headingWeight`) und `shapes` (`ThemeShapes`: Radien in dp je Material-3-Stufe) – dieselben Regeln wie
bei Farbschema-Dateien (`manifest-referenz.md`, Abschnitt `colorThemes`).


## 5d. Orte für Seitenleisten-Ansichten (API 10)

Seitenleisten-Ansichten (`PluginUiPoints.SIDEBAR`) bekommen standardmäßig **kein eigenes Rail-Symbol** mehr, sondern
eine Kachel im Panel „Werkzeuge“; Nutzer können bis zu drei Einträge an die Rail anheften. Mit `contributes.views`
legt ein Plugin fest, wohin seine Ansicht gehört und wann sie sichtbar ist:

```json
"contributes": {
  "views": [
    { "id": "git-graph", "container": "git" },
    { "id": "composables", "container": "files", "when": "gradleProject" }
  ]
}
```

| `container` | Ort |
|---|---|
| `files` | Reiter im Panel „Dateien“ |
| `search` | Reiter im Panel „Suche“ |
| `git` | Reiter im Git-Panel |
| `rail` | eigenes Symbol in der Rail (zählt nicht zu den angehefteten) |
| `tools` (Standard) | Kachel im Panel „Werkzeuge“ |

`id` ist die ID der `PluginSidebarView`. `when` nutzt die Syntax der Menüs (`!`, `&&`, `||`, `==`, `!=`, `=~`) mit
den Schlüsseln `projectOpen`, `gitRepository`, `gradleProject`, `flutterProject`, `nodeProject`, `rustProject`,
`pythonProject` und `projectHas:<pfad>` (Datei oder Ordner relativ zum Projekt). Ältere App-Versionen ignorieren
`views`; die Ansicht erscheint dort wie bisher in der Rail. Plan und Hintergrund: `docs/design/UI-AUFRAEUMEN.md`.

## 6. Menüs, Tastenkürzel, Bedingungen (`plugin.json` → `contributes`)

Neben `hostServices.registerMenuItem` (Code) gibt es die deklarative Form. Sie gilt für alle Stufen, auch für
deklarative und Sandbox-Plugins:

```json
"contributes": {
  "commands": [{ "id": "hello", "title": "Hallo sagen", "category": "Beispiel" }],
  "menus": {
    "editor/context": [{ "command": "hello", "when": "editorLangId == kotlin" }],
    "fileTree/context": [{ "command": "hello", "when": "resourceExtname == .md" }],
    "commandPalette": [{ "command": "hello", "when": "projectOpen" }]
  },
  "keybindings": [{ "command": "hello", "key": "ctrl+alt+h", "when": "editorHasSelection" }]
}
```

- Befehls-IDs ohne Punkt werden zu `<pluginId>.<id>` (der Befehl, den das Plugin mit `ide.commands.register`
  anmeldet). IDs mit Punkt (z. B. `cfm.git.commit`) bleiben unverändert, so lassen sich auch IDE-Befehle einhängen.
- `editor/context` erscheint im Editor-Menü (Werkzeugleiste), `fileTree/context` im Kontextmenü des Dateibaums (der
  Befehl bekommt `path` als Argument). `commandPalette` mit `when` blendet den Befehl in der Palette aus, solange die
  Bedingung nicht gilt.
- Tastenkürzel: `ctrl`, `alt`, `shift`, `meta` plus Taste, z. B. `ctrl+shift+k`. Ungültige Kürzel lehnt die
  Installation ab. Bei Konflikten gewinnt das zuerst geladene Plugin.
- `when` ist eine Teilmenge der VS-Code-Syntax: `!`, `==`, `!=`, `=~` (regulärer Ausdruck), `&&`, `||`, Klammern.
  Schlüssel: `editorLangId`, `resourceExtname`, `resourceFilename`, `resourcePath`, `projectOpen`, `gitRepo`,
  `editorHasSelection`. Ungültige Ausdrücke lehnt die Installation ab.

### 6.1 API 5 in der Sandbox

Sandbox-Plugins mit `apiVersion` 5 bekommen über `context.ide()` einen eingeschränkten Teil der API:

| Bereich | in der Sandbox |
|---|---|
| `commands.register` | ✅ (Berechtigung `commands`) |
| `events.subscribe` / `publish` | ✅ (Berechtigung `events`) |
| `statusBar.set` / `remove` | ✅ (Berechtigung `ui`) |
| alles andere (`commands.execute`, Einstellungen, Editor, Dateien, Git, Navigation) | `PluginPermissionException` |

Technik: Der Sandbox-Prozess kann die App nicht selbst aufrufen. Was das Plugin anmeldet, landet in einer
Ausgangspost, die jede Antwort an die App mitnimmt; zusätzlich holt die App sie alle 3 Sekunden ab. Befehle und
Ereignisse ruft die App per Anfrage in der Sandbox auf. Die App prüft jede Meldung mit denselben Regeln wie bei
In-Process-Plugins, Berechtigungen über die Sandbox-Liste hinaus werden ignoriert.

### 6.2 Beispiele

- `plugins/code/session-stats` – Sandbox: Befehle, Menüs, Tastenkürzel, `when`, Ereignisse, Statusleiste,
  Einstellungen, Editor-Aktion. Im Store direkt installierbar.
- `plugins/code/ide-showcase` – App-Prozess: alle Bereiche von `context.ide()`, Werkzeugfenster (Projektbaum mit
  Git-Status), Bildschirm, eigene Einstellungsseite (`settings().set`, neu in API 5). Im Store als Sideload-Download.
- Projektvorlage „Plugin · Code (Sandbox)“ (ab Vorlagen-Version 1.2.0) mit Befehl, Menüs und Tastenkürzel.

## 7. Lebenszyklus und Grenzen
- Alles über `ide()` Angemeldete (Befehle, Abos, Einstellungs-Beobachter, Statuseinträge) wird beim Deaktivieren oder
  Entfernen automatisch entfernt.
- Befehle laufen mit Zeitlimit (2 Minuten); Ausnahmen kommen beim Aufrufer als Fehler an und stürzen die App nicht ab.
- Dateien bis 8 MB lesen, höchstens 1000 Textänderungen je Auftrag, Ereignis-Nutzdaten höchstens 50 Einträge.

## 8. Kompatibilität
- Plugins mit `apiVersion` 2–4 laufen unverändert.
- `context.ide()` wirft dort `PluginPermissionException`; in der Sandbox gilt Abschnitt 6.1.
- `PluginHostServices.registerCommand` und `addEventListener` (API 2) bleiben bestehen. Ihre Befehle und Ereignisse
  erscheinen zusätzlich im Befehlsverzeichnis bzw. auf dem Bus.

## 9. Umsetzungsstand

| Etappe | Inhalt | Stand |
|---|---|---|
| 1 | Befehlsverzeichnis, Ereignisbus, IDE-Befehle `cfm.*`, Befehle in der Palette | ✅ |
| 2 | App-Einstellungen (feste Tabelle), Abschnitt „Plugin-Einstellungen“ | ✅ |
| 3 | Editor, Dateien, Git, Navigation, Statusleiste | ✅ |
| 4 | Werkzeugfenster, Bildschirme, Einstellungsseiten (`PluginUiPoints`) | ✅ |
| 5 | `contributes.menus`/`keybindings`/`when`, Sandbox-Anbindung per IPC | ✅ |

Code: `core/domain/.../extension/ide/IdeHost.kt` (Verträge), `libs/plugin-api/.../IdeApi.kt` (SDK),
`libs/plugin-impl/.../ide/` (Host), `libs/plugin-ui-api/.../PluginWindows.kt` (Oberflächen),
`core/domain/.../extension/ide/IdeMenus.kt` (Menüs, `when`),
`libs/plugin-sandbox/.../SandboxIde.kt` + `libs/plugin-impl/.../ide/HostSandboxIdeSink.kt` (Sandbox),
`feature/editor/.../plugin/EditorIdeConnector.kt`, `app/.../PluginUiHost.kt`, `app/.../IdeNavigationViewModel.kt`.
