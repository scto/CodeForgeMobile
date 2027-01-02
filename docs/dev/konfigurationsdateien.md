# Konfigurationsdateien (settings.json wie in VS Code)

CodeForgeMobile liest Einstellungen wie VS Code aus **einer `settings.json` je Ebene**. Kommentare (`//`, `/* */`) und
abschließende Kommas sind erlaubt. Gespeicherte Änderungen wirken nach etwa zwei Sekunden, ohne Neustart.

| Ebene | Datei | VS Code |
|---|---|---|
| Benutzer | `~/.codeforge/settings.json` | User `settings.json` |
| Workspace | `<projekt>/.codeforge/settings.json` bzw. Workspace-Datei `*.cfm-workspace` (Abschnitt `settings` oder oberste Ebene) | `.vscode/settings.json` bzw. `.code-workspace` |
| Ordner | `<ordner>/.codeforge/settings.json` (für Dateien darin) | Ordner-Einstellungen im Multi-Root-Workspace |

Alle Ebenen kennen dieselben Abschnitte: `editor`, `plugins`, `tools`, `lsp` (Sprachserver), `workbench`, dazu auf
Workspace-Ebene `folders`. `~` ist das Home der Terminal-Umgebung (`/data/data/com.codeforge.app/files/home`).

**Übernahme der früheren Dateien:** Eine vorhandene `~/.codeforge/lsp.json` wird beim Start als Abschnitt `lsp` in die
Benutzer-`settings.json` übernommen (Kommentare und Suite-Blöcke bleiben), `<ordner>/.codeforge/workspace.json` wird zu
`<ordner>/.codeforge/settings.json` (oder hineingeführt, wenn es sie schon gibt). Die alten Dateien bleiben als
`*.migriert.bak` liegen.

**Befehlspalette** (Kategorie „Einstellungen“, wie „Preferences: …“ in VS Code):

| Befehl | ID |
|---|---|
| Einstellungen öffnen (grafisch: Benutzer, Workspace, Ordner) | `cfm.config.edit` |
| Einstellungen: Benutzereinstellungen öffnen (JSON) | `cfm.config.openSettings` |
| Einstellungen: Workspace-Einstellungen öffnen (JSON) | `cfm.config.openWorkspace` |
| Einstellungen: Ordner-Einstellungen öffnen (JSON) | `cfm.workspace.folder.settings` |
| Einstellungen: Sprachserver bearbeiten (settings.json → lsp) | `cfm.config.openLsp` |
| Einstellungen: neu laden / wirksame Werte anzeigen | `cfm.config.reload` / `cfm.config.show` |
| Einstellungen: VS-Code-settings.json übernehmen | `cfm.config.importVsCode` |

## Rangfolge

Vorgabe < Einstellungsseite (Plugin bzw. App) < Benutzer < Workspace < Ordner. Sprachserver: Manifest des Plugins <
Einstellungen der App (an/aus, JVM-Optionen) < `lsp` der Benutzer-, Workspace- und Ordner-`settings.json`.

## settings.json

```jsonc
{
  "plugins": {
    "com.codeforge.plugin.google-java-format.formatter": { "style": "aosp", "maxLineLength": 120 }
  },
  "tools": {
    "paths": { "java": "/data/data/com.codeforge.app/files/usr/lib/jvm/java-21-openjdk/bin/java" },
    "env": { "JAVA_HOME": "/data/data/com.codeforge.app/files/usr/lib/jvm/java-21-openjdk" },
    "path": ["/data/data/com.codeforge.app/files/usr/opt/flutter-3.47.8/bin"]
  },
  "editor": { "fontSize": 14, "tabSize": 4, "wordWrap": true, "formatOnSave": true }
}
```

- `plugins`: Schlüssel wie auf der Einstellungsseite des Plugins (`contributes.settings`); gelten auch für
  `${setting:…}` in Kommandos von Formatierern, Werkzeugen und Sprachservern.
- `tools.paths`: Programmname → Pfad; ersetzt das erste Element von Sprachserver- und Werkzeug-Kommandos.
- `tools.env`, `tools.path`: Umgebung bzw. PATH-Ordner für Sprachserver und Werkzeuge.
- `editor`: `fontSize`, `tabSize`, `fontFamily`, `wordWrap`, `lineNumbers`, `minimap`, `stickyScroll`, `formatOnSave`
  – werden beim Start und nach jedem Speichern in die Editor-Einstellungen der App übernommen (die Datei hat Vorrang).

