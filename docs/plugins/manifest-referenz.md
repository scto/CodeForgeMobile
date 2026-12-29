# Erweiterungssystem (Plugins / Extensions)

Ein Plugin ist ein ZIP mit `plugin.json` im Wurzelverzeichnis. Es kann **deklarative Beiträge** (`contributes`)
und/oder **Code** (`entryPointClass`, `classes.dex`) enthalten. Der Store listet deklarative Plugins und
Sandbox-Code-Plugins (`"sandbox": true`, isolierter Prozess, siehe `docs/plugins/beispiele.md` Kapitel 10a.1);
übrige Code-Plugins gibt es nur per Sideload (Store → Installiert → „+“).
Vorlagen: `plugins/templates/`, Anleitung zum Selbermachen: `docs/plugins/entwickler-leitfaden.md`.

## Beschreibung (README im Paket)

Neben `plugin.json` kann das ZIP eine Langbeschreibung als Markdown mitliefern:

- `README.de.md` / `README.en.md` je Sprache, sonst `README.md` für alle Sprachen.
- Die App zeigt die Datei auf der Plugin-Einstellungsseite (Sprache des Geräts, sonst `README.md`).
- Der Store übernimmt sie in den Katalogeintrag (`readme`); fehlt sie, meldet `store-site/publish.py` einen Hinweis.
- Kurztext bleibt das Feld `description` in `plugin.json`. Die Kategorie-Texte kommen aus dem Store, nicht aus dem Paket.
- Die Datei ist auf 64 KB begrenzt. Sie wird nicht als Code ausgeführt; Markdown wird als Klartext angezeigt.

## Herkunft, Lizenz, Icon und Änderungen

Optionale Felder in `plugin.json` und Dateien im Paket für den Info-Block (unter dem Namen) und die Info-Seite (App:
Plugins → Plugin antippen bzw. ⋮ → Info; Web-Store: Paketseite):

| Angabe | Quelle | Anzeige |
|---|---|---|
| Ersteller | `publisher` | „von …“ |
| Repository | `repository` (HTTPS, z. B. GitHub) | Verweis „GitHub“/„Repository“ |
| Webseite des Erstellers | `homepage` (HTTPS) | Verweis „Webseite“, nur wenn anders als das Repository |
| Lizenz | `license` (SPDX, z. B. `MIT`) + `LICENSE`/`LICENSE.md`/`COPYING` im Paket | Kennung im Info-Block, Volltext im Reiter „Lizenz“ |
| Icon | `icon` (Pfad im Paket, PNG/WebP/JPEG, quadratisch, max. 512 KB; im Store auch SVG) | neben dem Namen; ohne Icon eine farbige Kachel mit dem Symbol der Plugin-Art |
| Änderungen | `CHANGELOG.md` (oder `CHANGELOG.<Sprache>.md`) im Paket | Reiter „Änderungen“; der Web-Store zeigt zusätzlich den Versionsverlauf |
| Build-Datum | `builtAt` in `build-info.json` (schreiben die Paket-Skripte) | „Build JJJJ-MM-TT“ |

Mitgelieferte Plugins (`publisher: codeforge`) ohne eigene Angaben verweisen auf das CodeForgeMobile-Repository und
dessen Lizenz (GPL-3.0).

```json
{
  "id": "dev.example.hello",
  "name": "Hello",
  "version": "1.2.0",
  "publisher": "example",
  "repository": "https://github.com/example/hello",
  "homepage": "https://example.dev",
  "license": "MIT",
  "icon": "icon.png"
}
```

## Module

| Modul | Inhalt |
|---|---|
| `:libs:plugin-api` | SDK für Code-Plugins: `CodeForgePlugin`, `PluginContext`, `PluginHostServices` (ab API 4 mit `project`, `build`, `services()`) |
| `:libs:plugin-ui-api` | Compose-Oberflächen: `PluginPanel`, ab API 4 `PluginPreview` (Vorschau je Dateityp) |
| `:core:domain` (`…domain.extension`) | Manifest-Modelle, `PluginManifestParser`, `ActiveContributions`, `ContributionRepository`, Farbschema-Parser |
| `:libs:plugin-impl` | Laufzeit: `PluginRuntime` (DexClassLoader), `PluginRegistry`, `PluginRepositoryImpl`, `ExtensionThemeRepositoryImpl`, Hilt-Modul |

## plugin.json (Manifest v2)

```json
{
  "id": "com.example.nord",
  "name": "Nord",
  "version": "1.0.0",
  "apiVersion": 2,
  "publisher": "example",
  "description": "Nord-Farbschema",
  "permissions": [],
  "entryPointClass": null,
  "contributes": {
    "colorThemes":   [{ "id": "nord", "label": "Nord", "uiTheme": "dark", "path": "themes/nord.json" }],
    "iconThemes":    [{ "id": "…", "label": "…", "path": "icons/theme.json" }],
    "languagePacks": [{ "locale": "fr", "label": "Français", "path": "l10n/fr.json" }],
    "grammars":      [{ "languageId": "zig", "scopeName": "source.zig", "path": "g/zig.tmLanguage.json", "extensions": ["zig"] }],
    "snippets":      [{ "languageId": "kotlin", "path": "snippets/kotlin.json" }],
    "lspServers":    [{ "id": "zls", "label": "ZLS", "languages": ["zig"], "command": ["${pluginDir}/zls"] }],
    "formatters":    [{ "id": "prettier", "label": "Prettier", "extensions": ["js", "ts"], "command": ["prettier", "--stdin-filepath", "${file}"] }],
    "tools":         [{ "id": "clean", "label": "Aufräumen", "command": ["python3", "${pluginDir}/tool.py", "${projectDir}", "${input}"] }],
    "requires":      [{ "manager": "pkg", "name": "python", "check": "python3" }],
    "extensionPack": ["com.example.icons"],
    "projectTemplates": [{ "id": "hello", "label": "Hallo-Welt", "path": "template", "languages": ["kotlin"], "gradleDsl": ["kts"] }]
  }
}
```

