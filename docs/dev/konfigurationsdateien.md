# Konfigurationsdateien (settings.json, lsp.json, workspace.json)

CodeForgeMobile liest – wie VS Code und Zed – Einstellungen auch aus Textdateien. Kommentare (`//`, `/* */`) und
abschließende Kommas sind erlaubt. Gespeicherte Änderungen wirken nach etwa zwei Sekunden, ohne Neustart.

| Datei | Ort | Inhalt |
|---|---|---|
| `settings.json` | `~/.codeforge/settings.json` | `plugins`, `tools`, `editor` (global) |
| `lsp.json` | `~/.codeforge/lsp.json` | Sprachserver (global) |
| `workspace.json` | `<projekt>/.codeforge/workspace.json` | `plugins`, `lsp`, `tools`, `editor` – nur für dieses Projekt, mit Vorrang |

`~` ist das Home der Terminal-Umgebung (`/data/data/com.codeforge.app/files/home`).

**Befehlspalette** (Kategorie „Konfiguration“): settings.json / lsp.json / workspace.json öffnen (legt sie mit einer
kommentierten Vorlage an), neu laden, wirksame Werte anzeigen, VS-Code-settings.json übernehmen.

## Rangfolge

Plugin-Einstellungen: Vorgabe des Plugins < Einstellungsseite des Plugins < `settings.json` < `workspace.json`.
Sprachserver: Manifest des Plugins < Einstellungen der App (an/aus, JVM-Optionen) < `lsp.json` < `workspace.json → lsp`.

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
`lsp.json` bzw. `workspace.json → lsp`.

## lsp.json

Schlüssel = Server-ID (z. B. `rust-analyzer`, `jdtls`, `pyright`, `dart`, `clangd`) oder Plugin-ID.

```jsonc
{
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
```

- `settings` beantwortet `workspace/configuration` (Abschnitt `rust-analyzer.check` usw.) und wird nach dem Start
  per `workspace/didChangeConfiguration` gesendet.
- `initializationOptions` geht mit `initialize` an den Server.
- `enabled: false` startet den Server nicht.

## Workspace: Ordner, Ordner-Einstellungen, Profile

```jsonc
// <projekt>/.codeforge/workspace.json
{
  "folders": ["../shared-lib", "/storage/emulated/0/Projekte/gemeinsam"]
}
```

- `folders`: weitere Wurzelordner (Multi-Root wie in VS Code). Sie stehen im Dateibaum unter dem Projekt und gehen
  als `workspaceFolders` an die Sprachserver. Palette: „Workspace: Ordner hinzufügen / entfernen / anzeigen“.
- Ordner-Einstellungen: `<ordner>/.codeforge/workspace.json` innerhalb des Projekts gilt für Dateien in diesem Ordner
  und hat Vorrang vor der Projektdatei (die nähere gewinnt). Gleiche Abschnitte (`plugins`, `lsp`, `tools`, `editor`).
  Palette: „Workspace: Ordner-Einstellungen öffnen“ (legt die Datei mit Vorlage an). Wirkt auf Sprachserver,
  Werkzeugläufe (nach Arbeitsordner) und Inlay-Hinweise; die Editor-Darstellung bleibt global.
- VS Code: „Workspace: VS-Code-Workspace übernehmen“ liest eine `.code-workspace` (aktive Datei, Pfad oder erste im
  Projekt) und überträgt `folders` und `settings` in die workspace.json (vorher `.bak`).
- Profile: `<projekt>/.codeforge/profiles.json` speichert je Name offene Dateien, aktive Datei, Werkbank und die
  sichtbare Ansicht der Seitenleiste.
  Im Arbeitsbereich: Tipp auf den Projektnamen (▾). In der Palette: „Workspace: Profil speichern“ hält den aktuellen Stand fest, „Profil wechseln“ stellt ihn wieder her (offene
  Dateien werden vorher gespeichert), „Profil löschen“ und „Profile anzeigen“.

## workbench (Layout der Rail)

Abschnitt `workbench` in `settings.json` (global) oder `workspace.json` (nur dieses Projekt). Nicht gesetzte Felder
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
`java.*`, `python.*`, `yaml.*`, `gopls`, `dart.*`, `clangd.*`, …) landen in `lsp.json`, Pfade (`java.jdt.ls.java.home`,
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