### Inlay-Hinweise (`editor`)

Wie in Android Studio zeigt der Editor Typ- und Parameterhinweise des Sprachservers sowie Ressourcenwerte
(`@string/app_name` in XML, `R.string.app_name` in Kotlin/Java; Farben als Farbfeld). Je Art abschaltbar:

```jsonc
"editor": {
  "inlayHints.types": true,       // Typen (z. B. ": List<String>")
  "inlayHints.parameters": true,  // Parameternamen (z. B. "name:")
  "inlayHints.resources": true    // Werte von string, color, dimen, integer, bool aus res/values*
}
```

Antippen eines Hinweises zeigt Tooltip und Ziel (Antippen der Karte springt zur Definition); bringt der Hinweis
Änderungen mit, übernimmt „Einfügen“ sie. Ein Tipp auf einen Ressourcenverweis zeigt den Wert in allen Sprachen.
Server-Vorgaben: Kotlin (Typen, Parameter, Ketten an), Java/jdtls (Parameternamen bei Literalen); änderbar in
`lsp` der Benutzer- bzw. Workspace-settings.json.

## Sprachserver (`lsp`)

Abschnitt `lsp` einer settings.json (früher eigene `lsp.json`). Schlüssel = Server-ID (z. B. `rust-analyzer`, `jdtls`, `pyright`, `dart`, `clangd`) oder Plugin-ID.

```jsonc
// ~/.codeforge/settings.json
{
  "lsp": {
  "rust-analyzer": {
    "enabled": true,
    "command": ["rust-analyzer"],
    "args": [],
    "env": { "RUST_LOG": "error" },
    "initializationOptions": {},
    "settings": { "rust-analyzer": { "check": { "command": "clippy" } } }
  },
  "jdtls": { "settings": { "java": { "format": { "enabled": false } } } }
  }
}
```

- `settings` beantwortet `workspace/configuration` (Abschnitt `rust-analyzer.check` usw.) und wird nach dem Start
  per `workspace/didChangeConfiguration` gesendet.
- `initializationOptions` geht mit `initialize` an den Server.
- `enabled: false` startet den Server nicht.
- Zed-Schreibweise wird ebenfalls gelesen: `binary: { "path", "arguments", "env" }` und `initialization_options`.
  Beim Übernehmen einer früheren lsp.json im Zed-Format (`languages` + `lsp`) zählt nur ihr Abschnitt `lsp`.

### Beispiel: kmp-lsp (Kotlin/Java/Swift)

Die Zed-Vorlage des Autors (`docs/dev/kmp-lsp-zed-settings.json`) entspricht in CodeForge:

```jsonc
// ~/.codeforge/settings.json
{
  "lsp": { "kmp-lsp": {
    // "command" weglassen: das Plugin kennt den Pfad ($PREFIX/opt/plugin-deps/kmp-lsp/kmp-lsp).
    "args": ["--stdio"],                       // optional, stdio ist Standard
    "env": { "JDK_JAVA_OPTIONS": "-Xmx768m" },  // für den JAR-Indexer (Bibliotheken)
    "initializationOptions": {
      "indexingOptions": { "ignorePatterns": ["build/**"], "jarPaths": [] }
    }
  } }
}
```

```jsonc
// ~/.codeforge/settings.json – Zed "format_on_save": "off", Vervollständigung bei Eingabe mit Doku
{
  "plugins": { "com.codeforge.plugin.kotlin-suite": { "lspServer": "kmp-lsp" } },   // Zed "language_servers"
  "editor": { "formatOnSave": false, "inlayHints": true }
}
```

- `language_servers` aus Zed wählt in CodeForge die Einstellung „Kotlin-Sprachserver“ der Kotlin Suite.
- `formatOnSave` gilt in CodeForge für alle Sprachen zugleich (keine Werte je Sprache).
- Hervorhebung: `feature/editor/src/main/assets/textmate/grammars/kotlin.tmLanguage.json` und
  `…/treesitter/kotlin/highlights.scm` stammen vom Autor von kmp-lsp (Tree-sitter-Query an tree-sitter-kotlin 0.3.x
  der App angepasst: `"null"` statt `(null_literal)`).

#### Fähigkeiten von kmp-lsp (Build `termux-8`, Plugin 1.2.0 / Kotlin Suite 1.6.6)