* v1-Manifeste (nur `id`, `name`, `version`, `description`, `entryPointClass`) bleiben gültig (`apiVersion` = 1).
* `id`: `[A-Za-z0-9][A-Za-z0-9._-]*`, kein `..`. Alle `path`-Werte sind relativ zum Plugin-Verzeichnis, ohne `..` und ohne führenden `/`.
* `permissions` (Code-Plugins und `tools`; `tools` verlangt `shell`): `commands`, `menus`, `file-events`, `git-events`, `shell`, `lsp`, `agent`, `editor`, `build-events`, `project-events`, `ui`, `run`, `notifications`, ab API 4 `project`, `build`, `network`, ab API 5 die IDE-Rechte (`files.read` usw.), ab API 9 `git.credentials`, ab API 11 `ai`. Unbekannte Werte lehnen die Installation ab.
* Ab API 4 (`apiVersion: 4`): `activationEvents` (`onStartup`, `onLanguage:<id>`, `onFileOpen:<muster>`, `onProject:<datei>`), `categories` (Store-Pfade wie `languages/jvm/kotlin`) und `tags`. Optional signiert (`signature.json`, siehe `docs/plugins/signaturen.md`) und mit Herkunft (`build-info.json`).
* Eine neuere `apiVersion` als die App kennt wird abgelehnt.
* Rein deklarative Plugins (ohne `entryPointClass`) laden keinen Code; ihre Beiträge werden direkt aus dem Manifest gelesen.
* Aktivieren/Deaktivieren schaltet die Beiträge sofort (`ContributionRepository.contributions`).

## Farbschemata (`colorThemes`)

Datei (`path`):

```json
{ "colors": { "primary": "#88C0D0", "onPrimary": "#2E3440", "background": "#2E3440", "surface": "#3B4252" },
  "textmateTheme": "syntax/nord.json" }
```

* Schlüssel sind Material-3-Rollen (`primary`, `onPrimary`, `primaryContainer`, `secondary`, `tertiary`, `error`, `background`, `surface`, `surfaceVariant`, `outline`, `surfaceContainer*`, …; Liste in `ColorThemeFileParser.ROLES`). Nicht angegebene Rollen kommen aus dem Standardschema der Helligkeit (`uiTheme`: `dark`/`light`). Unbekannte Rollen werden ignoriert.
* Farben als `#RGB`, `#RRGGBB` oder `#AARRGGBB`.
* `textmateTheme` (optional): VS-Code/TextMate-Theme-JSON für den Editor; Pfad **relativ zum Plugin-Verzeichnis** (nicht zur Theme-Datei), z. B. `syntax/dark.json`. Gilt, wenn in den Editor-Einstellungen „auto“ gewählt ist.
* `typography` (optional, ab App 3.15.19): Schrift der Oberfläche – `fontScale` (0.8–1.4, Faktor für alle Größen),
  `fontFamily` (`default`, `sans-serif`, `serif`, `monospace`; nur Systemschriften), `headingWeight` (100–900,
  Überschriften und Titel). Der Editor behält seine eigene Schrift (Editor-Einstellungen).
* `shapes` (optional, ab App 3.15.19): Eckenradien in dp (0–32) für die Material-3-Stufen `extraSmall` (Chips),
  `small` (Buttons, Felder), `medium` (Karten), `large` (Sheets, Dialoge), `extraLarge`. Fehlende Stufen behalten die
  Vorgabe 6/8/12/16/16. Ungültige Werte werden ignoriert, das Schema bleibt nutzbar; ältere Apps ignorieren beide Felder.

```json
{ "colors": { "primary": "#3574F0" },
  "typography": { "fontScale": 0.95, "fontFamily": "sans-serif", "headingWeight": 600 },
  "shapes": { "extraSmall": 3, "small": 4, "medium": 6, "large": 8, "extraLarge": 8 } }
```
* Auswahl: Einstellungen → Erscheinungsbild → „Aus Erweiterungen“. Gespeichert wird `ThemeConfig.color_scheme_id = "ext:<pluginId>/<themeId>"`; ist das Plugin weg oder deaktiviert, fällt die App auf das Standardschema zurück. Dynamic Color hat Vorrang, wenn aktiviert.

## Icon-Pakete (`iconThemes`)

Datei (`path`); alle Werte sind Bilddateien (PNG, WebP oder JPEG — **kein SVG**) relativ zur Theme-Datei:

```json
{ "file": "file.png", "folder": "folder.png", "folderOpen": "folder-open.png",
  "fileExtensions": { "kt": "kotlin.png", "tar.gz": "archive.png" },
  "fileNames": { "build.gradle.kts": "gradle.png" },
  "folderNames": { "src": "folder-src.png" }, "folderNamesOpen": { "src": "folder-src-open.png" } }
```

* Auflösung Datei: exakter Name → längste passende Endung (`tar.gz` vor `gz`) → `file` → App-Standardicon. Ordner: Name (offen/zu) → `folderOpen`/`folder`. Groß-/Kleinschreibung egal.
* Bilder werden auf ~96 px verkleinert geladen und gecacht; fehlende/defekte Bilder fallen auf das Standardicon zurück. Plugin-Icons werden nicht eingefärbt.
* Gilt in: Dateibaum, Editor-Tabs, Suchergebnissen, Git-Änderungen.
* Auswahl: Einstellungen → Erscheinungsbild → „Icon-Pakete“ (`ThemeConfig.icon_theme_id`, leer = Standard).

## Terminal-Farbschemata (`terminalThemes`)

```json
{ "id": "nord", "label": "Nord", "uiTheme": "dark", "path": "colors.properties" }
```

* `path` zeigt auf eine Datei im Format von Termux `colors.properties`: `foreground`, `background`, `cursor` und
  `color0`…`color15` als `#RRGGBB`; fehlende Farben ergänzt die App mit den Termux-Standardfarben.
* Auswahl unter Einstellungen → Terminal → Farbschema (mit Vorschau). Die App schreibt das gewählte Schema nach
  `~/.termux/colors.properties` (erste Zeile `# codeforge-terminal-theme: <id>`) und lädt das Terminal neu; eine
  eigene, von Hand geschriebene Datei wird vorher nach `~/.termux/backup/` gesichert.
* Eingebaut sind nur „Termux-Standard“ und „CodeForge“; weitere im Store (Themes → Terminal,
  `plugins/terminal/`), Autorenvorlage `plugins/templates/terminal-theme`.

## App-Funktionen freischalten (`features`)

```json
{ "contributes": { "features": ["debugger"] } }
```

* Schaltet eingebaute Funktionen frei, deren Code in der App liegt, die aber erst mit Plugin sichtbar sind.
  Bekannt: `debugger` (Haltepunkte, Haltepunkt-Übersicht, Debug-Leiste); unbekannte Werte werden ignoriert.
* Nur offizielle Plugins: `check_submission.py` lehnt Einreichungen mit `features` ab. Plugin:
  `com.codeforge.plugin.debugger.feature` (`plugins/tools/generate.py`, Store-Kategorie Code-Tools → Debugger).