Für die Fähigkeiten braucht es **keine Einträge** in der settings.json: kmp-lsp meldet sie beim Start, die
App nutzt alles, was gemeldet wird. Abschalten lässt sich jede Fähigkeit unter Einstellungen → Sprachserver →
kmp-lsp → Fähigkeiten (bzw. in den Einstellungen der Kotlin Suite), Inlay-Arten über `editor` → `inlayHints.*`.

| Fähigkeit | In der App |
|---|---|
| Inlay-Hinweise | Typen (`it`, Lambda-Parameter, `this`, `val`/`var` ohne Typ, Rückgabetyp bei `= …`) und Parameternamen `name:` vor Argumenten |
| Semantic Tokens | Färbung nach Bedeutung über Tree-sitter/TextMate (Schalter „Färbung nach Bedeutung“) |
| Call Hierarchy | Befehlspalette / Editor-Menü „Aufrufhierarchie“: Aufrufer und Aufgerufene |
| Typdefinition | „Zur Typdefinition“ (Befehlspalette, Editor-Menü) |
| Erweiterte Auswahl | Auswahl schrittweise vergrößern (`selectionRange`) |
| Code-Lens | „N references“ über Klassen, Funktionen und Properties; Antippen zeigt die Verweise |
| Dokument-Links | `http(s)://`-Adressen in Kommentaren und Strings |
| Quick-Fixes | „Implement members“, „Import …“, ungenutzte Importe entfernen, `@Suppress` für kmp-lsp-Warnungen (Deklaration oder Datei) |
| Datei verschieben | `package`-Zeile wird an den neuen Ordner angepasst (wenn sie vorher zum Ordner passte) |
| Formatierung | nur mit `KMP_LSP_KTFMT_JAR` (s. u.); sonst formatiert der ktfmt-Formatierer der Kotlin Suite |

Optionale Einstellungen:

```jsonc
// ~/.codeforge/settings.json
{
  "lsp": { "kmp-lsp": {
    "env": {
      "JDK_JAVA_OPTIONS": "-Xmx768m",
      // Formatieren über den Server statt über den Formatierer der Kotlin Suite (gleiches ktfmt):
      // "KMP_LSP_KTFMT_JAR": "/data/data/com.codeforge.app/files/usr/opt/plugin-deps/ktfmt/ktfmt.jar"
    },
    "initializationOptions": {
      "indexingOptions": {
        "ignorePatterns": ["build/**"],   // gitignore-Globs
        "jarPaths": [],                   // JARs/AARs ohne Gradle-Cache, z. B. "<WORKSPACE>/build/libs"
        "sourcePaths": []                 // eigene Quellen/Stubs (leer = ignoriert)
      }
    }
  }
}
```

**Speicher auf dem Telefon:** kmp-lsp liest die `*-sources.jar` aus dem Gradle-Cache (`GRADLE_USER_HOME` der App,
`~/.gradle`). Bei vielen Projekten kostet das viel RAM. Begrenzen lässt sich das mit `sourceJarPatterns` – diesen
Schlüssel liest kmp-lsp nur aus **`workspace.json` im Projektordner selbst** (nicht aus `.codeforge/settings.json`):

```json
{ "sourceJarPatterns": ["androidx.compose", "org.jetbrains.kotlinx"] }
```

Prüfen, was gefunden wird: Befehlspalette → „Kotlin: Quellwurzeln prüfen (kmp-lsp sources)“ (`kmp-lsp sources --root
<Projekt>`); entpacken für offline: „Kotlin: Bibliotheksquellen entpacken“ (`kmp-lsp extract-sources --gradle-home
"$GRADLE_USER_HOME"`, mit Probelauf). Terminal-Befehle von Plugins kennen dafür `${projectRoot}`.

**Umgebungsvariablen von kmp-lsp** (in `settings.json` → `lsp["kmp-lsp"].env`; ANDROID_HOME,
ANDROID_SDK_ROOT, JAVA_HOME, GRADLE_USER_HOME und HOME setzt die App selbst):