## Sprachpakete (`languagePacks`)

Datei (`path`): `{ "strings": { "<Name der String-Ressource>": "Übersetzter Text" } }`

* Schlüssel = **Ressourcenname** aus `core/resources/src/main/res/values/strings.xml` (z. B. `common_abbrechen`). Platzhalter (`%1$s`, `%2$d`) müssen wie im Original stehen; passen sie nicht, gilt der Originaltext.
* Fehlende Schlüssel fallen auf die App-Sprache zurück — ein Paket darf unvollständig sein.
* Wirkt auf `Res.string(...)` und `stringRes(...)` (alle UI-Texte). **Nicht abgedeckt:** Plurals, direkte `Context.getString(...)`-Aufrufe, System-Benachrichtigungen, native Terminal-Texte.
* Auswahl: Einstellungen → Erscheinungsbild → „Sprachpakete“ (`ThemeConfig.language_pack_id`, leer = App-Sprache). Max. 20 000 Einträge je Paket.

## Grammatiken (`grammars`)

Ab API 6 haben Plugin-Grammatiken auch für Sprachen mit eingebauter Grammatik Vorrang – mit eigenem Scope-Namen
(z. B. `source.kotlin.suite`); eine Grammatik mit dem Scope der eingebauten (`source.kotlin`) wird dort ignoriert.


`{ "languageId": "zig", "scopeName": "source.zig", "path": "g/zig.tmLanguage.json", "extensions": ["zig"] }`

* TextMate-Grammatik (JSON oder plist). Zuordnung per Dateiendung (ohne Punkt, case-insensitiv) oder exaktem Dateinamen (z. B. `justfile`).
* Gilt nur für Dateien **ohne eingebaute Grammatik** (eingebaut: Kotlin, Java, XML, JSON). Die Grammatik wird beim ersten Öffnen einer passenden Datei registriert; lässt sie sich nicht laden, bleibt der Editor bei Klartext.
* Ohne eigene Sprachkonfiguration (Klammerpaare/Kommentare) — nur Syntaxfarben.

## Snippets (`snippets`)

`{ "languageId": "kotlin", "path": "snippets/kotlin.json" }` — Datei im **VS-Code-Snippet-Format** (`prefix`, `body`, `description`).

* Scope ist immer die `languageId` des Beitrags. IDs sind `ext:<pluginId>/<languageId>/<Name>`.
* Erscheinen in der Auto-Vervollständigung und in den Snippet-Einstellungen, sind dort aber **schreibgeschützt** (nicht löschbar/bearbeitbar/abschaltbar — Plugin deaktivieren, um sie loszuwerden). Der Export enthält nur eigene Snippets.

## Extension-Packs / Bundles (`extensionPack`)

`"extensionPack": ["com.example.icons", "com.example.nord"]` — ein Plugin, das weitere Plugins als Mitglieder benennt (kann selbst nur ein Bundle sein, ohne eigene Beiträge).

* `ExtensionPacks.missingMembers` liefert fehlende Mitglieder; `ExtensionPacks.resolveClosure` löst verschachtelte Bundles aus einem Katalog auf (ohne Zyklen, Tiefe ≤ 4).
* Beim Installieren aus dem Store werden fehlende Mitglieder aus dem Katalog mit installiert (siehe Store-Integration, Phase 7).

## Einstellungsseite (`settings`)

```json
"settings": {
  "title": "Zig",
  "items": [
    { "key": "zigPath",  "type": "text",    "title": "Pfad zu zig", "default": "zig" },
    { "key": "semantic", "type": "boolean", "title": "Semantische Hervorhebung", "default": true },
    { "key": "style",    "type": "choice",  "title": "Stil",
      "options": [{ "value": "std", "label": "Standard" }, { "value": "compact" }], "default": "std" },
    { "key": "threads",  "type": "number",  "title": "Threads", "min": 1, "max": 8, "default": 2 }
  ]
}
```

* Erscheint im Plugins-Bildschirm unter **Einstellungen**; Änderungen werden sofort gespeichert
  (`files/plugin-settings/<id>.json`, beim Entfernen gelöscht).
* Typen `text`, `boolean`, `choice` (mit `options`), `number` (optional `min`/`max`); höchstens 50 Einträge, Schlüssel
  `[A-Za-z][A-Za-z0-9_.-]*`. Ungültige Werte fallen auf `default` zurück.
* **Deklarativ nutzbar:** `${setting:key}` in `lspServers` (`command`, `env`), `formatters` und `tools` (`command`)
  wird durch den Wert ersetzt – z. B. `"command": ["${setting:zigPath}", "fmt", "--stdin"]`. Sprachserver übernehmen
  Änderungen beim nächsten Start.
* **Code-Plugins** lesen sie mit `context.settings().getString/getBoolean/getInt(key)` und hören mit
  `addChangeListener { key -> … }` auf Änderungen.

### Einordnen, Formatprüfung, Schieberegler (API 6)

```json
"settings": {
  "title": "Kotlin", "group": "languages", "icon": "code", "order": 10,
  "items": [
    { "key": "pkg",  "type": "text",   "title": "Paket-Präfix", "default": "com.app",
      "pattern": "[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*" },
    { "key": "heap", "type": "number", "title": "Max. Heap (MB)", "min": 256, "max": 2048, "step": 128, "default": 768 }
  ]
}
```

* `group` ordnet die Seite in der Einstellungsübersicht ein: `appearance` (Darstellung & Editor), `languages`
  (eigener Abschnitt „Sprachen“), `build` (Build & Ausführen), `tools` (Erweiterungen), `system`. Ohne Gruppe – oder
  mit einer Gruppe, die eine ältere App nicht kennt – steht sie unter „Plugin-Einstellungen“.
* `icon`: `extension`, `palette`, `code`, `translate`, `language`, `build`, `terminal`, `key`, `cloud`, `bug`,
  `settings`, `text`. `order`: kleinere Werte stehen weiter oben (danach alphabetisch).
* `pattern` (nur `text`): regulärer Ausdruck, dem ein nicht leerer Wert ganz entsprechen muss (höchstens 200 Zeichen).
  Ungültige Eingaben werden markiert und nicht gespeichert; `default` muss passen.
* `step` (nur `number`, braucht `min` und `max`): Werte werden auf Vielfache von `step` ab `min` gerundet; die Seite
  zeigt einen Schieberegler.
* Diese Felder brauchen keine `apiVersion` 6: Ältere Apps ignorieren sie und zeigen ein normales Eingabefeld.

## Language Server (`lspServers`)

Alle Sprachserver kommen aus Plugins (die App hat keinen eingebauten Katalog mehr). Für eine Sprache gewinnt der erste aktivierte Plugin-Server, den der Nutzer nicht abgeschaltet hat (Einstellungen → Sprachserver).

```json
{ "id": "jdtls", "label": "Eclipse JDT LS (Java)", "languages": ["java"],
  "command": ["python3", "${deps}/jdtls/bin/jdtls", "--jvm-arg=${jvmArg}"],
  "env": { "SOME_OPTS": "${jvmArgs}" } }
```

* Platzhalter in `command` und `env`: `${pluginDir}`, `${home}`, `${deps}` (Ordner der Downloads aus `requires`, `$PREFIX/opt/plugin-deps`).
* JVM-Optionen: Ein Element mit `${jvmArg}` wird je Option des Nutzers wiederholt (ohne Optionen entfällt es); `${jvmArgs}` in einem `env`-Wert steht für alle Optionen. Nur Server mit einem dieser Platzhalter zeigen in den Einstellungen „JVM-Optionen“. Vorgaben für `kotlin-language-server`, `jdtls`, `lemminx` liegen in `LspServerDefaults`.
* Einstellungen (an/aus, Fähigkeiten, JVM) hängen an der Server-`id`; `vscode-*-language-server` teilen sich den Schlüssel `vscode-langservers-extracted`.
* Existiert das Programm (absoluter Pfad) oder eine Datei unter `${deps}` nicht, gibt es keinen Server. `env`-Werte werden an vorhandene Umgebungswerte angehängt.
* `rootMarkers` (optional, Dateinamen ohne Pfad, z. B. `["pyproject.toml", "setup.py"]`): Arbeitsordner des Servers ist der
  nächste Ordner oberhalb der Datei (höchstens bis zum Projektordner), der eine davon enthält; ohne Treffer der
  Projektordner. Je Arbeitsordner läuft eine eigene Sitzung (Monorepos, Unterprojekte).
* Mehrere Server je Sprache: Der erste eingeschaltete Server ist der Hauptserver. Weitere starten nur, wenn in ihren
  Einstellungen „Zusätzlich starten“ an ist. Je Funktion (Vervollständigung, Hover, Navigation, Umbenennen …)
  antwortet der erste Server, bei dem sie eingeschaltet ist und der sie meldet; Vervollständigung, Code-Actions und
  Diagnosen werden zusammengeführt.
* Robustheit: Jede Anfrage hat ein Zeitlimit (z. B. 10 s Vervollständigung, 60 s Umbenennen, 180 s `initialize`),
  danach `$/cancelRequest`. Ein abgestürzter Server wird automatisch neu gestartet; nach mehr als 3 Abstürzen in
  3 Minuten nicht mehr (Hinweis im Editor, Neustart über die Sitzungsliste).

## Einstellungsbildschirm (`hasSettings`, API 6)

Deklarative Plugins bringen keinen Compose-Code mit. Mit `hasSettings` (oberste Ebene von `plugin.json`) beschreiben
sie, welche Abschnitte der Einstellungsbildschirm hat; die App baut ihn aus ihren UI3-Bausteinen.

```json
"hasSettings": {
  "type": "languageSuite",
  "lsp": { "server": "kmp-lsp", "features": ["completion", "diagnostics", "hover", "signatureHelp",
           "codeActions", "formatting", "inlayHints", "navigation", "rename"], "settings": ["heapMb"] },
  "formatter": { "id": "ktfmt", "settings": ["style", "maxWidth"] },
  "languageFiles": true,
  "commands": true
}
```

* `type`: bisher `languageSuite` (Sprach-Suite).
* `lsp.server`: ID eines eigenen `lspServers`-Eintrags. `features` sind die Fähigkeiten, die der Server bietet – je ein
  Schalter (gleiche Einstellung wie unter Editor → Sprachserver). `settings`: Schlüssel aus `contributes.settings`,
  die im Abschnitt erscheinen.
* `formatter.id`: ID eines eigenen `formatters`-Eintrags, dazu seine `settings`.
* `languageFiles`: Abschnitt mit TextMate-Grammatik, Snippets, Tree-sitter-Queries und dem Zustand der Bibliothek
  (geladen, ABI-Version, fehlt, nicht unterstützt).
* `commands`: Abschnitt mit den Befehlen der Befehlspalette (Suchbegriffe, Bedingungen, Ziel).
* Einstellungen ohne Abschnitt erscheinen unter „Allgemein“; unten stehen Info und Lizenzen (`licenses/NOTICE.md`).
* Der Bildschirm öffnet sich aus Einstellungen → Sprachen und als Sheet aus Editor → Sprachserver verwalten.
* Sprach-Suiten installieren fehlende Voraussetzungen (`requires`) automatisch: nach der Installation und einmal je
  App-Start, wenn noch etwas fehlt. Braucht `apiVersion: 6`.

## Auswahl nach der Installation und enthaltene Plugins (API 6)

**Sprachserver zur Wahl (`whenSetting`, `askOnInstall`).** Ein Plugin darf mehrere Server anbieten, von denen einer
aktiv ist. Dazu eine Einstellung vom Typ `choice` mit `"askOnInstall": true` anlegen und Server sowie Voraussetzungen
mit `"whenSetting": "schlüssel=wert"` daran binden. Nach der Installation fragt die App einmal nach (Dialog „…
einrichten“); bis dahin ist keiner der gebundenen Server aktiv und es wird nichts für sie installiert. Gemeinsame
Voraussetzungen (z. B. ein JDK) bleiben ohne `whenSetting`. Wechselt der Nutzer später in den Einstellungen, installiert
die App die Voraussetzungen des neuen Servers.

```json
"settings": { "items": [
  { "key": "lspServer", "type": "choice", "title": "Kotlin-Sprachserver", "default": "kmp-lsp", "askOnInstall": true,
    "options": [ { "value": "kmp-lsp", "label": "kmp-lsp" }, { "value": "kotlin-language-server", "label": "Kotlin LS" } ] }
] },
"lspServers": [
  { "id": "kmp-lsp", "languages": ["kotlin"], "command": ["${deps}/kmp-lsp/kmp-lsp"], "whenSetting": "lspServer=kmp-lsp" },
  { "id": "kotlin-language-server", "languages": ["kotlin"], "command": ["…"], "whenSetting": "lspServer=kotlin-language-server" }
],
"requires": [
  { "manager": "pkg", "name": "openjdk-21", "check": "java" },
  { "manager": "download", "name": "kmp-lsp", "…": "…", "whenSetting": "lspServer=kmp-lsp" }
]
```