| Variable | Wirkung |
|---|---|
| `KMP_LSP_WORKSPACE_ROOT` | fester Projektordner statt `rootUri` |
| `KMP_LSP_MAX_FILES` | Obergrenze eager indexierter Dateien (Standard: alle) |
| `KMP_LSP_PARSE_WORKERS` | parallele Parser (Standard: halbe Kernzahl) – kleiner spart RAM |
| `KMP_LSP_LOG_FILE` | DEBUG-Protokoll in eine Datei |
| `KMP_LSP_KTFMT_JAR` | ktfmt für „Formatieren“ über kmp-lsp – die Kotlin Suite (ab 1.7.7) setzt ihn auf ihr ktfmt |
| `JDK_JAVA_OPTIONS` | JVM-Optionen des Bibliotheks-Indexers (kmp-jar-indexer) |

## Umgebung von Terminal und Skripten

Neben `ANDROID_HOME`, `ANDROID_SDK_ROOT`, `ANDROID_USER_HOME`, `GRADLE_USER_HOME`, `JAVA_HOME`, `SYSROOT` und
`PROJECTS` setzt die App **`CODEFORGE_PROJECT`** auf den Ordner des im Editor geöffneten Projekts (fehlt ohne Projekt).
Die erste Terminal-Sitzung und das kompakte Terminal starten dort; beim Schließen des Projekts entfällt die Variable
für neue Shells wieder.

## Workspace-Datei (`*.cfm-workspace`)

Eigener Workspace mit mehreren gleichrangigen Ordnern (Startseite → „Neuer Workspace“ / „Workspace öffnen“, Palette
„Workspace: speichern unter …“ / „Workspace-Datei öffnen“). Aufbau wie `.code-workspace` in VS Code: Einstellungen unter `settings` (oder wie bisher auf oberster Ebene), dazu `folders` (alle
Ordner, der erste ist der Hauptordner; relativ zur Datei), `tasks` und `launch`. Ist eine Workspace-Datei geöffnet,
ist sie die Workspace-Ebene, und `<wurzelordner>/.codeforge/settings.json` wird zur Ordner-Ebene. Vorgabeordner:
`~/.codeforge/workspaces/`. Ausführlich: `docs/dev/workspace-konzept.md` Abschnitt 7.

## Aufgaben und Start-Konfigurationen (`tasks.json`, `launch.json`)

```jsonc
// <ordner>/.codeforge/tasks.json
{ "tasks": [ { "label": "Debug-APK bauen", "type": "gradle", "task": ":app:assembleDebug", "group": "build" },
             { "label": "Lint", "type": "shell", "command": "./gradlew lint", "cwd": "${workspaceFolder}" } ] }
// <ordner>/.codeforge/launch.json
{ "configurations": [ { "name": "App installieren", "type": "gradle", "task": ":app:installDebug", "preLaunchTask": "Debug-APK bauen" } ] }
```

Dasselbe als `tasks`/`launch` direkt in der Workspace-Datei bzw. in der Workspace-`settings.json`. `gradle` läuft im Build-Panel des
Hauptordners, `shell` im Terminal. Palette: „Aufgabe ausführen“, „Standard-Build-Aufgabe“, „Standard-Test-Aufgabe“,
„Aufgaben konfigurieren“, „Start-Konfiguration ausführen“, „Start-Konfigurationen bearbeiten“.

## Workspace: Ordner, Ordner-Einstellungen, Profile

```jsonc
// <projekt>/.codeforge/settings.json
{
  "folders": ["../shared-lib", "/storage/emulated/0/Projekte/gemeinsam"]
}
```

- `folders`: weitere Wurzelordner (Multi-Root wie in VS Code). Sie stehen im Dateibaum unter dem Projekt und gehen
  als `workspaceFolders` an die Sprachserver. Palette: „Workspace: Ordner hinzufügen / entfernen / anzeigen“.
- Ordner-Einstellungen: `<ordner>/.codeforge/settings.json` innerhalb des Projekts gilt für Dateien in diesem Ordner
  und hat Vorrang vor der Projektdatei (die nähere gewinnt). Gleiche Abschnitte (`plugins`, `lsp`, `tools`, `editor`).
  Palette: „Workspace: Ordner-Einstellungen öffnen“ (legt die Datei mit Vorlage an). Wirkt auf Sprachserver,
  Werkzeugläufe (nach Arbeitsordner) und Inlay-Hinweise; die Editor-Darstellung bleibt global.
- VS Code: „Workspace: VS-Code-Workspace übernehmen“ liest eine `.code-workspace` (aktive Datei, Pfad oder erste im
  Projekt) und überträgt `folders` und `settings` in die Workspace-settings.json (vorher `.bak`).