**Enthaltene Plugins (`contributes.provides`).** Liste von Store-Plugin-IDs, deren Inhalt das Plugin mitbringt (z. B.
`com.codeforge.plugin.kmp-lsp.lsp`). Solange das Plugin installiert ist, zeigt der Store sie als installiert; einzeln
deinstallieren lassen sie sich nicht (Hinweis auf das enthaltende Plugin).

**Deinstallieren.** Was die App für ein Plugin installiert hat (Downloads unter `${deps}`, Pakete aus pkg, npm und pip),
vermerkt sie in `${deps}/.installed-by`. Beim Deinstallieren entfernt sie genau diese Programme, sofern kein anderes
Plugin sie braucht; Pakete, die vorher schon vorhanden waren, bleiben. pkg-Pakete werden mit `dpkg -r` entfernt (scheitert
bewusst, wenn andere Pakete davon abhängen).

## Toolchains (`toolchains`, API 6)

Eine Toolchain ist ein benannter Ordner mit Umgebungsvariablen, meist ein Download aus `requires`. Andere Beiträge –
auch aus anderen Plugins – binden sie über ihre ID ein. So wird z. B. ein JDK einmal installiert und von mehreren
Sprach-Plugins geteilt.

```json
{ "id": "dev.jdk21", "apiVersion": 6, "contributes": {
    "requires": [{ "manager": "download", "name": "jdk-21", "check": "bin/java", "arch": "aarch64",
                   "url": "https://…/jdk-21-aarch64.tar.xz", "sha256": "…", "archive": "tar.xz", "stripTopDir": true }],
    "toolchains": [{ "id": "jdk-21", "label": "JDK 21", "path": "${deps}/jdk-21", "check": "bin/java",
                     "env": { "JAVA_HOME": "${toolchain}", "PATH": "${toolchain}/bin" } }] } }
```

```json
{ "id": "dev.kotlin", "apiVersion": 6, "dependsOn": ["dev.jdk21"], "contributes": {
    "lspServers": [{ "id": "kls", "languages": ["kotlin"], "toolchains": ["jdk-21"],
                     "command": ["${toolchain:jdk-21}/bin/java", "-jar", "${pluginDir}/kls.jar"] }] } }
```

* `path` beginnt mit `${deps}/` oder `${pluginDir}/` (kein `..`); `check` ist eine Datei relativ dazu, die vorhanden
  sein muss. In `env` steht `${toolchain}` für den Ordner; `PATH` wird vor den bisherigen Suchpfad gestellt.
* Nutzen: `"toolchains": ["<id>"]` in `lspServers`, `tools` und `formatters` übernimmt die Umgebung; `${toolchain:<id>}`
  in `command` und `env` setzt den Ordner ein. Eigene `env`-Werte des Beitrags gewinnen (außer `PATH`, das verkettet wird).
* Fehlt eine Toolchain (kein aktives Plugin bietet sie an oder `check` fehlt), startet der Sprachserver nicht, das
  Werkzeug meldet „Toolchain fehlt“ und der Formatierer wird übersprungen. Nutzer installieren sie über die
  Voraussetzungen des anbietenden Plugins; Verbraucher sollten es in `dependsOn` nennen.
* Gleiche ID in mehreren Plugins: der erste aktive Anbieter gewinnt.
* Braucht `apiVersion: 6` – ältere Apps lehnen solche Plugins ab, statt sie halb zu laden.

## Tree-sitter-Grammatiken (`treeSitterGrammars`, API 6)

```json
{ "id": "dev.zig.treesitter", "apiVersion": 6, "permissions": ["native"], "contributes": {
    "treeSitterGrammars": [{ "languageId": "zig", "name": "zig", "extensions": ["zig"],
      "libraries": { "arm64-v8a": "native/arm64-v8a/libtree-sitter-zig.so",
                     "armeabi-v7a": "native/armeabi-v7a/libtree-sitter-zig.so" },
      "highlights": "queries/highlights.scm", "blocks": "queries/blocks.scm", "locals": "queries/locals.scm" }] } }
```

* Die Bibliothek muss das Symbol `tree_sitter_<name>` exportieren und für Android gebaut sein (NDK, je ABI).
  ABI-Version der Grammatik 13 oder 14 (Tree-sitter-Laufzeit des Editors, android-tree-sitter 4.3); andere Versionen
  werden nicht geladen, die Datei fällt auf TextMate bzw. Klartext zurück.
* Hat Vorrang vor dem eingebauten Parser (auch für Kotlin, Java, JSON, XML …) und gilt unabhängig von der Einstellung
  „Tree-sitter verwenden“; scheitert das Laden, folgt der eingebaute Parser bzw. TextMate. Farben kommen aus dem aktiven
  Theme (Capture-Namen wie `@keyword`, `@string`, `@function`).
* **Sicherheit:** Die `.so` ist nativer Code im App-Prozess. Deshalb Berechtigung `native` und `apiVersion` 6 Pflicht;
  der Store nimmt keine `.so` an – solche Plugins gibt es nur per Sideload aus vertrauenswürdiger Quelle.
* Pfade relativ zum Plugin, ohne `..`; Bibliotheken enden auf `.so`.

## Werkbank-Stile (`workbenchStyles`, API 9)

Ein Stil stellt die ganze App auf einmal um – etwa wie VS Code oder Android Studio. Er bündelt ein Farbschema (mit
allen Flächen und TextMate-Farben des Editors), Editor-Einstellungen und die Reihenfolge der Rail.

```json
{ "id": "dev.example.style", "apiVersion": 8, "contributes": {
    "colorThemes": [{ "id": "nacht", "label": "Nacht", "uiTheme": "dark", "path": "themes/nacht.json" }],
    "workbenchStyles": [{
      "id": "nacht", "label": "Nacht", "description": "Dunkel, große Schrift, Git vorne",
      "settings": { "theme.colorScheme": "nacht", "theme.mode": "dark", "editor.fontSize": 14,
                    "editor.fontFamily": "fonts/jetbrainsmono_regular.ttf", "editor.minimap": true },
      "workbench": { "rail": ["files", "git", "search"], "hidden": ["assets"] } }] } }
```

* `settings`: Schlüssel aus der Tabelle der App-Einstellungen (siehe `api-referenz.md`, Abschnitt 4.3); unbekannte
  Schlüssel und ungültige Werte werden übersprungen. `theme.colorScheme`/`theme.iconTheme` ohne `ext:` meinen ein
  Theme desselben Plugins. Höchstens 64 Einträge.
* `workbench.rail`/`hidden`: wie in `settings.json → workbench`; fehlt ein Feld, entfernt das Anwenden eine frühere
  Festlegung, sodass die Standardreihenfolge gilt.
* Anwenden: Einstellungen → Erscheinungsbild → Werkbank-Stil. Der aktive Stil steht danach in
  `settings.json → workbench.style`. Rein deklarativ, keine Berechtigung nötig.
* Beispiele: `plugins/styles/` (VS Code, Android Studio).

## Projektvorlagen (`projectTemplates`)

```json
{ "id": "compose-clean", "label": "Compose · Clean Architecture", "description": "…",
  "path": "template", "languages": ["kotlin"], "gradleDsl": ["kts"], "android": true, "minSdk": 24, "icon": "icon.png" }
```

* Erscheinen im Projekt-Assistenten nach den mitgelieferten Vorlagen (Kennzeichnung „Vorlage aus Plugin“). Auch die mitgelieferten Android-Vorlagen sind solche Plugins (`com.codeforge.plugin.android-*.template`, beim Start vorinstalliert, deinstallierbar, über den Store wiederherstellbar). Sprache, Gradle-DSL und Mindest-SDK sind auf die Angaben beschränkt; `android: false` blendet das Mindest-SDK aus.
* `l10n` (optional) übersetzt Anzeigename und Beschreibung je Sprachcode: `"l10n": { "en": { "label": "Empty Activity", "description": "…" } }`; ohne Eintrag für die Oberflächensprache gelten `label`/`description`.
* `path` ist ein Ordner mit Ebenen, die nacheinander kopiert werden (spätere überschreiben): `common/`, `kotlin/`|`java/`, `kts/`|`groovy/`, Kombination wie `kotlin-kts/`.
* Platzhalter in Pfaden und Textdateien: `{{projectName}}`, `{{packageName}}`, `{{packagePath}}`, `{{packageJni}}` (Package als JNI-Symbolteil, z. B. `com_example_app`), `{{minSdk}}`; unbekannte bleiben stehen. Dreifach geklammert (`{{{packageName}}}`) bleibt der Platzhalter als `{{packageName}}` stehen (für Vorlagen, die selbst Vorlagen erzeugen). Endet ein Datei- oder Ordnername auf `.tpl`, wird die Endung entfernt (`run.sh.tpl` → `run.sh`, `libs/sdk.jar.tpl` → `libs/sdk.jar`) – so bleibt die Vorlage für die Store-Prüfung deklarativ. Binärdateien (kein gültiges UTF-8 oder mit NUL-Byte, > 1 MiB) werden unverändert kopiert. Pfade, die aus dem Projekt herausführen, brechen die Erzeugung ab.
* Fehlen `gradlew` oder `gradle/libs.versions.toml`, kommen Wrapper bzw. Version Catalog der App dazu. Danach optional `git init` mit erstem Commit.
* Aus der Vorlage wird nichts ausgeführt; Store-tauglich (deklarativ). Vorlage für Autoren: `plugins/templates/project-template`, Beispiele: `plugins/project-templates/src`.

## Formatierer (`formatters`)

```json
{ "id": "shfmt", "label": "shfmt", "extensions": ["sh", "bash"], "fileNames": ["Justfile"],
  "command": ["shfmt", "-filename", "${file}"], "timeoutSeconds": 15 }
```

* Der Editor startet `command`, schreibt den Dateiinhalt auf **stdin** und ersetzt ihn durch **stdout**. Exit-Code ≠ 0 gilt als Fehler (erste Zeile von stderr wird angezeigt).
* Zuordnung über `extensions` (ohne Punkt, case-insensitiv) oder exakte `fileNames`; mindestens eines von beiden ist Pflicht. `timeoutSeconds` 1..120 (Standard 15).
* Platzhalter: `${file}` (absoluter Pfad der Datei), `${fileName}`, `${pluginDir}`, `${home}`.
* Das Programm muss vorhanden sein. Mit `requires` (siehe unten) bietet der Plugins-Bildschirm an, es zu installieren; fehlt es trotzdem, greift die nächste Strategie.
* Reihenfolge beim Formatieren: **Plugin-Formatierer** → LSP → ktlint/google-java-format → eingebauter Formatierer. Bereichsformatierung (Auswahl) unterstützen Plugin-Formatierer nicht.
* Läuft mit dem Termux-Prefix im `PATH` (`$PREFIX/bin`). Wie `lspServers` startet das Programme auf dem Gerät: Pakete mit Formatierern nur aus vertrauenswürdiger Quelle installieren.

## Voraussetzungen installieren (`requires`)

```json
"requires": [ { "manager": "pkg", "name": "clang", "check": "clangd" }, { "manager": "npm", "name": "pyright", "check": "pyright-langserver" } ]
```

* `manager`: `pkg` (Termux-Pakete, `apt-get install -y`), `npm` (`npm install -g`), `pip` (`python3 -m pip install`) oder `download`. `check` = Programmname, dessen Vorhandensein geprüft wird (Standard: letztes Segment von `name`).
* `download` lädt eine Datei mit Pflicht-Prüfsumme in `${deps}/<name>`:

  ```json
  { "manager": "download", "name": "lemminx", "archive": "file",
    "url": "https://download.eclipse.org/lemminx/releases/0.31.2/org.eclipse.lemminx-uber.jar",
    "sha256": "f4fde164…", "check": "org.eclipse.lemminx-uber.jar" }
  ```

  `archive`: `zip`, `tar.gz` oder `file`; `check` = relativer Pfad, der danach existieren muss (wird ausführbar gemacht). Die App merkt sich die SHA-256: Liefert ein Plugin-Update eine neue, gilt der Download wieder als fehlend (Update ohne App-Release). Entpackt wird erst in einen Nachbarordner, eine funktionierende alte Version bleibt bei Fehlern erhalten. Beim Deinstallieren werden Downloads gelöscht, die kein anderes aktives Plugin braucht. Im Store nur von `github.com`, `download.eclipse.org`, `registry.npmjs.org`.