- Profile: `<projekt>/.codeforge/profiles.json` speichert je Name offene Dateien, aktive Datei, Werkbank und die
  sichtbare Ansicht der Seitenleiste.
  Im Arbeitsbereich: Tipp auf den Projektnamen (▾). In der Palette: „Workspace: Profil speichern“ hält den aktuellen Stand fest, „Profil wechseln“ stellt ihn wieder her (offene
  Dateien werden vorher gespeichert), „Profil löschen“ und „Profile anzeigen“.

## workbench (Layout der Rail)

Abschnitt `workbench` in der Benutzer-`settings.json` oder der Workspace-`settings.json` (nur dieses Projekt). Nicht gesetzte Felder
erben von der globalen Datei; so kann ein Projekt z. B. nur die Reihenfolge ändern.

```jsonc
"workbench": {
  "layout": "com.example.layouts/minimal", // Layout-Vorlage eines Plugins (WorkbenchPoints.LAYOUT), optional
  "rail": ["files", "git", "search", "agent"],  // Reihenfolge; nicht genannte folgen in der Standardreihenfolge
  "hidden": ["assets", "layouts", "modules"]    // ausblenden
}
```

IDs der eingebauten Panels: `files`, `search`, `agent`, `git`, `modules`, `layouts`, `assets`, `plugins`.
Plugin-Ansichten: `<pluginId>/<ansichtsId>`. `files` und `plugins` lassen sich nicht ausblenden. Die Rail übernimmt
Änderungen nach dem Speichern (Neuladen nach etwa 2 s).

## extensions.json (Plugin-Empfehlungen)

`<projekt>/.codeforge/extensions.json` empfiehlt Plugins für ein Projekt – wie `.vscode/extensions.json`. Plugins
bleiben global installiert; die Datei installiert nichts.

```jsonc
{
  // Plugins, die dieses Projekt braucht
  "recommendations": ["com.codeforge.plugin.kotlin.lsp", "com.codeforge.plugin.gradle-tasks.tool"],
  // nicht anbieten, auch wenn ein Team-Mitglied sie empfiehlt
  "unwantedRecommendations": []
}
```

Die Plugins-Seitenleiste zeigt fehlende Empfehlungen unter „Empfohlen für dieses Projekt“ mit Installieren-Knopf.
Über ⋮ an einem installierten Plugin → „Für dieses Projekt empfehlen“ wird die ID eingetragen (Kommentare bleiben).

## VS Code übernehmen

Befehl „Konfiguration: VS-Code-settings.json übernehmen“. Quelle: die gerade offene `settings.json`, sonst
`.vscode/settings.json` im Projekt, sonst `Download/settings.json`. Sprachserver-Schlüssel (`rust-analyzer.*`,
`java.*`, `python.*`, `yaml.*`, `gopls`, `dart.*`, `clangd.*`, …) landen unter `lsp` derselben settings.json, Pfade (`java.jdt.ls.java.home`,
`dart.flutterSdkPath`, `rust-analyzer.server.path`, `clangd.path`) in `tools`, Editor-Werte in `editor`; alles andere
unverändert unter `vscode`. Die bisherigen Dateien werden als `.bak` gesichert.

## Werkzeugkatalog (`tool-catalog.json`)

Eingebaut in `libs/terminal-engine/src/main/assets/tool-catalog.json`, zur Laufzeit in `files/catalogs/tool-catalog.json`
(Abgleich mit `main` auf GitHub im Intervall des SDK-Katalogs; es gilt die neuere Fassung nach `updated`).

```json
{ "formatVersion": 1, "updated": "2026-12-25", "tools": [
  { "id": "ndk", "title": "Android NDK", "releases": [
    { "id": "ndk;r29", "version": "r29", "label": "r29", "channel": "stable", "recommended": true,
      "distros": ["termux", "ubuntu"], "abis": ["arm64-v8a", "armeabi-v7a"],
      "downloadBytes": { "aarch64": 162502068, "arm": 168024556 }, "installedBytes": { "aarch64": 520006617 },
      "notes": "…", "requires": [{ "tool": "jdk", "min": "17" }] } ] } ] }
```

- `id` = Installations-ID von `codeforge-env install` (bei `"kind": "plugin"` die Store-ID).
- `distros` leer = überall; `channel` `lts`/`stable`/`legacy`/`preview`.
- Aktualisieren: `python3 scripts/update_tool_catalog.py` (Workflow „Update tool catalog“, montags).