* Optional `arch` (`aarch64`, `x86_64`, `arm`, `i686`): Eintrag gilt nur auf dieser CPU – mehrere Einträge gleichen `name` je Architektur sind erlaubt (Beispiel: `com.codeforge.plugin.kmp-lsp.lsp`). `stripTopDir: true` entfernt beim Entpacken den einzigen obersten Ordner des Archivs (`zip`/`tar.gz`).
* **Nie automatisch:** Der Plugins-Bildschirm zeigt „Fehlende Programme: …" und installiert erst nach Bestätigung (Live-Ausgabe, abbrechbar). Die Prüfung gilt für aktivierte Plugins. Das PT-Menü fragt vor dem Start eines Werkzeugs genauso nach.
* Paketnamen werden validiert (keine Optionen wie `-g`, kein `..`). Im **Store** sind nur Pakete einer festen Freigabeliste erlaubt (`RequirementPolicy`: u. a. clang, nodejs, python, openjdk-17, golang, rust, ruff, shfmt, taplo, prettier, typescript, pyright …); per Sideload sind beliebige Namen möglich, weil der Nutzer die Liste vor der Installation sieht.
* Ersetzt das alte, nie ausgeführte `installScript` (wird weiter gelesen, aber ignoriert).

## Werkzeuge im PT-Menü (`tools`)

```json
{ "id": "migrate", "label": "Nach AndroidX migrieren", "description": "…",
  "command": ["python3", "${pluginDir}/tool.py", "${projectDir}", "${input}"],
  "prompt": { "label": "Modus", "default": "check",
              "options": [ { "value": "check", "label": "Prüfen" }, { "value": "apply", "label": "Anwenden" } ] },
  "confirm": "Vor dem Umstellen bitte committen.", "timeoutSeconds": 300 }
```

* `prompt.options` (Werte ohne Leerzeichen) zeigt ein Dropdown statt eines Textfelds; mit `textLabel`/`textHint` folgt zusätzlich ein Textfeld. Das Werkzeug erhält `"<auswahl> <text>"`.
* Erscheinen im **PT**-Dropdown im Kopf des Dateibaums (links neben ⋮). Ein Tipp öffnet bei `prompt`/`confirm` einen Dialog, prüft `requires` und startet dann `command` im Projektordner; die Ausgabe erscheint live in einem Dialog. Danach wird der Dateibaum aktualisiert.
* `command` läuft **ohne Shell** (jedes Element = ein Argument; `${input}` kann also keine Befehle einschleusen). Platzhalter: `${projectDir}`, `${pluginDir}`, `${home}`, `${input}`. `timeoutSeconds` 1..900 (Standard 120).
* Werkzeuge führen Programme/Skripte aus: Berechtigung `shell` ist Pflicht. Installation per Sideload oder (zum Testen) über die Store-Kategorie **`tool`** („Code-Tools“): `installFromFile(declarativeOnly = true, allowTools = true)` erlaubt `tools` und Skripte wie `.py`, lehnt aber weiter `entryPointClass`, `.dex/.jar/.so/.apk/.class/.aar` und `.sh` ab. Die App zeigt vor der Installation einen Bestätigungsdialog. Eine spätere, strengere Lösung (Signatur/Review) ist offen.
* Fertige Werkzeuge: `plugins/tools/` (VS-Code-Import, AndroidX, Version Catalog, unbenutzte Ressourcen, Formatieren, .gitignore, LICENSE, Aufräumen).

## Code-Plugins: Befehle, Menüs, Ereignisse (API v2)

```kotlin
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val host = context.hostServices
        host.registerCommand("count-lines", "Zeilen zählen") { args ->          // permissions: ["commands"]
            host.showMessage("Datei: ${args.activeFilePath}")
        }
        host.registerMenuItem("count", "Zeilen zählen", PluginMenuTarget.FILE_CONTEXT_MENU, "count-lines") // ["menus"]
        host.addEventListener { event ->                                          // ["file-events"] / ["git-events"]
            if (event is PluginEvent.FileSaved) host.showMessage("Gespeichert: ${event.path}")
        }
    }
    override fun onUnload() = Unit
}
```

* **Berechtigungen** stehen in `plugin.json → permissions`. Ohne sie wirft der Zugriff `PluginPermissionException` (das Plugin lädt dann nicht).
  `commands`, `menus`, `file-events`, `git-events` sind immer deklarationspflichtig. `shell` (`buildShellCommand`) und `lsp` (`lspClientRepository`)
  bleiben für **v1-Plugins** (ohne `apiVersion`) wie bisher erlaubt; ab `apiVersion: 2` müssen auch sie deklariert sein.
* **Menüs:** `EDITOR_MENU` → Plugin-Schaltfläche in der Editor-Leiste (erscheint nur, wenn ein Plugin Befehle registriert hat; alle Befehle bleiben dort erreichbar);
  `FILE_CONTEXT_MENU` → Kontextmenü im Dateibaum (Befehl bekommt den gewählten Pfad).
* **Ereignisse:** `FileOpened/FileSaved/FileClosed` (Editor), `GitCommitted/GitBranchChanged` (Git-Panel). Zustellung asynchron; ein werfender Listener stört weder andere Plugins noch die App.
* **Grenzen:** max. 100 Befehle/Menüeinträge je Plugin, Titel ≤ 120 Zeichen, Nachrichten ≤ 500 Zeichen, Befehl wird nach 60 s abgebrochen.

### Suchbegriffe und Bedingungen in der Befehlspalette (API 6)

```json
"commands": [
  { "id": "dev.b64.encode", "title": "Base64: Text kodieren", "category": "Werkzeuge",
    "keywords": ["base64", "encode", "verschlüsseln"], "requiresSelection": true }
]
```

* `keywords`: bis zu 10 Begriffe (je ≤ 30 Zeichen); die Palette findet den Befehl auch darüber, angezeigt werden sie nicht.
* `requiresActiveFile` / `requiresSelection`: der Befehl erscheint in der Palette nur mit offener Datei bzw. mit
  markiertem Text. Für feinere Regeln (Dateityp, Projekt, Git) weiterhin `menus.commandPalette` mit `when`.

### Befehle ohne Plugin-Code (`run`, API 6)

```json
"commands": [
  { "id": "kotlin.suite.assemble", "title": "Kotlin: App bauen", "keywords": ["gradle", "apk"],
    "run": { "command": "cfm.build.run", "args": { "task": "assembleDebug" } } },
  { "id": "dart.suite.pubGet", "title": "Dart: Pakete holen",
    "run": { "command": "cfm.terminal.run", "args": { "command": "dart pub get" } } }
]
```

* `run.command` muss ein eingebauter Befehl sein (`cfm.*`, Liste: Befehl „Alle Befehle auflisten“). Der Befehl erscheint
  in der Palette unter seinem Titel und ruft das Ziel mit `args` auf; `${file}` und `${fileName}` stehen für die
  aktive Datei.
* `cfm.terminal.run` startet Shell-Befehle und braucht deshalb die Berechtigung `shell`.
* Braucht `apiVersion: 6`.
* Beim Deaktivieren/Deinstallieren/Fehlschlagen von `onLoad` werden alle Registrierungen des Plugins entfernt.

## Kompatibilität (`minHostVersion`, `dependsOn`)

```json
"minHostVersion": "3.1.0",
"dependsOn": ["codeforge.python-tools"]
```

* `minHostVersion`: Mindestversion der App (`versionName`, numerisch je Segment verglichen). Ist die App älter, wird die **Installation abgelehnt**; eine bereits installierte Version bleibt unangetastet. Wird die App später ersetzt, bleibt das Plugin installiert, aber ungeladen, und der Plugins-Bildschirm nennt den Grund.
* `dependsOn`: IDs von Plugins, die installiert **und aktiviert** sein müssen. Fehlt eines, wird das Plugin nicht geladen und nicht aktivierbar; der Plugins-Bildschirm zeigt das fehlende bzw. deaktivierte Plugin.
* Beim Aktualisieren wird die alte Version erst beiseitegelegt und bei einem Fehler wiederhergestellt (Rollback).

## Beiträge für den KI-Agenten (`agentTools`, `mcpServers`)

Berechtigungen `agent` **und** `shell`; nur per Sideload (der Store lehnt sie ab).

```json
"permissions": ["agent", "shell"],
"contributes": {
  "agentTools": [
    { "id": "lint", "description": "Prüft eine Datei", "kind": "read",
      "inputDescription": "Relativer Dateipfad", "command": ["mylint", "${input}"], "timeoutSeconds": 60 }
  ],
  "mcpServers": [
    { "name": "docs", "url": "https://example.org/mcp" },
    { "name": "local", "command": "node", "args": ["${pluginDir}/server.js"] }
  ]
}
```

* `agentTools`: Das Modell sieht `plugin_<plugin>_<id>` mit einem Text-Parameter `input`, der `${input}` ersetzt (jedes Listenelement bleibt ein Argument, keine Shell; weitere Platzhalter `${projectDir}`, `${pluginDir}`, `${home}`). `kind: "read"` läuft ohne Rückfrage, `execute` (Standard) folgt dem Berechtigungsmodus des Agenten.
* `mcpServers`: Verbindung als `<plugin>-<name>`; wie Server aus `.mcp.json` **unvertraut**, bis der Nutzer sie im Verbindungs-Panel freigibt.

## Plugin-SDK-API (`:libs:plugin-api`)

Die öffentliche Binär-API des SDK ist in `libs/plugin-api/api/plugin-api.api` eingefroren (Binary-Compatibility-Validator). `./gradlew :libs:plugin-api:apiCheck` läuft in CI; eine beabsichtigte Änderung wird mit `./gradlew :libs:plugin-api:apiDump` übernommen und die Datei mit committet.

## Sicherheit

* ZIP-Einträge werden gegen Zip-Slip geprüft; Contribution-Dateien dürfen das Plugin-Verzeichnis nicht verlassen (kanonischer Pfad).
* Plugin-Code wird vor dem Laden schreibgeschützt gesetzt (Android 14+).
* Der Store bietet nur deklarative Plugins mit SHA-256 an.

## Status je Beitragsart

| Beitrag | Stand |
|---|---|
| `colorThemes` | umgesetzt (Phase 2) |
| `iconThemes` | umgesetzt (Phase 3): Dateibaum, Tabs, Suche, Git |
| `terminalThemes` | umgesetzt: Einstellungen → Terminal → Farbschema, Store-Kategorie Themes → Terminal; nicht auf Gerät getestet |
| `features` | umgesetzt: `debugger`; nicht auf Gerät getestet |
| `languagePacks` | umgesetzt (Phase 4), nicht abgedeckt: Plurals/`Context.getString` |
| `grammars` | umgesetzt (Phase 5), nur Dateien ohne eingebaute Grammatik |
| `snippets` | umgesetzt (Phase 5), schreibgeschützt |
| `formatters` | umgesetzt: stdin→stdout über externes Programm, nicht auf Gerät getestet |
| `tools` | umgesetzt: PT-Menü im Dateibaum, Live-Ausgabe, nur Sideload; nicht auf Gerät getestet |
| `agentTools` / `mcpServers` | umgesetzt (Sideload); nicht auf Gerät getestet |
| `requires` | umgesetzt: Prüfung + Installation nach Bestätigung (Plugins-Bildschirm, PT-Menü); nicht auf Gerät getestet |
| `extensionPack` | umgesetzt (Phase 5/7): Store installiert fehlende Mitglieder aus dem Katalog (Tiefe ≤ 4) |
| Store-Policy | umgesetzt (Phase 7): nur deklarative Kategorien (`theme`, `icons`, `language`, `grammar`, `snippets`, `lsp`, `bundle`); `installFromFile(declarativeOnly = true)` lehnt Archive mit `entryPointClass`, `.dex/.jar/.so/.apk/.sh` oder ohne Beiträge ab – Ausnahme Sandbox-Plugins nach `SandboxPolicy`; übrige Code-Plugins nur per Sideload |
| Code-Plugin-Hooks | umgesetzt (Phase 6): Befehle, Menüs, Datei-/Git-Ereignisse, Berechtigungen |
| `lspServers` | umgesetzt (Resolver) |
| `projectTemplates` | umgesetzt: Projekt-Assistent, Store-Kategorie „Projektvorlagen“; nicht auf Gerät getestet |
| `settings` (API 6: `group`, `icon`, `order`, `pattern`, `step`) | umgesetzt; nicht auf Gerät getestet |
| `commands` (API 6: `keywords`, `requiresActiveFile`, `requiresSelection`) | umgesetzt: Befehlspalette des Editors; nicht auf Gerät getestet |
| `toolchains` | umgesetzt (API 6): Sprachserver, Werkzeuge, Formatierer; nicht auf Gerät getestet |
| `treeSitterGrammars` | umgesetzt (API 6, Berechtigung `native`, nur Sideload); nicht auf Gerät getestet |
| `workbenchStyles` | umgesetzt (API 9, Entwurf): Erscheinungsbild → Werkbank-Stil; nicht auf Gerät getestet |
| Geräteprüfung | alles bisher nur per Unit-Test/Kompilierung geprüft, siehe `docs/toDelete/old/agents-agy/61-erweiterungssystem-geraetepruefung.md` |
