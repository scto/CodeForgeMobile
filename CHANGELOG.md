# Changelog

Alle wesentlichen Änderungen an diesem Projekt werden in dieser Datei dokumentiert.
Das Format basiert auf [Keep a Changelog](https://keepachangelog.com/de/1.1.0/),
dieses Projekt folgt [Semantic Versioning](https://semver.org/lang/de/).

> **Versionierung:** `versionName` und `versionCode` stehen in `app/build.gradle.kts`.
> Schema für den Code: `MAJOR*10000 + MINOR*100 + PATCH` (3.0.0 → `30000`).
> Gebaut und geprüft wird in CI (Debug-APK, Detekt, Unit-Tests); Gerätetests stehen je Version in den Release Notes.
> Stand und offene Punkte: `STATUS.md`.

## [Unreleased]

## [3.17.0] - 2027-01-02

### Neu / Added
- **Design-Studio: KI je Frame** – Der KI-Knopf erstellt jetzt für jeden gewählten Frame (Standard: alle) ein eigenes Bild in dessen Größe und Format und setzt es in den Frame, statt einen 512×512-Frame „KI-Entwurf“ anzuhängen. Das erste Ergebnis dient den weiteren Frames als Stilvorlage (gleiche Farben, Schriften, Motiv, Layout passend zum Format). „Ändern“ schickt den Inhalt jedes Frames mit, die KI analysiert und passt ihn an; der ursprüngliche Auftrag wird im Design gespeichert (`data-ai-prompt`) und mitgegeben. Übernommen wird in einem Schritt (ein Rückgängig). / Design Studio: AI per frame – the AI button now creates one image per selected frame (default: all) in its size and format and puts it into the frame instead of appending a 512×512 “AI draft” frame. The first result serves as the style reference for the other frames. “Change” sends each frame’s content, which the AI analyses and adapts; the original request is stored in the design (`data-ai-prompt`) and passed along. Results are applied in one step (one undo).
- **Datei-Aktionen im Dateibaum** – Das Kontextmenü zeigt oben Kacheln für Ausschneiden, Kopieren, Einfügen, Umbenennen, Löschen und Eigenschaften, dazu „Pfad kopieren“ und „Relativen Pfad kopieren“; die übrige Liste scrollt. Vorgemerkte Einträge stehen in einer Leiste über dem Baum („Ins Projekt einfügen“, ✕); bei Namenskonflikten bekommt die Kopie „Name (1)“. / File actions in the file tree – the context menu shows tiles for cut, copy, paste, rename, delete and properties at the top, plus “Copy path” and “Copy relative path”; the rest of the list scrolls. Pending entries appear in a bar above the tree (“Paste in project”, ✕); on name conflicts the copy gets “Name (1)”.
- **Eigenschaften mit mehr Details** – MIME-Typ, Ordner, Erstellt, Geändert, letzter Zugriff, POSIX-Rechte mit Oktalwert, Besitzer und Gruppe, Verknüpfungsziel, versteckt und bei Ordnern der rekursive Inhalt (Dateien, Ordner, Größe). / Properties with more details – MIME type, folder, created, modified, last accessed, POSIX permissions with octal value, owner and group, link target, hidden and, for folders, the recursive contents (files, folders, size).
- **Hell/Dunkel in den Vorschauen** – Markdown-Vorschau, Web-Vorschau, Office-Viewer und PDF-Viewer haben einen Knopf für Automatisch (App-Theme), Hell und Dunkel; im PDF-Viewer stellt „Dunkel“ die Seiten invertiert dar. / Light/dark in previews – Markdown preview, web preview, Office viewer and PDF viewer have a button for automatic (app theme), light and dark; in the PDF viewer “dark” shows the pages inverted.
- **Bilder-Galerie: überall suchen** – Neuer Schalter in den Plugin-Einstellungen durchsucht jeden Ordner des Projekts (auch build, .gradle, node_modules, versteckte Ordner) und findet Vector-Drawables auch außerhalb von `drawable`; Umschalten sucht sofort neu. / Image gallery: search everywhere – a new switch in the plugin settings searches every project folder (including build, .gradle, node_modules, hidden folders) and finds vector drawables outside `drawable` too; toggling rescans immediately.
- **Plugin „ProGuard/R8-Regeln“** – Seitenleiste „R8-Regeln“ zeigt alle Regeln der `.pro`-Dateien nach Gruppen (Behalten, Mitglieder, Namen, `-if`, Warnungen, Annahmen, Attribute, Optionen) mit Erklärung, Status von Verkleinern/Umbenennen/Optimieren und Hinweisen auf zu breite, doppelte oder R8 abschaltende Regeln. Schalter je Regel kommentiert sie aus bzw. ein, Antippen springt in die Datei; 13 Vorlagen (Stacktraces, Gson, Retrofit, OkHttp, kotlinx.serialization, Parcelable, Serializable, Enums, JNI, WebView, eigene Views, Log entfernen, Room) lassen sich auswählen und einfügen. / “ProGuard/R8 rules” plugin – the “R8 rules” sidebar lists all rules of the `.pro` files by group (keep, members, names, `-if`, warnings, assumptions, attributes, options) with an explanation, the shrink/obfuscate/optimize status and hints on overly broad, duplicate or R8-disabling rules. A switch per rule comments it out or back in, tapping jumps into the file; 13 templates (stack traces, Gson, Retrofit, OkHttp, kotlinx.serialization, Parcelable, Serializable, enums, JNI, WebView, custom views, strip logging, Room) can be selected and inserted.
- **Mehr Plugins in der Seitenleiste** – Plugins ohne eigene Seitenleiste erscheinen jetzt mit ihren Bildschirmen, Werkzeugfenstern, Bereichen und Vorschauen (zeigen die aktive Datei) unter „Werkzeuge“ und lassen sich wie die übrigen Einträge an die Leiste heften; nicht angeheftete bleiben aus der Leiste heraus. / More plugins in the sidebar – plugins without their own sidebar now appear with their screens, tool windows, panels and previews (showing the active file) under “Tools” and can be pinned to the rail like the other entries; unpinned ones stay out of the rail.
- **SweetEditor als dritter Editor (Vorschau)** – [SweetEditorCompose](https://github.com/lumkit/SweetEditorCompose) (AGPL-3.0) mit nativem C++-Kern ist als Modul `:libs:sweeteditor` eingebunden (Quellen für Kotlin 2.2 übernommen, native Bibliotheken für arm64-v8a und x86_64). Stufe 1: SweetLine-Hervorhebung für 18 Sprachen, Farben aus dem App-Theme (hell/dunkel), Zeilennummern, Faltung, Suche, Zeilenumbruch, Diagnosen und Inlay-Hints des Sprachservers. Auswahl in den Editor-Einstellungen oder „Öffnen mit …“; auf Geräten ohne passende Bibliothek zeichnet Sora. / SweetEditor as a third editor (preview) – [SweetEditorCompose](https://github.com/lumkit/SweetEditorCompose) (AGPL-3.0) with its native C++ core is included as module `:libs:sweeteditor` (sources adapted for Kotlin 2.2, native libraries for arm64-v8a and x86_64). Stage 1: SweetLine highlighting for 18 languages, colours from the app theme (light/dark), line numbers, folding, search, word wrap, language server diagnostics and inlay hints. Choose it in the editor settings or via “Open with …”; devices without a matching library use Sora.
- **Editor-Auswahl oben in den Editor-Einstellungen** – Sora, xedit und SweetEditor als Knöpfe nebeneinander mit Beschreibung (ersetzt den Schalter „xedit-Editor“). / Editor choice at the top of the editor settings – Sora, xedit and SweetEditor as side-by-side buttons with a description (replaces the “xedit editor” switch).

### Geändert / Changed
- **Einstellungen wie in VS Code: eine settings.json je Ebene** – `~/.codeforge/lsp.json` entfällt: Sprachserver stehen unter `lsp` in der Benutzer-`settings.json`; die Projektdatei heißt `<projekt>/.codeforge/settings.json` (wie `.vscode/settings.json`), Ordner-Einstellungen `<ordner>/.codeforge/settings.json`, Workspace-Dateien dürfen die Einstellungen wie `.code-workspace` unter `settings` führen. Vorhandene lsp.json und workspace.json werden beim Start übernommen (Kommentare und Suite-Blöcke bleiben, Sicherung `*.migriert.bak`). Befehle heißen jetzt „Einstellungen: Benutzer-/Workspace-/Ordner-Einstellungen öffnen (JSON)“, „Sprachserver bearbeiten“ springt zum Abschnitt `lsp`; der grafische Editor zeigt Benutzer, Workspace und Ordner, die VS-Code-Übernahme schreibt alles in eine Datei. / Settings like VS Code: one settings.json per level – `~/.codeforge/lsp.json` is gone: language servers live under `lsp` in the user `settings.json`; the project file is `<project>/.codeforge/settings.json` (like `.vscode/settings.json`), folder settings `<folder>/.codeforge/settings.json`, workspace files may keep settings under `settings` like `.code-workspace`. Existing lsp.json and workspace.json are migrated on start (comments and suite blocks kept, backup `*.migriert.bak`). Commands are now “Settings: Open User/Workspace/Folder Settings (JSON)”, “Edit language servers” jumps to the `lsp` section; the graphical editor shows user, workspace and folder, the VS Code import writes everything into one file.
- **Neues App-Icon** – Adaptives Launcher-Icon aus dem neuen Icon-Pack: Smartphone mit Neon-Verlaufsrahmen, Code-Klammern, Amboss und „CFM“ auf dunklem Raster mit Lichtflecken; einfarbige Variante für Android-13-Themen-Icons. / New app icon – adaptive launcher icon from the new icon pack: phone with a neon gradient frame, code brackets, anvil and “CFM” on a dark grid with light spots; monochrome variant for Android 13 themed icons.
- **Build-Log, Probleme und Tests scrollen waagerecht** – Ohne Zeilenumbruch bleibt jede Zeile ganz und lässt sich seitlich scrollen (Balken unten zeigt die Position). Der Umbruch ist jetzt standardmäßig aus und für Probleme und Tests ebenfalls einstellbar (Einstellungen → Build & Ausführen → Log-Ausgabe). / Build log, problems and tests scroll horizontally – without wrapping each line stays whole and can be scrolled sideways (a bar at the bottom shows the position). Wrapping is now off by default and also configurable for problems and tests (Settings → Build & run → Log output).

### Behoben / Fixed
- **SVG-Studio und Design-Studio: leere Zeichenfläche** – Die WebView der Zeichenfläche maß ihr Fenster an der Inhaltshöhe (0 px), daher war nichts zu sehen und der Zoom stand auf 2 %. Sie füllt jetzt ihren Platz und passt das SVG ein, sobald sie ausgelegt ist (SVG-Studio 2.1.1, Design-Studio 1.1.1). / SVG Studio and Design Studio: empty drawing canvas – the canvas WebView sized its window to the content height (0 px), so nothing was visible and zoom showed 2 %. It now fills its space and fits the SVG once laid out (SVG Studio 2.1.1, Design Studio 1.1.1).
- **Decompiler: „JadxSecurity$SecureDBFHolder“** – JADX setzt Xerces-Schalter, die Android nicht kennt; die XML-Fabrik scheiterte beim Laden. Das Plugin (1.0.1) nutzt eine Fabrik, die nur unterstützte Schalter setzt. / Decompiler: “JadxSecurity$SecureDBFHolder” – JADX sets Xerces features unknown to Android, so the XML factory failed to load. The plugin (1.0.1) uses a factory that only sets supported features.
- **CI: Kern-Tests schlugen fehl** – Ein Rest des Store-Publishings (`plugins/tools/src/com.codeforge.plugin.all-plugins`) war mit eingecheckt; der Ordner ist entfernt. / CI: core tests failed – a leftover of store publishing (`plugins/tools/src/com.codeforge.plugin.all-plugins`) had been committed; the folder is removed.
- **APK-Analyse: Signatur-Karte unlesbar** – Fester hellgrüner Hintergrund mit heller Schrift im Dunkelmodus; die Karte nutzt jetzt die Theme-Fläche mit Status-Tönung. / APK analysis: signature card unreadable – a fixed light green background with light text in dark mode; the card now uses the theme surface with a status tint.

## [3.16.4] - 2027-01-02

### Neu / Added
- **Zeitmessung der genauen Vorschau** – Im App-Log (Tag `CFPreviewPerf`) stehen Start des warmen Renderers, Prüfung durch den Sprachserver, Kompilieren (im Renderer oder mit Gradle), Render-Auftrag und je Vorschau die reine Renderzeit, die Zeit ab Start und ab Anforderung. / Exact preview timing – the app log (tag `CFPreviewPerf`) records the warm renderer start, language server check, compiling (in the renderer or with Gradle), render request and, per preview, the pure render time, time since start and since the request.

### Behoben / Fixed
- **Genaue Vorschau blieb bei „Kompiliert …“ stehen** – Musste Gradle im Build-Panel kompilieren, wartete die Vorschau nur auf neuere Klassendateien. War das Build-Panel belegt, schlug Gradle fehl oder war alles aktuell, kam nie ein Render-Auftrag („Nicht gerendert“). Jetzt wird das Ergebnis des Laufs ausgewertet: Fehler erscheinen, sonst wird sofort gerendert. / Exact preview stuck at “Compiling …” – when Gradle had to compile in the build panel, the preview only waited for newer class files. If the panel was busy, Gradle failed or everything was up to date, no render request followed (“Not rendered”). The run’s result is now evaluated: errors are shown, otherwise rendering starts right away.
- **APT-Repo „extras“ wurde nicht erstellt** – Der aarch64-Build lief in das 6-Stunden-Limit von GitHub: `fastfetch` zog seine optionalen Build-Abhängigkeiten (ImageMagick, Graphviz, Ghostscript, LLVM …) nach, während die übrigen 22 Pakete in unter einer Stunde fertig waren. `fastfetch` ist aus der Etappe `extras-1` entfernt. / APT repo “extras” was not created – the aarch64 build hit GitHub’s 6-hour limit because `fastfetch` pulled in its optional build dependencies (ImageMagick, Graphviz, Ghostscript, LLVM …), while the other 22 packages finished in under an hour. `fastfetch` was removed from stage `extras-1`.

## [3.16.3] - 2027-01-02

### Neu / Added
- **Einstellungen → Build & Ausführen → Log-Ausgabe** – Neue Seite für die Darstellung von Build-Ausgabe, Logcat, Problemen und Tests: Farben je Reiter an/aus, Zeilennummern, Datum und Uhrzeit (mit Millisekunden) vor jeder Zeile, Zeilenumbruch, in Logcat farbige Tags (feste Farbe je Tag) und Prozess-/Thread-ID, im Build Gradle-Details dämpfen. Jeder Farbrolle (Fehler, Warnung, Erfolg, Gradle-Task, Überschrift, Befehl, Schritt, Link, Prozent/Dauer, Gedämpft, Text) lässt sich eine eigene Farbe zuweisen; eine Vorschau zeigt das Ergebnis sofort. / Settings → Build & Run → Log output – new page for build output, Logcat, problems and tests: colors per tab on/off, line numbers, date and time (with milliseconds) before each line, line wrapping, colored Logcat tags (fixed color per tag) and process/thread ID, dimmed Gradle details in the build tab. Each color role (error, warning, success, Gradle task, heading, command, step, link, percent/duration, muted, text) can get its own color; a preview shows the result immediately.
- **Editor: Lesezeichen** – Zeilen lassen sich markieren (Textaktions-Menü → Code → „Lesezeichen setzen/entfernen“, Befehlspalette, F11). Ein blaues Band im Rand zeigt sie; „Nächstes/Vorheriges Lesezeichen“ (Alt+F11 / Alt+Umschalt+F11) springt dorthin, nach dem letzten wieder zum ersten. Lesezeichen wandern beim Bearbeiten mit und bleiben in `.codeforge/bookmarks.json` des Projekts gespeichert. / Editor: bookmarks – mark lines (text action menu → Code → “Toggle bookmark”, command palette, F11). A blue ribbon in the gutter shows them; “Next/Previous bookmark” (Alt+F11 / Alt+Shift+F11) jumps there and wraps around. Bookmarks move with edits and are stored in the project’s `.codeforge/bookmarks.json`.

### Geändert / Changed
- **Plugin-Vorlagen 1.6.1** (Code-Plugin, Sandbox, Workbench, UI): Plugin-SDK auf den aktuellen Stand der Plugin-API gebracht. / Plugin templates 1.6.1 (code plugin, sandbox, workbench, UI): plugin SDK updated to the current plugin API.
- **Editor: Textaktions-Menü mit Gruppe „Code“** – Formatieren, Umbenennen und Lesezeichen stehen gesammelt in einem Menü hinter „Code ▾“; die Leiste ist bis 320 dp breit. Damit passen die häufigen Aktionen auf dem Telefon ohne Scrollen. / Editor: text action menu with a “Code” group – Format, Rename and Bookmark are collected in a menu behind “Code ▾”; the bar is up to 320 dp wide, so the common actions fit on a phone without scrolling.
- **Editor: schnelleres Scrollen mit Tree-sitter** – Der Zeilen-Cache der Syntaxhervorhebung richtet sich nach dem sichtbaren Bereich (drei Bildschirme, 60–600 Zeilen) statt fest 60 Zeilen. Bei kleiner Schrift oder im Querformat wird nicht mehr jedes Bild neu berechnet. / Editor: faster scrolling with tree-sitter – the highlighting line cache follows the visible area (three screens, 60–600 lines) instead of a fixed 60, so small fonts and landscape no longer recompute every frame.
- **sora-editor-Fork 0.24.7-cfm.2** (Ideen aus wuxianggujun/tina-sora-editor, LGPL 2.1). / sora-editor fork 0.24.7-cfm.2 (ideas from wuxianggujun/tina-sora-editor, LGPL 2.1).

### Behoben / Fixed
- **Decompiler (JADX) im Release-Build** – Das Plugin brach mit „No interface method getLogger … ILoggerFactory“ bzw. „jadx.api.JadxArgs“ ab: Plugins laden `org.slf4j` aus der App, und R8 hatte die Methode dort entfernt. slf4j bleibt jetzt vollständig erhalten. / Decompiler (JADX) in release builds – the plugin failed with “No interface method getLogger … ILoggerFactory” or “jadx.api.JadxArgs”: plugins load `org.slf4j` from the app, where R8 had removed the method. slf4j is now kept intact.
- **Absturz (OutOfMemoryError) beim Öffnen sehr großer Dateien** – Dateien über 10 MB und Binärdateien werden nicht mehr als Text geladen; stattdessen erscheint ein Hinweis mit Größe und Grenze. / Crash (OutOfMemoryError) when opening very large files – files over 10 MB and binary files are no longer loaded as text; a message with size and limit appears instead.
- **Absturz beim Speichern der Projekteinstellungen in einem Arbeitsbereich** – Bei einer Arbeitsbereichsdatei (`*.cfm-workspace`) landete `project-settings.json` unter der Datei statt in ihrem Ordner (ENOTDIR); Schreibfehler beenden die App nicht mehr. / Crash when saving project settings in a workspace – with a workspace file (`*.cfm-workspace`) `project-settings.json` was written below the file instead of its folder (ENOTDIR); write errors no longer end the app.
- **Build-Ausgabe fast einfarbig mit `--info`** – Gradle-Detailzeilen wie „Stored cache entry“, „Caching disabled for task“, „is not up-to-date because“ oder „Resolve mutations … started“ wurden nicht erkannt und erschienen in normaler Textfarbe; sie werden jetzt gedämpft, sodass Tasks, Warnungen und Fehler wieder herausstechen (abschaltbar). / Build output almost monochrome with `--info` – Gradle detail lines such as “Stored cache entry”, “Caching disabled for task”, “is not up-to-date because” or “Resolve mutations … started” were not recognized and appeared in plain text color; they are now dimmed so tasks, warnings and errors stand out again (can be turned off).
- **Editor: Abstürze mit Tree-sitter** – Veraltete Knotenbereiche während einer Änderung (z. B. Einfügen über eine Auswahl) führen nicht mehr zu Ausnahmen, und die Sprache wird erst freigegeben, wenn die Analyse beendet ist. / Editor: tree-sitter crashes – stale node ranges during an edit (e.g. pasting over a selection) no longer throw, and the language is released only after the analysis stopped.
- **Editor: Tastatur bei großen Dateien** – Fordert eine Tastatur sehr viel Umgebungstext an, gibt der Editor höchstens 32 KB zurück statt der ganzen Datei (vorher `TransactionTooLargeException`). / Editor: keyboard with large files – when a keyboard asks for a lot of surrounding text, the editor returns at most 32 KB instead of the whole file (previously `TransactionTooLargeException`).

## [3.16.2] - 2027-01-01

### Neu / Added
- **Release-Signatur in den Compose-Projektvorlagen** – Clean 1.3.0, Navigationsmenü 1.3.0, Untere Navigation 1.3.0,
  Notizen 1.2.0 und Podcast 1.2.0 bringen das Convention-Plugin `app.android.signing` (nach dem Vorbild von
  CodeForgeMobile) mit und wenden es im `:app`-Modul an: `keystore.properties` oder `SIGNING_*`-Variablen, sonst
  Debug-Schlüssel mit Warnung; `CI=true`/`-Psigning.required=true` lässt Release-Builds ohne Schlüssel scheitern.
  Dazu `keystore.properties.example` und `.gitignore`-Einträge. In einem erzeugten Projekt geprüft (Warnung, Abbruch,
  unvollständiger Satz, `signingReport` mit eigenem Keystore). / Compose project templates ship a release signing
  convention plugin.
- **Terminal startet im geöffneten Projekt** – neue Shells bekommen `CODEFORGE_PROJECT` (Ordner des im Editor
  geöffneten Projekts); die erste Terminal-Sitzung und das kompakte Terminal starten dort. Beim Schließen des Projekts
  entfällt die Variable wieder. / Terminal starts in the open project (`CODEFORGE_PROJECT`).

### Geändert / Changed
- **Groovy Suite 1.8.1** – Einstellungsseite mit der Protokollstufe des Rust-Sprachservers (`RUST_LOG`). / Groovy Suite 1.8.1 with a log-level setting.
- **kmp-lsp-Konfiguration** – Kotlin Suite 1.7.7 setzt `KMP_LSP_KTFMT_JAR` (Formatieren über kmp-lsp mit dem ktfmt der
  Suite); lsp.json-Vorlage und Doku nennen alle Variablen (`KMP_LSP_WORKSPACE_ROOT`, `KMP_LSP_MAX_FILES`,
  `KMP_LSP_PARSE_WORKERS`, `KMP_LSP_LOG_FILE`, `KMP_LSP_KTFMT_JAR`) und die Projektdatei `workspace.json`
  (`sourcePaths`, `jarPaths`, `sourceJarPatterns`); korrigiert: leeres `sourcePaths` in lsp.json schaltet nichts ab.
  / kmp-lsp configuration documented; ktfmt wired for kmp-lsp formatting.

### Behoben / Fixed
- **Tree-sitter für Kotlin fiel auf TextMate zurück** – sora-editor lehnt Queries mit Nicht-ASCII-Zeichen ab („use
  non-ASCII characters in scm source is unexpected“), die Kotlin-Queries hatten Umlaute in Kommentaren. Queries werden
  beim Laden bereinigt (Kommentare auf ASCII, auch für Plugin-Grammatiken), die Kotlin-Queries sind ASCII. / Kotlin
  Tree-sitter queries no longer fail on non-ASCII comments.

## [3.16.1] - 2027-01-01

### Behoben / Fixed
- **Android-Plattform doppelt installiert (`android-37.0-2`)** – gespiegelte Plattformen aus codeforge-tools hatten nur
  `source.properties`; sdkmanager/AGP erkennen Plattformen mit Nebenversion aber nur über `package.xml`, hielten
  `platforms;android-37.0` für fehlend und installierten sie daneben („Observed package id … in inconsistent
  location“). `codeforge-env` schreibt jetzt `package.xml` beim Installieren und repariert bestehende Plattformen bei
  jedem Lizenzabgleich; Duplikate werden mit Löschbefehl gemeldet. Mit echtem sdkmanager geprüft. / Mirrored platforms
  get a package.xml so AGP no longer installs a duplicate.
- **Meldung bei fehlgeschlagenem `apt update`** – nennt jetzt die betroffenen Quellen (aus den `Err:`-Zeilen von apt,
  z. B. ein noch nicht veröffentlichtes Extras-Repo) statt pauschal die URL des Haupt-Repos. / apt update failures
  name the failing sources.

## [3.16.0] - 2027-01-01

### Neu / Added
- **Mehrere APT-Repos: Main, Extras, Extras2** – neben dem Haupt-Repo (gh-pages, fast am 1-GB-Limit) gibt es
  flache, signierte Repos als Assets am Release `apt-<name>` (`deb https://github.com/scto/terminal-packages-codeforge/releases/download/apt-extras ./`).
  Build-Workflow: Eingabe `apt_repo` bzw. Etappen-Flag `repo=<name>`, neuer Job `assemble_flat` mit
  `tools/apt/assemble_flat_repo.sh` (neueste Version je Paket/Architektur, Pakete aus main fallen weg, veraltete Assets
  werden gelöscht) samt Test mit echtem `apt-get`; `apt_packages_json.py` liest flache Repos. Etappen `extras-1`
  (lazygit, gitui, tig, delta, fzf, bat, eza, zoxide, starship, just, hyperfine, tokei, dust, duf, sd, jless, yq,
  glow, micro, direnv, ncdu, tree, fastfetch, ugrep) und `extras2-1` (Ruby, Lua 5.4, LuaJIT, lua-language-server,
  Erlang, Elixir, Zig, zls, texlab, Scala, Groovy). / Multiple APT repositories: flat, signed release-asset repos
  extras and extras2 next to main.
- **Paketquellen in der App** – Einstellungen → Paketmanager → „Paketquellen“: Repos hinzufügen (Vorlagen Extras/
  Extras2 oder eigene, flach oder Suite + Komponenten, Optionen wie `signed-by=`/`trusted=yes`), bearbeiten,
  ein-/ausschalten, löschen; Hinweis und Knopf „Paketlisten aktualisieren“ nach Änderungen. Schreibt
  `$PREFIX/etc/apt/sources.list` bzw. `sources.list.d/<id>.list` (atomar). / Package sources screen: add, edit,
  enable/disable and delete APT repositories.

### Behoben / Fixed
- **Suiten-Test nach dem Smali-/Groovy-Umbau** – `SuitePluginsValidTest` kennt Smali als Suite mit nachgeladenem
  Server (ohne Store-Einzelteile, ohne Formatierer); die Groovy Suite hat wieder eine Einstellungsseite
  (Protokollstufe des Rust-Servers, `RUST_LOG`). / Suite test updated for Smali/Groovy; Groovy suite log-level setting.
- **Code-Plugins mit fehlenden Berechtigungen** – Empfehlungen 1.0.1 und Hex-Editor 1.1.1 (`commands.execute`:
  „Holen“ meldete „Store nicht erreichbar“, Öffnen im Hex-Editor tat nichts), draw.io-Editor 1.1.1, Medien-, Office-
  und PDF-Betrachter 1.0.1 (`editor`) sowie Code Runner 1.0.1 (`ui`). Neue Prüfung
  `scripts/check_plugin_permissions.py` (auch in der CI) vergleicht die IDE-API-Aufrufe jedes Code-Plugins mit seiner
  plugin.json. / Code plugins declared missing permissions; new CI check for plugin permissions.

### Geändert / Changed
- **Smali Suite 1.8.0 mit dem offiziellen smali-lsp** – statt des eigenen Rust-Servers lädt die Suite
  [surendrajat/smali-lsp](https://github.com/surendrajat/smali-lsp) 2.2.0 (Release-JAR, GPL-3.0, prüfsummengesichert)
  und startet ihn mit Java (`java -XX:TieredStopAtLevel=1 -Xmx… -jar smali-lsp.jar lsp`): Diagnosen mit Quick-Fixes,
  Definition/Verwendungen, Aufruf- und Typhierarchie, Code Lens, Inlay-Hinweise, Semantic Tokens, Vervollständigung,
  Umbenennen, Formatieren. Einstellung „Sprachserver-Heap“ statt Protokollstufe. Der eigene `plugins/lsp/smali-lsp`
  und der Skill `rust-smali-lsp` sind entfernt. / Smali Suite 1.8.0 uses the official smali-lsp 2.2.0 (JVM) instead of
  the own Rust server, which was removed.
- **Groovy Suite 1.8.0 mit Rust-Sprachserver** – der Groovy Language Server läuft jetzt als Rust-Port
  [Nexus-SvK/groovy-language-server](https://github.com/Nexus-SvK/groovy-language-server) (Commit 58a84d4,
  Apache-2.0), für arm64-v8a, armeabi-v7a und x86_64 im Plugin enthalten (`bin/<abi>`, 16-KB-Seiten) – ohne JVM-Start
  und ohne Heap-Einstellung; JDK-Klassen über `JAVA_HOME` bzw. `java` im PATH (`groovy.java.home` in lsp.json). Das
  Groovy-4-JAR bleibt für „Skript ausführen“, „Syntax prüfen“ und die Konsole. `build_rust_crate.sh` baut dafür auch
  aus Git (`CRATE_GIT`). / Groovy Suite 1.8.0 bundles the Rust port of groovy-language-server; the Groovy jar stays for
  running scripts.

## [3.15.36] - 2026-12-31

### Behoben / Fixed
- **Release-Build brach ab** – R8 fand Verweise der SSH-Bibliothek (Apache MINA sshd) auf Klassen, die es auf
  Android nicht gibt (java.rmi, JMX, JAAS, optionale BouncyCastle-Teile); Regeln ergänzt, sshd bleibt erhalten.
  / Release build: R8 rules for Apache MINA sshd.

### Neu / Added
- **Empfehlungen-Plugin** (`plugins/code/recommendations`) – wie „Empfohlene Erweiterungen“ in VS Code: Seitenleiste
  „Empfohlen“ mit Plugins für den geöffneten Workspace aus `.codeforge/extensions.json`, aus `.vscode/extensions.json`
  (über 50 VS-Code-Erweiterungen zugeordnet) und aus erkannten Projektdateien, jeweils mit Grund; „Holen“ öffnet den
  Store, „Für Workspace empfehlen“/„Ausblenden“ pflegen die extensions.json, Zähler 💡 in der Statusleiste.
  Neue App-Befehle `cfm.plugins.installed` und `cfm.store.open` (Store mit Suche). / Recommendations plugin.
- **Error Lens 1.2** – Statusleiste mit Zählern und Meldung am Cursor (Tippen springt zum nächsten Problem), Befehle
  „Error Lens ein/aus“ und je Schweregrad, nächstes/vorheriges Problem (F8 / Umschalt+F8), Meldung anzeigen, Problem per
  Kommentar ignorieren (ESLint, Ruff/Flake8, Pylint, mypy, ShellCheck, TypeScript, Dart, Clippy, ktlint, Detekt/Kotlin,
  Stylelint, markdownlint), neue Anzeige-Modi „alle außer Cursorzeile“ und „Zeilen um den Cursor“, mehrzeilige Meldungen,
  nur Hinterlegung, Dateien per Glob ausnehmen. / Error Lens: status bar, toggles, navigation, ignore comments.
- **draw.io-Editor 1.1** – bearbeitbare Bilder `.drawio.svg` und `.drawio.png` (Diagramm eingebettet, wie in Draw.io
  Integration für VS Code), Export als SVG/PNG oder bearbeitbares Bild neben die Datei, neue Diagramme in allen drei
  Formaten, Einstellungen für Thema (Kennedy, Minimal, Atlas, Dunkel, Einfach, Skizze), Skizzen-Stil, Raster,
  LaTeX-Formeln und eigene Bibliotheken. / draw.io editor: editable SVG/PNG, export, themes, libraries.
- **Decompiler-Plugin** (`plugins/code/decompiler`, Engines nach dem Decompile-Modul von ZeroStudio) – Dateibaum/Editor
  → „Dekompilieren“: `.class`/`.jar` mit CFR, `.dex`/`.apk`/`.aar`/`.aab` mit JADX (wahlweise JADX auch für Jars),
  komplett auf dem Gerät. Ergebnis im Ordner `<name>-quellen` neben der Datei, durchsuchbare Liste, Antippen öffnet die
  Klasse im Editor. Erkennt die Art am Inhalt und gibt DEX nie an CFR. / Decompiler plugin (CFR, JADX).
- **Code-Plugins mit eigenen Bibliotheken** – Abhängigkeiten in der Gradle-Konfiguration `pluginLib` werden gedext und
  mit ihren Ressourcen als `libs/runtime.jar` ins Plugin-ZIP gelegt; die App lädt sie hinter `classes.dex`
  (`PluginDexPath`). Anleitung im Entwickler-Leitfaden. / Code plugins can bundle libraries (`pluginLib`).
- **Aktions-System aus ZeroStudio** – neues Modul `:libs:actions-core` (portiert aus ZeroStudio `core/actions/core`
  und `core/shortcuts/core`, AGPL-3.0): typisierte Aktionen mit Provider-Besitz, versionierte Registry,
  kontextbezogener Zustand, Aktionsbäume für Menüs/Leisten, Dispatcher mit Ausführungsrichtlinien
  (Drop/Join/Replace/Queue/Parallel, Timeout), Tasks mit Fortschritt, Suche/Verlauf/Empfehlungen und
  Tastenkürzel-Registry. Die App hält ein `ActionRuntime` (Hilt) und spiegelt jede Aktion als Befehl `action.<id>`
  ins Befehlsverzeichnis – damit in Befehlspalette, Menüs, Plugins und Agent nutzbar. Zwei fehlerhafte
  Upstream-Tests korrigiert. / Unified action system ported from ZeroStudio, bridged into the IDE command registry.
- **Git: Submodule, Fehlersuche, LFS, flacher Klon** – Git-Menü → „Submodule“ zeigt jeden Eintrag mit Zustand
  (aktuell, anderer Commit, nicht initialisiert) und bietet „Initialisieren & aktualisieren“ (alle oder einzeln) sowie
  „URLs synchronisieren“. „Fehler eingrenzen (bisect)“: guten Commit wählen, die App checkt Prüf-Commits aus, bis der
  erste fehlerhafte feststeht (Gut/Schlecht/Überspringen, danach zurück zum Branch). Git LFS über den eingebauten
  JGit-Filter: neue Dateien werden als Zeiger committet, „LFS-Dateien laden“ und Klonen holen echte Inhalte. Beim
  Klonen optional „Flach klonen“ (`--depth 1`). / Submodule status/update/sync, bisect, built-in Git LFS, shallow clone.
- **Git-Verlauf bearbeiten und durchsuchen** – Interaktiver Rebase ab einem Commit (Reihenfolge ändern, pick,
  reword, edit, squash, fixup, drop), Reflog mit „Branch hier“, „Reset hierhin“ und „Auschecken“ zum Wiederherstellen
  verlorener Commits, Commit-Suche nach Text, Autor und Pfad, Branch-Vergleich wie in einem Pull Request (voraus,
  zurück, geänderte Dateien mit Diff), Commit als Patch anzeigen/kopieren/speichern (`patches/`) und Patches
  anwenden. / Interactive rebase, reflog restore, commit search, branch compare, patch export and apply.
- **Git über SSH** – Remotes wie `git@github.com:…` oder `ssh://…` funktionieren jetzt (JGit mit Apache MINA sshd):
  Schlüssel und `known_hosts` liegen in `~/.ssh` der App-Umgebung (dieselben wie für `git`/`ssh` im Terminal), neue
  Hosts werden beim ersten Kontakt übernommen, geänderte Hostschlüssel abgelehnt. Git-Menü → „SSH-Schlüssel“ zeigt
  den öffentlichen Schlüssel zum Kopieren oder erzeugt ein Ed25519-Paar. Dazu „Push mit Optionen“ (Remote wählen,
  force-with-lease, Tags, Upstream setzen) und „Alle Remotes holen“.
  / Git over SSH with key management, push options (force-with-lease, remote, tags, upstream) and fetch all.
- **Git: Dateien im Index verwalten** – „Nicht mehr verfolgen“ (`git rm --cached`) und „Aus dem Repository löschen“
  (`git rm`) je Datei, „Unversionierte Dateien aufräumen“ (`git clean`) mit Vorschau, Auswahl, Ordnern und optional
  ignorierten Dateien. Umbenennen im Dateibaum zieht versionierte Dateien im Index nach (`git mv`, Modus bleibt);
  das Kontextmenü des Dateibaums bietet Vormerken, Nicht mehr verfolgen, Ausführbar umschalten und .gitignore.
  / Git rm, rm --cached, mv and clean with preview; Git actions in the file tree.
- **Git: Ausführungsrechte bleiben erhalten** – im gemeinsamen Speicher setzt die App `core.filemode = false` (auch
  für bestehende Repos), damit `git add` den Modus 100755 aus dem Index übernimmt statt ihn auf 100644 zu setzen. Neu:
  „Als ausführbar markieren (+x)“ / „Ausführbarkeit entfernen“ je Datei (wie `git update-index --chmod`), „+x“-Kennzeichen
  in der Änderungsliste, Moduswechsel im Diff, „Ausführungsrechte wiederherstellen“ im Git-Menü (App-Speicher) und
  automatische Markierung neuer Skripte (`gradlew`, `*.sh`, Shebang) beim Vormerken.
  / Git keeps executable bits on shared storage; toggle, show and restore the executable flag.
- **PT-Werkzeug „Compose-Multiplatform-Migration“** (`com.codeforge.plugin.cmp-migrate.tool`): prüft ein
  Jetpack-Compose-Projekt und stellt es auf Compose Multiplatform um – neues KMP-Modul mit
  `com.android.kotlin.multiplatform.library` und Compose Multiplatform 1.13 (Ziele android, jvm, ios, wasm), portable
  Dateien nach `commonMain`, `R.*` → Compose-Ressourcen (`Res.*`, Strings und Drawables nach `composeResources`),
  Version Catalog, Wurzel-Plugins, settings und App-Abhängigkeit; Bericht mit allem, was in der App bleibt (und warum).
  / New PT tool that migrates Jetpack Compose projects to Compose Multiplatform.
- **Sicherheits-Scan vor der Installation aus dem Speicher** (Plugins-Bildschirm und Store-Seitenleiste „+“): Die App
  liest das Archiv statisch – DEX-Code mit eigenem Parser (welche Methode des Plugins ruft Netzwerk, Prozesse,
  nachgeladenen Code, native Bibliotheken, Reflection, Zwischenablage, Standort/Konten, App-Installation auf) und
  Skripte (Prozesse, Netzwerk, `curl … | sh`, rekursives Löschen außerhalb des Projekts, eval, Zugriff auf fremde
  App-Daten/Schlüssel). Funde erscheinen mit Gewicht (Hinweis, Warnung, Gefahr) und Fundstelle in einem Dialog; erst
  „Installieren“ installiert. Funde in mitgelieferten Bibliotheken (Kotlin, AndroidX, R8) werden nur gezählt.
  / Static security scan (DEX calls and scripts) before sideloading a plugin.
- **Einheitlich gefärbte Ausgaben** (Build-Ausgabe, Logcat-Nachrichten, Test-Stacktraces und stdout/stderr,
  App-Meldungen): Grundfarbe nach Zeileninhalt (Fehler, Warnung, Erfolg, Kopf, Befehl, Schritt, gedämpft), Gradle-Task-
  Pfad fett mit gedämpftem bzw. rotem Ergebnis (UP-TO-DATE, FROM-CACHE, FAILED), Prozent, Dauer und URLs
  hervorgehoben, ANSI-Farben von npm/cargo/pytest übernommen statt als Steuerzeichen angezeigt.
  / Consistent colored output across build, logcat, tests and app messages (incl. ANSI colors).

### Behoben / Fixed
- **Debug-APK ließ sich nicht packen** – JGit/sshd-Bibliotheken bringen gleichnamige OSGi-Metadaten mit
  (`OSGI-INF/l10n/plugin.properties`); diese werden beim Packen jetzt ausgeschlossen. / Exclude duplicate OSGi
  metadata from JGit/sshd jars.
- Git-Unit-Tests von `:core:data` laufen mit eigenem, leerem Home-Verzeichnis und hängen nicht mehr von der globalen
  Git-Konfiguration ab (`gpg.format=ssh` ließ sie scheitern). / Git unit tests isolated from the global git config.
- **Workflow „Delete old workflow runs“:** setzt jetzt `permissions: actions: write`; mit dem standardmäßig nur
  lesenden Token scheiterte das Löschen. / Grants actions: write to the cleanup workflow.
- **Fehlende Programme von Plugins** (z. B. markdownlint → markdownlint-cli2, yamllint, VS Code Import → librsvg):
  Die App installiert die Voraussetzungen aller aktiven Plugins jetzt automatisch nach – bisher nur bei Sprach-Suiten
  und direkt nach einer Installation, ältere Plugins blieben rot markiert. Mit Wiederholungen bei Fehlschlag, nie in
  einer Schleife. Titel in der Meldungsleiste ohne doppeltes „Installiere Install …“.
  / Missing plugin programs are installed automatically for all active plugins.
- **Projektvorlagen mit Hilt** (Compose Clean, Bottom-Nav, Drawer, Notizen, Podcast): nach einem Update auf Kotlin 2.5.0
  brach der Build mit „Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0“ ab
  (google/dagger#5415, ausgelöst in Hilts Aggregations-Task). Das Convention-Plugin hebt `kotlin-metadata-jvm` jetzt in
  allen Konfigurationen auf die Kotlin-Version des Catalogs; mit Kotlin 2.5.0 gebaut und geprüft. Vorlagen 1.2.1/1.1.1.
  / Hilt templates build with Kotlin 2.5.0 (kotlin-metadata-jvm aligned to the Kotlin version).
- **Vorlage „Compose Podcast“** auf den Stand eines echten Projekts gebracht: Kotlin 2.5.0, Hilt 2.61, Compose 1.12.1
  (1.13 verlangt compileSdk 37.1), Material3 1.5.0, Lifecycle 2.11.1, Activity 1.13.1, Navigation 2.10.2, Core 1.20.0;
  `hiltViewModel` aus `androidx.hilt:hilt-lifecycle-viewmodel-compose` 1.4.0 (alter Import deprecated), Positions-Slider
  im Player mit der neuen `SliderState`-API. Mit `assembleDebug` und allen Unit-Tests ohne Warnung gebaut.
  / Compose Podcast template updated (Kotlin 2.5.0, current AndroidX, no deprecations).
- **Hell-Modus in Compose-Vorlagen** (Podcast, Clean, Bottom-Nav, Drawer, Notizen, Compose leer): Mit Androids
  „Erzwungenem Dunkel“ färbte das System die helle App dunkel um, die Vorschau-Kacheln in den Einstellungen wirkten
  vertauscht. Fenster-Theme setzt `android:forceDarkAllowed=false`; Hell/Dunkel steuert Compose.
  / Compose templates opt out of force dark so the light theme stays light.

### Geändert / Changed
- **Aufgeräumt** – gemeinsame Helfer in `:core:common` (`Shell.quote`/`quoteIfNeeded`, `ByteSizes.format`,
  SHA-256 über `Sha256Utils`) statt mehrfacher Kopien in Workspace-Aufgaben, Flutter-Befehlen, MCP-Start,
  Speicher-/Debug-/Store-/Projektinfo-Anzeige, Ubuntu-Installer, Compose-Vorschau und Plugin-Signaturen. Größen
  erscheinen überall einheitlich in KiB/MiB/GiB. Gebaute Beispiel-Plugins (`plugins/examples/out/`) sind nicht
  mehr versioniert. / Shared helpers in core:common, consistent size units, build outputs untracked.
- **Aufräumen `scripts/`:** APT-Hilfsskripte (`check-apt-consistency.py`, `bootstrap-forbidden.txt`,
  `apt_packages_json.py`, `check-group-order.py`, `rehome-large-packages.sh`, `setup-gpg-secrets.sh`, `fix-fork.sh`,
  `sync-codeforge-env-package.sh` und ihre Tests) liegen jetzt in `tools/apt/`; Pfade in `build_codeforge_repo.sh`,
  Workflow `rehome-large-packages.yml` und Doku angepasst. Abgeschlossene Versuche (Compose-Vorschau, XML→Compose,
  JDI/DAP, Init-Reihenfolge) nach `tools/spikes/`, eingecheckte `.class`-Dateien entfernt. Defekter Workflow
  `update-readme.yml` (Skript fehlte) entfernt. / Moved APT helper scripts to tools/apt and spikes to tools/spikes,
  removed the broken update-readme workflow.
- **`scripts/check_string_locales.py`** vergleicht nur noch Format-Platzhalter, `\n` und `\@` zwischen en/de;
  `\'`/`\"` hängen von der Sprache ab und galten fälschlich als Fehler (8 Fehlmeldungen weg). / String check no
  longer flags language-dependent quote escapes.
- **Sprach-Suiten 1.7:** alle 32 Suiten melden jetzt auch semantische Tokens (`semanticTokens`) als Fähigkeit, damit
  sie in den Suite-Einstellungen ein- und ausschaltbar sind; Mindest-App 3.15.30 (erst ab dort kennt der
  Manifest-Parser den Namen). / Language suites 1.7 declare semantic tokens (min. app 3.15.30).
- **Alte Agenten-Aufträge** (`.agents/agy/`, 01–61) nach `docs/toDelete/old/agents-agy/` verschoben. / Archived old
  agent task files.

## [3.15.35] - 2026-12-27

### Behoben / Fixed
- **Absturz beim Öffnen eines Projekts**, wenn die zuletzt geöffnete `.cfm-workspace`-Datei gelöscht oder
  umbenannt wurde (`FileNotFoundException` in `WorkspaceSessionStore`): der Ordner öffnet jetzt allein.
  / Crash when the last opened workspace file was deleted or renamed.

### Geändert / Changed
- **APT-Repo: Etappe `21-proot`** (`proot`, `libtalloc`, `libandroid-shmem`) für Ubuntu per PRoot – bisher fiel der
  Installer dafür auf packages-cf.termux.dev zurück; `tools/apt/packages.sh` wieder deckungsgleich mit
  `apt-stages.conf` (Etappen 19a–21). `proot` steht in `prefix-exceptions.conf` (der Treffer „com.termux“ ist nur ein
  Warntext im Binary). Das Repo führt nur aarch64 und arm. / APT repo: new stage 21-proot.
- **UI3-Nachlauf** – letzte `ListItem` durch `CfListRow` ersetzt (Dateibaum-Kontextmenü, Plugin-Abfragen,
  Test-Aktionen, Git-Zugänge, Über-Seite), einfache Filter-Chips durch `CfChip`, vier Kopfzeilen durch
  `SettingsTopBar`, fünf Dialoge im UI3-Panel, „Mit Claude nutzen“ mit UI3-Abständen und -Buttons; Ausnahmen im
  UI3-Inventar begründet.
  / UI3 follow-up: remaining list items, chips, top bars and dialogs moved to UI3 components.
- **Dokumentation auf aktuellem Stand** – README (Deutsch und Englisch) komplett neu mit neuen Bildschirmfotos (u. a.
  Asset Studio), Website-Startseite, Entwicklerhandbuch, Build-Logic, Stand (`docs/dev/status.md`, früher
  `STATUS.md`), Anwenderhandbuch und User Guide (Editoren, Workspaces, Asset Studio, Theme-Builder, SVG-/Design-Studio,
  Updates), Plugin-API-Versionen bis 11, Modulgraph und Plugin-Liste neu erzeugt, neue Übersichten `plugins/README.md`
  und `tools/README.md`; veraltete Hinweise „nicht gebaut“ entfernt. Beschreibung des xedit-Editors in den
  Einstellungen aktualisiert.
  / Documentation brought up to date: new READMEs and screenshots, website, developer and user guides.
- **Ordnerstruktur aufgeräumt** – alle Plugin-Quellen liegen unter `plugins/`: `plugins/code` (Code-Plugins, Gradle
  `:plugins:code:<name>`), `plugins/themes`, `plugins/icons`, `plugins/textmate`, `plugins/terminal`, `plugins/styles`,
  `plugins/tools`, `plugins/content`, `plugins/lsp` (Rust-Sprachserver), `plugins/project-templates`,
  `plugins/templates` und `plugins/examples`. Die APT-Bauskripte liegen in `tools/apt/`. Skripte, Tests, CI und Doku
  sind angepasst; veraltete Dokumente liegen in `docs/toDelete/old`, überflüssige in `docs/unnecesary`.
  / Repository layout cleaned up: all plugin sources under `plugins/`, APT tooling under `tools/apt/`.

## [3.15.34] - 2026-12-27

### Hinzugefügt
- plugins: Design-Studio (Frames, Import, Export SVG/PDF/HTML/PNG, Quellcode, KI-Entwurf); SVG-Studio zeichnet Frames
- themebuilder: AMOLED, Neutral-Variante und Export MaterialKolor
- assetstudio: Masken-Vorschau, Ebenen verschieben, PNG-Vordergrund, Export als ZIP/Ordner
- plugins: Plugin-API 11 (ide.ai) und SVG-Studio 2.1.0 mit KI-Auftrag und grafischem Editor

### Geändert
- domain: 60 Code-Plugins (Design-Studio)
- plugin-api: API-Abbild für ide.ai (API 11) aktualisiert

### Behoben
- svg-tools: Schachbrett aus linearen Verläufen (Plugin 2.0.3)
- svg-tools: Vorschau in fester Pixelgröße statt %/vh (Plugin 2.0.2)
- svg-tools: Vorschau zeigt das SVG (direkt eingebettet statt data:-Bild), Plugin 2.0.1

## [3.15.33] - 2026-12-27

### Hinzugefügt
- xedit: Minimap, Sticky Scroll, Regenbogen-Klammern, Zeilenabstand und LSP-Folding

## [3.15.32] - 2026-12-27

### Hinzugefügt
- xedit: Farbvorschau, Klammerpaare, Einrückungslinien, Folding, Auto-Paare und Editor-Einstellungen wie in Sora
- plugins: SVG-Studio – SVG ansehen, bearbeiten, anlegen und exportieren (svg-tools 2.0.0)

### Geändert
- xedit: Einrückung im Raw-String
- xedit: Detekt-Regeln im Farbvorschau-Test
- plugins: kmp-lsp termux-8 in Plugin 1.2.0 und Kotlin Suite 1.6.6
- Unable to import a Gradle project:

### Behoben
- svg-tools: CSS-Regex für Android (ICU) mit escapter Klammer
- editor: Syntax-Farben wieder sichtbar (Semantic-Token-Hülle meldet sich als Absender)

## [3.15.31] - 2026-12-27

### Hinzugefügt
- editor: Aufrufhierarchie (Call Hierarchy); kmp-lsp termux-6 in Plugin 1.1.0 und Kotlin Suite 1.6.5; Doku zu kmp-lsp

## [3.15.30] - 2026-12-26

### Hinzugefügt
- suites: Kotlin Suite 1.6.4 mit kmp-lsp sources/extract-sources; ${projectRoot} in Terminal-Befehlen
- editor: Semantic Tokens im LSP-Client, in Sora und xedit; xedit mit Tree-sitter, Vorkommen, Code-Lens, Links, Linked Editing, Zeilenhinweisen und Auswahlleiste

### Geändert
- sdk: Plugin-SDK der Code-Vorlagen aktualisiert (Semantic-Token-Modelle)
- suites: Kotlin Suite 1.6.3 (Queries und Grammatik von kmp-lsp, codeforge-env-Pfad für kotlin-lsp)
- update kmp-lsp-settings.json
- create kmp-lsp-settings.json

### Behoben
- editor: Kotlin-Tree-sitter-Query lauffähig, Grammatik und Queries von kmp-lsp, lsp.json liest Zed-Format
- editor: Hover-Karten mit Markdown, Meldungen in derselben Karte, kein Blame-Popup bei jedem Tipp
- codeforge-env auch mit Ubuntu auf der Android-Seite, Kotlin-LSP-Start, keine falschen Plugin-Zeitlimits

## [3.15.29] - 2026-12-26

### Behoben / Fixed
- **SVG-Studio: Schachbrett-Hintergrund fehlte** – ältere WebViews kennen `conic-gradient` nicht; das Muster entsteht
  jetzt aus linearen Verläufen (Plugin 2.0.3). / Checkerboard background now renders in older WebViews.
- **SVG-Studio zeigte keine Vorschau** – die WebView lud das SVG als `data:`-Bild bei gesperrtem Netz nicht; das SVG
  steht jetzt direkt im Dokument in fester Pixelgröße (ohne `%`/`vh`, die manche WebViews als 0 auswerten), PNG-Export
  rastert über eine Blob-URL (Plugin 2.0.2). / SVG Studio preview was blank.
- **xedit: Inlay-Hinweise nach Pinch-Zoom zu groß** – die Hinweise wachsen und schrumpfen jetzt mit dem Text. /
  Inlay hints now follow pinch zoom in xedit.
- **Syntax-Farben im Editor fehlten** – seit den Semantic Tokens verwarf sora die Ergebnisse der Analyse (falscher
  Absender), dadurch fehlten Farben, Klammerpaare und Diagnosen der Analyse in Editor und Theme-Vorschau. /
  Syntax colors were missing in the editor and theme preview.
- **Kotlin: Tree-sitter-Hervorhebung lief nie** – die Query nutzte `(null_literal)`, das die mitgelieferte
  Grammatik (tree-sitter-kotlin 0.3.x) nicht kennt; die ganze Query wurde abgelehnt und der Editor fiel auf TextMate
  zurück. Jetzt Queries und TextMate-Grammatik vom Autor von kmp-lsp, gegen die Grammatik geprüft (Funktionsnamen auch
  hinter Annotationen). / Kotlin tree-sitter highlighting never worked (unknown node `null_literal`); now uses the
  kmp-lsp author's queries and TextMate grammar, validated against the bundled grammar.
- **Hover-Karten aufgeräumt** – Markdown in Karten von Sprachservern und Plugins wird formatiert (fett, kursiv,
  Code, Links) statt als Rohtext mit `**` und Backticks; Steuerzeichen wie ANSI-Folgen in Git-Autorennamen
  verschwinden. Meldungen der getippten Stelle stehen oben in derselben Karte – das zweite, überlappende
  Diagnose-Fenster ist aus. Plugin-Hover (z. B. GitLens-Blame) erscheinen nicht mehr bei jedem Tipp, sondern über
  „Dokumentation“. / Hover cards render markdown, merge diagnostics into one card and no longer pop up plugin blame on
  every tap.
- **Kotlin LSP (JetBrains) startete mit Ubuntu nicht** – war Ubuntu die aktive Umgebung, fehlte `codeforge-env` auf
  der Android-Seite; der Sprachserver konnte die Linux-Laufzeit nicht einrichten („codeforge-env: inaccessible or not
  found“). Die App legt das Skript jetzt auch dann nach `$PREFIX/bin`; das Startskript der Kotlin Suite (1.6.3) ruft
  es über den vollen Pfad. / Kotlin LSP now finds codeforge-env when Ubuntu is active.
- **Keine falschen Zeitlimit-Fehler der Editor-Plugins** – wurde eine Anfrage an Plugins abgebrochen, weil sich Text
  oder Datei änderten, stand im Log „Zeitlimit überschritten“ mit Stacktrace; Abbrüche werden jetzt weitergereicht, nur
  echte Zeitüberschreitungen erscheinen als Warnung. / Cancelled plugin decoration requests are no longer logged as
  timeouts.
- **Absturz im Diff-Viewer** – erschien dieselbe Datei mehrfach im Diff (z. B. neu angelegt und geändert), stürzte die
  Liste mit „Key … was already used“ ab; die Einträge haben jetzt eindeutige Schlüssel. / Diff viewer no longer crashes
  on duplicate file entries.
- **Composable Map 1.0.1** – der PNG-Export brach mit „quality must be 0..100“ ab; Composables mit kleinem
  Anfangsbuchstaben (liefern Werte, z. B. `rememberX()`) sind standardmäßig ausgeblendet (Einstellung). / PNG export
  fixed; value-returning composables hidden by default.
- **Voraussetzungen über npm/pip** – fehlen `npm` oder `pip`, installiert die App zuerst `nodejs` bzw. `python-pip`
  (in Ubuntu `npm`/`python3-pip`) und erlaubt pip dort globale Installationen (PEP 668). In Ubuntu bringt `clang` jetzt
  auch `clangd` mit, `nodejs` auch `npm`. / npm/pip are installed on demand; Ubuntu gets clangd with clang.

## [3.15.28] - 2026-12-26

### Geändert / Changed
- **Editor-Werkzeugleiste aufgeräumt** – statt rund 35 Symbolen in einer scrollenden Leiste stehen fest nur noch
  Befehlspalette, Build-Stand, KI, Glühbirne (nur wenn die Datei Meldungen hat), Sprachserver-Zustand,
  Rückgängig/Wiederholen und „Weitere Aktionen“. Dieses ⋮ öffnet ein Blatt mit Kacheln in Gruppen: Datei, Bearbeiten
  (inkl. Imports), Zeilen, Navigation, Ändern, KI & Debug, Plugins. / Editor toolbar reduced to the essentials;
  everything else in a grouped “More actions” sheet.
- **Eine Leiste beim Tippen** – ist die Tastatur offen, blendet sich die Werkzeugleiste aus und die Symboltasten unten
  bekommen Rückgängig und „Weitere Aktionen“; mit Hardware-Tastatur entfallen die Symboltasten. / While typing only the
  symbol bar (with undo and more actions) is shown; hidden with a hardware keyboard.
- **Aufgeräumte Seitenleiste** – die Rail zeigt nur noch Dateien, Suche, Agent, Git und Plugins, bis zu drei
  angeheftete Einträge, „Werkzeuge“ und Terminal. Module, Layouts, Asset Studio, Theme, Projekt-Info, Abhängigkeiten
  und alle Plugin-Ansichten liegen als Kacheln im neuen Panel „Werkzeuge“; lange drücken heftet an die Rail an
  (gilt für alle Projekte). In `workbench.rail` genannte Einträge bleiben in der Rail. / Calmer rail: core panels,
  up to three pinned items and a new “Tools” panel for everything else.
- **Plugin-API 10: Orte für Plugin-Ansichten** – `contributes.views` ordnet eine Seitenleisten-Ansicht einem Ort zu
  (Reiter in Dateien, Suche oder Git, eigenes Rail-Symbol oder Werkzeuge) und blendet sie mit `when` ein
  (`gitRepository`, `gradleProject`, `flutterProject`, `projectHas:<pfad>` …). Die mitgelieferten Plugins nutzen das:
  Git Graph, GitLens, Datei-Historie, GitHub Actions und PRs als Reiter im Git-Panel, Todo Tree und Lesezeichen unter
  Suche, Composable Map, Lokale Historie, Bildergalerie und String-Editor unter Dateien. / Plugin API 10: view
  containers and `when` for sidebar views; bundled plugins become tabs in Files, Search and Git.
- **Statusleiste, Auswahl-Leiste, eigene Werkzeugleiste** – Statuseinträge der Plugins zeigen nur den wichtigsten
  Eintrag, der Rest steckt im Chip „+n“. Die Leiste bei markiertem Text hat „KI fragen“, „Mehr“ öffnet das Blatt
  „Weitere Aktionen“. Im Blatt holt langes Drücken eine Aktion fest in die Werkzeugleiste (bis zu vier). Die
  Kopfzeile zeigt nur noch ☰, Projekt, Start/Tasks/Ausgabe und ⋮ (Layout-Umwandlung, Debugger). / Collapsed plugin
  status, AI in the selection bar, pinnable toolbar actions, slimmer header.

### Geändert / Changed
- **README neu (Deutsch und Englisch) mit neuen Screenshots** – Funktionen, Plugins, Architektur und Einstieg auf dem
  aktuellen Stand; Screenshots aller Bildschirme neu erzeugt, neu dazu Projekt-Assistent und KI-Agent
  (Screenshot-Tests auf Robolectric-SDK 35), Beispielbild der Composable Map. / Rewritten README (DE/EN) with fresh
  screenshots.
- **Vorschläge für eine aufgeräumte Oberfläche** – `docs/design/UI-AUFRAEUMEN.md`: Rail mit fünf Kern-Einträgen,
  Plugin-Ansichten gesammelt und anheftbar, eine Leiste unter dem Editor je nach Tastatur, Werkzeugleiste mit vier
  Plätzen und gruppiertem ⋮-Menü. / Proposals for a calmer workspace UI.

### Neu / Added
- **Projektvorlage „Plugin · Code mit Oberfläche (UI3)“** – eigenständiges Plugin-Projekt (Android-Bibliothek mit
  Compose) mit neuem UI-SDK `codeforge-plugin-ui-sdk.jar` (`:libs:plugin-ui-api` + UI3-Bausteine,
  `build_plugin_sdk.py --ui`); Beispiel: Seitenleisten-Ansicht „TODOs“ mit Kopf, Suche, Zeilen, Badges, Leerzustand,
  Befehl und Unit-Tests. Plugin-Vorlagen 1.6.0 (Google-Maven zuerst, ohne Plugin-Portal); CI prüft auch das UI-SDK.
  / New project template "Plugin · Code with UI (UI3)" with a UI SDK jar.
- **App-Updates: Vorabversionen (Beta)** – `update.json` hat jetzt Schema 2 mit `channels.prerelease`; der
  Release-Workflow trägt Vorabversionen dort ein (stabile Releases weiter oben, ältere Apps lesen unverändert). Neuer
  Schalter „Vorabversionen anbieten (Beta)“ unter Einstellungen → Updates; das Update-Fenster kennzeichnet sie.
  / App updates: pre-release channel in update.json and a switch in the update settings.
- **Neues Plugin „Design-Studio“ (wie Figma)** – Frames in festen Größen (Smartphone, Tablet, Desktop, Web, App-Icon,
  Social-Post, Story, A4, Präsentation oder frei) auf einer Zeichenfläche: Formen, Text, Stift, Bilder, Verläufe, Ebenen;
  Lage und Größe per Zahl; Frames anlegen, umbenennen, drehen, in der Größe ändern und löschen; Vorschau je Frame;
  Quellcode als SVG (bearbeitbar), Vector Drawable, Compose und HTML; Import von SVG (als Frame), PNG, JPG, WebP und GIF;
  Export als SVG, PDF (eine Seite je Frame), HTML, PNG (frei und je Dichte), Vector Drawable und Compose; KI-Entwurf
  eines Frames. Format `.cfdesign` (lesbares SVG), öffnet aus dem Dateibaum direkt im Studio. Das SVG-Studio kann dafür
  verschachtelte Frames zeichnen (Werkzeug „Frame“, Füllung = Frame-Hintergrund, Felder X/Y/B/H).
  / New “Design Studio” plugin (Figma-like): frames, drawing, import, preview, source code, SVG/PDF/HTML/PNG export, AI draft.
- **Theme-Builder: Funktionen aus MaterialKolor** – reines Schwarz (AMOLED) für das dunkle Schema, eigene
  Neutral-Variant-Palette und Export „MaterialKolor“ (`Theme.kt` mit `DynamicMaterialTheme`, Grundfarbe, Stil,
  Kontrast, Spezifikation und festen Paletten); beides fließt auch in die Übernahme ins Projekt (`.codeforge/theme.json`).
  / Theme builder: AMOLED, neutral variant and MaterialKolor export.
- **Asset Studio: Masken, Ebenen bearbeiten, Export als ZIP/Ordner** – Vorschau aller Launcher-Masken (Kreis, Squircle,
  Abgerundet, Quadrat, Tropfen, Themed, Legacy, Play Store) mit Sicherheitszone, Vordergrund verschieben (auch im
  Adaptive-XML über Inset-Ränder), PNG als Vordergrund-Ebene, Ziel „Ins Projekt“, „Als ZIP“ oder „Als Ordner“
  (`asset-export/`). / Asset Studio: mask previews, layer editing and ZIP/folder export.
- **Plugin-API 11: KI der App für Plugins** – `IdeApi.ai` (`isConfigured`, `stream`, `complete`) mit der Berechtigung
  `ai` nutzt den eingestellten Anbieter samt Tageslimit; Plugins sehen keinen Schlüssel. / Plugin API 11: `ide.ai`.
- **SVG-Studio 2.1.0: KI-Auftrag und grafischer Editor** – „SVG mit KI“ erzeugt oder ändert Grafiken (live gestreamt,
  Vorschau, Übernehmen); neuer Reiter „Zeichnen“ mit Auswahl, Verschieben, Größe, Rechteck, Ellipse, Linie, Stift, Text,
  Füllung, Kontur, Dicke, Deckkraft, Eckenradius, Verläufen, Reihenfolge, Gruppieren, Duplizieren, Löschen, Zoom und
  Verschieben mit zwei Fingern. / SVG Studio 2.1.0 with AI prompts and a graphical editor.
- **xedit: Minimap, Sticky Scroll, Regenbogen-Klammern, Zeilenabstand und Folding des Sprachservers** – rechts eine
  Übersicht mit Syntaxfarben und sichtbarem Ausschnitt (Tippen/Ziehen scrollt), oben die Kopfzeilen der umgebenden
  Blöcke (Tipp springt hin), Klammern je Tiefe farbig, Zeilenabstand aus den Einstellungen und Faltungsbereiche über
  `textDocument/foldingRange` (sonst nach Einrückung). / xedit gains minimap, sticky scroll, rainbow brackets, line
  spacing and language-server folding.
- **xedit: Funktionen wie in Sora** – Farbvorschau (Kästchen vor Farbliteralen), Klammerpaare hervorheben,
  Einrückungslinien, Code-Folding, automatische Klammer-/Anführungszeichen-Paare, Einrückung mit Leerzeichen oder Tab,
  Zeilen-Hervorhebung, Ligaturen, Lupe, Pinch-Zoom und Tastatur-Vorschläge folgen jetzt den Editor-Einstellungen. /
  xedit now supports color previews, bracket matching, indent guides, folding, auto pairs and more editor settings.
- **SVG-Studio (Plugin `svg-tools` 2.0.0)** – `.svg` öffnet direkt im Studio: Vorschau mit Zoom, Hintergrund und
  Vollbild, Code mit XML-Farben, Live-Vorschau und Formen zum Einfügen, Farben überall ersetzen, Elementbaum mit
  Attribut-Editor, Export als Vector Drawable, Compose-ImageVector, PNG (auch je Dichte) und Data-URI, neue Dateien
  aus Vorlagen. / SVG Studio plugin: view, edit, create and export SVG files.
- **kmp-lsp termux-8** – Plugin „kmp-lsp“ 1.2.0 und Kotlin Suite 1.6.6: `@Suppress` für kmp-lsp-Warnungen samt
  Quick-Fixes, `}`-Einrückung, robuste Codeblöcke im Hover. / kmp-lsp termux-8 in the plugins.
- **Aufrufhierarchie** – Befehlspalette bzw. Editor-Menü „Aufrufhierarchie“ (wenn der Sprachserver
  `callHierarchyProvider` meldet, z. B. kmp-lsp): Sheet mit Umschalter Aufrufer/Aufgerufene und aufklappbarem Baum
  (Kinder werden beim Aufklappen geladen), Antippen springt zur Funktion bzw. Aufrufstelle. / Call hierarchy view.
- **kmp-lsp termux-6** – Plugin „kmp-lsp“ 1.1.0 und Kotlin Suite 1.6.5 laden den neuen Build (Parameternamen-Hints,
  Call/Type Hierarchy, Code-Lens „N references“, Links, Typdefinition, „Implement members“, Paketzeile beim
  Verschieben); installierte Fassungen laden ihn wegen der neuen Prüfsumme neu. `docs/dev/konfigurationsdateien.md`
  beschreibt die Fähigkeiten, optionale Einträge und `sourceJarPatterns`. / kmp-lsp termux-6 build in the plugins.
- **Kotlin Suite 1.6.4: kmp-lsp-Werkzeuge in der Befehlspalette** – „Quellwurzeln prüfen“ (`kmp-lsp sources --root`
  mit der Projektwurzel; zeigt, welche Quellordner aus `workspace.json` bzw. dem Gradle-/Maven-Layout gefunden werden)
  sowie „Bibliotheksquellen entpacken“ und dessen Probelauf (`kmp-lsp extract-sources --gradle-home` mit dem
  `GRADLE_USER_HOME` der App). Terminal-Befehle von Plugins kennen dafür den Platzhalter `${projectRoot}`.
  / Kotlin Suite commands for `kmp-lsp sources` and `extract-sources`; `${projectRoot}` in terminal commands.
- **Semantic Tokens (Färbung nach Bedeutung)** – Der LSP-Client fragt `textDocument/semanticTokens/full` ab
  (Legende des Servers, `workspace/semanticTokens/refresh`) und legt die Farben über Tree-sitter/TextMate: Typen,
  Parameter, Properties, Funktionen, Enum-Konstanten und Annotationen so, wie der Server sie auflöst; veraltete Symbole
  durchgestrichen. Beim Tippen wandern die Tokens mit, bis die neue Antwort da ist. Schalter unter Sprachserver →
  Fähigkeiten. kmp-lsp liefert sie für Kotlin, Java und Swift. / Semantic highlighting from the language server in
  both editors.
- **xedit nutzt alle Fähigkeiten wie Sora** – Tree-sitter-Färbung (dieselbe Analyse und Queries wie Sora), Semantic
  Tokens, Vorkommen des Symbols, Code-Lens, Dokument-Links, verknüpftes Bearbeiten, Test-/Vorschau-/Update-Hinweise am
  Zeilenende, Plugin-Zeilenhinweise und -Färbungen, Merge-Konflikte und eine Auswahlleiste mit Kopieren/Einfügen und den
  IDE-Textaktionen. xedit zeichnet jetzt auch Durchstreichungen; bei überlappenden Spans gewinnt der zuletzt gesetzte.
  / xedit now supports tree-sitter, semantic tokens, highlights, code lens, links, linked editing, line hints and a
  selection bar.
- **lsp.json versteht Zed-Schreibweise** – `binary: { path, arguments, env }` und `initialization_options`; eine
  ganze Zed-settings.json (z. B. die kmp-lsp-Vorlage) kann direkt als lsp.json dienen. Beispiel für kmp-lsp in
  `docs/dev/konfigurationsdateien.md`. / lsp.json reads Zed-style server entries and whole Zed settings files.
- **Plugin „Composable Map“** – Visuelle Übersicht aller `@Composable`-Funktionen eines Projekts: Seitenleiste mit
  Aufrufbaum (Wurzeln zuerst, aufklappbar), Suche, Modulfilter und Sprung zur Definition; Export als SVG und PNG
  (Spalten von den Screens bis zu den kleinsten Bausteinen, farbig nach Modul, Kurve je Aufruf, hell/dunkel,
  Zielordner einstellbar). / New plugin that maps all composables of a project and exports the overview as SVG and PNG.
- **README für jedes Plugin** – `scripts/generate_plugin_readmes.py` erzeugt aus `plugin.json` (und bei Code-Plugins
  aus dem Quelltext) eine README mit Beschreibung, Bedienung (Seitenleiste, Befehle, Menüs, Tastenkürzel, Werkzeuge,
  Sprachserver, Farbschemata, Vorlagen), Einstellungen, Voraussetzungen, Berechtigungen und Installation – für alle
  201 Plugins im Repo; `README.extra.md` ergänzt eigene Abschnitte, `--check` meldet veraltete. Die README liegt im
  Paket und dient im Store als Langbeschreibung. / Generated README for every plugin.

### Neu / Added
- **KI-Agent: Skills aus Repositorys, Marketplaces und Sammelarchiven** – Skills lassen sich jetzt auch aus
  Git-Repositorys (GitHub, GitLab, Codeberg/Gitea, Bitbucket; auch `…/tree/<zweig>/<ordner>`, geladen als Archiv),
  aus `marketplace.json`/`plugin.json` bzw. Listen mit `plugins` (Format von Claude Code; relative und
  GitHub-/Git-Quellen) und aus ZIP-Archiven mit vielen Skills in Unterordnern installieren. Jeder Ordner mit
  `SKILL.md` wird ein Skill; die Meldung nennt alle installierten und nicht installierbaren Einträge. / Agent skills
  from git repositories, marketplace/plugin manifests and multi-skill archives.

### Neu / Added
- **Workspace nach VS-Code-Vorbild abgeschlossen** – Suche und Ersetzen über alle Workspace-Ordner; Git mit Auswahl je
  Repository; „Terminal hier öffnen“ und Ordner zum Workspace hinzufügen/entfernen im Kontextmenü des Dateibaums;
  Workspace-Vertrauen mit eingeschränktem Modus (Werkzeugpfade, Sprachserver-Kommandos und Aufgaben fremder Workspaces
  erst nach Rückfrage, Hinweis „Eingeschränkt“ im Kopf); Editor-Darstellung je Ordner (Schrift, Tabs, Umbruch …
  aus `<ordner>/.codeforge/workspace.json`). / Multi-root search, git and terminal, folder management in the file
  tree, workspace trust and per-folder editor settings.

### Behoben / Fixed
- **Plugin-Voraussetzungen unter Ubuntu** – Programme, die Ubuntu anders nennt oder gar nicht paketiert, werden jetzt
  automatisch richtig installiert: `openssh` → openssh-client, `librsvg` → librsvg2-bin, `sqlite` → sqlite3,
  `android-tools` → adb; `ruff`, `taplo`, `marksman`, `neocmakelsp` aus dem neuesten GitHub-Release der Projekte
  (passend zur Architektur); Rust über rustup (stable mit rustfmt, clippy, rust-analyzer), Dart als offizielles SDK,
  Flutter stable aus Git. Fehlt ein Paket ganz, nennt die Meldung den Grund. / Plugin requirements install correctly
  under Ubuntu (name mapping, upstream releases, rustup, Dart/Flutter SDKs).

## [3.15.27] - 2026-12-25

### Behoben / Fixed
- **Absturz von Plugins mit Shell-Befehlen unter Ubuntu (z. B. Git Graph)** – Die Shell für Plugins startete die
  Bash aus dem Ubuntu-Rootfs direkt statt über PRoot („Cannot run program …/ubuntu/rootfs/usr/bin/bash“). Sie läuft
  jetzt in der gewählten Umgebung; Git Graph 1.0.1 meldet Startfehler, statt die App abstürzen zu lassen. / Plugin
  shell commands run through PRoot under Ubuntu.

### Neu / Added
- **Eigenständiges Workspace-Modell nach VS-Code-Vorbild** – Workspace-Dateien `*.cfm-workspace` mit mehreren
  gleichrangigen Ordnern (der erste ist der Hauptordner), Einstellungen, Aufgaben und Start-Konfigurationen:
  - Startseite: „Neuer Workspace“ (Name, Ordner wählen) und „Workspace öffnen“; Workspaces stehen mit eigenem Symbol und
    Ordnerzahl in „Zuletzt geöffnet“ und lassen sich umbenennen, kopieren und löschen (nur die Datei).
  - Palette: „Workspace: speichern unter …“, „Workspace-Datei öffnen“, Ordner hinzufügen/entfernen.
  - Einstellungs-Ebenen Benutzer < Workspace < Ordner, in der grafischen Konfiguration mit neuem Reiter „Ordner“.
  - Workspace-Zustand: offene Editoren (auch aus weiteren Ordnern), aktive Datei und Seitenleisten-Ansicht werden je
    Workspace gemerkt und beim Öffnen wiederhergestellt (Workspace-Dateien im App-Speicher).
  - Aufgaben (`tasks.json`/`tasks`) und Start-Konfigurationen (`launch.json`/`launch`) mit `shell` (Terminal) und
    `gradle` (Build-Panel), `preLaunchTask`, Platzhaltern und Befehlen zum Ausführen und Anlegen.
  Der VS-Code-Import bleibt als optionaler Umstieg. / Standalone workspace model (multi-root workspace files, setting
  scopes, workspace state, tasks and launch configurations).

### Behoben / Fixed
- **Absturz „ForegroundServiceDidNotStartInTime“** – Der Hintergrunddienst (Benachrichtigung bei Builds, Terminals,
  Installationen) beendete sich, wenn die Arbeit beim Start schon vorbei war, ohne vorher `startForeground` aufzurufen;
  Android 17 brach die App dann ab. Er zeigt die Benachrichtigung jetzt immer zuerst und beendet sich danach. /
  Fixed foreground service crash.
- **Paketmanager unter Ubuntu lud endlos** – Die Paketliste lief je Paket durch eine Shell-Schleife mit
  Unterprozessen; beim Ubuntu-Archiv (~60 000 Pakete in PRoot) dauerte das Minuten. Jetzt in einem awk-Lauf;
  Aktualisierbares kommt aus `apt list --upgradable`. Ohne Paketlisten (frisches Rootfs) wird zuerst `apt update`
  ausgeführt, installierte Pakete erscheinen immer. / Ubuntu package list loads quickly.

## [3.15.26] - 2026-12-25

### Geändert / Changed
- **Paketmanager folgt der gewählten Linux-Umgebung** – Ist Ubuntu gewählt, laufen Liste, Installieren, Entfernen,
  Paketlisten und Upgrade mit apt im Ubuntu-Rootfs (Ubuntu-Archiv) statt mit dem Termux-Repo; der Termux-Katalog wird
  weder abgeglichen noch angezeigt. Unter der Suche steht die Quelle der Pakete. / The package manager follows the
  selected Linux environment (Ubuntu apt when Ubuntu is selected).

### Geändert / Changed
- **renovate.json neu** – Gruppen (Kotlin/KSP, AGP, Compose, Hilt, Kotlinx, Test-Bibliotheken, GitHub Actions, je
  Rust-Sprachserver eine PR), wöchentlich montags, Sicherheits-Updates sofort; Vorlagen, Fremdcode und der
  sora-editor-Fork bleiben ausgenommen, JGit bleibt auf 6.x, verbotene Crates werden nie vorgeschlagen. /
  New Renovate configuration.

## [3.15.25] - 2026-12-25

### Neu / Added
- **Workspace, Teil 2** – Profile merken sich auch die sichtbare Ansicht der Seitenleiste und stellen sie beim Wechsel
  wieder her; Ordner-Einstellungen wirken jetzt auch auf Werkzeugläufe (`tools`) und Inlay-Hinweise; neuer Befehl
  „Workspace: VS-Code-Workspace übernehmen“ für `.code-workspace`-Dateien (Ordner und Einstellungen);
  „Konfiguration anzeigen“ listet die Ordner. / Profiles restore the sidebar view, folder settings for tools and
  inlay hints, `.code-workspace` import.
- **Profilmenü im Arbeitsbereich** – Tipp auf den Projektnamen (▾) zeigt die Workspace-Profile: wechseln, den
  aktuellen Stand als Profil speichern, Profil löschen; das aktive Profil steht neben dem Projektnamen. / Workspace
  profile menu in the header.

### Neu / Added
- **Workspace wie in VS Code** – Profile je Projekt (`.codeforge/profiles.json`: offene Dateien, aktive Datei,
  Werkbank) mit Speichern, Wechseln, Löschen und Liste in der Befehlspalette; Multi-Root über
  `workspace.json → folders` (weitere Wurzeln im Dateibaum und als `workspaceFolders` für Sprachserver);
  Ordner-Einstellungen über `<ordner>/.codeforge/workspace.json` mit Vorrang für Dateien darin. / Workspace profiles,
  multi-root folders and folder-level settings.

## [3.15.24] - 2026-12-25

### Behoben
- lsp: Server-Meldungen kürzen, Wiederholungen und KLS-Rauschen ausblenden

## [3.15.23] - 2026-12-25

### Behoben / Fixed
- **Sprachserver-Meldungen ohne Stacktrace-Flut** – Stacktraces in der Meldungsleiste sind auf erste Zeile und
  Ursache gekürzt, gleiche Meldungen eines Servers erscheinen höchstens einmal pro Minute. Bekanntes Rauschen des
  kotlin-language-server (Fehler beim Analysieren von Gradle-Skripten, die er trotz Einstellung beim Start einliest,
  „URI is excluded“ während der Indizierung) wird ausgeblendet. / LSP messages are shortened and deduplicated.
- **Terminal unter Ubuntu: Eingaben erschienen erst nach Neuzeichnen** – Beim Start der Ubuntu-Sitzung fehlte der
  Session-Client der Terminal-Activity; Ausgaben kamen an, die Ansicht wurde aber erst bei Tastatur-/App-Wechsel
  aktualisiert. / Ubuntu terminal now redraws on every keystroke.
- **Sprachserver: nicht umgesetzte Methoden** – Meldet ein Server eine Fähigkeit, die er nicht umsetzt
  (kotlin-language-server: codeLens, documentLink), fragt die Sitzung sie nach der ersten Fehlerantwort nicht mehr;
  das Protokoll bleibt frei von Stacktraces. kotlin-language-server analysiert Gradle-Skripte (`*.kts`) standardmäßig
  nicht mehr (Absturz „Failed to analyze declaration Build_gradle“, langsame Indizierung). / LSP stops repeating
  unsupported requests; KLS scripts disabled by default.
- **Ubuntu: Installiert-Status und JAVA_HOME** – Voraussetzungen wie `openjdk-21` gelten in Ubuntu als vorhanden, wenn
  das JDK im Rootfs liegt (`/usr/lib/jvm/java-21-openjdk-<arch>`); der Paketmanager zeigt in Ubuntu die Ubuntu-Pakete mit
  ihrem Installationsstand statt der Termux-Liste. Termux-JDK-Pfade in der Umgebung von Sprachservern und Werkzeugen
  (z. B. `JAVA_HOME` der Kotlin-/Java-Suite) werden in Ubuntu auf das JDK derselben Version umgeschrieben – der Kotlin
  Language Server startet wieder. / Ubuntu: correct installed state, JAVA_HOME rewritten for language servers.

## [3.15.22] - 2026-12-25

### Hinzugefügt
- onboarding: Kotlin-/Java-/XML-Suite mit Sprachserver, NDK/CMake mit allen Versionen

### Behoben
- onboarding: Benachrichtigungs-Status echt prüfen, Einstellungen öffnen

## [3.15.21] - 2026-12-24

### Neu / Added
- **Ubuntu (PRoot) für Builds, Sprachserver, Vorschau und Plugins** – Ist Ubuntu aktiv, laufen Gradle-Builds,
  Sprachserver, Compose-Vorschau (kotlinc, d8), Signierung (keytool/apksigner), Debug-Adapter, MCP-Server und
  Plugin-Werkzeuge im Ubuntu-Rootfs. Zentrale Pfade (SDK, JDK, aapt2, Kotlin, Gradle) zeigen dort ins Rootfs; da der
  App-Ordner in PRoot unter demselben Pfad eingebunden ist, gelten sie innen und außen. Android-Systemprogramme
  (logcat, adb vom System) laufen weiter direkt. Plugin-Anforderungen (`pkg`) werden in Ubuntu per apt installiert. /
  Builds, language servers, Compose preview and plugin tools run inside Ubuntu when it is active.
- **Einstellungen → Terminal → Linux-Umgebung** – Termux oder Ubuntu umschalten, Ubuntu nachträglich installieren
  (mit Fortschritt). / Switch between Termux and Ubuntu and install Ubuntu from the terminal settings.

### Behoben / Fixed
- **Onboarding: Benachrichtigungen** – Der Status zeigte immer „Erteilt“ (bei targetSdk 28 meldet Android die
  Berechtigung stets als erteilt), die Karte ließ sich daher nicht antippen. Jetzt zählt, ob Benachrichtigungen für die
  App eingeschaltet sind; ein Tipp öffnet die Benachrichtigungs-Einstellungen der App. / Notification permission status
  is now real; tapping opens the app's notification settings.

## [3.15.20] - 2026-12-22

### Hinzugefügt
- onboarding: neues Onboarding mit Profilen, Versionswahl und Warteschlange

### Behoben
- plugins: GitHub Actions/PRs 1.1.1 – Log laufender Jobs, Remote-Suche
- welcome: Projekt im Hintergrund löschen, mit Fortschritt

## [3.15.19] - 2026-12-22

### Behoben / Fixed
- **GitHub Actions / GitHub PRs 1.1.1** – Log eines laufenden Jobs zeigt einen Hinweis statt „HTTP 404 BlobNotFound“
  (GitHub liefert Logs erst nach Ende des Jobs). Das Repository wird auch gefunden, wenn das Projekt ein Unterordner ist
  oder `.git` eine Datei ist (Worktree, Submodul); die Meldung nennt den gefundenen Remote. „API-Adresse“ ist als „für
  github.com so lassen“ beschriftet. / Friendlier log message for running jobs, better remote detection.
- **Projekt löschen ohne Einfrieren** – Der Ordner wandert sofort in `.cfm/trash` und verschwindet aus der Liste; das
  eigentliche Löschen läuft im Hintergrund mit vier Threads (auf dem gemeinsamen Speicher deutlich schneller) und zeigt oben
  im Startbildschirm einen Fortschritt mit Anzahl gelöschter Einträge. Reste abgebrochener Läufe werden beim nächsten Start
  entfernt. Beim Öffnen eines Projekts laufen die ersten Dateizugriffe des Build-Panels nicht mehr auf dem Main-Thread. /
  Project deletion runs in the background with progress; project opening no longer blocks the UI thread.
- **Veraltete Tests** – Zwei Manifest-Tests erwarteten noch API 8 bzw. 38 Projektvorlagen. / Two stale manifest tests fixed.
- **Store-Prüfung** – Einreichungen mit `apiVersion` 5–9 wurden abgelehnt (nur 2–4 erlaubt), Berechtigungen nicht
  geprüft. Jetzt API 2–9, unbekannte Berechtigungen als Fehler, sensible (z. B. `git.credentials`) sowie Werkbank-Stile
  und Schrift-/Radiuswerte als Hinweis. / Store submission check accepts API 2–9 and validates permissions.
- **Genaue Vorschau mit Configuration Cache** – Projekte mit `org.gradle.configuration-cache=true` scheiterten, weil das
  Init-Skript der Vorschau Aufgaben zur Laufzeit registriert. Die Vorschau-Läufe nutzen jetzt `--no-configuration-cache`,
  normale Builds behalten den Cache. / Exact preview works with configuration cache enabled in the project.

### Neu / Added
- **Ubuntu 24.04 per PRoot** (Beta, Ergänzung zur Termux-Umgebung) – im Onboarding wählbar; installiert wird nur die
  gewählte Umgebung. PRoot aus Termux-Paketen, Ubuntu Base 24.04.x von Canonical (SHA-256 geprüft), Entpacken mit
  Fortschritt, Geschwindigkeit und Restzeit, Basispakete per apt. Terminal und `codeforge-env` laufen in Ubuntu
  (JDK aus dem Ubuntu-Archiv, Gradle und Kotlin als offizielle Distributionen, statische SDK-/NDK-Werkzeuge aus dem
  Mirror). Builds und Sprachserver in Ubuntu folgen. Details `docs/dev/ubuntu-proot.md`. / Ubuntu 24.04 via PRoot as an
  alternative environment in onboarding, terminal and codeforge-env.
- **Download-Geschwindigkeit und Restzeit** – `codeforge-env` meldet bei Downloads Größe, Geschwindigkeit (gleitendes
  5-Sekunden-Fenster) und Restzeit (`CFSDK|DL|…`, im Text „12.3 MB / 85.0 MB · 3.2 MB/s · noch 0:23“); Onboarding und
  SDK-Manager zeigen sie an. / Download speed and remaining time in codeforge-env and the install UI.
- **Einrichtung läuft im Hintergrund weiter** – die Installations-Warteschlange des Onboardings läuft in einem eigenen,
  bildschirmunabhängigen Installer; der Vordergrunddienst hält die App am Leben und zeigt „Einrichtung 3/9: JDK 21 ·
  3.2 MB/s · 0:23“ in seiner Benachrichtigung. Zurück im Onboarding geht es bei der laufenden Installation weiter. /
  Onboarding installation continues when leaving the screen or backgrounding the app.
- **Neues Onboarding** (Vorbild PhoneIDE, im CodeForge-UI3-Design): Datenschutzerklärung mit Zustimmung, Farbschema-Wahl
  auf jeder Seite, Einführung (Terminal, KI-Agent, APK-Build), Wahl der Linux-Umgebung (Termux; Ubuntu 24.04 per PRoot als
  Ergänzung angekündigt), Berechtigungen als Karten, Einrichtung der Umgebung in drei Abschnitten, Profile (Kotlin + Java,
  Flutter, Native C/C++), Speicherprüfung, Versionswahl für jedes Werkzeug (JDK, cmdline-tools, Plattform, Build-Tools,
  Platform-Tools, Gradle, Kotlin, Git, Flutter, NDK, CMake) und eine Installations-Warteschlange mit Fortschritt je
  Komponente und Live-Konsole statt des sichtbaren Terminal-Skripts. Texte in sechs Sprachen. / New onboarding with privacy
  consent, theme choice, profiles, storage check, per-tool version choice and an install queue.
- **Plugin GitLens 1.0.0** – Nach dem Vorbild von eamodio.gitlens: Blame der Cursorzeile am Zeilenende („Autor, vor 3 Tagen
  • Nachricht“, eigener Name als „Du“), Commit-Details als Hover, geänderte Zeilen gegenüber HEAD farbig hinterlegt (auch
  ungespeichert), Seitenleiste mit Commit der Zeile, Zeilenverlauf (`git log -L`), Dateiverlauf und Diffs je Commit bzw.
  zum aktuellen Stand. / New GitLens plugin: inline blame, commit hover, quick-diff line highlights, line and file history.
- **Plugin Error Lens 1.1.0** – Zeile oder nur der Bereich wird in der Farbe des Schweregrads hinterlegt, Anzeige wahlweise
  für alle Zeilen, nur die Cursorzeile oder das nächste Problem, eigene Vorlage (`$message`, `$source`, `$code`,
  `$severity`, `$count`) und Ausschlussfilter für Meldungen und Quellen. / Error Lens: line/range highlight, follow cursor,
  message template, exclude filters.
- **„Öffnen mit …“ und Plugin-Editoren (Plugin-Basis, Phase 3)** – Im Kontextmenü des Dateibaums wählt „Öffnen mit …“
  zwischen Sora, xedit und Editoren aus Plugins. Plugins zeichnen ihren Editor selbst (`EditorProvider.contentId` →
  `PluginEditorView`, API 9); mit Vorrang ≥ 2 öffnen sie passende Dateien direkt. Der Hex-Editor (1.1.0) übernimmt so
  Binärdateien (`.bin`, `.dex`, `.so`, `.class` …) und ist für alle anderen Dateien wählbar. / "Open with …" and plugin
  editors with their own view; hex editor opens binary files directly.
- **Projektvorlage „Plugin · Werkbank (API 9)“ (Plugin-Basis, Phase 5)** – Kotlin-Plugin mit Befehl nur für JSON,
  Editor-Kontextmenü, Farbschema mit Schrift und Formen, Layout-Vorlage und Ereignissen; Logik mit Unit-Test.
  / Project template for workbench plugins (API 9).
- **Themes mit Schrift und Formen (Plugin-Basis, Phase 4)** – Farbschema-Dateien (`contributes.colorThemes`) und
  `ThemeContribution` (API 9) können optional `typography` (`fontScale`, `fontFamily`, `headingWeight`) und `shapes`
  (Eckenradien je Material-3-Stufe) mitbringen; die App legt sie über die Vorgaben der UI-Dichte. Ältere Themes und
  Apps bleiben unverändert. / Color themes may set typography and corner radii (plugin base plan, phase 4).

## [3.15.18] - 2026-12-21

### Neu / Added
- **Klonen: Branch und Submodule** – Im Klon-Dialog lässt sich der Branch wählen (Eingabe oder „Branches laden“ per
  `ls-remote`, Standard-Branch markiert; leer = Standard) und per Schalter „Submodule mitklonen“ rekursiv klonen.
  / Clone dialog: choose the branch (with remote branch list) and include submodules.
- **Plugin-API 9: Git-Zugangsdaten der App** – `IdeGitApi.accessToken(host)` mit der Berechtigung `git.credentials`
  liefert das Token aus den App-Einstellungen (GitHub-Anmeldung bzw. Git-Zugangsdaten). „GitHub Actions“ und
  „GitHub Pull Requests und Issues“ (1.1.0) nutzen es, wenn im Plugin kein eigenes Token steht – kein Eintrag je Plugin
  mehr nötig. / Plugin API 9: plugins may read the app's Git host token (git.credentials); both GitHub plugins use it.
- **Projekte ohne Gradle-Wrapper** – fehlt `gradlew`, baut die App mit dem installierten Gradle (Termux-Paket
  `$PREFIX/opt/gradle` oder die neueste schon geladene Distribution in `~/.gradle/wrapper/dists`) statt abzubrechen; die
  Build-Ausgabe nennt die genutzte Version. Der Gradle Language Server nutzt in solchen Projekten ebenfalls das
  installierte Gradle und lädt keine Distribution mehr von `services.gradle.org`. Flutter-Projekte bleiben unverändert.
  / Projects without gradlew build with the installed Gradle; the Gradle language server uses it too instead of
  downloading from services.gradle.org.

### Geändert / Changed
- **Editor in settings.json/workspace.json: alle Einstellungen** – Statt 8 kennt der Abschnitt `editor` jetzt alle
  rund 50 Editor-Einstellungen (Schrift, Lineal, Faltung, Inlay-Hinweise, Tree-sitter, Sprachserver-Grenzen,
  Formatieren je Sprache, Editor-Widget …). Eine Tabelle (`EditorConfigKeys`) speist Datei-Vorlage, Konfigurations-
  ansicht, Übernahme in die App und die Plugin-API (`editor.<key>`), Werte werden geprüft. / The `editor` section now
  supports all editor settings from one shared key table.
- **Probleme: Hinweis bei fehlender Verbindung** – Meldungen wie `UnknownHostException: services.gradle.org` zeigen
  darunter „Keine Internetverbindung – … nicht erreichbar“. / Problems tab explains name-resolution failures.

### Behoben / Fixed
- **kmp-lsp meldete Fehler in gradle.properties** – Der LSP-Client gab Dateien ohne passenden Sprachserver an die
  einzige bzw. aktive Sitzung weiter; kmp-lsp las so `.properties` als Kotlin. Jetzt nur Sitzungen, deren Server die
  Sprache kann (Sprache notfalls aus der Dateiendung). / LSP routing no longer sends files to servers of another
  language (kmp-lsp no longer reports errors in gradle.properties).
- **lsp.json: Einträge für kmp-lsp und clangd** – Die Vorlagen enthielten nur `env` bzw. `args`. kmp-lsp bekommt jetzt
  `initializationOptions.indexingOptions` (`ignorePatterns`, `jarPaths`, `sourcePaths` als Hinweis) laut
  kmp-lsp-Doku; seine Fähigkeiten (Hover, Vervollständigung, Typ-Hinweise, Signaturhilfe …) sind immer aktiv und haben
  keine Schalter. clangd bekommt `fallbackFlags`, `clangdFileStatus` und die wichtigsten Argumente als Kommentar.
  Vorlagenstand 3: vorhandene Suite-Blöcke werden beim nächsten Start ersetzt. / lsp.json templates for kmp-lsp and
  clangd now list their real options; suite blocks are refreshed (template version 3).

## [3.15.17] - 2026-12-21

### Neu / Added
- **Workflows „Lint“ und „Detekt“** – manuell startbar mit Auswahl `check`/`fix` (Lint: Android Lint `lintDebug`/`lintFix`,
  ktlint `ktlintCheck`/`ktlintFormat`; Detekt: `detekt`, `detekt -PdetektAutoCorrect=true`, `detektBaseline`), optional
  nur ein Modul; Korrekturen als Patch-Artefakt, auf Wunsch direkt committet. / Manual „Lint“ and „Detekt“ workflows with
  check/fix choice, optional module, fixes as patch artifact or pushed commit.

### Behoben / Fixed
- **Genaue Vorschau: android-all-Download** – Maven Central leitet große JARs auf `gcp.mirrors.maven.org` um; der Host
  fehlte in der Hosts-Datei des glibc-Java („UnknownHostException“). Fehler wird jetzt verständlich gemeldet, und
  Gradle-Statuszeilen („> Task … SKIPPED“) erscheinen nicht mehr als Ursache. / Exact preview: android-all download
  failed on the mirror redirect; clearer error, no more task status lines as cause.
- **Compiler- und Lint-Warnungen** – veraltete APIs ersetzt (`ExposedDropdownMenuAnchorType`, AutoMirrored-Icons,
  `LocalClipboard` über `rememberTextClipboard()`, `PrimaryTabRow`, `rememberTooltipPositionProvider`, `setForced`,
  `scaledDensity`), Opt-ins, redundante Zweige, Screenshot-Test-Composables groß benannt, Icons über den Version
  Catalog. / Deprecated APIs and compiler/lint warnings cleaned up.

## [3.15.16] - 2026-12-21

### Behoben
- editor,welcome: Parameter-Hinweise über Signaturhilfe, Absturz beim Projekt-Löschen
- preview,plugins: Vorschau-Laufzeit automatisch, Live-Vorschau findet mehr Symbole, Suiten wiederholen Installation

## [3.15.15] - 2026-12-21

### Neu
- **Dokumente: Workspace-Konzept und Plugin-Basis** – `docs/dev/workspace-konzept.md` vergleicht Workspace, Einstellungen
  und Erweiterungen bei VS Code, Helix und Zed mit dem Ist-Zustand von CodeForgeMobile. `docs/dev/plugin-basis-refactoring-plan.md`
  beschreibt in Phasen den Umbau auf eine Plugin-Basis wie bei VS Code. / Documentation: workspace concept comparison
  and a phased plan for a plugin-based architecture.
- **Einstellungen: Plugins nach Store-Kategorien** – Die Plugin-Einstellungen sind nach den Kategorien des Plugin-Stores gruppiert.
  Jede Kategorie zeigt einen Info-Block mit Typ, Tags sowie Kurz- und Langtext; jede Plugin-Seite zeigt Kurz- und Langbeschreibung.
  Kategorien und Texte kommen aus dem Store-Katalog. / Settings: plugins are grouped by store category, with a category info
  block (type, tags, short and long description) and per-plugin descriptions taken from the store catalog.
- **Git: `safe.directory` wird automatisch gepflegt** – Beim Erstellen, Klonen, Importieren und in Plugin-Befehlen, die in einem
  Git-Repository laufen, prüft die App den `safe.directory`-Eintrag in der `~/.gitconfig` der Umgebung. Fehlt er oder ist er
  falsch (z. B. mit Schrägstrich oder veraltetem Pfad), wird er korrigiert; andere Einträge bleiben erhalten. / Git: the app
  now keeps the `safe.directory` entry in the environment's `~/.gitconfig` correct on create, clone, import and in plugin
  commands that run inside a repository.
- **Plugins: Beschreibung aus der README** – Liegt im Plugin-Paket eine `README.md` (oder `README.<Sprache>.md`), zeigt die
  Plugin-Einstellungsseite sie als Langbeschreibung. Der Store übernimmt sie in den Katalog. / Plugins: a `README.md` (or
  `README.<language>.md`) in the package is shown as the long description on the plugin settings page and goes into the store
  catalog.
- **Web-Store: Einordnung wie in der App** – Oberste Kategorien mit Info-Block (Typ, Tags, Kurz- und Langtext), Unterkategorien als Filter bzw. Gruppen, Tags je Plugin und ausklappbare README. Ältere Kataloge ohne Baum bleiben lesbar. / Web store: classification as in the app – top-level categories with info block (type, tags, short and long text), subcategories as filters or groups, tags per plugin and expandable README. Older catalogs without a tree remain readable.
- **Plugins: Icon, Info-Block und Info-Seite** – Jedes Plugin zeigt neben dem Namen ein Icon (eigenes Bild aus dem Paket oder eine farbige Kachel mit dem Symbol der Plugin-Art) und darunter Ersteller, installierte Version, Build-Datum, Lizenz sowie Verweise auf GitHub-Repository und Webseite. Die neue Info-Seite (Plugin antippen bzw. ⋮ → Info) hat die Reiter Beschreibung, Änderungen (CHANGELOG.md) und Lizenz. Neue optionale Manifestfelder: `repository`, `homepage`, `license`, `icon`. Der Web-Store zeigt dasselbe samt Versionsverlauf. / Plugins: icon, info block and info page – every plugin shows an icon next to its name (own image from the package or a coloured tile with the plugin type symbol) and below it the author, installed version, build date, license and links to the GitHub repository and website. The new info page (tap the plugin or ⋮ → Info) has the tabs Description, Changelog (CHANGELOG.md) and License. New optional manifest fields: `repository`, `homepage`, `license`, `icon`. The web store shows the same including the version history.
- **Einstellungen: Plugin-Zeilen mit Icon und Info-Zeile** – Unter „Plugin-Einstellungen“ zeigt jede Zeile das Plugin-Icon, den Kurztext und Ersteller · Version · Build-Datum. / Settings: plugin rows with icon and info line – every row under “Plugin settings” shows the plugin icon, the short text and author · version · build date.
- **Workspace umbenennen und duplizieren** – Am Startbildschirm (⋮ an der Projektkarte bzw. in der Detailansicht) lässt sich ein Projekt umbenennen oder duplizieren. Die Kopie lässt Build-Ausgaben (`build`, `.gradle`, `.cxx`, `node_modules`) weg und übernimmt Git-Verlauf und `.codeforge`-Einstellungen; `safe.directory` wird für den neuen Pfad gesetzt. / Rename and duplicate a workspace – on the start screen (⋮ on the project card or in the detail view). The copy skips build outputs and keeps the Git history and `.codeforge` settings; `safe.directory` is set for the new path.
- **Plugin-Empfehlungen je Projekt (`.codeforge/extensions.json`)** – Wie `.vscode/extensions.json`: `recommendations` und `unwantedRecommendations`. Die Plugins-Seitenleiste zeigt fehlende Empfehlungen unter „Empfohlen für dieses Projekt“ mit Installieren-Knopf; ⋮ an einem Plugin → „Für dieses Projekt empfehlen“ trägt es ein. / Plugin recommendations per project – like `.vscode/extensions.json`. The plugins sidebar lists missing recommendations under “Recommended for this project”; ⋮ on a plugin → “Recommend for this project” adds it.
- **Plugin-API 9 (Entwurf): Werkbank aus Beiträgen** – `WorkbenchSpi.kt` legt Befehle, Aktionen, Ansichten, Editoren, Themes, Layouts und Werkbank-Ereignisse als Andockstellen fest (Plan Phase 0). Noch ohne Verhaltenswechsel. / Plugin API 9 (draft): workbench made of contributions – extension points for commands, actions, views, editors, themes, layouts and workbench events (plan phase 0). No behaviour change yet.
- **Plugin-Basis Phase 1: Befehle, Aktionen und Ereignisse als Beiträge** – Befehle aus `WorkbenchPoints.COMMAND` erscheinen in Palette, Menüs und Agent, aber nur, wenn ihr `isAvailable` zur Lage passt; Aktionen aus `WorkbenchPoints.ACTION` landen im Editor- und Dateibaum-Kontextmenü; Werkbank-Ereignisse (Datei geöffnet/gespeichert/geschlossen, Workspace, Build) gehen an `WorkbenchPoints.EVENTS`. / Plugin base phase 1: commands, actions and events as contributions – commands appear in palette, menus and agent only when `isAvailable` matches; actions go into the editor and file tree context menus; workbench events reach `WorkbenchPoints.EVENTS`.
- **Layout der Rail aus settings.json/workspace.json** – Abschnitt `workbench` mit `rail` (Reihenfolge), `hidden` (ausblenden) und `layout` (Vorlage eines Plugins); pro Projekt überschreibbar. Gilt für eingebaute Panels und Plugin-Ansichten. / Rail layout from settings.json/workspace.json – `workbench` section with `rail`, `hidden` and `layout`; per-project override; applies to built-in panels and plugin views.
- **Farbschemata aus Code-Plugins (`WorkbenchPoints.THEME`)** – erscheinen in der Theme-Auswahl wie Schemata aus `contributes.colorThemes`; Rollen nach Material 3 oder die Aliasse `brand`, `blueprint`, `text`, `textSecondary`, `border`. Dazu ein Beispiel-Plugin für alle Werkbank-Beiträge (`docs/plugins/beispiel-werkbank/`). / Colour schemes from code plugins appear in the theme picker; plus an example plugin for all workbench contributions.
- **Plugin-Basis Phase 2 abgeschlossen: Ansichten als Beiträge** – Die Rail entsteht aus Ansichtsbeiträgen (eingebaute Panels und Plugin-Ansichten gleichberechtigt, angeordnet nach dem Layout); Plugin-Ansichten können als Reiter im unteren Panel erscheinen; Aktionen für die Editor-Leiste landen im Plugin-Menü. / Plugin base phase 2 completed: views as contributions – the rail is built from view contributions (built-in panels and plugin views alike, ordered by the layout); plugin views can appear as tabs in the bottom panel; editor toolbar actions go into the plugin menu.
- **Editoren als Beiträge (API 9)** – Sora und xedit melden sich unter `WorkbenchPoints.EDITOR` an (`cfm.editor.sora`, `cfm.editor.xedit`); Plugins können Dateien über `EditorSession` lesen, ändern und speichern. Im xedit-Editor öffnet ein langer Druck auf den Rand die Bearbeitung eines Haltepunkts. / Built-in editors registered as `EditorProvider`s; long press on the xedit gutter edits a breakpoint.
- **xedit: Haltepunkte und Git-Rand** – feste Randspalte mit Haltepunkten (Antippen setzt/entfernt, wenn der Debugger aktiv ist), angehaltener Zeile und Git-Änderungen (neu, geändert, gelöscht) wie in Sora. / xedit: breakpoints and git markers in a fixed gutter.
- **xedit im UI3-Design** – Vorschlagsliste, Infokarte und schwebende Leiste nutzen die Farben der App (Fläche, Rahmen, Text, Akzent; Auswahl in Markenfarbe 14 %), Live-Templates mit Markierung „tpl“; Suchtreffer werden im xedit-Editor hervorgehoben. / xedit in UI3: popups use the app's colours; search matches are highlighted.
- **xedit: Vervollständigung** – Vorschläge des Sprachservers, der Plugins und Live-Templates beim Tippen (nach Buchstaben und `.`), Snippets mit Sprungstellen (Tab springt weiter). / xedit: completion from language server, plugins and live templates, snippets with tab stops.
- **xedit: Diagnosen, Inlay-Hinweise und Hover** – Fehler und Warnungen werden unterstrichen (Welle oder Linie wie eingestellt), Inlay-Hinweise stehen wie in Sora und Android Studio im Text: Typ und Parameter als Pille, Ressourcenwerte kursiv, Farben mit Farbfeld. Der Editor macht ihnen echten Platz (Cursor, Auswahl, Umbruch und Antippen rechnen mit). Antippen eines Hinweises zeigt Tooltip, Ziel und „Einfügen“; Antippen eines Symbols die Hover-Karte. / xedit: diagnostics, inlay hints that take real room in the line, and hover.
- **Zweiter Editor: xedit (Vorschau)** – der Editor aus scto/xedit-app ist eingebaut (`:libs:xedit-editor`, `:libs:xedit-piecetable`) und unter Einstellungen → Editor → „xedit-Editor (Vorschau)“ umschaltbar (`editor.engine`: `sora|xedit`). Färbung mit denselben TextMate-Grammatiken und Themes wie Sora, Schrift, Größe, Tabulator, Umbruch, Zeilennummern und Farben aus dem Theme; Rückgängig, Zwischenablage, Suche, Sprünge und Symbolleiste laufen über die neue Editor-Schnittstelle `EditorSurface`. Diagnosen, Hover, Inlay-Hinweise und Vervollständigung folgen. / Second editor: xedit (preview) – built in and switchable under Settings → Editor; TextMate highlighting, theme colours, toolbar actions via the new `EditorSurface` interface; language features follow.
- **Werkbank-Stile als Plugins** – ein Plugin kann die ganze App auf einmal umstellen: Farbschema mit allen Flächen und Editor-Farben, Schrift, Zeilenabstand, Minimap, Cursor und die Reihenfolge der Seitenleiste (`contributes.workbenchStyles`). Auswahl unter Einstellungen → Erscheinungsbild → Werkbank-Stil; der aktive Stil steht in `settings.json → workbench.style`. Neue Stil-Plugins „VS Code“ und „Android Studio“ (je Hell/Dunkel, `style-plugins/`). Neue Einstellungsschlüssel `theme.density`, `editor.ligatures`, `editor.cursorAnimation`, `editor.pinLineNumbers`. / Workbench styles as plugins – one plugin restyles the whole app (colours incl. editor, font, spacing, minimap, cursor, sidebar order); pick under Appearance → Workbench style; new “VS Code” and “Android Studio” style plugins.
- **Inlay-Hinweise und Hover wie in Android Studio** – Typ- und Parameterhinweise erscheinen als dezente Pille, Ressourcenwerte (`@string/app_name` in XML, `R.string.app_name` in Kotlin/Java) kursiv, Farben als Farbfeld. Antippen zeigt Tooltip und Ziel (Antippen der Karte springt zur Definition), „Einfügen“ übernimmt die Änderungen des Hinweises. LSP vollständig: Beschriftungsteile mit Ziel und Tooltip, `textEdits`, `inlayHint/resolve`, `workspace/inlayHint/refresh`. Hover auf einem Ressourcenverweis zeigt den Wert in allen Sprachen. Je Art abschaltbar (`editor` → `inlayHints.types/.parameters/.resources`); Kotlin zeigt jetzt Typ-, Parameter- und Kettenhinweise. / Inlay hints and hover like Android Studio – type and parameter hints as subtle pills, resource values in XML and Kotlin/Java, colours as swatches; tap shows tooltip and target, “Insert” applies the hint's edits; full LSP support (label parts, textEdits, resolve, refresh); resource hover with all translations; per-kind switches.

### Behoben / Fixed

- **Tree-sitter-Färbung der Kotlin-Suite** – fehlte einer Grammatik die Query für Codeblöcke oder Klammern, lehnte android-tree-sitter die leere Query ab („Query cannot be null or blank“) und der Editor fiel auf TextMate zurück („Plugin-Grammatik kotlin nicht nutzbar“). Fehlende Queries werden jetzt durch eine leere, gültige ersetzt; gilt für Plugin- und eingebaute Grammatiken. / Fixed tree-sitter grammars without blocks/brackets queries being rejected.
- **Absturz beim Löschen eines Projekts** – `deleteRecursively` brach mit AssertionError ab, wenn ein Ordner während des Löschens verschwand oder ein Verweis war (z. B. Build-Ordner eines laufenden Gradle-Daemons). Gelöscht wird jetzt Eintrag für Eintrag, Verweise ohne ihr Ziel. / Fixed a crash when deleting a project.
- **Parameternamen als Inlay-Hinweise für Kotlin und Java** – Sprachserver ohne eigene Parameter-Hinweise (kmp-lsp liefert nur Typen) bekommen sie jetzt wie in Android Studio aus der Signaturhilfe: `text:` vor positionsgebundenen Argumenten, nicht vor einfachen Namen und nicht nach benannten Argumenten; bis zu 80 Aufrufe je Datei, nahe dem Cursor zuerst. Abschaltbar mit `inlayHints.parameters`. / Parameter-name inlay hints for Kotlin and Java via signature help.
- **Compose-Vorschau: Laufzeit automatisch, verständliche Fehler** – fehlt ein JDK, installiert die Vorschau OpenJDK 17, auf arm64 zusätzlich die Linux-Laufzeit `preview-glibc`; ein Hinweis mit Fortschritt steht über der Vorschau. Die Live-Vorschau erkennt jetzt auch `enum class`, `annotation class`, `fun interface`, `const val` und Erweiterungsfunktionen in Nachbardateien (z. B. `Variant` der Farbbibliothek). Viele fehlende Typen werden zu einer Zeile zusammengefasst, mit dem Hinweis auf „Genau (Gradle)“ für Code aus anderen Modulen oder generiertem Code (Protobuf, R). / Compose preview installs OpenJDK 17 and the glibc runtime automatically, finds enums and extension functions in sibling files and summarises unresolved references.
- **Sprach-Suiten installieren zuverlässiger** – schlägt die automatische Installation fehl (z. B. Paketverwaltung beim App-Start noch nicht bereit), folgen drei Wiederholungen im Hintergrund (20 s, 1 min, 5 min), danach beim nächsten Öffnen der App nach 2 min. / Language suites retry failed installs automatically.
- **Sprachserver aus Plugins im Terminal erreichbar** – heruntergeladene Programme wie kmp-lsp lagen nur unter `$PREFIX/opt/plugin-deps/<name>/` und fehlten im PATH. Sie werden jetzt in `$PREFIX/opt/plugin-deps/bin` verlinkt (steht im PATH des Terminals und der Werkzeuge); bestehende Installationen bekommen den Verweis beim nächsten Prüfen, beim Entfernen verschwindet er. / Plugin-downloaded programs such as kmp-lsp are now linked into `$PREFIX/opt/plugin-deps/bin` on the PATH.

## [3.15.14] - 2026-12-18

### Geändert
- **Vollständige Suite-Einträge in lsp.json, settings.json und workspace.json** – jede Sprach-Suite trägt jetzt für
  **alle** ihre Sprachserver (auch die zur Wahl stehenden, z. B. kmp-lsp, Kotlin Language Server und Kotlin LSP)
  vollständige Vorlagen ein: `settings` mit allen wichtigen Schlüsseln, `env`/`args`/`initializationOptions` und die
  möglichen Werte als Kommentar (statt leerem `"settings": {}`). Die Suite-Einstellungen in settings.json und
  workspace.json stehen mit Titel und möglichen Werten je Zeile. Ältere Blöcke werden beim nächsten Start ersetzt;
  der Konfig-Editor zeigt dieselben Schlüssel. / Language suites now add complete, commented templates for all
  their language servers and settings; older blocks are replaced automatically.

## [3.15.13] - 2026-12-18

### Neu
- **Konfiguration grafisch bearbeiten** – neue Seite Einstellungen → System → „Konfigurationsdateien“ (Befehl
  „Konfiguration: grafisch bearbeiten“): settings.json, lsp.json und workspace.json in Reitern wie in VS Code, mit Suche,
  Filter „Nur geänderte“, Abschnitten für Editor, Programme, jedes Plugin und jeden Sprachserver (Schalter, Argumente,
  Umgebung, bekannte `settings`). Geänderte Werte sind markiert und einzeln zurücksetzbar; Kommentare in den Dateien
  bleiben erhalten. / Graphical editor for settings.json, lsp.json and workspace.json (VS Code style).
- **Sprach-Suites tragen sich in die Konfiguration ein** – bei der Installation bekommt lsp.json je Sprachserver einen
  Eintrag mit seinen `settings`, settings.json und die workspace.json des geöffneten Projekts eine kommentierte Vorlage
  der Suite-Einstellungen. Die Blöcke sind markiert und verschwinden bei der Deinstallation wieder. / Language suites
  add marked entries to settings.json, lsp.json and workspace.json on install and remove them on uninstall.
- **Rust Suite 1.6.1** – installiert rust-analyzer ausdrücklich mit (Toolchain). Der Suite-Bau prüft jetzt, dass jedes
  Programm eines Sprachservers oder Formatierers über `requires` automatisch installiert wird. / Rust suite installs
  rust-analyzer; the suite build verifies every server/formatter program is installed automatically.

### Geändert
- **Befehlspalette zeigt nur, was gerade geht** – Befehle einer Sprach-Suite erscheinen nur bei passender Datei bzw.
  passendem Projekt (z. B. „Java: formatieren“ nur in Java-Dateien, Gradle-Befehle nur mit Gradle-Projekt); Befehle von
  Plugins, deren Programme fehlen, sind ausgeblendet; Git-Befehle nur in einem Git-Repository, Build-Befehle nur mit
  Build-Datei, Editor-Befehle nur mit offener Datei. / The command palette only lists commands that work in the
  current situation (file language, project, installed tools, Git).

## [3.15.12] - 2026-12-18

### Neu
- **Editor: weitere Sprachserver-Fähigkeiten** – gleiche Symbole werden beim Antippen hervorgehoben (schreibende
  Zugriffe kräftiger), Start- und End-Tag ändern sich gemeinsam (verknüpftes Bearbeiten, z. B. HTML/XML/Vue),
  Code-Lens-Hinweise erscheinen als antippbare Chips über der Zeile (z. B. „3 references“ öffnet die Verweise) und
  Dokument-Links sind antippbar (Datei oder URL öffnen). Jede Fähigkeit lässt sich je Sprachserver abschalten. /
  Editor: document highlights, linked editing, code lens and document links from language servers.
- **AIDL-Sprachserver: Umbenennen** – Typen und Methoden lassen sich projektweit umbenennen (offene und indizierte
  Dateien). / AIDL language server: rename across the workspace.
- **Sprach-Suites 1.6.0 (Kotlin 1.6.2)** – jede Suite bietet jetzt alle 13 Sprachserver-Fähigkeiten an; genutzt wird,
  was der laufende Server beim Start meldet. Die Suites setzen CodeForgeMobile 3.15.12 voraus. / Language suites:
  every suite offers all 13 capabilities (used when the server supports them); requires app 3.15.12.
- **Editor: Hover-Dokumentation beim Antippen** – tippt man auf eine Funktion, Klasse oder Variable, erscheint nach
  kurzer Pause die Dokumentation des Sprachservers als kleine Karte direkt über der Zeile (darunter, wenn oben kein
  Platz ist); sie wandert beim Scrollen mit. Tippen auf die Karte öffnet die volle Ansicht, Schreiben oder Tippen
  woanders schließt sie. Abschaltbar unter Einstellungen → Editor → „Dokumentation beim Antippen“. / Editor: tapping a
  symbol shows its hover documentation as a small card above the line (can be turned off in the editor settings).
- **Code-Plugins direkt aus dem Store** – Code-Plugins lassen sich jetzt standardmäßig direkt aus dem Store
  installieren: Download mit SHA-256-Prüfung, VirusTotal falls aktiv, Rückfrage vor jeder Installation. Wer nur
  Sideload über „+“ möchte, schaltet unter Einstellungen → Debug „Code-Plugins aus dem Store“ aus. / Code plugins
  install directly from the store by default (sideload-only can be chosen in the debug settings).

### Behoben
- **Absturz bei der Zurück-Geste: „IndexOutOfBoundsException: Index -1 out of bounds for length 1“** – bekannter
  Fehler im Predictive-Back-Handler von Navigation Compose; Navigation Compose 2.8.1 → 2.9.8. / Crash during the
  back gesture (Navigation Compose predictive back race) fixed by updating Navigation Compose to 2.9.8.
- **Eigener App-Build: „Could not find incbin file …/bootstrap-aarch64.zip“** – `embedTerminalBootstrap` kennt jetzt
  auch die Bootstrap-ZIPs als Ausgabe und lädt sie neu, wenn der build-Ordner fehlt (vorher UP-TO-DATE ohne ZIPs).
  / The bootstrap task now re-downloads the ZIPs when they are missing.
- **Systeminfo zeigte Compose BOM 2025.09.00** statt der verwendeten 2026.08.00. / System info shows the correct
  Compose BOM.
- **Kotlin Suite 1.6.1: Installation scheiterte mit „Unerlaubter Pfad in einer Sprach-Suite: bin/kotlin-lsp.sh“** – der
  Starter des JetBrains Kotlin LSP heißt jetzt `bin/run.sh`, den einzigen in Sprach-Suiten erlaubten Starter. / Kotlin
  Suite 1.6.1 installs again: the Kotlin LSP launcher is now the permitted `bin/run.sh`.

## [3.15.11] - 2026-12-17

### Neu
- **Kotlin Suite 1.6.0: Kotlin LSP von JetBrains als dritte Wahl** – neben kmp-lsp und dem Kotlin Language Server
  bietet die Suite bei der Installation jetzt den offiziellen JetBrains-Server (IntelliJ-Analyse) an. Nur arm64; die App
  lädt das Archiv von download.jetbrains.com (ca. 375 MB, entpackt 1,2 GB, SHA-256 geprüft) und startet die mitgelieferte
  JetBrains Runtime 25 über die Linux-Laufzeit (`preview-glibc`, richtet sich beim ersten Start selbst ein). Braucht
  App 3.15.11. / Kotlin Suite 1.6.0 offers JetBrains' official Kotlin LSP as a third server choice at install time
  (arm64 only, started through the glibc runtime).
- **Sprachserver: Pull-Diagnosen (LSP 3.17, `textDocument/diagnostic`)** – Fehler von Servern, die Diagnosen nur auf
  Anfrage liefern (z. B. JetBrains Kotlin LSP), erscheinen jetzt im Editor; nach dem Öffnen fragt die App bei leerem
  Ergebnis einige Male nach, `workspace/diagnostic/refresh` wird beachtet. / The LSP client now supports pull
  diagnostics.

### Geändert
- **Linux-Laufzeit `preview-glibc` enthält zlib** (`libz.so.1`, für die JetBrains Runtime). / The glibc runtime now
  includes zlib.
- **Live-Vorschau: vorgewärmter Compiler (Idee aus ZeroStudio)** – der warme Kotlin-Compiler-Daemon merkt sich
  Klassenpfad, Compose-Plugin und `d8.jar` der letzten Vorschau und kompiliert beim Öffnen der Vorschau einmal eine
  kleine Compose-Datei samt D8 im Hintergrund. Die erste echte Vorschau ist dadurch deutlich schneller (lokal gemessen
  4,5 s → 0,9 s). Unter JDK 19+ legt der Daemon zusätzlich ein CDS-Archiv an (schnellerer Neustart), und er bleibt
  länger am Leben (5 min statt 2 min, 150 statt 40 Läufe). / The live preview's warm compiler daemon now remembers the
  last classpath, Compose plugin and d8.jar and pre-compiles a small Compose file plus D8 in the background when the
  preview opens, so the first real preview is much faster; it also uses a CDS archive on JDK 19+ and lives longer.

### Behoben
- **ktlint-Plugin 1.1.0: „Paket fehlt im APT-Repo (ktlint)“** – ktlint 1.8.0 kommt jetzt als JAR von Maven Central
  (SHA-256 geprüft) und läuft mit OpenJDK 21. / The ktlint plugin now downloads ktlint 1.8.0 from Maven Central
  instead of requiring a missing APT package.

## [3.15.10] - 2026-12-17

### Behoben
- **Live-Vorschau: „cannot inline bytecode built with JVM target 11 into bytecode … 1.8“** – der Vorschau-Compiler
  übersetzt jetzt mit `-jvm-target 11`, passend zu Compose 1.12. / The live preview compiler now targets JVM 11 to
  match Compose 1.12.

## [3.15.9] - 2026-12-17

### Geändert
- **Compose BOM 2026.08.00** (Compose 1.12, Material3 Adaptive 1.3); dafür `compileSdk` 37 (targetSdk bleibt 28). /
  Compose BOM 2026.08.00 (Compose 1.12, Material3 Adaptive 1.3); compileSdk raised to 37 (targetSdk stays 28).

### Neu
- **Sieben weitere Code-Plugins nach Open-VSX-Vorbildern** (Store): Teilvergleich (Partial Diff), Regex-Tester,
  Markdown-Werkzeuge (Markdown All in One), Projektfarben (Peacock), Bild einfügen (Paste Image), SFTP-Sync und
  GitHub Pull Requests und Issues. / Seven more code plugins modelled on Open VSX extensions: Partial Diff, Regex
  Tester, Markdown tools, Project colors (Peacock), Paste Image, SFTP sync and GitHub Pull Requests and Issues.

### Behoben
- **Absturz der App in der Live-Vorschau** (`NoSuchMethodError` … `androidx.compose.runtime.Updater`), wenn das Projekt mit
  einer anderen Compose-Version gebaut wurde: Fehler des Projektcodes beim Messen, Zeichnen und Neuzusammensetzen werden
  jetzt abgefangen; die Vorschau zeigt einen Hinweis auf „Genau (Gradle)“. / The live preview no longer crashes the app
  when project code fails (e.g. a Compose version mismatch); it shows a hint to use “Exact (Gradle)”.

## [3.15.8] - 2026-12-17

### Behoben
- **Absturz beim Beenden des Vorschau-Daemons** (`InterruptedIOException` im Thread `cf-preview-daemon-err`) – der
  Leser für die Fehlerausgabe fängt das Schließen des Stroms jetzt ab. / Fixed a crash when the preview daemon was
  stopped while its stderr was being read.

## [3.15.7] - 2026-12-17

### Behoben
- **Sprachserver mit `java` (lemminx, Gradle-/Groovy-LS, java-language-server): „Cannot run program "java": error=2“** –
  das Programm wird jetzt im PATH der Server-Umgebung bzw. unter `JAVA_HOME/bin` gesucht und absolut gestartet. /
  Language servers launched as a bare program (e.g. `java`) are now resolved against the server's PATH and `JAVA_HOME`.
- **lemminx beendete sich nach ~60 s mit Exit 1** – `initialize` sendet `processId: null`; der Elternprozess-Wächter
  des Servers hielt die App für beendet. / lemminx (and other servers with a parent-process watcher) no longer exit
  after a minute: `initialize` now sends `processId: null`.

## [3.15.6] - 2026-12-16

### Behoben
- **Genaue Vorschau mit glibc-Java: „Couldn't create repository directory /data/data/com.termux/files/home/.m2“** –
  die glibc von Termux setzt Termux-Pfade ein; Render-Tests und Vorschau-Daemon bekommen jetzt `user.home`, Temp-Ordner
  und eine Hosts-Datei (DNS ohne `resolv.conf`) der App. / glibc Java now gets the app's home, temp dir and a hosts
  file, so Robolectric no longer tries the Termux home and can download android-all.

## [3.15.5] - 2026-12-16

### Geändert
- update.json: 3.15.4 (31504)

### Behoben
- build: eindeutige Zeilenschlüssel im Tests-Tab (Absturz bei doppelten Testmethoden)

## [3.15.4] - 2026-12-16

### Geändert
- update.json: 3.15.3 (31503)

### Behoben
- agent: Antworten als Markdown darstellen (Überschriften, Listen, Codeblöcke mit Kopieren)
- composepreview: warmen Renderer nach erfolgreicher Vorbereitung direkt starten
- composepreview: glibc-Java als JavaLauncher statt executable (Toolchain-Konflikt)

## [3.15.3] - 2026-12-16

### Hinzugefügt
- plugins: Runde 5 – Version Lens, Lint-Berichte, Coverage Gutters, JSON → Code, Dateiverlauf, Log-Helfer
- composepreview: Prototyp Linux-Laufzeit (glibc + JRE 21) für die genaue Vorschau

### Geändert
- update.json: 3.15.2 (31502)

### Behoben
- build,signing: apksigner-Skript aus der App starten (Shebang /bin/bash)

## [3.15.2] - 2026-12-16

### Geändert
- update.json: 3.15.1 (31501)

### Behoben
- build: EISDIR durch baselineProfiles, APK-Analyse meldet Signatur nicht mehr fälschlich ungültig
- composepreview: kein endloses „Startet … (gradle)“, Robolectric-glibc-Fehler erklärt

## [3.15.1] - 2026-12-16

### Behoben / Fixed
- **Absturz im Tests-Tab beim Scrollen** („Key … was already used“): Dieselbe Testmethode kann mehrfach im Ergebnis
  stehen (mehrere Varianten, Wiederholungen); die Zeilenschlüssel enthalten jetzt die Position. / Tests tab no longer
  crashes when the same test appears more than once.
- **KI-Agent zeigte Markdown roh** (`### Ursache`, ```` ```kotlin ````): Antworten werden jetzt dargestellt – Überschriften,
  Listen, Zitate, Trennlinien, Codeblöcke mit Sprache und „Kopieren“, Inline-Code, fett/kursiv und Links; auch während
  des Streamens (offener Codeblock). / Agent replies are now rendered as Markdown.
- **„Neu starten“ des warmen Renderers meldete „keine Startbeschreibung“**, obwohl die Vorbereitung durchlief: War
  der Gradle-Task UP-TO-DATE, blieb die Startbeschreibung unverändert und der Renderer startete nicht. Nach erfolgreicher
  Vorbereitung startet er jetzt direkt aus der vorhandenen Beschreibung. / Warm renderer now starts right after a
  successful preparation, even when the Gradle task was up to date.
- **Genaue Vorschau mit glibc-Java: „Toolchain from `executable` property does not match toolchain from
  `javaLauncher` property“** bei Projekten mit Toolchain (z. B. `jvmToolchain(17)`): Das Init-Skript setzt jetzt einen
  eigenen `JavaLauncher` (Linux-JRE 21) statt `executable`. / glibc Java now set as JavaLauncher, so projects with a
  Java toolchain no longer fail.
- **apksigner startete aus der App nicht** („Cannot run program …/apksigner: error=2“ in APK-Analyse und Signieren):
  `apksigner` ist ein Skript mit `#!/bin/bash`, das es unter Android nicht gibt; termux-exec greift nur im Terminal.
  Neuer `ScriptLauncher` (`:libs:terminal-engine`) stellt den Interpreter aus `$PREFIX/bin` voran. / apksigner now
  starts from the app (shebang interpreter mapped to `$PREFIX/bin`).
- **Release-Build: „baselineProfiles: open failed: EISDIR“:** Die APK-Suche nach `output-metadata.json` nahm wegen
  fehlender Klammern jeden Pfad unter `build/outputs/apk` – auch den Ordner `release/baselineProfiles` (AGP legt ihn
  beim Release an) – und versuchte ihn als Datei zu lesen. / Release builds: APK lookup no longer tries to read the
  `baselineProfiles` directory.
- **APK-Analyse meldete „Signatur ungültig“ ohne Prüfergebnis:** `apksigner` hatte nur 15 s (zu kurz für große APKs auf
  dem Telefon) und die Ausgabe wurde erst nach Prozessende gelesen. Jetzt 180 s, paralleles Lesen; liefert apksigner kein
  Ergebnis, zeigt die Analyse „konnte nicht geprüft werden“ samt Ausgabe statt „ungültig“. / APK analyzer no longer
  reports an invalid signature when apksigner produced no result.
- **Genaue Compose-Vorschau hing bei „Warmer Renderer – Startet … (gradle)“:** Das Build-Panel meldet den Ausgang
  angeforderter Läufe jetzt zurück (`TestRunRequestBridge.outcomes`). Scheitert oder startet die Vorbereitung bzw. das
  Rendern nicht (Build-Panel beschäftigt), zeigt die Vorschau den Grund; „Abbrechen“ beendet einen hängenden Start.
  Der Robolectric-Fehler `libdl.so.2 not found` wird erkannt und erklärt: Robolectrics native Laufzeit ist für
  glibc-Linux gebaut und lädt unter Android nicht – auf dem Gerät bleibt „Live“. / Exact Compose preview no longer
  hangs on "Starting … (gradle)"; build-panel outcomes are reported back and the Robolectric glibc error is explained.
- **Plugins mit UI3-Oberfläche stürzten im Release-Build ab** (`NoClassDefFoundError: com.codeforge.ui3.CfComponentsKt`,
  z. B. Project Manager): R8 hatte `:libs:ui3-kit` umbenannt/entfernt. Keep-Regel in `libs/plugin-ui-api/consumer-rules.pro`
  ergänzt; neue CI-Prüfung `scripts/check_plugin_keep_rules.py` stellt sicher, dass jedes von Code-Plugins genutzte
  App-Paket erhalten bleibt. / UI3 plugins crashed in release builds (missing R8 keep rule for ui3-kit); fixed and
  guarded by a CI check.

## [3.15.0] - 2026-12-16

### Geändert / Changed
- **Asset Studio – weitere Plattformen:** aus denselben Ebenen zusätzlich iOS (`AppIcon.appiconset` mit
  `Contents.json`, deckend), macOS (`.icns`, in Flutter auch `appiconset`, Raster 824/1024), Windows (`.ico` mit
  PNG-Einträgen) und Web/PWA (Favicons, `favicon.ico`, apple-touch-icon, maskierbare Icons, `site.webmanifest`,
  HTML-Ausschnitt); Flutter- und KMP-Ordner werden erkannt, sonst `app-icons/`. / Generates iOS, macOS, Windows and
  web/PWA icons from the same layers.
- **Asset Studio – Icon-Sammlungen von GitHub:** im Symbolkatalog neben den Material-Icons eigene Sammlungen
  hinzufügen (`owner/repo[/ordner]` oder GitHub-Link) oder aus Vorlagen wählen (Lucide, Tabler, Phosphor, Heroicons,
  Feather, Bootstrap, Ionicons, Fluent UI, Simple Icons); Liste per Tree-API einmal geladen und zwischengespeichert,
  SVGs über raw.githubusercontent.com (Ersatz jsDelivr), Vorschau im Raster, Übernahme als Vektor. / Icon catalog
  can add GitHub icon collections (SVG/vector XML) next to Material icons.
- **Asset Studio – Launcher-Icon aus Ebenen:** eigener Import für Vordergrund-, Hintergrund- und Monochrom-XML (auch
  SVG) neben der Adaptive-XML; die Ebenen gelten wie in Android Studio als volle 108-dp-Flächen und werden ohne
  Skalierung und ohne Inset-Wrapper als `<name>_foreground/_background/_monochrome` geschrieben; PNGs entstehen
  daraus. SVG-`currentColor` wird als Schwarz übernommen. / Asset Studio builds the launcher icon from imported
  foreground, background and monochrome layers (full 108 dp, written unchanged).

### Hinzugefügt / Added
- **Sechs Code-Plugins (Runde 5):** Version Lens (neuere Versionen in libs.versions.toml, Gradle-Skripten,
  pubspec.yaml, Cargo.toml, package.json; Aktualisieren per Schnellkorrektur), Lint-Berichte (Android Lint, Detekt,
  ktlint, SARIF als Zeilenhinweise und Seitenleiste), Coverage Gutters (Kover/JaCoCo/LCOV je Zeile, API 8),
  JSON → Code (Kotlin kotlinx/Moshi/Gson, Dart, TypeScript), Dateiverlauf (git log --follow, Diff, Vergleich,
  Wiederherstellen) und Log-Helfer (Log-Zeile für die Variable am Cursor, alle entfernen/auskommentieren).
  / Six new code plugins: Version Lens, lint reports, Coverage Gutters, JSON to code, file history, log helper.
- **Genaue Compose-Vorschau auf dem Gerät (Prototyp):** Optionale Linux-Laufzeit `codeforge-env install preview-glibc`
  (Termux-glibc 2.44 + gcc-libs, Temurin-JRE 21 aarch64, ca. 85 MB, SHA-256 geprüft) unter `$PREFIX/opt/preview-glibc`.
  `bin/java` startet das JRE über den glibc-Lader; das Init-Skript der Vorschau stellt `composePreview*`-Tasks darauf um
  (`CODEFORGE_PREVIEW_GLIBC=0` schaltet ab), der warme Renderer nutzt es ebenfalls. Bei „libdl.so.2 not found“ bietet
  die Vorschau die Installation an. Robolectrics native Bibliothek lädt damit (unter qemu geprüft); auf dem Gerät
  noch zu bestätigen. / Exact Compose preview on device (prototype): optional glibc + Linux JRE runtime.
- **Plugin-API 8:** `TextDecorationProvider` (`PluginAnnotationPoints.TEXT_DECORATION_PROVIDER`) hinterlegt
  Textbereiche im Editor farbig (Hintergrund und Rahmen, über `HighlightTextContainer` des Sora-Editors; Schriftfarbe
  bleibt beim Theme) und `IdeNavTarget.OpenProject(path)` wechselt das Projekt. Doku: `docs/plugins/api-referenz.md`
  Abschnitt 5b. / Plugin API 8: text decorations (background/border ranges) and opening a project.
- **Zehn weitere Sprachen (Grammatik + Snippets, Store):** GraphQL, Terraform/HCL, Nix, Gleam, Elixir, Haskell,
  OCaml, Julia, Solidity und C# als TextMate-Grammatik und Snippet-Paket; dazu das LSP-Plugin „GraphQL Language
  Server“ (npm `graphql-language-service-cli`, ab App 3.15.0 auf der Freigabeliste). / Ten more languages (grammar +
  snippets) and a GraphQL language server plugin.
- **draw.io-Editor (Code-Plugin):** .drawio/.dio im eingebetteten draw.io-Editor (embed.diagrams.net, JSON-Protokoll)
  bearbeiten, Speichern zurück in die Datei, optional automatisch; neue Diagramme per Befehl. / draw.io editor plugin.
- **Sechs Code-Plugins für API 8:** Project Manager (Favoriten, zuletzt geöffnet, gefundene Projekte nach Typ), Better
  Comments, TODO Highlight, Rainbow Brackets, Indent Rainbow und Blockman; alle mit Einstellungen für Farben und
  Deckkraft, Klammern/Kommentare über einen gemeinsamen fehlertoleranten Scanner. Benötigen App 3.15.0. / Six new
  API 8 code plugins: Project Manager, Better Comments, TODO Highlight, Rainbow Brackets, Indent Rainbow, Blockman.
- **Plugins, Runde 4b:** / Plugins, round 4b:
  - *Flutter-Generatoren*: Bloc, Cubit, Riverpod (Notifier, AsyncNotifier, Provider, optional @riverpod) und
    Feature-Gerüst mit Vorschau; vorhandene Dateien bleiben unangetastet. / Bloc, Cubit, Riverpod generators.
  - *ARB-Editor*: Übersetzungen als Tabelle, fehlende/leere/abweichende Platzhalter markiert, Bearbeiten,
    Hinzufügen, Umbenennen; Reihenfolge und @-Metadaten bleiben. / ARB translation table editor.
  - *Pubspec Assist*: pub.dev durchsuchen (Version, Likes, Punkte, Downloads) und in pubspec.yaml eintragen,
    danach `pub get`. / Search pub.dev and add dependencies.
  - *REST-Client 1.1.0*: Umgebungen aus `http-client.env.json`, Systemvariablen, cURL kopieren.
  - *ADB über WLAN 1.1.0*: gespeicherte Logcat-Filter (App per PID, Tag, Stufe, RegEx).
- **Plugins, Runde 4a:** / Plugins, round 4a:
  - *Git Graph* (nach mhutchie.git-graph): Commit-Graph mit Spuren und Ref-Schildchen, Details, Auschecken,
    Branch/Tag, Cherry-Pick, Revert, Reset. / Commit graph with actions.
  - *Code Runner* (nach formulahendry.code-runner): aktive Datei im Terminal ausführen (35 Sprachen, eigene Befehle).
  - *Conventional Commits*: Commit-Nachricht per Formular mit Prüfung, direkt committen.
  - *Archiv-Browser*: ZIP/JAR/APK/AAR/AAB/VSIX/TAR/TGZ/GZ durchsuchen, Texte ansehen, entpacken (Zip-Slip-sicher).
  - *PDF-Viewer* (PdfRenderer), *Office-Viewer* (DOCX/XLSX/PPTX), *Medien-Viewer* (Audio/Video mit Metadaten).
  - *SVG-Werkzeuge*: Vorschau, Verkleinern, Formatieren. *PlantUML-Vorschau* über PlantUML-Server (einstellbar).
- **Plugin Bilder-Galerie** (`image-gallery.code`, nach Image Asset Manager / Flutter Asset Viewer): alle Bilder des
  Projekts als Raster in der Seitenleiste, Suche, Format-Filter, große Vorschau mit Abmessungen, Pfad kopieren und
  Referenz (`R.drawable.x`, `@drawable/x`, Asset-Pfad) einfügen. / Image gallery sidebar plugin.
- **Plugins, Runde 3:** / Plugins, round 3:
  - *Lesezeichen* (`bookmarks.code`, nach alefragnani.Bookmarks): Zeilen markieren (🔖 am Zeilenende), springen
    (nächstes/vorheriges, über Dateien), Seitenleiste nach Datei; verschobene Zeilen werden nachgeführt. / Bookmarks
    with line markers, jumping and a sidebar.
  - *Path Intellisense* (`path-intellisense.code`, nach christian-kohler.path-intellisense): Pfad-Vervollständigung in
    Strings (`./`, `../`, `/`, Projektpfade), Hover mit Typ und Größe. / Path completion in strings, hover info.
  - *Auto Rename Tag* (`auto-rename-tag.code`, nach formulahendry.auto-rename-tag): Partner-Tag zieht beim Umbenennen
    mit (HTML, XML/Android-Layouts, Vue, Svelte, JSX/TSX, PHP). / Renames the paired tag automatically.
  - *Rechtschreibung Deutsch (cspell)* (`cspell-de.tool`, nach streetsidesoftware.code-spell-checker): Englisch plus
    Deutsch (DE oder CH), Projekt-`cspell.json` wird übernommen. / German + English spell checking with cspell.

## [3.14.1] - 2026-12-16

### Hinzugefügt / Added
- **Plugins, Runde 2:** / Plugins, round 2:
  - *EditorConfig* (`editorconfig.code`, nach EditorConfig.EditorConfig): liest `.editorconfig` (Glob-Muster, `root`,
    `unset`), stellt Tabulatorbreite und echte Tabulatoren je Datei ein (und zurück), korrigiert beim Speichern
    Zeilenenden, Leerraum am Zeilenende und die letzte Zeile; Statusleiste, Vorlage per Befehl. / Reads `.editorconfig`,
    applies indentation per file and fixes line endings, trailing whitespace and final newline on save.
  - *Lokale Historie* (`local-history.code`, nach xyz.local-history): Stand bei jedem Speichern (außerhalb des Projekts),
    Seitenleiste „Historie“ mit Diff und Wiederherstellen. / Snapshot on every save, sidebar with diff and restore.
  - *actionlint* (`actionlint.tool`): prüft GitHub-Actions-Workflows; Programm (Go, 1.7.12) für arm64-v8a,
    armeabi-v7a und x86_64 im Plugin (`build_bintools.py`). / Lints GitHub Actions workflows, binary bundled.
  - *yamllint* (über pip) und *ktlint* als Werkzeug-Plugins. / yamllint (pip) and ktlint as tool plugins.

### Behoben / Fixed
- Store: Plugins mit eingebautem Programm außerhalb der Sprach-Suiten (Harper, typos, actionlint) ließen sich nicht aus
  dem Store installieren (`FirstPartySuitePolicy` erlaubte `bin/` nur für `*-suite`); Harper und typos 1.0.1 setzen
  App 3.14.1 voraus. / Store installs of first-party plugins with bundled binaries failed; now allowed.

## [3.14.0] - 2026-12-16

### Hinzugefügt / Added
- **Neue Plugins nach VS-Code-Extensions (Open VSX):** / New plugins modelled on Open VSX extensions:
  - *Error Lens* (`error-lens.code`, nach usernamehw.errorlens): Meldungen der Sprachserver am Zeilenende, farbig nach
    Schweregrad, mit Quelle und Anzahl.
  - *Git Blame* (`git-blame.code`, nach waderyan.gitblame/GitLens): Autor, Zeit und Commit der Cursorzeile, auch für
    ungespeicherte Änderungen (`git blame --contents -`).
  - *Todo Tree* (`todo-tree.code`, nach Gruntfuggly.todo-tree): TODO/FIXME/HACK/BUG/XXX/NOTE in einer Seitenleiste mit
    Filter, Suche und Sprung; Speichern liest die Datei neu ein.
  - *ADB über WLAN* (`adb-wireless.code`, nach HanWang.android-adb-wlan): Koppeln mit Code (auch eigenes Handy über
    127.0.0.1), Verbinden, Geräte, APK installieren und starten, Logcat im Terminal; Ports aus `adb mdns services`.
  - *GitHub Actions* (`github-actions.code`, nach GitHub.vscode-github-actions): Läufe, Jobs, Schritte und Logs,
    Neustart (alle/fehlgeschlagene) und Abbruch; Repository aus `origin`, Token in den Einstellungen.
  - *Mermaid-Vorschau* (`mermaid-preview.code`, nach bierner.markdown-mermaid): Diagramme aus ```mermaid-Blöcken und
    .mmd-Dateien; Mermaid 12.4.1 wird einmalig geladen und per SHA-256 geprüft.
  - *ShellCheck* und *markdownlint* als Werkzeug-Plugins (PT-Menü); ShellCheck ist jetzt Teil des Shell-Bundles.
  - *Rainbow CSV/TSV* als Grammatiken (nach mechatroner.rainbow-csv): jede Spalte in eigener Farbe.
  - *Material Icon Theme* (PKief, MIT) als Icon-Paket mit über 1100 Symbolen (aus der VSIX, SVG → PNG).
  - *Protobuf Suite* mit protols (Rust, im Plugin), tree-sitter-proto, Grammatik und Snippets aus vscode-proto3 und
    clang-format; *typos* (Tippfehler im Code) und *Harper* (englische Grammatik) als Sprachserver mit eingebautem
    Programm (`tool-plugins/suites/build_spell.py`, `build_rust_crate.sh`).
- **Plugin-API 7: Zeilenhinweise** (`PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER`, `LineAnnotation`): Hinweise am
  Zeilenende, gezeichnet als eigener Inlay-Hint im Sora-Editor. / Plugin API 7 adds end-of-line annotations.
- **Warmer Renderer für die genaue Compose-Vorschau:** Die App startet den Vorschau-Daemon von compose-ai-tools
  (compose-preview-daemon, Protokoll v2) direkt aus `build/compose-previews/daemon-launch.json` und hält die
  Robolectric-JVM warm. „Vorbereiten“ führt einmal `composePreviewDaemonStart` + `composePreviewDiscover` im Build-Panel
  aus; danach kompiliert der Daemon im Prozess (Build Tools API, bei KSP/KAPT über `composePreviewCompile`) und rendert
  ohne Gradle-Lauf. Speichern rendert automatisch neu; Startfortschritt, Renderzeit und Fehler je Vorschau stehen im
  Bereich, nach 10 Minuten ohne Nutzung beendet sich der Daemon. / Warm preview daemon: one Gradle bootstrap, then
  in-process compile and render without Gradle, re-render on save.
- **Compile-Sperre vor dem Rendern:** Meldet der Sprachserver Fehler in der Datei (oder schlägt das Kompilieren im
  Daemon fehl), rendert die Vorschau nicht, sondern listet die Fehler mit Sprung zur Zeile. Neu:
  `LspClientRepository.diagnosticsFor(path)`. / Compile-error gate using LSP diagnostics, with jump-to-line.
- **Vorschau-Status an den `@Preview`-Randsymbolen:** Das Auge neben einer `@Preview`-Funktion wird grün, wenn die
  genaue Vorschau gerendert ist, und rot bei einem Fehler. / Gutter icons show rendered/failed state of exact previews.

### Geändert / Changed
- APT-Build: `prepare-runner` entfernt die Microsoft-Paketquellen des Runner-Images vor `apt-get update` (403 brach den
  Assemble-Schritt ab). / Runner drops Microsoft apt sources that returned 403.
- Bereich der genauen Vorschau auf UI3 umgestellt (`CfCard`, `CfPrimaryButton`, `CfListRow`, `CfEmptyState`). /
  Exact preview pane migrated to UI3.

## [3.13.3] - 2026-12-15

### Geändert / Changed
- **Genaue Compose-Vorschau bei Compose-Multiplatform-Modulen:** compose-ai-tools rendert KMP-Module (z. B. `:shared` der
  KMP-Vorlage) immer mit Skiko (Desktop), dessen native Bibliothek unter Android nicht lädt – der Lauf scheiterte mit
  „Cannot find libskiko-linux-arm64.so“. Die Vorschau erkennt solche Module jetzt, startet keinen aussichtslosen
  Gradle-Lauf mehr und verweist auf die schnelle Vorschau. / Exact preview explains that Compose Multiplatform modules
  cannot be rendered on Android (Skiko) instead of running a failing Gradle build.
- **Logcat im Build-Panel nach UI3-Vorgabe:** statt einer Karte je Eintrag kompakte Monospace-Zeilen (11 sp) mit
  3-dp-Streifen in Level-Farbe, Kopf „Zeit Level Tag pid-tid“ und umbrechender Nachricht; Warnungen/Fehler farbig,
  Abstürze getönt mit anklickbaren Stack-Frames. Werkzeugleiste als `CfToolbar`, Level-Chips V D I W E, Paket-,
  Absturz- und Quell-Chip statt Material-FilterChips; keine Schrift unter 11 sp mehr.
  / Logcat panel redone per UI3 spec: compact monospace rows with level stripe instead of cards.

## [3.13.2] - 2026-12-15

### Hinzugefügt / Added
- **„Gradle-Cache reparieren“ im Build-Panel:** Scheitert ein Build an einem beschädigten Gradle-Cache (z. B. „Could not
  deserialize analysis from a file …/transforms/…/instrumentation-hierarchy.bin“, meist nachdem Android einen Build
  beendet hat), zeigt die Ausgabe einen Hinweis mit Schaltfläche: Daemons beenden, die betroffenen Cache-Ordner unter
  `~/.gradle/caches` löschen, Build wiederholen. Geladene Abhängigkeiten bleiben erhalten.
  / "Repair Gradle cache" in the build panel for corrupted transform caches.

## [3.13.1] - 2026-12-15

### Behoben
- **Suiten installierten ihre Programme nicht automatisch:** Bestätigte man im Auswahldialog den vorgegebenen
  Sprachserver (z. B. kmp-lsp), änderten sich die aktiven Beiträge nicht und die automatische Installation lief nie an
  (nur „Voraussetzungen installieren“ half). Der Auto-Installer reagiert jetzt auch auf die Einstellungen der Suiten.
  Zudem fiel die Installation des gewählten Sprachservers weg, wenn für dieselbe Suite noch ein Lauf aktiv war (Store
  installiert z. B. ktfmt, während man den Sprachserver bestätigt) – sie wird jetzt dahinter eingereiht.
  / Suites now install their programs automatically after confirming the language server, also while another install
  for the same suite is running.

## [3.13.0] - 2026-12-15

### Hinzugefügt / Added
- **Code-Plugin Hex-Editor** (`code-plugins/hex-editor`, API 5) nach dem Vorbild von VS Code Hex Editor: Hex- und
  Textspalte (4/8/16 Bytes pro Zeile), Daten-Inspektor (binär, oktal, (u)int8–64, uint24, float32/64, UTF-8/16,
  Unix-Zeit; Little/Big Endian), Suche nach Text oder Byte-Mustern mit `??`, Gehe zu Offset (hex, dezimal, relativ),
  Ersetzen/Einfügen/Anhängen/Löschen mit Rückgängig/Wiederholen und Speichern. Öffnen über Dateibaum-Kontextmenü,
  Editor-Menü, Befehlspalette (Strg+Alt+H); für Dateien im Editor zusätzlich die Vorschau „Hex-Ansicht“.
  / Hex editor code plugin modelled on VS Code Hex Editor.
- **Sprach-Suiten Vue, Svelte, Astro und Gradle:** Vue (Vue Language Tools 2/Volar, Prettier), Svelte (Svelte Language
  Server) und Astro (Astro Language Server) mit Tree-sitter, TextMate, Snippets und Befehlen (Projekt anlegen, npm install,
  Dev-Server, Build, vue-tsc/svelte-check/astro check); Gradle-Suite für `.gradle`-Skripte mit dem Gradle Language Server aus
  VS Code (stdio-Build in codeforge-tools) und Befehlen für die üblichen Gradle-Aufgaben. `.gradle` gehört jetzt zur
  Gradle-Suite (Groovy-Suite 1.5.1).
- **Sprachserver-Plugins Tailwind CSS, Angular und marksman** (zusätzlich startbar neben HTML/CSS/TS).
- **Plugin-Manifest: `initializationOptions` für Sprachserver** (mit Platzhaltern `${home}`, `${deps}`, `${pluginDir}`,
  `${setting:…}`); Angaben aus lsp.json/workspace.json gewinnen.
  / Vue, Svelte, Astro and Gradle suites; Tailwind CSS, Angular and marksman LSP plugins; LSP `initializationOptions` in
  plugin manifests.

### Geändert / Changed
- **Markdown-Suite 1.5.1:** marksman ist der Standard-Sprachserver; der VS-Code-Markdown-Server bleibt wählbar (er
  braucht vom Editor `markdown/parse` und liefert sonst nur einen Teil der Funktionen). Store-Freigabeliste um
  `marksman`, `@vue/language-server@2`, `svelte-language-server`, `@astrojs/language-server`,
  `@tailwindcss/language-server` und `@angular/language-server` erweitert.
  / Markdown suite defaults to marksman; store allowlist extended.

### Behoben
- **Git im gemeinsamen Speicher:** Repos unter `/storage/emulated/…` bzw. `/sdcard` nutzt JGit jetzt ohne symbolische
  Links (`core.symlinks = false`). Kein abgelehnter `tmplink`-Versuch mehr beim Anlegen, Klonen von Repos mit Links
  bricht dort nicht mehr ab. Der Projekt-Assistent weist auf Speicherorte im gemeinsamen Speicher hin.
  / Git on shared storage works without symbolic links; the project wizard warns about shared-storage locations.

## [3.12.1] - 2026-12-15

### Behoben
- **Absturz beim Markieren in der Meldungsleiste:** Wechselte eine Gruppe während des Markierens von „läuft“ zu
  „fertig“ (z. B. beim Update auf platform-tools 37.0.2), klappte sie automatisch zu und die App stürzte ab
  (`NoSuchElementException: Cannot find value for key` im SelectionManager). Eine berührte Gruppe bleibt jetzt offen.
  / Fixed a crash when selecting text in the message bar while an install finished.

### Hinzugefügt / Added
- **Neue Sprach-Suiten (8) mit VS-Code-Sprachservern:** Groovy (groovy-language-server, als JAR in codeforge-tools
  gebaut; Skripte ausführen, Syntax prüfen, Gradle-Befehle), HTML, CSS/SCSS/Less und Markdown (vscode-langservers-extracted,
  Prettier), Go (gopls, gofmt), PHP (Intelephense), SQL (sql-language-server, sql-formatter mit Dialektwahl, SQLite) und
  Dockerfile (dockerfile-language-server-nodejs). Jede Suite bringt Tree-sitter-Bibliothek und Queries (ABI 14, vier ABIs),
  TextMate-Grammatik, Snippets, Befehle für die Befehlspalette und eine Einstellungsseite mit. Die JSON-Suite bietet
  zusätzlich den VS-Code-JSON-Server zur Wahl neben light-json-lsp. Die Store-Freigabeliste kennt dafür die Pakete
  `php`, `sqlite`, `intelephense`, `sql-language-server`, `sql-formatter` und `dockerfile-language-server-nodejs`.
  / 8 new language suites (Groovy, HTML, CSS/SCSS/Less, Markdown, Go, PHP, SQL, Dockerfile) with VS Code language servers.
- **Projektvorlage „Compose · Leere Activity“** (`compose-empty`): wie „Empty Activity“ in Android Studio – ein Modul,
  Compose-BOM (Compose 1.12), Material 3, Edge-to-Edge, `Scaffold`, `AppTheme` mit dynamischen Farben, Version Catalog,
  AGP 9, Unit- und Compose-UI-Test. Lokal gebaut (APK, Tests, Lint). / New "Compose · Empty Activity" project template.

## [3.12.0] - 2026-12-13

### Hinzugefügt / Added
- **Projektvorlage Kotlin Multiplatform · Compose** (`kmp-compose-app`): Aufbau wie der KMP-Assistent von Android
  Studio (AGP 9) – `:shared` mit gemeinsamer Compose-Oberfläche und `HomeViewModel` (Android über
  `com.android.kotlin.multiplatform.library`, JVM, iOS, JS, Wasm), `:androidApp`, `:desktopApp` (Hot Reload),
  `:webApp`, `iosApp` (SwiftUI). Lokal gebaut: Android-APK, JVM-Tests, Desktop, JS und Wasm. / New KMP project template
  following the Android Studio wizard (AGP 9 layout).
- **App-Sprache wählbar:** Auf der ersten Seite der Einführung zeigt eine Sprachauswahl („🌐 Deutsch ▾“) die
  verfügbaren App-Sprachen; neu sind Dänisch, Französisch, Italienisch und Chinesisch (maschinell übersetzt, fehlende
  Texte fallen auf Englisch zurück). Ab Android 13 auch unter „App-Sprache“ in den Systemeinstellungen. / Language picker
  in onboarding; new Danish, French, Italian and Chinese translations (machine-translated).
- **GitHub-Manager:** Anmeldung mit Nutzername und Personal Access Token (wird bei GitHub geprüft und verschlüsselt
  gespeichert), Übersicht mit Profil, Scopes, Konto-Kacheln, Schnellaktionen, zuletzt geänderten Repositories und
  API-Kontingent (nach unten ziehen aktualisiert), Seitenleiste mit allen geplanten Bereichen, Verbindungsart und
  Abmelden. Erreichbar unter Einstellungen › Git › GitHub-Manager. / GitHub manager with token sign-in, dashboard and
  drawer.
- **Theme-Builder – Typografie, Formen, Verläufe, Theme.kt:** neue Reiter für Schriften (Überschrift/Fließtext),
  Größe, Strichstärken und Buchstabenabstand, Eckenradien (abgerundet/abgeschrägt), benannte Verläufe aus Rollen,
  eigenen Farben oder Hex sowie „Erweiterungen“ (eigene Farben mit Angleichung an die Grundfarbe, Namen von
  Theme-Funktion und Erweiterungsobjekt, Teile an/aus). Export „Theme.kt“ erzeugt eine vollständige Datei mit
  Farbschemata, `AppTypography`, `AppShapes`, `ExtendedColors`, `AppGradients`, `CompositionLocal`s und
  `MaterialTheme.extendedColors`/`.gradients`. Die Vorschau übernimmt Typografie und Formen. / Theme builder: typography,
  shapes, gradients, custom colors and a complete Theme.kt export with customizable extensions.
- **Asset Studio – Launcher-Icon aus XML-/SVG-Satz:** „XML-/SVG-Satz importieren“ nimmt mehrere Dateien gemeinsam an
  (`ic_launcher.xml`, `…_background.xml`, `…_foreground.xml`, optional `…_monochrome.xml` und `colors.xml`) und löst
  die Verweise ohne geöffnetes Projekt auf; fehlende werden gemeldet. Vektoren mit Verläufen (`<aapt:attr>`),
  `fillType` und transparenter Füllung werden korrekt gelesen und gerendert. SVG-Dateien werden überall (Quelle,
  Ebenen, Satz) in Vektor-XML umgewandelt (Formen, Gruppen, Transformationen, Verläufe). Neue Ausgabe-Wahl
  „Adaptive-XML + PNG“ oder „Nur PNG“ (mdpi–xxxhdpi, rund und eckig), dazu `<name>-playstore.png` (512 px).
  Importierte 108-dp-Ebenen erscheinen in Vorschau und PNGs wie auf dem Gerät. Nach dem Erzeugen bietet das Studio an,
  `android:icon`/`android:roundIcon` im Manifest zu setzen. / Asset Studio imports a picked XML/SVG launcher set,
  converts SVG to vector XML, renders gradients, exports PNG-only or adaptive + PNG incl. a 512 px Play Store icon and
  offers to update the manifest.

### Behoben
- **Veralteter `URL(String)`-Konstruktor** in `ai-client`, `agent`, `mcp`, `core:data` durch `URI.create(…).toURL()`
  ersetzt. / Replaced the deprecated `URL(String)` constructor.
- **Build-Warnung in build-logic:** `DownloadUtils` nutzt `URI.create(…).toURL()` statt des veralteten
  `URL(String)`-Konstruktors. / `DownloadUtils` no longer uses the deprecated `URL(String)` constructor.

## [3.11.2] - 2026-12-13

### Behoben
- **Build auf dem Gerät – protoc:** `:core:datastore` ermittelt `protoc` jetzt selbst: auf Android das Paket
  `protobuf` aus dem CodeForge-/Termux-Präfix bzw. `PATH` (unabhängig von der Daemon-Umgebung), sonst das
  Maven-Artefakt; Vorrang hat `-Pcodeforge.protoc=…` oder `PROTOC`. Fehlt es, erklärt eine klare Meldung
  `pkg install protobuf`. / The on-device build now finds `protoc` from the CodeForge/Termux prefix or `PATH` instead
  of the glibc Maven binary; override via `-Pcodeforge.protoc` or `PROTOC`.
- **Build-Warnungen:** veraltete Gradle-Delegaten (`by tasks.registering`, `by configurations.creating`) und
  Projekt-Abhängigkeit per `Project`-Objekt (Dokka) ersetzt; Annotationen an Konstruktor-Properties gelten
  projektweit für Parameter und Feld (`-Xannotation-default-target=param-property`, KT-73255); doppeltes
  `Json`-Objekt in `ThemeExport` entfernt; die AGP-Warnung zu `android.aapt2FromMavenOverride` wird bei Builds aus
  der App unterdrückt. Plugin-Vorlagen 1.4.0 ohne veraltete Delegaten. / Fixed Gradle 10 deprecations, KT-73255
  annotation warnings, a redundant Json instance and the aapt2-override AGP warning; plugin templates 1.4.0.

## [3.11.1] - 2026-12-13

### Behoben
- **Voraussetzungen der Sprach-Suiten:** Mehrere aus dem Store installierte Suiten starteten ihre Installationen
  gleichzeitig – die Paketverwaltung verträgt das nicht, Programme blieben „fehlend“ (z. B. lemminx, libxml2-utils,
  kmp-lsp). Alle Installationen laufen jetzt über eine Sperre nacheinander, und ein fehlgeschlagenes Programm bricht
  die übrigen nicht mehr ab. / Requirement installs are serialized and no longer stop at the first failure.
- **Herkunft in der Plugin-Liste:** „tool-pluginssuites“ wird als „tool-plugins/suites“ angezeigt. / Builder path keeps
  its slashes.

## [3.11.0] - 2026-12-13

### Behoben
- **Sprach-Suiten aus dem Store:** Die Installation brach mit „Nur deklarative oder Sandbox-Plugins erlaubt: Enthält
  ausführbare Datei“ ab. Eigene Suiten (`com.codeforge.plugin.*-suite`, Herausgeber codeforge) dürfen jetzt genau
  ihre Tree-sitter-Bibliotheken (`native/<abi>/lib*.so`) und Sprachserver (`bin/<abi>/…`, `bin/run.sh`) mitbringen;
  Plugin-Code bleibt verboten, alle anderen Store-Regeln gelten weiter. `libxml2-utils` steht auf der Freigabeliste
  (XML-Suite). / First-party language suites install from the store.

### Hinzugefügt / Added
- **Theme-Builder nach dem Vorbild von MaterialKolor:** Kopf mit großer Grundfarbe, HCT-Werten und Hinweis, wenn die
  Primärfarbe ruhiger als die Grundfarbe ist; Mischen (zufällige Grundfarbe, Stil und eigene Paletten sperrbar),
  Rückgängig, Einfügen von Farbe oder Theme-JSON; Stil-Raster mit Musterfarben, Beschreibung und neuem Stil CMF (2026);
  Kontrast „Reduziert“ mit Anzeige des Verhältnisses (AA/AAA); Spezifikation 2021/2025; Reiter App, Komponenten,
  Rollen, Paletten und Kontrast; Vorschau hell, dunkel oder geteilt mit verschiebbarem Trenner; „Code exportieren“
  (Compose, XML, JSON). / Theme builder modelled on MaterialKolor: shuffle, undo, paste, style grid with CMF, reduced
  contrast, 2021/2025 spec, tabs, split preview and code export.
- **Sprach-Suiten im Store:** alle 19 Suiten (Version 1.5.0) stehen jetzt unter „Werkzeuge › Sprach-Suiten“ und
  lassen sich direkt aus dem Store installieren und aktualisieren (Kategorie `tool`, daher auch mit 3.10.0). /
  All 19 language suites are available in the store.

### Behoben
- **Code-Plugins unter AGP 9:** `dexPluginClasses` suchte die Klassen noch unter `tmp/kotlin-classes/release`; mit dem
  eingebauten Kotlin liegen sie unter `intermediates/built_in_kotlinc`. Gilt auch für die Plugin-Vorlagen (1.3.0). /
  Code plugins dex the classes from the AGP 9 built-in Kotlin output.

## [3.10.0] - 2026-12-13

### Geändert / Changed
- **Projektvorlagen auf AGP 9.5.3 / Gradle 9.9.4** (wie CodeForgeMobile): Android- und Compose-Vorlagen, JVM-CLI;
  KSP 2.3.15; eingebautes Kotlin und neue DSL. Versionen der Vorlagen-Plugins erhöht, damit installierte Fassungen
  aktualisiert werden. / Project templates moved to AGP 9.5.3 and Gradle 9.9.4, template plugin versions bumped.
- **Compose-Vorschau: Laufzeit auf Kotlin 2.4.20** (`composePreviewKotlin`), passend zum `kotlinc` aus dem APT-Repo;
  neuer Release `compiler-runtime-2025.09.00-k2.4.20` in codeforge-tools. / Compose preview runtime now targets
  Kotlin 2.4.20 to match the on-device compiler; new runtime release in codeforge-tools.

### Hinzugefügt / Added
- **Asset Studio: Launcher-Icons aus Ebenen.** Hintergrund als Farbe, Bild oder Vektor-XML (volle 108 dp), eigene
  monochrome Ebene für Themed Icons, Übernahme vorhandener `adaptive-icon`-XML (Datei oder `ic_launcher` des
  Projekts; `@color`, `@drawable`, `@mipmap`, `<inset>` und `<shape>` werden im Projekt aufgelöst). Daraus entstehen
  `mipmap-anydpi-v26`-XML und Legacy-PNGs mit dem gewählten Hintergrund. / Asset Studio builds launcher icons from
  foreground, background and monochrome layers and imports existing adaptive-icon XML.
- **KI-Agent: Skills verwalten und installieren.** Neue Skills-Ansicht in der Kopfzeile des Agenten: Projekt-,
  installierte und mitgelieferte Skills mit Herkunft; Installation aus Datei (ZIP, `.skill`, `SKILL.md`) oder von einer
  HTTPS-Adresse (GitHub-Ansichten werden auf die Rohdatei umgestellt), Entfernen, Tippen übernimmt den Skill in den
  nächsten Auftrag. Archive werden gegen Zip-Slip und Übergröße geprüft. / Agent skills view with install from file or URL.
- **Sprach-Suiten AIDL, Properties, Log, Smali (1.5.0):** Tree-sitter-Parser (Properties, Smali, AIDL aus
  tree-sitter-grammars bzw. amaanq, Log mit eigener Grammatik für Logcat, Stacktraces und Build-Ausgaben); Sprachserver
  mit Gliederung, Faltung, Hover, Vervollständigung, Formatierung (AIDL, Properties) und Hervorhebung. / Tree-sitter
  grammars and richer language servers for the four own-server suites.
- **Vier neue Sprach-Suiten mit eigenen Sprachservern (jetzt 19):** AIDL, Properties, Log und Smali. Die Server
  (`lsp-servers/`, Rust, aus den Skills `rust-aidl-lsp`, `rust-properties-lsp`, `rust-log-lsp`, `rust-smali-lsp`)
  liegen für arm64-v8a, armeabi-v7a und x86_64 im Plugin – keine Installation nötig. Dazu TextMate-Grammatiken (neu
  für AIDL und Logs), Snippets, Befehle und eine Einstellungsseite unter „Sprachen“ (Protokollstufe des Servers).
  Bauen: `tool-plugins/suites/build_rust_lsp.sh`, `build_suites.py`. / Four new language suites (AIDL, properties,
  log, smali) with bundled Rust language servers.

### Geändert / Changed
- **Build: AGP 9.** Android Gradle Plugin 9.5.3, Gradle 9.9.4, Kotlin 2.2.21, KSP 2.3.15, Hilt 2.59.2,
  protobuf-Plugin 0.10.1, Dokka 2.3.1, Roborazzi 1.81.0. Built-in Kotlin statt `org.jetbrains.kotlin.android`, neue
  DSL in den Convention-Plugins, BuildConfig-Felder über die Variant-API. Die Compose-Vorschau nutzt weiter die
  Compiler-Laufzeit für Kotlin 2.1.21 (eigene Version `composePreviewKotlin`). / Build upgraded to AGP 9.5.3,
  Gradle 9.9.4 and Kotlin 2.2.21 with built-in Kotlin and the new DSL.

### Behoben
- **Lua-Suite:** meldete „Fehlt: lua54“, weil das APT-Repo kein solches Paket hat. Lua 5.4.7 wird jetzt im Plugin
  mitgeliefert (für arm64-v8a, armeabi-v7a, x86_64); „Lua: Datei ausführen“ nutzt es. / Lua suite bundles Lua 5.4.
- **Logcat-Panel:** Such- und Tag-Feld als UI3-Suchfelder – Platzhalter werden bei großer Systemschrift nicht mehr
  abgeschnitten; Level-Badge (D, V, …) jetzt getönt und lesbar statt weiß auf hellem Grund. / Logcat filter fields no
  longer clip their placeholders; level badges are readable.
- **Compiler-Laufzeit-Workflow:** `packCompilerRuntime` ist als nicht konfigurations-cache-fähig markiert (CI brach
  unter Gradle 9.9 ab). / `packCompilerRuntime` opts out of the configuration cache.
- **Terminal-Schriftgröße:** blieb bei manchen Bildschirmdichten (z. B. 2,25) bei 12 stehen, weil Termux Pixel in
  2er-Schritten speichert und 13 sp beim Zurückrechnen wieder 12 sp ergab. Die Einstellung merkt sich jetzt die
  gewählte Größe; nur ein Zoom im Terminal überschreibt sie. / Terminal font size no longer sticks at 12 on some
  screen densities.
- **Sprach-Suiten:** Schlägt das automatische Nachinstallieren der Programme fehl (Netz, Paketverwaltung beim Start
  nicht bereit), versucht die App es nach 10 Minuten erneut, sobald sie wieder im Vordergrund ist – vorher erst nach
  einem Neustart. / Failed automatic suite tool installs are retried when the app returns to the foreground.

## [3.9.1] - 2026-12-11

### Behoben
- **Release-Notes:** Der Hinweis „mit dem Android-Debug-Schlüssel signiert“ entfällt (Releases werden mit dem
  Release-Schlüssel signiert, der Workflow bricht sonst ab); die Installationsanleitung nennt die aktuelle APK. Die
  englischen Notes zu 3.9.0 sind übersetzt. / Release notes no longer claim a debug-key signature, name the current
  APK, and the 3.9.0 English notes are translated.

## [3.9.0] - 2026-12-11

### Hinzugefügt / Added
- **KI-Agent, Einstieg und Bereich:** Leerer Chat mit Projekt, Modell und vier Vorschlägen (Struktur, Datei prüfen,
  Build-Fehler, „Wo wird … behandelt?“); Fußzeile mit Projekt · Modell und „Einstellungen“; im Werkzeug-Dialog Karten
  für Vertrauen und Dateisystem-Bereich, Zähler je Abschnitt und Abzeichen Erlaubt/Fragt/Gesperrt je Werkzeug; neues
  Werkzeug `get_app_settings`. / Agent welcome with starter prompts, model footer, scope cards, effective permission
  badges and a read-only `get_app_settings` tool.
- **KI-Agent, Reiter und automatischer Kontext:** Das Agenten-Panel hat jetzt die Reiter Chat, Aktivität (alle
  Werkzeugaufrufe mit Ergebnis), Plan (Aufgabenliste mit Fortschritt), Änderungen (alle Züge mit Diff, „Im Editor
  öffnen“ und „Rückgängig“) und Kontext. Im Kontext-Reiter wird festgelegt, was jede Nachricht automatisch mitbringt:
  aktuelle Datei, offene Tabs, verwandte Dateien, Projektdateien, Probleme, Git-Status – mit Vorschau und
  Token-Schätzung. Neue Erwähnungen `@selection` (markierter Text) und `@terminal` (letzte Terminalausgabe). / Agent
  panel tabs (chat, activity, plan, changes, context), configurable automatic context with preview, and new
  `@selection` and `@terminal` mentions.
- **KI-Agent, Regeln je Werkzeug:** In der neuen Werkzeugliste (Regler-Symbol) lässt sich jedes Werkzeug auf
  Standard, Erlauben, Fragen oder Sperren stellen; „Dieses Werkzeug immer erlauben“ bei einer Rückfrage. Die Regeln
  werden gespeichert. / Per-tool rules (default, allow, ask, block) in a new tool list, plus "always allow this tool".
- **KI-Agent, Erwähnungen:** `@file:pfad`, `@folder:pfad`, `@problems` und `@git` hängen Dateiinhalt, Dateiliste,
  aktuelle Diagnosen bzw. den Git-Diff an die Nachricht an; Vorschläge erscheinen beim Tippen. / Mentions attach file
  content, folder listings, current problems or the git diff to a message, with suggestions while typing.
- **KI-Agent, neue Werkzeuge:** `list_files` (Dateibaum bis Tiefe 8), `search_files` (unscharfe Suche nach Datei- und
  Ordnernamen), `glob` (`**`, `*`, `?`, `[…]`, `{a,b}`, neueste zuerst), `grep` (reguläre Ausdrücke mit
  `include`-Glob), `git_status`, `git_diff` (Arbeitskopie oder Index) und `open_in_editor` (Datei im Editor öffnen und
  zur Zeile springen). Alle nur lesend, ohne Freigabe. / New read-only agent tools for file trees, fuzzy and glob
  file search, regex search, git status/diff and opening files in the editor.
- **Skill `rust-smali-lsp`** (`.claude/skills/rust-smali-lsp`): Anleitung für einen statisch prüfenden Language
  Server in Rust für Dalvik-Smali (logos + rowan, C-frei; `tree-sitter-smali` 1.0.0 nur mit `tree-sitter ~0.20.10`),
  Registermodell (`pK = v(L+K)`, `this`, Wide-Paare), Prüfung nach Instruktionsformat (4/8/16 Bit), Labels/`.catch`,
  Hover, methodenlokales Label-Rename, Workspace-Navigation, Smoke-Test `--mode smali`; Referenz der Dalvik-Regeln,
  drei Evals und 20 Trigger-Anfragen. / New Claude skill for a Rust language server for smali.
- **Skill `rust-log-lsp`** (`.claude/skills/rust-log-lsp`): Anleitung für einen schnellen Language Server in Rust
  für Android-Logs (Logcat, Stacktraces, Tombstones, ANR, Gradle/Kotlinc/AAPT2) mit Zeilen-Index statt Voll-AST
  (memchr, aho-corasick), gedrosselten Diagnosen (≤ 250), Symbolen, Folding, Links auf Workspace-Dateien,
  Signal-Hover, 50k-Zeilen-Perf-Test und Smoke-Test `--mode log`; Referenz der Logformate, drei Evals und
  20 Trigger-Anfragen. / New Claude skill for a fast Rust language server for Android log files.
- **Skill `rust-properties-lsp`** (`.claude/skills/rust-properties-lsp`): Anleitung für einen Language Server in Rust
  für `.properties`-Dateien (tower-lsp-server, ropey, rowan; kein `split('=')`), Referenz mit den Kantenfällen von
  `java.util.Properties` (gegen OpenJDK geprüft) und den Profilen für `gradle.properties` (AGP 8/9),
  `local.properties`, `gradle-wrapper.properties` und `keystore.properties`, Smoke-Test `--mode properties`, drei
  Evals und 20 Trigger-Anfragen. / New Claude skill for a Rust language server for `.properties` files.
- **Skill `rust-aidl-lsp`** (`.claude/skills/rust-aidl-lsp`): Anleitung für einen fehlertoleranten AIDL-Language-Server
  in Rust (tower-lsp-server, tokio, dashmap, ropey, logos + rowan; verbotene Crates und `println!` begründet),
  Referenz der AIDL-Regeln (Richtungs-Tags, `oneway`, Transaktions-IDs, Annotationen, Import-Auflösung über Gradle
  und `Android.bp`), Smoke-Test `scripts/lsp_smoke_test.py --mode aidl` (JSON-RPC über stdio) und drei Evals.
  / New Claude skill for building an AIDL language server in Rust, with spec reference, stdio smoke test and evals.

### Geändert / Changed
- **Einstellungen:** „Farbschema“ steht jetzt in den Editor-Einstellungen (oben), nicht mehr in der Übersicht. Der
  Abschnitt „Sprachen“ der Übersicht entfällt; die Einstellungen der Sprach-Plugins erscheinen in den
  Editor-Einstellungen unter Tree-sitter. / Color scheme moved into editor settings; language plugin settings moved
  from the settings overview to the editor settings.
- **Skills `rust-aidl-lsp` und `rust-properties-lsp`:** Hinweis ergänzt, dass `tower-lsp-server` 0.23 bei einem
  nicht dekodierbaren Frame still beendet, samt Gegenmittel (Eingangsfilter). / Added the tower-lsp-server
  bad-frame pitfall to both skills.

## [3.8.1] - 2026-12-09

### Hinzugefügt / Added
- **Suite-Einstellungen:** eigener Bildschirm für Sprach-Suiten mit den Abschnitten Sprachserver (Fähigkeiten als
  Schalter), Formatierer, Sprachdateien (TextMate, Snippets, Tree-sitter-Queries, Zustand der Bibliothek),
  Befehlspalette sowie Info und Lizenzen. Aus Einstellungen → Sprachen als Vollbild, aus Editor → Sprachserver
  verwalten als Sheet. Beschrieben über das neue Manifest-Feld `hasSettings`.
  / Settings screen for language suites (language server features, formatter, language files with library status,
  command palette, info, licenses), described by the new manifest field `hasSettings`.
- **Fehlende Programme automatisch installieren:** nach der Installation eines Plugins aus einer Datei (wie im Store)
  und einmal je App-Start für Sprach-Suiten. / Missing programs are installed automatically after sideloading and,
  for language suites, once per app start.
- Sprach-Suiten 1.1.0 mit `hasSettings`. / Language suites 1.1.0 with `hasSettings`.
- **Drei neue Sprach-Suiten (1.2.0):** Bash (bash-language-server mit ShellCheck, shfmt, Befehle zum Ausführen und
  Prüfen), Python (Pyright, Ruff Format, Befehle für Ausführen, ruff check, pytest, venv, pip) und C/C++ (clangd mit
  Hintergrund-Index/clang-tidy/Header-Einfügen als Einstellung, clang-format mit Stilwahl, CMake und
  compile_commands.json). Jede mit Tree-sitter-Bibliothek für vier ABIs, TextMate-Grammatik und Snippets; Suiten können
  jetzt mehrere Sprachen enthalten. / Three new language suites: Bash, Python and C/C++ (clangd, clang-format, CMake),
  each with tree-sitter libraries, TextMate grammar and snippets; suites may now cover several languages.
- **Plugin-Sicherheit (VirusTotal):** Einstellungen → Erweiterungen → Plugin-Sicherheit. Vor jeder Plugin-Installation
  (Store und Datei) fragt die App mit dem eigenen API-Schlüssel bei VirusTotal nach (nur die SHA-256, keine Datei);
  Modus Aus, Warnen oder Sperren, optional unbekannte Dateien sperren, Ergebnis im Ausgabefenster; dazu Schlüsseltest
  und Prüfung beliebiger Dateien. / Plugin security: optional VirusTotal hash lookup before every plugin installation
  (off, warn or block), key test and manual file check; the key stays encrypted on the device.

- **Web-Vorschau (Code-Plugin):** HTML-Dateien und Markdown in einer WebView, live aus dem Editor. Eigener
  Markdown-Renderer (CommonMark und GFM: Setext-Überschriften, verschachtelte Listen, Aufgaben, Tabellen mit
  Ausrichtung, Bilder mit relativen Pfaden, Referenzlinks, Fußnoten, eingebettetes HTML) in den Theme-Farben.
  Standardmäßig ohne JavaScript und Netz, Dateien nur aus dem Projektordner; beides je Vorschau einschaltbar.
  / Web preview plugin: HTML and Markdown (CommonMark/GFM) in a WebView, JavaScript and network off by default,
  file access limited to the project.
- **Lua-Suite:** EmmyLua Analyzer (emmylua_ls) und luafmt für Android gebaut und im Plugin enthalten (arm64-v8a,
  armeabi-v7a), Tree-sitter Lua, TextMate, Snippets mit LuaCATS-Annotationen, Befehle; `.lua` hat jetzt die
  Sprach-ID `lua`. / Lua suite with bundled emmylua_ls and luafmt built for Android; `.lua` files now use language id `lua`.

- **Zig-Suite:** ZLS und Zig (Download wie das ZLS-Plugin), Tree-sitter Zig v1.1.2, TextMate, Snippets, `zig fmt`
  (optional mit `--ast-check`) und Befehle für build, run, test, init. / Zig suite with ZLS, zig fmt and build commands.
- **Lua-Suite** jetzt auch für x86_64 (Emulatoren); alle Suiten 1.3.0. / Lua suite also for x86_64; all suites 1.3.0.
- **D und SDL im Editor:** TextMate-Grammatiken für `.d`/`.di` und `.sdl` (aus xed-dlang, MIT), Sprach-ID `d`.
  / D and SDL syntax highlighting.
- **Build-Symbol in der Editorleiste:** wackelnder Schraubenschlüssel während Gradle läuft, danach 5 s Haken oder
  schüttelndes Kreuz, sonst abgeblendet; Tippen zeigt den Stand. `IdeProgressRegistry.finished` meldet Abschlüsse.
  / Build status icon in the editor toolbar (running, succeeded, failed).

- **Compose-Vorschau: Varianten und `@PreviewParameter`.** Mehrere `@Preview` an einer Funktion, die eingebauten
  Multipreviews (`@PreviewLightDark`, `@PreviewScreenSizes`, `@PreviewFontScale`, `@PreviewDynamicColors`) und eigene
  Multipreview-Annotationen der Datei werden je Variante als eigener Chip angeboten. Funktionen mit
  `@PreviewParameter(Provider::class, limit)` rendern alle Werte des Providers untereinander (kompilierter Weg).
  / Compose preview: preview variants for stacked and multipreview annotations, `@PreviewParameter` support.

- **Neue Sprach-Suiten (1.4.0): Flutter, YAML, TOML, TypeScript, Rust.** Flutter: Flutter-SDK 3.47.8 mit Dart, Dart
  Analysis Server, Tree-sitter, TextMate, Snippets, dart format, 7 Projektvorlagen (Zähler bis Widget-Katalog) und 15
  Befehle. YAML: yaml-language-server und Prettier. TOML: Taplo als Server und Formatierer. TypeScript/JavaScript:
  typescript-language-server, Prettier, Tree-sitter für TS und TSX. Rust: Toolchain 1.99.1, rust-analyzer, rustfmt und
  cargo-Befehle. Alle mit Befehlspalette, Snippets und Einstellungen unter „Sprachen“.
  / New language suites: Flutter (SDK, templates), YAML, TOML, TypeScript/JavaScript and Rust.
- **Sprachserver-Auswahl bei Kotlin und Java:** Nach der Installation fragt ein Dialog, ob kmp-lsp oder der Kotlin
  Language Server bzw. JDT LS oder java-language-server genutzt wird; nur dessen Programme werden installiert, später
  in den Suite-Einstellungen umstellbar (Manifest: `whenSetting`, `askOnInstall`). / Kotlin and Java suites ask which
  language server to install.
- **Suiten im Store:** Enthaltene Tools (Sprachserver, Formatierer, Grammatiken, Snippets, Vorlagen) erscheinen als
  installiert (`contributes.provides`). Beim Deinstallieren eines Plugins entfernt die App die Programme, die sie dafür
  installiert hat und die kein anderes Plugin braucht – auch Pakete aus pkg, npm und pip (Vermerk in
  `${deps}/.installed-by`). / Suites mark their bundled tools as installed in the store; uninstalling removes the
  programs installed for them.

### Geändert / Changed
- **KI-Einstellungen neu aufgebaut** wie die Schlüssel-Einrichtung im Agenten-Panel: Kopf mit Symbol, Anbieter und
  Modell als Dropdown (Modell auch frei eintippbar), Schlüsselfelder mit Anbietersymbol, Endpunkt des aktiven
  Anbieters, Agent-Limits einklappbar, Datenschutz als Optionskarten, Link zur Schlüsselseite des Anbieters.
  / AI settings redesigned like the agent key setup: provider and model dropdowns, key fields with provider icons,
  endpoint of the active provider, collapsible agent limits.
- Sprach-Suiten 1.2.0: Queries liegen je Sprache unter `queries/<sprache>/`. / Suites 1.2.0 keep queries per language.

## [3.8.0] - 2026-12-08

### Hinzugefügt / Added
- **Plugin-API 6** (aus dem Vergleich mit einem vorgeschlagenen Plugin-System übernommen, bestehende Plugins laufen
  unverändert):
  - **Toolchains** (`contributes.toolchains`): benannter Ordner mit Umgebungsvariablen (z. B. JDK mit `JAVA_HOME`),
    den Sprachserver, Werkzeuge und Formatierer aller Plugins über `"toolchains"` bzw. `${toolchain:<id>}` nutzen;
    fehlt sie, startet der Beitrag nicht.
  - **Tree-sitter-Grammatiken aus Plugins** (`contributes.treeSitterGrammars`): Parser-Bibliothek je ABI plus Queries,
    Prüfung der Grammatik-Version vor dem Laden; Berechtigung `native`, nur Sideload (der Store nimmt keine `.so` an).
  - **Einstellungsseiten einordnen:** `group` (Darstellung, Sprachen, Build, Werkzeuge, System), `icon`, `order` –
    Plugin-Seiten erscheinen im passenden Abschnitt der Einstellungen, neuer Abschnitt „Sprachen“.
  - **Einstellungsfelder:** `pattern` (Formatprüfung für Text, ungültige Eingaben werden markiert) und `step`
    (Schieberegler für Zahlen).
  - **Befehle:** `keywords` (Suche in der Befehlspalette) sowie `requiresActiveFile`/`requiresSelection`.
  - **Befehle ohne Plugin-Code** (`commands[].run`): ein deklarativer Befehl ruft einen eingebauten `cfm.*`-Befehl mit
    festen Argumenten auf (`${file}` = aktive Datei); `cfm.terminal.run` braucht `shell`.
  - **Plugin-Grammatiken haben Vorrang:** Tree-sitter- und TextMate-Grammatiken aus Plugins gelten auch für Kotlin,
    Java, XML, JSON usw. (TextMate mit eigenem Scope), Rückfall auf die eingebauten bei Fehlern.
  - **Sprach-Suiten** (`tool-plugins/suites/`): Kotlin, Java, XML, Dart, JSON – je Sprachserver, Tree-sitter-Bibliothek
    (vier ABIs) und Queries, TextMate, Snippets, Formatierer, Befehle und Einstellungen; nur Sideload.
  / Plugin API 6: shared toolchains, plugin tree-sitter grammars (`native` permission, sideload only), grouped settings
  pages, `pattern`/`step` setting fields, command keywords and palette conditions, declarative command targets,
  plugin grammars take precedence, five language suites (Kotlin, Java, XML, Dart, JSON).

## [3.7.2] - 2026-12-07

### Geändert / Changed
- **Flutter-Builds schneller und kleiner:** `flutter build apk` baut ohne eigene Angabe nur noch für die Architektur
  des Geräts (`--target-platform android-arm64` usw. statt arm + arm64 + x64); nach dem Build zeigt das Protokoll die
  APK-Größe und ihre größten Einträge. Fehlt die vom Projekt verlangte NDK-Version (`flutter.ndkVersion`), nimmt
  CodeForge die höchste installierte, damit native Bibliotheken gekürzt werden; ohne NDK erscheint ein Hinweis.
  / Flutter builds only for the device ABI, APK size report, NDK fallback for stripping native libraries.

### Behoben
- **Riesige Flutter-/NDK-APKs (über 1 GB):** Die Geräte-NDKs liefern ihre Werkzeuge unter `prebuilt/linux-arm64`, AGP
  sucht `llvm-strip` aber immer unter `prebuilt/linux-x86_64` und packte deshalb `libapp.so` und Plugin-Bibliotheken
  samt Debug-Daten ein. CodeForge legt die Verknüpfung `linux-x86_64 → linux-arm64` jetzt bei der NDK-Installation
  und für bereits installierte NDKs beim nächsten Gradle-Build an. / Device NDKs now get a `linux-x86_64` host link
  so AGP finds `llvm-strip` and strips native libraries.

## [3.7.1] - 2026-12-06

### Neu / Added
- **Agent: API-Schlüssel einrichten** direkt im Panel (Symbol 🔑 in der Kopfzeile, ohne Schlüssel automatisch): KI-Anbieter
  wählen, je Anbieter ein Schlüsselfeld mit Anzeigen/Verbergen (Gemini, Anthropic, Grok, OpenRouter, OpenCode,
  OpenAI-kompatibel), Basis-URL für eigene Anbieter, „Weiter“ speichert und setzt den aktiven Anbieter; Link zur
  Schlüsselseite des Anbieters. / Agent: API key setup in the panel.
- **Einstellungen der Code-Faltung** als eigener Abschnitt: an/aus, Größe des Faltsymbols (50–150 % der Zeilenhöhe),
  Abstand um das Symbol (0–100 %), Faltstil Pfeil-Symbol oder Marke mit Linie. / Code folding settings: icon size,
  padding and style.

### Behoben
- **Absturz beim Öffnen des Terminals** (3.7.0): `TermuxActivity.onResume` färbte die Sitzungsliste um, bevor die
  Verbindung zum Terminal-Dienst stand (`NullPointerException` in `termuxSessionListNotifyUpdated`). / Terminal crash
  on resume before the service connection.

## [3.7.0] - 2026-12-06

### Neu / Added
- **AGENTS.md und Skill `kmp-libraries`:** Agenten wählen Kotlin-Multiplatform-Bibliotheken über den
  klibs.io-MCP-Server aus und prüfen Ziele, Koordinaten, Versionen, Lizenz und Pflege. / AGENTS.md and
  `kmp-libraries` skill for choosing KMP libraries via klibs.io.
- **SDK-Manager: Installationskette.** Einträge in jedem Reiter zum Installieren oder Entfernen vormerken (Badge,
  Zähler im Tab); „Los geht's“ führt alles nacheinander aus (erst Entfernen, dann Installieren, Halt beim ersten
  Fehler, erneut startet bei den offenen Schritten). Rückgängig, Zurücksetzen, einzelne Schritte entfernen.
  „Android-Version wechseln“ erzeugt die Kette für Plattform, Build-Tools und Platform-Tools in einem Zug (z. B.
  36 → 37). Die Kette läuft weiter, wenn man den SDK-Manager verlässt. SDK-Manager im UI3-Stil (Tabs, Zeilen mit
  Badges, UI3-Dialog). / SDK manager install chain with queue, run, undo/reset and Android version switch; UI3 look.
- **aapt2 für alle Gradle-Builds:** CodeForge wählt das aapt2 der installierten build-tools passend zum Projekt
  (`buildToolsVersion`, sonst `compileSdk` aus build.gradle[.kts], Versionskatalog, build-logic: gleiche Version →
  gleiche Hauptversion → höchste) und übergibt es bei App-Builds als `-Pandroid.aapt2FromMavenOverride`. Für Terminal-
  und Flutter-Builds pflegt CodeForge eine markierte Zeile in `~/.gradle/gradle.properties` (höchste build-tools,
  nach jeder Installation/Deinstallation neu); das Init-Skript `~/.gradle/init.d/codeforge-aapt2.init.gradle.kts`
  meldet im Build-Log, welches aapt2 gilt, und setzt fehlende Ausführungsrechte (aapt2, aidl, zipalign, apksigner, d8 …).
  Eigene Angaben (-P, gradle.properties) haben Vorrang. Kein x86-aapt2 von Google Maven mehr, kein Fehler wegen
  `build-tools/37.0.0` bei installiertem 37.0.3. / Per-project aapt2 resolution for all Gradle builds.
- **SDK-Lizenzen:** Nach jeder SDK-Installation nimmt `codeforge-env` die Android-SDK-Lizenzen an (Lizenz-Hashes,
  zusätzlich `sdkmanager --licenses`, falls vorhanden); neu `codeforge-env licenses`. / SDK licenses accepted after
  every install.
- **Standard-Debug-Key:** Beim ersten Start legt CodeForge einen Debug-Keystore an (ohne JDK, Alias
  `androiddebugkey`, Passwörter `android` wie Android Studio – keine Eingabe nötig) bzw. übernimmt ein vorhandenes
  `~/.android/debug.keystore`. Er signiert alle Debug-Builds (`~/.android/debug.keystore` und Gradle-Init-Skript
  `~/.gradle/init.d/codeforge-debug-signing.gradle`, das `key.properties` des Projekts nutzt) und Release-Builds,
  solange kein eigener Schlüssel erstellt oder importiert wurde. Keystore-Manager: „Debug-Key erstellen“. Neue und
  importierte Projekte erhalten `debug.keystore`, `key.properties` und auskommentierte `.gitignore`-Einträge. /
  Default debug key created on first start, used for debug builds and as release fallback; copied with
  key.properties into new/imported projects.
- **Meldungsleiste statt Ausgabefenster:** wieder eine kompakte Flashbar – im Projekt als fester Bereich zwischen
  Symbolleiste und Editor (verdeckt keine Knöpfe), sonst schwebend unten. Tipp auf die Titelleiste klappt auf/zu;
  zugeklappt Fortschrittsbalken im Titel und laufender Text, aufgeklappt je Werkzeug/Plugin/Sprachserver eine per ▸
  aufklappbare Gruppe mit farbiger Ausgabe. Alles anzeigen (Vollansicht), Kopieren, Teilen, Leeren – auch bei
  30 Installationen. Neu: Meldungen der Sprachserver (Start, Startfehler, Absturz, `window/showMessage`).
  Gradle-Builds erscheinen nur noch im Build-Panel; Verschieben/Position entfällt. / Compact message bar replaces the
  output window: fixed area below the toolbar in projects, per-task collapsible groups, colored output, full view,
  language server messages; Gradle output only in the build panel.
- **Kotlin Language Server 1.3.15** (Build aus dem Android-Code-Studio-Umfeld, `AndroidCSOfficial/acs-language-servers`,
  fwcd-Basis, MIT): ohne SQLite/H2-Symbolcache (glibc-Native-Libs laden unter Android nicht), JetBrains-Decompiler
  statt fernflower, neuere Guava/jcommander. Plugin 1.2.0. / Kotlin LS 1.3.15 build from the ACS project.
- **Neue Sprachserver-Plugins:** `light-json-lsp` (Rust, aus Xed-Editor/JSON-LSP; JSON/JSONC mit Schemas,
  Formatierung, Schlüssel-Sortierung – ohne Node.js) und **ZLS (Zig)** samt Zig 0.17.1 (ZLS 0.17.0, statische
  Binaries für aarch64/arm/x86_64). `.zig`/`.zon` öffnen jetzt als Zig, `.jsonc` als JSON. / New LSP plugins
  light-json-lsp and ZLS (incl. Zig 0.17.1); `.zig`/`.zon` and `.jsonc` mapped.
- **Plugin-Downloads als `tar.xz`** (`archive: "tar.xz"`, über org.tukaani:xz) und `ziglang.org` als erlaubter
  Store-Download-Host. `PATH` in `env` eines Sprachservers wird dem vorhandenen PATH vorangestellt. / tar.xz
  downloads, ziglang.org allowed, LSP `env.PATH` is prepended.
- **Editor-Theme „Feslake“** (KiquarSL, Xed-Editor) als Farbschema-Plugin mit TextMate-Theme, Dunkel/Hell; Xed-Themes
  lassen sich über `textmate-plugins/xed/` umwandeln. / Feslake theme converted from Xed-Editor.
- **Build-Panel:** jeder Reiter (Ausgabe, Probleme, Logcat, Tests) lässt sich über ⋮ leeren; Zeilen der Ausgabe mit
  Datei/Zeile sind unterstrichen und springen in den Editor; Länge der Ausgabe folgt der globalen Einstellung.
  / Build panel: clear every tab, jump from output lines, global line limit.
- **Virtuelles Dateisystem (VFS) und inkrementeller Projektindex:** Der Index wird einmal aufgebaut und danach
  von einem eigenen Beobachter aktuell gehalten (inotify für Terminal/andere Apps plus Meldungen aus Editor, Git,
  Agent, Plugins); nur geänderte Dateien/Ordner werden neu gelesen. Dazu ein Inhalts-Cache (begrenzt, gültig
  solange Größe/Zeit gleich) und die Editor-Überlagerung: ungespeicherte Puffer sind für Suche und Agent
  sichtbar. / Virtual file system with an incrementally updated project index, content cache and unsaved-buffer
  overlay.
- **Datei schnell öffnen** (Befehlspalette → Navigation, Strg+Umschalt+N): unscharfe Suche über alle
  Projektdateien aus dem Index. / Quick Open (fuzzy file search, Ctrl+Shift+N).
- **Suche:** Filter nach Dateiart (Kotlin, Java, XML, Gradle) und Modul; Ergebnisse aktualisieren sich bei
  Änderungen am Projekt. / Search scopes by file kind and module; live re-run on changes.
- **Gradle:** Modul-Auswahl im Task-Sheet (`assembleDebug` → `:app:assembleDebug`) ohne vorherigen Sync;
  Modulliste exakt aus `settings.gradle`. / Run tasks per module; modules from the index.
- **Module Maker:** zeigt vorhandene Module und verhindert doppelte Einträge. / Shows existing modules,
  rejects duplicates.
- **Agent:** Projektübersicht (Module, Kataloge, Dateiarten) im Kontext; Suchen/Lesen über das VFS.
  / Project overview in the agent context; file tools use the VFS.
- **Sprachserver:** Änderungen außerhalb des Editors werden gemeldet (`workspace/didChangeWatchedFiles`),
  `workspaceFolders` wird gesendet. / LSP receives external file changes and workspace folders.
- Editor-Einstellungen → Projekt-Indexierung: **„Ignorierte Abhängigkeits-Updates zurücksetzen“**; mit
  „Ignorieren“ abgelehnte Updates werden wieder angeboten. / Reset ignored dependency updates.
- **Debug-Einstellungen: „Onboarding zurücksetzen“** mit Bestätigung – startet die App neu und zeigt Einführung,
  Berechtigungen und Auswahl der Entwicklungsumgebung erneut; Werkzeuge, Projekte und Einstellungen bleiben,
  installierte Komponenten werden übersprungen. / Debug settings: reset onboarding (restarts the app).
- **Onboarding: Auswahl der Entwicklungsumgebung** vor dem Terminal (UI3): Android-SDK 36/37 (Plattform,
  Platform-Tools, Build-Tools; Standard 37), JDK 17/21/25 (Standard 21), NDK r27–r30 (Standard r29), CMake
  3.22.1/3.31.6/4.1.2 (Standard 4.1.2), NDK und CMake auch überspringbar, Vorschau des Befehls, „Los geht's – installieren“; die Auswahl geht als
  `codeforge-env setup …` ins Terminal. / Onboarding toolchain selection before the setup terminal.
- **Skills-System und Design-Doku:** `CLAUDE.md`, 13 Skills unter `.claude/skills/`, `docs/design/` (UI3-Designsystem,
  Migrationsplan, Schritt 2, Einschätzung, Inventar, Screen-Spezifikationen) und `docs/plugins/UI3-PLUGIN-LEITFADEN.md`
  mit Beispiel-Plugin. / Skills system and UI3 design docs incl. plugin developer guide.

### Geändert / Changed
- **CHANGELOG und STATUS überarbeitet:** Einträge seit 3.6.3 zusammengefasst (UI3 als ein Eintrag, überholte
  Einträge zum entfernten Ausgabefenster gestrichen), versehentlich unter 3.6.3 gelandete Einträge zurück nach
  *Unreleased*; `STATUS.md` neu auf dem aktuellen Stand. Release-Skript trägt neue Versionen in die
  Release-Notes-Übersicht ein. / Changelog and status cleaned up.
- **Neues Design UI3 in der ganzen App** (Figma-UI3-Struktur, CodeForge-Farben Indigo/Cyan, neues Modul
  `:libs:ui3-kit`): kompaktere Schrift, Radien 6/8/12/16, 48-dp-Kopfzeilen auf Panel-Fläche, Karten mit Haarlinie statt
  Schatten, Darstellungsdichte Kompakt/Standard. / New UI3 design across the app (ui3-kit, compact bars, hairlines).
  - Seitenleiste als Icon-Leiste (Rail) mit Panels; Startbildschirm, Projekt-Assistent, Einstellungen, Store,
    SDK-Manager, Signierung, Projekteinstellungen, Abhängigkeiten, J2K/X2C, Theme-Builder (Rahmen), Layout-Designer,
    Asset Studio, Onboarding und Plugins im UI3-Stil.
  - Arbeitsbereich: neue Editor-Tabs (✕ am aktiven Tab, Punkt bei ungespeicherten Dateien), Symbolleiste mit
    32-dp-Kacheln, unteres Panel (Ausgabe, Probleme, Logcat, Tests, Debug) mit UI3-Kopf, Tabs mit Zählern und
    eingeklapptem Griff; Editor-Sheets und Dialoge mit Panel-Kopf, Bestätigungen als UI3-Dialoge (löschen rot).
  - Terminal: Sitzungsleiste oben (Tabs, ✕, „+“), Extra-Tasten als Kacheln, gefülltes Eingabefeld; XML-Theme mit dem
    CodeForge-Schema, Terminal-Hülle folgt dem aktiven App-Theme. Terminal-Text und ANSI-Farben bleiben.
  - Editor-Popups (Vervollständigung, Textaktionen) als abgesetzte Fläche mit Haarlinie, Farben aus dem Editor-Theme.
  - Mitgelieferte Code-Plugins und Plugin-Fenster nutzen die UI3-Bausteine; Web-Store und Doku-Website im UI3-Design.
- **Screenshots und README:** Screenshots neu erzeugt (UI3) und um Editor-Tabs, unteres Panel (Probleme), Debug-Panel
  und Einrichtung (Toolchain) ergänzt, je hell und dunkel; README (EN/DE) und Startseite der Doku zeigen alle. README
  beschreibt UI3-Design und Plugin-API 5 mit Links auf Plugin-System und Leitfaden. / New UI3 screenshots in README
  and docs.
- **Dokumentation neu geordnet:** `docs/` in Anwender (`user`), Plugins (`plugins`), Entwicklung (`dev`),
  Infrastruktur (`infra`), Design (`design`) und Release Notes gegliedert; 65 überholte Task-, Verifikations- und
  Vergleichsberichte entfernt (im Git-Verlauf erhalten), Verweise angepasst. Neu: **Plugin-System** (Aufbau,
  Vertrauensstufen, Beitragsarten, API-Versionen, Lebenszyklus, Store) und **Entwickler-Leitfaden** (vom Projekt bis zur
  Veröffentlichung). Doku-Website mit neuer Navigation, Release-Notes-Übersicht und UI3-Design (CodeForge-Farben,
  Haarlinien, Radien 6–12 px); Handbücher um Editor-Tabs, Symbolleiste, Terminal-Sitzungsleiste, unteres Panel und
  Meldungsleiste ergänzt. / Documentation restructured, new plugin system page and developer guide, docs site in UI3.
- **agy-Aufträge verschoben:** `agy-tasks/` liegt jetzt unter `.agents/agy/` (neben `AGENTS.md`); Verweise in
  README, STATUS und Doku angepasst, Abgleich mit dem Archiv dokumentiert. / agy tasks moved to `.agents/agy/`.
- **Einrückungs-/Faltungslinien deutlicher:** grüne Blocklinien (1,5 dp), der Block um den Cursor kräftig, die
  übrigen halbtransparent – unabhängig vom Theme gut sichtbar. / Clearer indent/fold guides, current block highlighted.
- **Sprachserver „Zusätzlich starten“:** Hinweis auf Speicher-/CPU-Bedarf und mögliche doppelte Meldungen, sobald
  die Option aktiv ist. / Alongside option shows a RAM/CPU and duplicate-results warning.
- **JVM-Werkzeuge auf JDK 21:** Kotlin Language Server, Eclipse JDT LS, java-language-server, LemMinX,
  ktfmt und google-java-format verlangen `openjdk-21` statt `openjdk-17` (JDT LS braucht mindestens Java 21). Kotlin LS
  und JDT LS starten mit fest eingestelltem `JAVA_HOME` auf JDK 21 – unabhängig vom JDK, das für Gradle gewählt ist.
  Ob ein JDK fehlt, wird jetzt über `$PREFIX/lib/jvm/java-<n>-openjdk` geprüft (vorher genügte irgendein `java`).
  `codeforge-env` bevorzugt ohne Auswahl JDK 21 (bisher gewann alphabetisch JDK 17). / JVM tools moved to JDK 21,
  Kotlin LS 1.3.13, pinned JAVA_HOME, version-exact JDK check, JDK 21 preferred.
- Java→Kotlin- und XML→Compose-Scanner, Layout-Liste und Projekt-Info lesen aus dem Index statt den Ordner
  jeweils selbst zu durchlaufen; Projekt-Info merkt sich Zeilenzahlen je Datei. Dateibaum und Layout-Liste
  aktualisieren sich bei neuen/gelöschten Dateien selbst. / Scanners, layout list and project info use the
  index; file tree and layout list refresh automatically.
- Abhängigkeits-Updates reagieren auf Index-Änderungen statt selbst neu zu scannen. / Dependency updates
  follow index changes.
- Der Schalter „Projekte automatisch indizieren“ heißt jetzt „Beim Öffnen nach Konvertierbarem suchen“ und
  beschreibt, was er tut (Java→Kotlin- und XML→Compose-Scan); der Index für Abhängigkeits-Updates wird immer
  erstellt. / Indexing switch renamed to reflect that it only controls the converter scans.

### Behoben
- **Unlesbare Texte im Dunkelmodus:** Texte ohne eigene Farbe außerhalb von Scaffold/Surface erbten Schwarz;
  `CodeForgeTheme` setzt jetzt die Inhaltsfarbe. Editor-Tabs springen beim Öffnen nicht mehr unnötig zum gewählten Tab.
  / Dark-mode text colour fallback; editor tabs no longer scroll needlessly.
- Umgebungsvariablen aus Sprachserver-Plugins wurden an vorhandene Werte angehängt – `JAVA_HOME` wurde so ungültig.
  Jetzt werden nur `…_OPTS`/`…_OPTIONS` angehängt, alles andere ersetzt. / Plugin env vars other than *_OPTS now
  replace instead of append.
- **Mehrere Sprachserver je Sprache** (kmp-lsp + kotlin-language-server, jdtls + Java-Server): „unresolved“-Fehler
  eines zusätzlichen Servers ohne Android-Classpath erscheinen nur noch, wenn der Hauptserver sie bestätigt;
  doppelte Meldungen werden zusammengefasst. Hover, Definition, Signatur fragen den nächsten Server, wenn der erste
  nichts liefert; Vervollständigung wartet nicht mehr auf einen langsamen Server (Zeitlimit je Server).
  / Multiple language servers: filtered unresolved diagnostics, hover/definition fallback, per-server timeouts.
- Sprachserver: Die Fähigkeiten `workspace.configuration`/`didChangeConfiguration` gingen durch einen doppelten
  `workspace`-Block im `initialize` verloren. / LSP workspace capabilities were overwritten.
- **Abhängigkeits-Updates nach Revert/Reset:** Ändern sich Versionskatalog, `*.gradle(.kts)` oder
  `gradle.properties` außerhalb des Dialogs (Git-Revert, Reset, Checkout, Pull, Agent, Speichern im Editor),
  wird sofort neu geprüft und zurückgenommene Updates werden wieder angeboten. Bisher geschah das erst nach
  Schließen und erneutem Öffnen des Projekts. / Dependency updates are re-checked after external build-file
  changes (git revert/reset, editor save).
- Nach einem Update wird das Projekt nur noch einmal statt zweimal indexiert. / Applying an update no longer
  indexes the project twice.

## [3.6.3] - 2026-12-02

### Neu / Added
- **KI-Anbieter OpenCode (Zen)** in den KI-Einstellungen, für Chat, Editor und Agent: Schlüssel aus der
  OpenCode-Console, Modelle über Chat Completions (`opencode.ai/inference/openai/v1`), „Modelle abrufen“ lädt die
  öffentliche Liste und blendet Claude/Qwen/GPT (andere Schnittstellen) und Gratis-Modelle (nur in OpenCode) aus.
  / OpenCode (Zen) AI provider.
- **Plugins in der Seitenleiste** (neues Symbol „Plugins“ neben Git, Layouts, Asset Studio): kompakter Store wie bei
  Acode – Suche, Sortierung, „+“ (Plugin-Archiv installieren), „Store öffnen“; aufklappbar „Entdecken“ (eine Zeile je
  Paket mit Typ-Symbol, Version, Downloads und Installieren-Knopf) und „Installiert“ (roter Marker, Menü mit
  Aktivieren/Deaktivieren, Voraussetzungen, Einstellungen, Info, Protokoll, Entfernen). Tippen öffnet die Details.
  / Plugins panel in the workspace sidebar (compact store and installed plugins).
- **Konfigurationsdateien wie bei VS Code/Zed:** `~/.codeforge/settings.json` (Plugin-Einstellungen, Programmpfade,
  Umgebung, Editor), `~/.codeforge/lsp.json` (Sprachserver: Kommando, Argumente, Umgebung, `initializationOptions`,
  `settings`, an/aus) und `<projekt>/.codeforge/workspace.json` (dieselben Abschnitte, Vorrang im Projekt); JSON mit
  Kommentaren, wirkt nach dem Speichern ohne Neustart. Plugin-Einstellungen aus den Dateien überschreiben die
  Einstellungsseite; Sprachserver erhalten `initializationOptions`, beantworten `workspace/configuration` und bekommen
  `didChangeConfiguration`. Befehlspalette „Konfiguration: …“ (Dateien öffnen, neu laden, wirksame Werte, VS Code
  übernehmen). Siehe `docs/config-files.md`. / settings.json, lsp.json and workspace.json like VS Code/Zed.
- **VS-Code-settings.json übernehmen** (Befehlspalette): Sprachserver-Einstellungen → `lsp.json`, Pfade → `tools`,
  Editor → `editor`, Rest unter `vscode`; Sicherung als `.bak`. / Import VS Code settings.
- **Roter Marker bei Plugins mit Problemen** (Installiert und am Reiter): fehlende Programme, leere Pflicht-
  Einstellungen (`"required": true`), Inkompatibilität, fehlende Bundle-Mitglieder, nicht geladener Code.
  / Red marker for plugins that need attention.
- **Leiste „Build-Ausgabe · Logcat · Probleme“ am unteren Rand** des Arbeitsbereichs: Tippen öffnet das Blatt;
  Status und Fehler-/Warnungszahl sind immer sichtbar (bei offener Tastatur ausgeblendet). / Bottom bar opens the build panel.
- **Programme gleich mit dem Plugin installieren:** Nach der Installation aus dem Store holt die App die fehlenden
  Programme (`requires`) aller neu installierten Plugins nacheinander nach – auch für Bundle-Mitglieder, Werkzeuge,
  Formatierer und Toolchains, nicht nur Sprachserver. / Store installs plugin requirements right away.
- **Neues Projekt: Gruppen, Ziel-SDK, Version.** Vorlagen stehen in aufklappbaren Gruppen (Android – Compose,
  Android – Views, Android – Native (C++), Flutter, Kotlin/JVM, CodeForge-Plugins, Weitere), darin alphabetisch;
  aufgeklappte Gruppen bleiben gemerkt. Store-Vorlagen fallen automatisch in die passende Gruppe (oder ihre eigene
  über `group` im Manifest). Neu wählbar: Ziel-SDK (Standard: höchste installierte Plattform, sonst 36; `compileSdk`
  wird mindestens so hoch gesetzt), versionCode und versionName (Flutter: `version: x.y.z+code` in `pubspec.yaml`).
  Gilt auch für Vorlagen ohne Platzhalter; neue Platzhalter `{{targetSdk}}`, `{{versionCode}}`, `{{versionName}}`.
  / New project: grouped, sorted templates; target SDK, versionCode and versionName.
- **Updates und Kataloge** (Einstellungen → System): Intervall je Liste (bei jedem Start / täglich / wöchentlich /
  nur manuell, Standard täglich) für Plugin-Store, SDK-Manager und Paketmanager, „Kataloge jetzt aktualisieren“.
  Die Listen liegen gemeinsam in `files/catalogs/` (`store.json`, `sdk-manager.json`, `packages.json`,
  `state.json` mit letztem Abgleich und ETag) und erscheinen sofort; abgeglichen wird bedingt im Hintergrund.
  / Updates & catalogs settings; lists in files/catalogs shown instantly.
- **App-Updates über `update.json`:** Beim Start (laut Intervall) prüft die App die Datei im App-Repo; bei einer
  neueren stabilen Version fragt sie „Jetzt aktualisieren / Später / Diese Version überspringen“, lädt die APK,
  prüft die SHA-256 und startet den Installer. Der Release-Workflow schreibt `update.json` bei stabilen Releases.
  Debug-Builds prüfen nicht (andere Signatur). / In-app updates for stable releases.
- **SDK-Manager:** Sofortansicht aus `sdk-manager.json` (scto/codeforge-tools, vom Katalog-Workflow erzeugt;
  eingebaute Fassung beim ersten Start), JDK 25 (`openjdk-25` aus dem APT-Repo), Plattformen 28 bis 37.2 (Google
  benennt sie ab 36.1 mit Nebenversion: android-37.0 – daher fehlte „37“ bisher); gespiegelte Plattformen
  (`android-platform-<N>` in codeforge-tools, Workflow „Mirror Android Platforms“) haben Vorrang vor Googles
  sdkmanager. / SDK manager: instant list, JDK 25, platforms up to 37.2.
- **Paketmanager:** Sofortansicht aus `packages.json` des APT-Repos (erzeugt `build_codeforge_repo.sh` mit
  `scripts/apt_packages_json.py`) bzw. der letzten Liste. / Package manager shows its list instantly.
- **Neuer Java-Sprachserver „java-language-server“** (georgewfraser, MIT) im Store: schlanker Server auf Basis von
  javac, Alternative zu Eclipse JDT LS. Für Java 17 gebaut (läuft mit openjdk-17/-21), Quelle und Archiv in
  scto/codeforge-tools. / New store plugin java-language-server.
- **Bundles mit Auswahl** (`contributes.extensionPackChoices`): Vor der Installation fragt der Store je Gruppe, welches
  Plugin dazukommt (Optionsfelder bzw. Kontrollkästchen). „Kotlin und Java“ 1.2.0 nutzt das: Java-Sprachserver (Eclipse
  JDT LS oder java-language-server), Kotlin-Sprachserver (Kotlin Language Server von fwcd oder kmp-lsp) und LemMinX
  für Android-XML ja/nein; ktfmt und google-java-format kommen immer mit. Die Store-Webseite zeigt die Auswahl in der
  Detailansicht. / Bundles can ask which members to install; the Kotlin & Java bundle lets you pick the Java, Kotlin
  and XML servers.
- **SDK-Manager: vollständige build-tools und platform-tools 28.0.0 – 37.0.3** aus msmt2018/android-sdk-tools
  (gespiegelt in scto/codeforge-tools, `arm64-v8a` und `armeabi-v7a`): offizielle Google-Pakete mit `d8.jar` und
  `apksigner`, die nativen Programme statisch für Android gebaut. Sie haben im SDK-Manager Vorrang vor den bisherigen
  Quellen. Die Lzhiyong-Pakete (nur Binaries, keine Jars) werden nicht mehr angeboten. / Complete build-tools and
  platform-tools 28.0.0–37.0.3; Lzhiyong packages removed.
- **Debug-Builds prüfen `minHostVersion` nicht mehr**, damit Store-Plugins für die nächste Version vorab getestet
  werden können (Release-Builds unverändert). / Debug builds skip the minHostVersion check.
- **Flutter-Projekte:** 7 neue Projektvorlagen im Store (Kategorie „Projektvorlagen → Flutter“): Zähler-App,
  Login-Ablauf, Banking-Wallet, Essenslieferung, Kassensystem, Team-Chat und ein Widget-Katalog mit rund 250 Screens
  in 38 Kategorien (Apps und Screens aus fluttertemplates.dev, MIT). Vorlagen mit `languages: ["dart"]` haben die
  Ebenen `common/` + `dart/` und die Platzhalter `{{dartName}}`/`{{org}}`. Der Start-Knopf baut Flutter-Projekte mit
  `flutter build apk --<variante>` (beim ersten Mal legt `flutter create --platforms=android .` den Android-Ordner an),
  installiert und startet die APK; die Task-Liste bietet `pub get`, `analyze`, `test`, `clean`, `doctor`,
  `build appbundle`. / Flutter project templates and Flutter builds via the run button.
- **Store-Bundles „Flutter Full“ und „Rust Full“:** Flutter Full installiert in einem Schritt das neue Plugin
  „Flutter SDK“ (Flutter 3.47.8 + Dart für Android-arm64 aus nullij/flutter-sdk-android-arm64, gespiegelt in
  scto/codeforge-tools, samt git und Android-SDK-Eintrag), den Dart Analysis Server, Dart-Grammatik und -Snippets und
  die 7 Flutter-Projektvorlagen. Rust Full (bisher „Rust“, jetzt 1.1.0) bringt das neue Plugin „Rust-Toolchain“
  (Rust 1.99.1 aus nullij/android-rust-toolchain: rustc, cargo, rustdoc, rustfmt, rust-analyzer, rust-src; clang als
  Linker; `RUST_ROOT`/`PATH` über `$PREFIX/etc/profile.d` wie in der Anleitung) plus rust-analyzer, rustfmt und Taplo.
  Beide Plugins haben Befehle im PT-Menü (flutter doctor/pub get/analyze/test/…, Toolchain testen mit `cargo run`,
  cargo build/run/test/check/fmt/new/clean). Technisch: `codeforge-env pkg flutter|rust|rustfmt|rust-analyzer|cargo`
  installiert die Toolchain (SHA-256 fest, Mirror mit Upstream als Ausweich) – das behebt „Package 'rust' has no
  installation candidate“; Toolchain-Voraussetzungen dürfen bis zu 60 Minuten laden. Der SDK-Manager zeigt Flutter
  und Rust nicht mehr. / „Flutter Full“ and „Rust Full“ store bundles install the Flutter and Rust toolchains.
- **Formatierer google-java-format 1.37.0 und ktfmt 0.65 im Store**, je mit Einstellungsseite (GJF: Google/AOSP, maximale Zeilenlänge,
  Importe sortieren/entfernen, Strings umbrechen, Javadoc, Modifier, nur Importe, Heap; ktfmt: Kotlinlang/Google/Meta,
  unbenutzte Importe, .editorconfig für Breite und Einzüge, Heap). Die JARs kommen SHA-256-geprüft aus Maven Central
  bzw. GitHub-Releases; beide sind auch im
  Bundle „Kotlin und Java“. / google-java-format and ktfmt formatter plugins with settings pages.
- **Plugins: bedingte Einstellungs-Platzhalter** `${setting:key?--flag}` und `${setting:key=WERT?--flag}` – das
  Argument entfällt, wenn die Bedingung nicht zutrifft; Formatierer kennen jetzt auch `${deps}`. `repo1.maven.org` ist
  als Download-Quelle für Store-Plugins erlaubt. / Conditional setting placeholders, `${deps}` for formatters, Maven
  Central as download host.
- **8 neue Sprachpakete:** Dänisch, Schwedisch, Norwegisch (Bokmål), Finnisch, Tschechisch, Ungarisch, Ukrainisch,
  Koreanisch (Teilübersetzung wie die bisherigen 10 Pakete). / 8 new language packs (da, sv, nb, fi, cs, hu, uk, ko).

### Geändert / Changed
- **`codeforge-env setup` installiert jetzt die SDK-Plattform 37.0** statt 36 (`--platform 36` wählt die alte).
  / `codeforge-env setup` now installs SDK platform 37.0 instead of 36.
- **SDK-Manager-Reiter** in neuer Reihenfolge: Build-Tools, SDK Platforms, Platform-Tools (adb), Commandline-Tools,
  JDK, NDK, CMake; alle Listen neueste zuerst. / New tab order in the SDK manager.
- **Store sortiert standardmäßig A–Z** (App und Webseite, Wahl wird gemerkt); „Installiert“ ebenfalls nach Name.
  / Store sorted A–Z by default.
- **Tags im Store aufklappbar** (App und Web-Store): zugeklappt bleiben nur die gewählten Tags sichtbar, der Titel
  zeigt Anzahl und Auswahl. Der Web-Store gliedert „Alle“ jetzt ebenfalls in aufklappbare Bereiche nach Typ; Suche
  oder Tags öffnen alle Bereiche. / Collapsible tag area in the app and web store; web store „All“ grouped by type.
- **Plugins und Store übersichtlicher:** Die Ansichten „Alle“ (Store) und „Installiert“ gliedern die Einträge in
  aufklappbare Bereiche nach Typ (Bundles, Sprachserver, Formatierer, Grammatiken, Snippets, Projektvorlagen,
  Werkzeuge, Code-Plugins, Farbschemata, Icons, App-Sprachen) mit Anzahl im Titel. Bei Suche oder gewählten Tags sind
  alle Bereiche offen; installierte Plugins mit Hinweisen öffnen ihren Bereich selbst. Store-Kategorien bereinigt:
  jeder Eintrag liegt in genau einem Reiter (höchstens eine Unterkategorie). Programmiersprachen sind nur noch Tags,
  Vorschau-, Build-, Test- und Beispiel-Plugins liegen unter „Werkzeuge“, Flutter SDK und Rust-Toolchain unter
  „Werkzeuge → Toolchains“. / Store „All“ and „Installed“ grouped into collapsible sections by type; every store item
  now appears in exactly one tab.
- **Build kompakt wie in Android Code Studio:** In der Editor-Leiste sitzen jetzt drei Knöpfe statt des großen Panels:
  grüner **Start** baut die projektweite Build-Variante (`assemble<Variante>`), installiert und startet sie – gedrückt
  halten wählt die Variante (aus den `assemble…`-Tasks, gespeichert in `.codeforge/build-variant`); während des Builds
  wird daraus **Stopp** mit Fortschrittsring. **Tasks** öffnet eine durchsuchbare Liste mit Häkchen – mehrere Tasks
  laufen in der angetippten Reihenfolge in einem Gradle-Lauf. **Ausgabe** öffnet das Build-Blatt; ein Zähler zeigt
  Fehler/Warnungen, ein grüner Punkt den Erfolg. Das Blatt selbst hat nur noch eine Kopfzeile (Status, Start/Stopp,
  Sync, Tasks, Mehr, Schließen) und schmale Reiter; Kopieren/Teilen/Speichern/Leeren liegen unter „Mehr“. /
  Compact build UI: run button with project-wide build variant, multi-select task sheet, output sheet with a single
  header row.
- **SDK-Manager startet schneller:** Die Paketliste kommt aus `catalog.json` des Mirrors (eine kleine Datei vom CDN)
  statt aus mehreren Seiten der GitHub-API; ohne Netz aus einer Fassung, die die App mitbringt (wie beim
  Plugin-Store). / SDK manager loads its package list from a compact catalog instead of the GitHub API.
- **Ersteinrichtung ohne Python, Node.js und TypeScript:** `codeforge-env setup` installiert sie nur noch mit `--web`;
  sonst kommen sie bei Bedarf über die Store-Pakete „Python“ und „Web“ (deren `requires`). Pyright fordert jetzt
  zusätzlich Python an. / First-run setup no longer installs Python/Node.js/TypeScript; the Python and Web store
  bundles install them on demand.

## [3.6.2] - 2026-11-27

### Behoben
- **Ersteinrichtung installierte die SDK-Plattform 36:** Das Onboarding übergab `--platform 36`; jetzt
  `android-37.0` passend zu Build-/Platform-Tools 37. / Initial setup now installs platform 37 instead of 36.
- **Flutter-Build zeigte nach „Got dependencies!“ minutenlang nichts:** `flutter build` läuft jetzt mit `-v`,
  gefiltert auf Gradle-Tasks, Fehler, Warnungen und Downloads (nach einem Fehler die ganze Ausgabe).
  / Flutter builds now show Gradle progress.
- **SDK-Manager: NDK** jetzt neueste zuerst (r30 … r20; „r“-Versionen wurden nicht als Zahl verglichen).
  / NDK list sorted newest first.
- **Flutter-Build im gemeinsamen Speicher** („lacked sufficient permissions to execute …/android/gradlew“): In
  `/storage/emulated/0` gibt es keine Ausführrechte. `flutter build` läuft dort jetzt in einer Kopie unter
  `~/.cache/codeforge/flutter-build/`; die APKs landen wie gewohnt in `build/app/outputs` im Projekt.
  / Flutter builds work for projects in shared storage.
- **Einstellungen → Plugin-Einstellungen:** Plugins mit `contributes.settings` öffnen ihre Einstellungen statt des
  Stores. / Plugin settings entries open the plugin's settings instead of the store.
- **Flutter: Build und Dart-Sprachserver starteten nicht** („Cannot run program "dart": error=2“): Das Flutter-SDK
  nutzt Skripte mit `#!/usr/bin/env bash`, den Pfad gibt es auf Android nicht. App-Prozesse (Build, Sprachserver,
  Werkzeuge, Formatierer) laufen jetzt wie das Terminal mit termux-exec (`LD_PRELOAD`), und `codeforge-env` stellt
  Shebangs von Toolchains bei der Installation auf `$PREFIX` um. / Flutter build and Dart LSP failed to start.
- **Flutter-Vorlagen erstellten kein Projekt:** Der Assistent stellte die Sprache auf Java um und meldete dann einen
  Sprachfehler im ausgeblendeten Sprachfeld, sodass „Erstellen“ scheinbar nichts tat. Vorlagen ohne Kotlin/Java
  (Dart) werden jetzt nicht mehr auf die Sprache geprüft. / Flutter templates silently failed to create a project.
- **Absturz beim Abbrechen eines Plugin-Werkzeugs** (`InterruptedIOException: read interrupted by close()` in
  `PluginToolRunnerImpl`): Wird der Prozess bei Abbruch oder Zeitüberschreitung beendet, endet das Lesen der Ausgabe
  jetzt sauber. / Fixed crash when a plugin tool run is cancelled or times out.
- **Absturz beim Öffnen eines Projekts (3.6.0/3.6.1):** Der Editor las beim Start der Plugin-Menüs
  (`contributes.menus`) das Projektverzeichnis, bevor es angelegt war (NullPointerException in `EditorViewModel`).
  Regressionstest mit `Dispatchers.Main.immediate`. / Crash when opening a project.

## [3.6.1] - 2026-11-27

### Neu / Added
- **String-Editor (Plugin):** visueller Editor für `strings.xml`, portiert aus StringEditor (raredeveloperofc,
  GPL-3.0) nach Kotlin/Jetpack Compose. Symbol „Strings“ in der Seitenleiste des Projekts (neben Layouts und Themes)
  mit allen String-Dateien nach Modul und Sprache; Editor mit Liste und XML, Suche, Sortieren, Verschieben, Kopieren
  als `@string`/`R.string`, `translatable`, Sprachwechsel, fehlende Übersetzungen ergänzen. Liest und schreibt
  verlustfrei (Kommentare, Arrays, Plurals, Formatierung bleiben). Auch über Dateibaum und Editor-Menü. / String
  editor plugin with sidebar icon, list and XML views, translations; lossless round-trip.
- **Plugin-API: Seitenleiste** (`PluginUiPoints.SIDEBAR`): Plugins setzen ein Symbol mit eigener Ansicht in die
  Leiste der Projekt-Seitenleiste. / Plugins can add an icon and view to the workspace sidebar.

### Behoben
- **Code-Plugins luden in Release-APKs nicht (seit 3.0.0):** R8 benannte die Kotlin-Standardbibliothek, Coroutines,
  `core.domain` und die Plugin-UI-API um, gegen die Plugins zur Laufzeit linken. Diese bleiben jetzt erhalten
  (Consumer-Regeln in `:libs:plugin-api` und `:libs:plugin-ui-api`). Debug-Builds waren nicht betroffen. / Code
  plugins failed to load in release builds because R8 renamed the classes they link against.

## [3.6.0] - 2026-11-27

### Neu / Added
- **Plugin-API 5 – CodeForge Mobile aus Plugins vollständig ansteuern** (`docs/plugin-api-v5.md`):
  `PluginContext.ide()` mit Befehlsverzeichnis (IDE-Befehle `cfm.editor.*`, `cfm.git.*`, `cfm.build.run`,
  `cfm.terminal.run`, `cfm.settings.open` … ausführen, eigene anmelden), Ereignisbus (Datei, Editor, Git, Build,
  Projekt, Einstellungen, Plugin-zu-Plugin), App-Einstellungen lesen/ändern, Editor (Zustand, öffnen, ändern,
  auswählen, speichern), Projektdateien, Git, Navigation und Statusleiste – je Bereich mit eigener Berechtigung.
  Compose-Oberflächen: Werkzeugfenster, Bildschirme, Einstellungsseiten (neuer Abschnitt „Plugin-Einstellungen“).
  Befehle stehen auch in der Befehlspalette („Befehle“). Nur für Plugins im App-Prozess (Sideload); alles
  Angemeldete wird beim Deaktivieren entfernt. / Plugin API 5: full IDE control (commands, event bus, settings,
  editor, files, git, navigation, status bar, tool windows, screens, settings pages).
- **Plugin-Menüs, Tastenkürzel und `when`-Bedingungen** in `plugin.json` (`contributes.commands`, `menus` für
  `editor/context`, `fileTree/context`, `commandPalette`, `keybindings`), Bedingungen in VS-Code-Syntax
  (`editorLangId == kotlin && !editorHasSelection`). **Sandbox-Plugins mit API 5** dürfen eigene Befehle anmelden,
  Ereignisse abonnieren/senden und die Statusleiste nutzen. / Plugin menus, keybindings and `when` clauses in
  `plugin.json`; sandboxed plugins get commands, events and the status bar from API 5.
- **Beispiel-Plugins für API 5 im Store:** „Sitzungsstatistik (Sandbox)“ (Statusleiste, Befehle, Menüs,
  Tastenkürzel, Ereignisse, Einstellungen; direkt installierbar) und „IDE-Werkzeugkasten (API 5)“ (Projektbaum mit
  Git-Status, Übersicht für Editor/Git/Befehle/Ereignisse/App-Einstellungen/Navigation, eigene Einstellungsseite;
  Sideload). Projektvorlage „Plugin · Code (Sandbox)“ 1.2.0 mit Befehl, Menüs und Tastenkürzel. Neu in der API:
  `PluginSettings.set` für eigene Einstellungsseiten. / API 5 sample plugins in the store (session stats in the
  sandbox, full IDE showcase), sandbox template 1.2.0, `PluginSettings.set`.
- **Compose-Vorschau „Genau (Gradle)“:** zweiter Modus neben der Live-Vorschau. Rendert die `@Preview`s des Moduls
  mit dem Gradle-Plugin von compose-ai-tools (`ee.schimke.composeai.preview` 2.104.0, Apache-2.0, Robolectric) über
  ein mitgeliefertes Init-Skript – ohne Änderung am Projekt, mit echten Abhängigkeiten, Ressourcen und Theme. Der Lauf
  erscheint im Build-Panel, die Bilder der Datei (`previews.json`) direkt im Vorschau-Tab; Tipp öffnet das PNG.
  **Randsymbol (Auge) neben `@Preview`** öffnet den Vorschau-Tab mit dieser Funktion; Multi-Previews
  (`@PreviewLightDark`, eigene `@…Previews`) zählen jetzt als Vorschau.
  / Exact Gradle-based Compose preview mode and preview gutter icons.
- **Test-Symbole in der Randspalte des Editors (wie in Android Studio):** neben Testklassen, `@Test`- und
  `@PreviewTest`-Funktionen steht ein Symbol in der Symbolspalte; Unit-Tests laufen per Tipp im richtigen Modul,
  Screenshot-Tests (Roborazzi, Compose-Screenshot-Plugin, AGP-Test-Suites) öffnen ein Blatt: mit Referenzbildern
  vergleichen, Referenzbilder aktualisieren, Ergebnisbilder (Referenz/Tatsächlich/Unterschied) ansehen, HTML-Bericht
  öffnen. Das Build-Panel öffnet sich beim Start. Ersetzt die Test-Chips am Zeilenende.
  / Gutter test icons with run, screenshot validate/update and result viewing.
- **KI-Agent: Googles Skill `agp-9-upgrade` mitgeliefert** (Apache-2.0, unverändert, mit Lizenz und Herkunft);
  braucht keine Freigabe, ein Projekt-Skill gleichen Namens hat Vorrang. `use_skill` lädt jetzt auch
  Referenzdateien aus Unterordnern (`file`), mehrzeilige `description` im Frontmatter wird vollständig gelesen.
  / Agent ships Google's agp-9-upgrade skill; use_skill can load reference files.

### Geändert / Changed
- **Befehlspalette aufgeteilt** in `:libs:command-palette-api` (Verträge) und `:libs:command-palette-impl` (ein
  Anbieter je Bereich, Filter, Hilt). Neue Bereiche Git, Dateibaum, Build & Ausführen und Agent & KI; IDE-Befehle
  `cfm.*` landen automatisch im passenden Bereich, Ausführen-/Testeinträge der Plugins unter Build & Ausführen. Eigene
  Anbieter per Hilt-Multibinding (`docs/dev/CommandPalette.md`). / Command palette split into API/impl modules with
  one provider per area (Git, file tree, build & run, agent & AI …).
- **Gefilterte Testläufe griffen nie:** Gradle-Aufrufe wurden stur an Leerzeichen zerlegt, `--tests "Klasse"` kam
  mit Anführungszeichen bei Gradle an. Aufrufe werden jetzt wie in einer Shell zerlegt (betraf Einzeltests aus dem
  Editor und „Fehlgeschlagene wiederholen“). / Filtered test runs now work (shell-like argument splitting).
- **OpenRouter-Anmeldung: „Unable to resolve host openrouter.ai“ behoben.** Die Rückleitung erreichte die App,
  während sie noch hinter dem Browser im Hintergrund lag; Android sperrt Hintergrund-Apps das Netz, der Schlüsseltausch
  schlug sofort fehl. Netzfehler werden jetzt bis zu 3 Minuten wiederholt – sobald man zur App zurückwechselt, wird der
  Schlüssel abgeholt; die Browserseite sagt das auch. / OpenRouter sign-in retries the key exchange until the app is back
  in the foreground.
- **SDK-Manager öffnet sofort:** zuletzt geladene Paketliste wird sofort gezeigt und im Hintergrund aktualisiert,
  5 Minuten im Speicher wiederverwendet (nach Installation/Deinstallation neu); das Skript speichert auch das
  entfernte Manifest 6 Stunden zwischen, „Aktualisieren“ umgeht alle Zwischenspeicher (`CFSDK_REFRESH=1`).
  / SDK manager shows the last list instantly and refreshes in the background.
- **PT-Werkzeug „AGP-9-Migration“ nach Googles Skill `agp-9-upgrade` ergänzt:** hebt KSP (2.3.6) und Hilt (2.59.2)
  an, stellt `kapt(…)` für KSP-fähige Prozessoren auf `ksp(…)` um (sonst `legacy-kapt`), ergänzt
  `buildFeatures.buildConfig`, entfernt Übergangsschalter in `gradle.properties` und meldet Paparazzi < 2.0.0-alpha05.
  / AGP 9 migration tool now follows Google's agp-9-upgrade skill (KSP/Hilt bumps, kapt → KSP, BuildConfig, flags).

### Behoben
- **„Mit OpenRouter anmelden“ blieb auf einer `localhost`-Adresse hängen:** Der Rückleitungs-Empfänger wurde von
  leeren Vorab-Verbindungen des Browsers (Preconnect) blockiert; jetzt wird jede Verbindung parallel mit Zeitlimit
  bedient. Erreicht die Rückleitung die App nicht (Android pausiert Apps im Hintergrund), lässt sich die Adresse aus
  der Adresszeile einfügen; die Anmeldung kann abgebrochen werden. Gilt auch für die MCP-Anmeldung.
  / OpenRouter sign-in no longer hangs on the localhost callback; paste fallback added.

## [3.5.2] - 2026-11-26

### Geändert / Changed
- **Store öffnet sofort** (nach dem Vorbild des CodeAssist-Stores): Die letzte geladene Fassung – beim ersten Start
  der mit der App ausgelieferte Katalog – erscheint ohne Wartezeit; im Hintergrund wird bedingt nachgeladen
  (`If-None-Match`/ETag, unverändert nur HTTP 304), ein geladener Katalog wird 5 Minuten im Speicher
  wiederverwendet, Statistik lädt parallel. Ungültige Antworten ersetzen nie die letzte gute Fassung.
  / Store shows instantly: cached or bundled catalog first, conditional refresh in the background.

### Behoben
- Absturz beim Öffnen des Editors in 3.5.1 („Can't instantiate abstract class“): Cursor-Animator und Auswahlgriffe
  wurden per Reflection erzeugt, was R8 im Release-Build nicht sieht. / Editor crash on open in 3.5.1 release builds.

## [3.5.1] - 2026-11-26

### Geändert / Changed
- **Einstellungen neu gegliedert** (nach dem Vorbild von CodeAssist): Abschnitte „Darstellung & Editor“ (Darstellung,
  Editor, Farbschema, Code-Stil, Tastenbelegung, Symbole & Makros, Snippets) und „Build & Ausführen“ (Build & Run,
  SDK-Manager, Keystore-Manager); übrige Seiten unter „Weitere“. Großer, einklappender Titel, abgerundete Gruppen,
  Chip-, Schalter- und Schiebereglerzeilen als gemeinsame Bausteine (`:core:ui` `SettingsComponents`).
  / Settings regrouped into “Appearance & Editor” and “Build & Run” with a shared CodeAssist-style look.
- Editor-Einstellungen aufgeteilt: **Farbschema** (Themes als Chips, Vorschau mit Kotlin/XML/Markdown) und
  **Code-Stil** (Formatieren beim Speichern je Sprache, Einrückung, eigene Formatierer) sind eigene Seiten.
  / Editor settings split into Color Scheme and Code Style pages.
- Darstellung, Build & Run, SDK-Manager und Keystore-Manager im neuen Stil. / Restyled pages.
- Einstellungen „Erweiterungen“ (Plugins, Pakete, Versionskontrolle, KI, Mit Claude verwenden), „System“ (Speicher,
  Daten & Datenschutz, Projektordner, Terminal, Protokolle) und „Info“; Versionskontrolle, KI, Terminal, Pakete,
  Protokolle, Projektordner, Compose-Vorschau, Hilfe und Info im neuen Stil. / “Extensions”, “System” and “Info” sections.

### Behoben
- Editor: **Sticky Scroll, Minimap und Pinch-Zoom** wirkten nicht – sie wurden über Komponenten/Methoden angesprochen,
  die es in sora-editor 0.24 nicht gibt. Jetzt über `props.stickyScroll`, `props.showMinimap` und `setScalable`.
  / Sticky scroll, minimap and pinch-to-zoom had no effect.
- „Regenbogen-Klammern“ gibt es in sora-editor nicht; die Einstellung heißt jetzt „Klammerpaare hervorheben“ und
  schaltet die Hervorhebung des Klammerpaars am Cursor. „Desktop-Tastaturkürzel“ schaltet jetzt die Kürzel der
  Tastenbelegung (vorher ohne Wirkung). / Bracket-pair and shortcut settings now do what they say.

### Hinzugefügt / Added
- **Inlay-Hinweise:** Parameternamen und abgeleitete Typen vom Sprachserver (`textDocument/inlayHint`) direkt im
  Code; Farbmarken vor Farbliteralen zeichnet jetzt sora selbst (statt Compose-Overlay). Abschaltbar.
  / LSP inlay hints and native color swatches.
- **Maus & Kontextmenü:** Mausmodus (automatisch/immer/nie), Rechtsklick-Menü mit den IDE-Aktionen (Quick-Fix,
  Formatieren, Umbenennen, Definition, Kommentar …), Stil der Auswahlgriffe. / Mouse mode and IDE context menu.
- Editor: Zeilennummer beim schnellen Scrollen, Faltmarken als Linien, Zeichenabstand, Lineal (80/100/120 Spalten),
  **Beim Einfügen einrücken** (mehrzeiliger Code wird an die Zielzeile angepasst, relative Einrückung bleibt).
  / Fast-scroll line tip, fold marks, letter spacing, ruler, re-indent on paste.
- **Tastenbelegung** (Einstellungen → Tastenbelegung): 37 Editor-Aktionen in Gruppen (Bearbeiten, Code, Navigation,
  Tabs, Faltung), Suche, Zähler „Geändert“, Konfliktwarnung, Zurücksetzen. Kürzel antippen und neue Tasten drücken
  (Esc bricht ab, Backspace entfernt); ohne Hardware-Tastatur per Modifikator-Chips und Tastenname. „Zweimal Umschalt“
  öffnet die Befehlspalette. Der Editor nutzt die Belegung statt fest eingebauter Kürzel.
  / Configurable keymap with key capture; the editor uses it.
- **Symbole & Makros** (Einstellungen → Symbole & Makros): Einträge der Symbolleiste anheften, sortieren, eigene
  Symbole und Makros (`$0` = Cursorposition) hinzufügen; Aktionen Tab, Zeilenkommentar, Zeile hoch/runter/duplizieren/
  löschen, Ein-/Ausrücken, Rückgängig/Wiederholen, Cursor links/rechts. Sprachspezifische Symbole werden optional
  angehängt; die Leiste lässt sich ausblenden. / Configurable symbol bar with macros.
- **Speicher** (Einstellungen → System): Gesamtverbrauch mit Balken, Kategorien (Abhängigkeiten, Build-Ausgaben,
  Vorschauen, App-Cache, Projektdateien, Linux-Umgebung, Sonstiges) mit „Leeren“, Projekte mit „Löschen“. Folgt keinen
  symbolischen Links. / Storage page.
- **Daten & Datenschutz:** Absturzberichte löschen, Caches leeren, Protokolle, Systeminfo, alle Projekte als ZIP
  sichern (ohne Build-Ausgaben). / Privacy & Data page with project backup.
- **Mit Claude verwenden:** lokalen MCP-Server des Agenten schalten, Token erneuern, Befehle für `adb forward`,
  Claude Code und Claude Desktop zum Kopieren. / Use with Claude page.
- Editor (sora-editor): aktuelle Zeile hervorheben, Einrückungslinien mit Hervorhebung des aktuellen Blocks,
  Bildlaufleisten, Zeilennummer-Tipp markiert Zeile, Zeilen im Sticky Scroll, Stil der Fehler-Unterstreichung,
  blinkender Cursor und Cursor-Animation (Gleiten/Überblenden/Skalieren); die Suche hinterlegt jetzt alle Treffer im
  Editor. / More sora-editor options; search highlights all matches.

## [3.5.0] - 2026-11-26

### Geändert / Changed
- **Debugger als Plugin:** Haltepunkte, Haltepunkt-Übersicht und Debug-Leiste sind standardmäßig ausgeblendet und
  erscheinen erst mit dem Plugin „Debugger“ (`com.codeforge.plugin.debugger.feature`, Store → Code-Tools → Debugger).
  Deaktivieren oder Deinstallieren blendet sie wieder aus; gespeicherte Haltepunkte bleiben erhalten. Neue
  Beitragsart `contributes.features` (nur offizielle Plugins); Plugin-Autorenvorlagen 1.1.1 mit aktuellem SDK.
  / Debugger moved behind a plugin, off by default.

### Behoben
- Code-Faltung: Tippen auf die Faltmarken ging an die Haltepunkt-Fläche verloren. Jetzt faltet ein Tipp irgendwo auf
  die Randspalte einer faltbaren Zeile; mit Debugger-Plugin gehört die linke Hälfte den Haltepunkten, die rechte der
  Faltung. Faltmarken sind größer. / Fold markers did not react to taps.
- Lupe: nutzt jetzt die System-Lupe von Android (API 28+) statt der PixelCopy-Lupe von sora-editor, die in der
  Compose-Oberfläche nicht erschien. / Magnifier now uses the Android system magnifier.
- Zeilennummern anheften: Die Einstellung erklärt jetzt, dass sie nur ohne Zeilenumbruch wirkt (mit Umbruch gibt es
  kein seitliches Scrollen). / Pin line numbers explains that it needs word wrap off.

### Hinzugefügt / Added
- **KI-Agent: IDE-Werkzeuge** (nach dem Vorbild von CodeAssist): Sprachserver (`find_symbol`, `go_to_definition`,
  `find_references`, `rename_symbol`, `list_quick_fixes`/`apply_quick_fix`, `organize_imports`, `format_file`), Projekt
  (`project_overview`, `project_diagnostics`, `list_tasks`, `move_path`, `rename_path`), Abhängigkeiten
  (`search_dependency`, `add_dependency` mit Version Catalog), `web_fetch`/`http_request`, `ask_user` mit Antwortknöpfen,
  Projektgedächtnis (`read_memory`/`write_memory`), Bilder (`view_image`, `screenshot_preview` rendert eine Compose-Vorschau).
  / Agent IDE tools.
- **KI-Agent: Ersatzschlüssel und Anfragelimit** je Anbieter (Einstellungen → KI): Schlüsselwechsel bei 429,
  erschöpftem Kontingent oder abgelehntem Schlüssel; Takten der Anfragen pro Minute (konfiguriert oder aus 429
  gelernt). „Mit OpenRouter anmelden“ (OAuth PKCE) und Verbrauchsanzeige. / Backup keys, pacing, OpenRouter sign-in.
- **MCP:** Anmeldung bei MCP-Servern über den Browser (OAuth 2.1 nach MCP-Spezifikation, Tokens werden erneuert);
  CodeForge selbst als MCP-Server auf `127.0.0.1:8765` mit Token, gleiche Freigaben wie im Agenten.
  / MCP OAuth sign-in and CodeForge as MCP server.
- **PT-Werkzeug „AGP-9-Migration“** (`com.codeforge.plugin.agp9-migrate.tool`): stellt Projekte auf Android Gradle
  Plugin 9.0 um – AGP/Gradle 9.1/Kotlin 2.2.10, eingebautes Kotlin (kotlin-android entfernen, `kotlinOptions` →
  `kotlin.compilerOptions`), kapt → `com.android.legacy-kapt`, entfernte `gradle.properties`-Schalter, `dexOptions`,
  `CommonExtension<…>`; meldet alte Variant-API und weitere Handarbeit. Modus Prüfen/Anwenden, Zielversion wählbar.
  / AGP 9 migration tool.

## [3.4.0] - 2026-11-26

### Behoben

- Absturz `IndexOutOfBoundsException` in `ColorMap.getColor` nach einem Theme-Wechsel (z. B. über die Theme-Vorschau): veraltete TextMate-Farb-IDs fallen auf die Textfarbe zurück, der Editor analysiert nach dem Wechsel neu. / Crash in `ColorMap.getColor` after switching the editor theme fixed.

### Geändert / Changed
- sora-editor 0.23.4 → 0.24.7 (Fork), android-tree-sitter 4.3.1 → 4.3.2; Diagnosen laufen über die Provider-API.
  Plugin-Autorenvorlagen 1.1.0 (prüfen auch `terminalThemes`). / sora-editor fork 0.24.7, tree-sitter 4.3.2.

### Hinzugefügt / Added
- **Code-Faltung:** sora-editor kommt jetzt aus dem Fork `scto/codeforgemobile-sora-editor` (0.24.7, als
  `third_party/sora-editor` mit Patch und Build-Skript eingebunden). Faltmarken in der Randspalte, Ellipse für
  eingeklappte Bereiche; gefaltet werden die Code-Blöcke der Sprache sowie – je Dateityp – Klammerblöcke,
  Blockkommentare, Kommentarfolgen, Imports, XML-Elemente und mehrzeilige Tags, Einrückungsblöcke (Python, YAML) und
  Markdown-Abschnitte. Befehlspalette: „Faltung umschalten“, „Alles einklappen“, „Alles ausklappen“; abschaltbar in den
  Editor-Einstellungen. / Code folding via the sora-editor fork.
- **Terminal-Farbschemata:** Einstellungen → Terminal → Farbschema mit Vorschau (Prompt, Git-Ausgabe, 16 Farben);
  eingebaut „Termux-Standard“ und „CodeForge“, zehn weitere im Store (Dracula, Nord, Solarized Dark/Light, Gruvbox,
  One Dark, Monokai, Tokyo Night, Catppuccin Mocha, GitHub Light) plus Bundle. Neue Plugin-Beitragsart
  `terminalThemes`, Autorenvorlage „Plugin · Terminal-Farbschema“. / Terminal color schemes with store plugins.
- Editor: Das Kontextmenü bei Long-Click/Auswahl hat neben Alles auswählen/Kopieren/Einfügen/Ausschneiden jetzt
  Kommentar umschalten, Quick-Fix, Formatieren, Umbenennen, Gehe zu Definition und „Weitere Aktionen“ (Befehlspalette
  inkl. Plugin-Befehle); die Leiste scrollt seitlich. / Editor context menu with extra actions.
- Editor-Einstellungen: Live-Vorschau unter der Theme-Auswahl – echter Editor mit Beispielcode, folgt Theme, Schrift,
  Schriftgröße, Zeilenabstand, Zeilennummern, Umbruch, Ligaturen und unsichtbaren Zeichen. / Live editor preview.
- Einstellungen → Debug → System-Diagnose: Gerät, Anzeige & Rendering (Bildwiederholrate, OpenGL ES, Vulkan, HDR,
  Farbraum), Laufzeit & Arbeitsspeicher, Speicherplatz, App- und Bibliotheksversionen; „Als Text kopieren“ für
  Fehlerberichte. / System diagnostics screen.
### Entfernt / Removed
- **Plugin-API 1 für Code-Plugins** (angekündigt in 3.3): Installation wird abgelehnt, installierte werden nicht mehr
  geladen und in der Plugin-Liste mit Hinweis gezeigt; `shell`/`lsp` müssen immer im Manifest stehen. Deklarative
  Plugins sind nicht betroffen. / Plugin API 1 for code plugins removed (announced in 3.3).

## [3.3.0] - 2026-11-25

### Hinzugefügt / Added
- Store: Einreichungen werden automatisch geprüft (Workflow `submission.yml`, `check_submission.py`: Archiv, Manifest,
  Store-Regeln, Version bei Updates) und mit Bericht samt SHA-256 kommentiert. / Automatic checks for store submissions.
- CI prüft, ob das Plugin-SDK der Code-Vorlagen zu `:libs:plugin-api` passt (`build_plugin_sdk.py --check`). /
  CI checks that the code templates' plugin SDK is current.
- Terminal-Einstellungen → „Berechtigungen & Integration“: erklärt, warum das eingebaute Terminal keine
  Termux-Berechtigung „Befehle ausführen“ und kein `allow-external-apps` braucht, zeigt den Status von „Über anderen
  Apps einblenden“ und der Akku-Optimierung (mit „Erlauben“, Prüfung bei Rückkehr) und lädt `termux.properties` neu. /
  Terminal settings: permissions & integration section.
- Terminal-Einstellungen → „termux.properties“: ganze Datei im Vollbild-Editor bearbeiten; vor dem Speichern wird die
  bisherige Datei nach `~/.termux/backup/termux.properties.<Zeit>.bak` gesichert (die letzten 10 bleiben), danach werden
  die Einstellungen neu geladen. / Edit termux.properties with automatic backups.
- Projektvorlagen für Plugin-Autoren (13, auch im Store): je Plugin-Art ein eigenständiges Projekt – Farbschema,
  Icon-Theme, Sprachpaket, Grammatik, Snippets, Sprachserver, Formatierer, Werkzeug, Bundle, Projektvorlage,
  Agent-Werkzeug, Code (Sandbox) und Code (voll). Plugin-ID ist das Package, `./gradlew packagePlugin` prüft und packt
  das ZIP; Code-Vorlagen bringen das Plugin-SDK als `compileOnly`-JAR mit (d8 über `ANDROID_HOME`). Einreichen über das
  neue Issue-Formular „Plugin einreichen“ im Store-Repo. Neue Autoren-Vorlage `templates/tool`. / Project templates for
  plugin authors (one per plugin kind), build with `./gradlew packagePlugin`, submit via the store's issue form.
- Vorlagen-Engine: `{{{name}}}` lässt einen Platzhalter stehen, Endung `.tpl` wird beim Erzeugen entfernt. /
  Template engine: escaped placeholders and `.tpl` suffix.
- Tree-sitter-Highlighting aktiv (Einstellung „Tree-sitter verwenden“) für Kotlin, Java, JSON, XML, C, C++, Bash,
  CMake, TOML, YAML: Farben kommen aus dem aktiven Editor-Theme (auch Theme-Plugins), zusätzliche Abfrage-Prädikate
  `#eq?`, `#any-of?`, `#lua-match?`; LSP-Vervollständigung bleibt erhalten, bei Ladefehlern gilt TextMate. /
  Tree-sitter highlighting enabled with colors from the active editor theme.
- Theme-Builder neu als Projekt-Werkzeug (Seitenleiste → Theme), nach dem Vorbild von materialkolor.com: Material-3-Theme
  aus einer Grundfarbe oder einem Bild, 9 Palettenstile, 3 Kontraststufen, eigene Sekundär-/Tertiär-/Neutral-/Fehler-
  Paletten, Live-Vorschau hell/dunkel, alle 36 Farbrollen mit Kontrastwerten. „Ins Projekt übernehmen“ zeigt die
  Änderungen vorab und schreibt `ui/theme/ThemeColors.kt` + passt `Theme.kt` an (Compose) bzw. `theme_colors.xml` +
  App-Style in `themes.xml` (XML); Sicherung in `.codeforge/backup/`, Einstellungen in `.codeforge/theme.json`.
  „Als App-Farbschema“ installiert das Theme als Farbschema-Plugin. / New theme builder as a project tool (like
  materialkolor.com) with live preview, apply to Compose/XML projects, or install as app color scheme.
- `:libs:color-utilities` (Googles material-color-utilities, Kotlin, Apache 2.0) und `:libs:theme-kit` (Engine,
  Code-Erzeugung, Projekt-Übernahme, Plugin-Export). / Google's color utilities and a theme kit module.

### Geändert / Changed
- Vorlage „Keine Activity“ (1.0.1) legt den Quellordner des Packages wieder an; Code-Vorlagen erklären, dass
  `ANDROID_HOME` im Terminal gesetzt ist und die Build-Tools aus dem SDK-Manager kommen. / Small template fixes.
- Editor-Einstellungen → Editor-Theme: Neben „Automatisch“, Dark+ und Light+ sind jetzt die Editor-Themes aller
  installierten Theme-Plugins (Store) wählbar, unabhängig vom App-Farbschema; wird das Plugin entfernt, gilt wieder
  „Automatisch“. Der tote Ordner `extensions/themes` wird nicht mehr gelesen. / Editor themes from installed store
  plugins are selectable in editor settings.
- Projektvorlagen: Die 9 mitgelieferten Android-Vorlagen (Keine/Leere Activity, Native C++, Basic, Navigation Drawer,
  Bottom Navigation, Tabs, Ohne AndroidX, Jetpack Compose) sind jetzt normale Vorlagen-Plugins
  (`com.codeforge.plugin.android-*.template`), werden beim Start vorinstalliert und lassen sich wie Store-Vorlagen
  deaktivieren oder deinstallieren; erzeugt wird nur noch über die Plugin-Engine (Ergebnis dateigleich zu vorher).
  `projectTemplates` kennt neu `l10n` (übersetzte Texte) und den Platzhalter `{{packageJni}}`. / The 9 built-in
  project templates are now preinstalled template plugins; one generator engine, localized labels and `{{packageJni}}`.
- Plugin-API 1 für Code-Plugins abgekündigt (erlaubt `shell`/`lsp` ohne Berechtigung): Warnung in der Plugin-Liste und
  nach der Installation, ab CodeForge 3.4.0 abgelehnt. / Plugin API 1 for code plugins is deprecated (rejected from 3.4.0).
- Eigene CodeForge-Farbgebung (Indigo `#6366F1` aus dem Icon, Cyan `#06B6D4` als Akzent) statt Material-Standard-Lila.
  / CodeForge's own color scheme from the app icon.
- Einstellungen → Erscheinungsbild ersetzt den bisherigen Theme-Bildschirm: Hell/Dunkel/System, dynamische Farben,
  CodeForge oder Farbschemata aus dem Store, Icon- und Sprachpakete. / New appearance settings page.
- Store-Farbschemata werden aus ihren Grundfarben vollständig abgeleitet (Container, Flächen, Ränder) und folgen dem
  Hell/Dunkel-Modus, wenn das Paket beide Varianten hat. / Store color schemes derive a full scheme and follow
  light/dark mode.

### Intern / Internal
- `scripts/pluginkit.py`: gemeinsames Packen für alle Generatoren, `templates/build.py` und den Store – überall
  `build-info.json`, optionale Signatur und reproduzierbare ZIPs (gleiche Quelle → gleiche SHA-256, der Store meldet
  nur echte Änderungen); versehentlich mitgepackte `.pyc` im Readme-Tool entfernt. Tests: `scripts/test_pluginkit.py`.
  / Shared plugin packaging with build info, optional signing and reproducible archives.
- Paket `feature.settings.extensions` → `feature.settings.lsp`, Klassen `Extensions*` → `LspServers*` (enthält nur noch
  die Sprachserver-Verwaltung). / Package renamed to match its content.

### Entfernt / Removed
- Die 15 eingebauten Farb-Presets und die eigene Palette in der App; die Presets gibt es weiter im Store, eine frühere
  Auswahl wird beim Installieren des Pakets übernommen. / Built-in presets and custom palette (presets remain in the store).
- Altlasten des früheren Erweiterungs-Managers: toter Plugins-Vollbildschirm (`PluginsRoute`), 97 ungenutzte Texte
  (DE/EN). / Leftovers of the former extensions manager: dead plugins screen and 97 unused strings.
- `code-plugins/code-plugin.gradle.kts` und `examples/plugin-packaging.gradle.kts` → ein gemeinsames
  `gradle/code-plugin.gradle.kts` für alle Code-Plugins (Android-Library und Kotlin, Build-Info, Signatur); Vorlage
  und Leitfaden-Beispiel auf API 4. / One shared packaging script for all code plugins.

### Doku / Docs
- Veraltete Aussagen korrigiert (Store mit Sandbox-Plugins, kein Extensions-Manager mehr, Wege „Einstellungen →
  Store → Installiert“ und „Erscheinungsbild“); Inventur `docs/plugin-system-inventur.md`. / Outdated docs fixed.

### Hinzugefügt / Added
- Plugin-Sandbox (`libs/plugin-sandbox`): Code-Plugins mit `"sandbox": true` laufen im isolierten Prozess
  `:plugin_sandbox` (eigene UID, ohne Rechte), Messenger-IPC, `InMemoryDexClassLoader`; Editor-Aktionen,
  Quick-Fixes, Vervollständigung, Hover, Definition, Referenzen, Umbenennen. Sandbox-Plugins sind aus dem Store
  installierbar. / Plugin sandbox: code plugins with `"sandbox": true` run in an isolated process without
  permissions and can be installed from the store.
- Code-Plugin „Textwerkzeuge“ (`text-tools`, Sandbox): 17 Textaktionen. / Code plugin “Text tools” (sandboxed).

### Behoben
- Sandbox-Plugins luden nicht (Zeitüberschreitung): `Application.onCreate` lief auch im isolierten Prozess
  `:plugin_sandbox` und brachte ihn zum Absturz (Hilt, DataStore, Termux, Dienste). Dort wird jetzt nichts
  initialisiert (`@CustomInject`). Der Transport bricht bei totem Prozess sofort mit klarer Meldung ab und gibt die
  Bindung frei. / Sandboxed plugins failed to load (timeout): the app no longer initialises inside the isolated
  sandbox process; the transport fails fast with a clear message.
- REST-Client: Regex mit unescapter `}` warf auf Android `PatternSyntaxException`. / REST client regex crash on
  Android (unescaped `}`).

## [3.2.0] - 2026-11-20

### Hinzugefügt (Plugins, API 4)
- **Plugin-API 4:** Projekt-Dienst (Module, Build-Ergebnisse des letzten Gradle-Builds), Build-Dienst (Gradle-Aufgaben
  ausführen, nur Aufgabennamen), Dienste zwischen Plugins (`services()`), Vorschauen je Dateityp (`PluginPreview`, wie
  `customEditors` in VS Code), Aktivierungsereignisse (`onLanguage`, `onFileOpen`, `onProject`), Katalogangaben
  (`categories`, `tags`). Neue Berechtigungen `project`, `build`, `network`.
- **Signaturen und Herkunft:** Plugins können signiert sein (EC P-256, `scripts/plugin-sign.py`); Updates müssen
  denselben Schlüssel tragen. `build-info.json` (Commit, Datum) in allen Paketen; der Plugins-Bildschirm zeigt Signatur,
  Herkunft und Aktivierung.
- **Sieben Code-Plugins** (`code-plugins/`, Sideload): Markdown-Vorschau, Daten-Betrachter (CSV/TSV/JSON),
  SQLite-Betrachter, Projekt-Skripte (npm/pnpm/yarn/bun, Make, Cargo, Go, just), REST-Client (`.http`),
  Gradle-Aufgaben, Python-Tests (pytest).
- **Acht Sprachpakete** als Bundles (Python, Rust, Go, Web, C/C++, Shell, Konfiguration, Kotlin/Java).
- **VS-Code-Konverter:** übernimmt Farbschemata, Icon-Themes, Grammatiken samt Dateiendungen, Snippets und
  Extension-Packs; lädt direkt von Open VSX (`openvsx:<publisher>.<name>`) und schreibt einen Bericht über nicht
  Übertragbares.
- **Store:** Kategorienbaum, Tags, Suche, sechs Sortierungen, Bewertungen (GitHub-Formular) und Downloads (Release des
  Store-Repos), täglich aktualisiert; Detailansicht mit Rezensionen und „Bewerten“ in App und Website; Spiegel-Download
  als Rückfall.
- Doku: Leitfaden (API 4, Code-Plugins, VS Code → CodeForge), Plugin-Liste, Plugin-Signaturen.

### Behoben
- Sprachpakete der Oberfläche: Übersetzungen nach Schlüssel statt Position zugeordnet (neue Texte verschoben alle
  folgenden; das Veröffentlichen des Stores brach ab).

### Hinzugefügt (Compose-Vorschau)
- **Gradle-Build-Ergebnisse nutzen:** Liegt ein aktueller Gradle-Build des Projekts vor (keine Quell- oder
  Ressourcendatei neuer als der Build; AGP 8 und 9, Android- und reine Kotlin/JVM-Module), kompiliert die Vorschau nur
  noch die geöffnete Datei gegen die Build-Klassen und das `R.jar` des App-Moduls. Nachbardateien und Ersatz-`R` entfallen;
  Bibliotheken des Projekts (`mergeExtDex`) stehen zur Laufzeit bereit. Gilt für kompilierte und interpretierte Vorschau.
  Ist der Build veraltet oder passt er nicht (z. B. andere Compose-Version), läuft die Vorschau wie bisher.
- **Echte Ressourcen:** Mit Gradle-Build lädt die Vorschau die gelinkten Ressourcen (`*.ap_`) – Bilder
  (`painterResource`), Fonts, Texte, Farben und Dimensionen kommen aus dem Projekt statt aus Platzhaltern. Ressourcen
  der IDE (z. B. Texte für Bedienungshilfen in Material 3) bleiben als Rückfall erreichbar.
- Hinweis unter der Vorschau: „Klassen und Ressourcen aus dem letzten Gradle-Build“.

## [3.1.5] - 2026-11-18

### Hinzugefügt (Compose-Vorschau)
- Einstellungen → „Compose-Vorschau“ (`ComposePreviewSettingsScreen`) mit Schalter „Kompilierte Vorschau“:
  An = bisheriger Weg (kotlinc + D8, Standard), Aus = **interpretierte Vorschau** (experimentell). Der Wechsel
  rendert die geöffnete Vorschau sofort neu.
- Interpretierte Vorschau: Nur die geöffnete Datei wird von einem eigenen Kotlin-Interpreter ausgeführt;
  Nachbardateien und andere Module werden wie bisher einmal kompiliert und zwischengespeichert, Compose/Material 3
  laufen als echter Code (per Reflection inkl. Compose-Aufrufkonvention, Kotlin-Metadaten, Wertklassen wie `Dp`/`Color`,
  `remember`/State, Lambdas, `R`-Ressourcen aus `res/values*`). Nicht Unterstütztes (z. B. Klassen in der Zieldatei,
  `object`-Ausdrücke) fällt automatisch auf die kompilierte Vorschau zurück – mit Hinweis auf den Grund.
- Jede Vorschau zeigt, wie sie entstanden ist und wie lange sie gedauert hat („Interpretiert · 85 ms“ bzw.
  „Kompiliert · 12 400 ms“), für direkte Vergleiche.

## [3.1.4] - 2026-11-16

### Behoben (Compose-Vorschau)
- „Funktion '…Preview' nicht in kompiliertem Code gefunden“ bei `private` `@Preview`-Funktionen (üblich in Android
  Studio und in allen Projektvorlagen): die Vorschau sucht jetzt auch private statische Methoden der Datei-Klasse.

## [3.1.3] - 2026-11-16

### Geändert (Compose-Vorschau)
- Mehrmodul-Projekte: die Vorschau findet Quellen aus allen Modulen des Gradle-Projekts (z. B. `:core:designsystem`,
  `:core:domain`), nicht mehr nur aus dem eigenen Modul.
- `R` aus anderen Modulen (z. B. `:core:resources`): Ersatzklassen aus den `res/values*`-Ordnern; `stringResource`,
  `pluralStringResource`, `stringArrayResource`, `colorResource` und `dimensionResource` liefern die echten Texte und
  Werte (passend zur Sprache der Vorschau), `painterResource` einen Platzhalter.
- ViewModels, Activities, Hilt-Module und Funktionen, die ein ViewModel holen (`hiltViewModel()`, typischerweise die
  „Route“), werden für die Vorschau entfernt; UI-Zustand und Ereignisse in derselben Datei bleiben, ebenso Konstanten
  aus dem `companion object`. `@Inject` & Co. stören nicht mehr.
- Zoom-Leiste unter der Vorschau (− / Zoomstufe / +, 50–400 %, Tippen auf die Stufe = 100 %); vergrößert Bild und
  Texte, bei mehr als 100 % verschiebbar.
- Wechsel Auto/Hell/Dunkel kompiliert nicht neu (der Build kommt aus dem Cache) und behält das bisherige Bild, bis das
  neue fertig ist; ein fehlgeschlagener Stand wird nicht bei jedem Wechsel erneut kompiliert.

### Geändert (Projektvorlagen)
- Alle Compose-Vorlagen (`compose-clean`, `compose-drawer`, `compose-bottomnav`) 1.1.0: `build-logic` mit
  Convention-Plugins (`app.android.application`, `app.android.library`, `app.android.library.compose`,
  `app.android.feature`, `app.android.hilt`, `app.jvm.library`, `app.quality`), Hilt über KSP, detekt 2.0 und ktlint
  (`./gradlew detekt ktlintCheck`), alle Texte und Themes zentral in `:core:resources`, `compileSdk` 37 (Android 17);
  `targetSdk` bleibt 35.
- „Kotlin/Java · Konsole“ (`jvm-cli`) 1.1.0: `build-logic` mit Convention-Plugin; bei Kotlin zusätzlich detekt und
  ktlint.

### Hinzugefügt (Projektvorlagen)
- Vorlage „Compose · Notizen-App“ (`compose-notes`): eigenes Designsystem in `:core:designsystem` (Theme hell/dunkel,
  vier Akzentfarben, Formen, Verläufe, Komponenten), Übersicht mit Suche und Raster, Editor mit Notizfarben und
  Anheften, Einstellungen mit Theme-Vorschau.
- Vorlage „Compose · Podcast-App“ (`compose-podcast`): gleiches Designsystem plus eigene Symbole; Entdecken (Kategorien,
  Empfehlung, Trends), Bibliothek, Podcast-Seite mit Abo, Vollbild-Player mit animiertem Cover und Mini-Player
  (simulierte Wiedergabe), Einstellungen inkl. Standardtempo.
- Vorlage „Compose · Navigationsmenü“ (`compose-drawer`): `ModalNavigationDrawer` mit drei Bildschirmen – Start,
  Notizen (Liste, Hinzufügen, Löschen) und Einstellungen (Hell/Dunkel, dynamische Farben).
- Vorlage „Compose · Untere Navigationsleiste“ (`compose-bottomnav`): `NavigationBar` mit Heute (Fortschritt,
  Tagesziel), Aufgaben (Filter, Abhaken, Hinzufügen) und Profil; Abzeichen mit offenen Aufgaben.
- Beide: Clean Architecture in mehreren Modulen, MVI mit StateFlow, Hilt, typsichere Navigation, Texte in Englisch und
  Deutsch, Unit-Tests für Use Cases und ViewModels.

### Geändert (Sprachserver)
- Plugin „kmp-lsp“ 1.0.2 lädt kmp-lsp aus dem Release `termux-2`: keine falschen „expected at most 0 argument(s)“-
  Warnungen mehr bei Konstruktoren von Bibliotheks-Klassen und bei Compose-Aufrufen wie `Text(…)`/`Icon(…)`.

### Geändert (Build)
- `gradle.properties`: Locale (en_US) und UTF-8 jetzt über `org.gradle.jvmargs` statt `systemProp.*`, wo sie keine
  Wirkung hatten; der Gradle-Daemon beendet sich nach 30 statt 180 Minuten Leerlauf.

## [3.1.2] - 2026-11-15

### Hinzugefügt
- app: Fortschrittsleiste aufklappbar (alle Vorgänge, Laufzeit, letzte Ausgabezeilen)
- build: schnellerer Gradle-Sync (tasks statt tasks --all), Live-Ausgabe in der Fortschrittsleiste, Task-Auswahl mit Abschnitten

### Geändert
- release: Version 3.1.1

## [3.1.1] - 2026-11-15

### Geändert (Fortschrittsleiste)
- Die Leiste für laufende Vorgänge lässt sich per Tipp aufklappen: alle Vorgänge statt höchstens zwei, Laufzeit,
  längere Detailtexte und die letzten Ausgabezeilen je Vorgang. Zugeklappt zeigt ein „+N“ weitere Vorgänge an.

### Geändert (Gradle-Sync beim Öffnen)
- Der Sync beim Öffnen eines Projekts läuft als `tasks` statt `tasks --all`: deutlich weniger Arbeit für Gradle und
  nur noch Tasks mit Gruppe in der Auswahl. Die vollständige Liste bleibt als Eintrag „tasks --all“ abrufbar.
- Die Fortschrittsleiste zeigt beim Sync und Build die jeweils letzte Gradle-Ausgabe („Configure project :app“,
  Downloads …), nicht mehr nur laufende Tasks.
- Task-Auswahl mit Abschnitten: „Häufig“ zuerst, danach aufklappbare Gruppen (Build, Install, Verification …).

## [3.1.0] - 2026-11-15

### Hinzugefügt (Plugin-API 3: Tests je Datei)
- Test-Quellen für Plugins (`PluginLanguagePoints.TEST_PROVIDER`, Berechtigung `run`): Start-Knopf an jeder Testzeile
  (nach dem Lauf grün oder rot), „Tests dieser Datei ausführen“ in der Befehlspalette; das Ausgabeblatt listet alle
  Tests, fehlgeschlagene zuerst.

### Geändert (Sprachserver: weniger Anfragen)
- Gleiche LSP-Anfragen, die gleichzeitig laufen, teilen sich eine Antwort. Hover, Definition, Verwendungen, Gliederung,
  Faltung und Inlay-Hints werden bis zur nächsten Änderung eines Dokuments (höchstens 30 s) gemerkt; leere Antworten
  und Fehler nie.

### Hinzugefügt (Plugin-API 3: Navigation und Umbenennen ohne Sprachserver)
- Neue Andockstellen `DEFINITION_PROVIDER`, `REFERENCE_PROVIDER` und `RENAME_PROVIDER`: Plugins beantworten „Gehe zur
  Definition“, „Verwendungen suchen“ und „Umbenennen“, wenn kein Sprachserver ein Ergebnis liefert. Umbenennen nutzt
  dieselbe Vorschau mit Rückgängig.

### Hinzugefügt (Plugin-API 3: Fortschritt, Rückfragen, Benachrichtigungen)
- `context.feedback()`: `withProgress` (Leiste über allen Bildschirmen), `confirm` und `choose` (Dialoge, das Plugin
  wartet auf die Antwort) sowie `notify` (Systembenachrichtigung, neue Berechtigung `notifications`).
- Beim Deaktivieren eines Plugins enden seine offenen Rückfragen und Fortschrittsanzeigen automatisch.

### Behoben
- Release-Build schlug fehl („InternalProblems … removed in Gradle 9.6.0“): Der Gradle-Wrapper war auf 9.9.1 gehoben
  worden, AGP 8.13 läuft aber nur bis Gradle 9.5. Wrapper wieder auf 8.14.3.

## [3.0.9] - 2026-11-15

### Hinzugefügt (Plugin-API 3, Teil 5: Sprache, Ausführen, Oberfläche)
- Vervollständigungs- und Hover-Quellen für Plugins (`PluginLanguagePoints.COMPLETION_PROVIDER`/`HOVER_PROVIDER`):
  Vorschläge werden mit denen des Sprachservers zusammengeführt, Hover greift, wenn der Server nichts liefert.
- Ausführen-/Test-Aufgaben (`RUN_TASK`, Berechtigung `run`) in der Befehlspalette; Ausgabe, Exit-Code und
  Testzusammenfassung live in einem Blatt, abbrechbar.
- Neues Modul `:libs:plugin-ui-api`: Plugins liefern eigene Compose-Bereiche (`PluginPanel`, Berechtigung `ui`), die
  über die Befehlspalette geöffnet werden und Dateien öffnen oder Meldungen zeigen können.

### Hinzugefügt (Einstellungsseiten für Plugins)
- `contributes.settings` im Manifest: Einstellungen vom Typ Text, Ja/Nein, Auswahl und Zahl (mit Bereich); Seite im
  Plugins-Bildschirm unter „Einstellungen“, sofort gespeichert, „Vorgabe wiederherstellen“ je Eintrag.
- `${setting:key}` in `lspServers`, `formatters` und `tools` – auch rein deklarative Plugins sind damit einstellbar.
- Plugin-API 3: `context.settings()` mit `getString`/`getBoolean`/`getInt` und `addChangeListener`.

### Hinzugefügt (Sprachserver: Robustheit, mehrere Server)
- Zeitlimit für jede LSP-Anfrage (je Methode, z. B. 10 s Vervollständigung, 60 s Umbenennen, 180 s Start) mit
  `$/cancelRequest`; auch ein abgebrochener Aufrufer bricht die Anfrage beim Server ab. Endet die Verbindung, scheitern
  wartende Anfragen sofort, statt ewig zu hängen.
- Automatischer Neustart abgestürzter Server (Hinweis im Editor); nach mehr als 3 Abstürzen in 3 Minuten nicht mehr.
- Mehrere Server je Sprache: Einstellung „Zusätzlich starten“ je Server (z. B. kmp-lsp neben dem Kotlin Language
  Server). Je Funktion antwortet der erste Server, bei dem sie eingeschaltet ist; Vervollständigung, Code-Actions und
  Diagnosen werden zusammengeführt. Neue abschaltbare Funktionen: „Navigation“ und „Umbenennen“.
- `lspServers[].rootMarkers`: Arbeitsordner je Datei (nächster Ordner mit z. B. `pyproject.toml`), eigene Sitzung je Ordner.

### Hinzugefügt (Plugin-API 3, Teil 2: Editor)
- Editor-Aktionen für Plugins (`PluginExtensionPoints.EDITOR_ACTION`, Berechtigung `editor`): Zugriff auf Text, Cursor
  und Auswahl der aktiven Datei (`EditorContext`), Änderungen als Effekte (`ApplyEdits`, `MoveCaret`, `Select`,
  `CreateFile`, `OpenFile`, `ShowMessage`). Je nach Art in Befehlspalette, Refactoring-Menü oder Schnellkorrekturen;
  30 s Zeitlimit, Fehler im Plugin-Protokoll.
- Schnellkorrektur-Quellen (`QUICK_FIX_PROVIDER`): Vorschläge zu den Diagnosen am Cursor.
- Eingebaute Aktionen über dieselbe Andockstelle: „Zeilen sortieren“, „Doppelte Zeilen entfernen“,
  „Groß-/Kleinschreibung umschalten“.
- Neue Plugin-Ereignisse: `EditorActivated`, `DiagnosticsChanged`, `BuildStarted`, `BuildFinished`, `ProjectOpened`,
  `ProjectClosed`; neue Berechtigungen `editor`, `build-events`, `project-events`.

### Hinzugefügt (Plugin-API 3, Teil 1)
- Gemeinsames `ExtensionRegistry` (`core:domain`): typisierte `ExtensionPoint<T>`, jeder Beitrag gehört einem Plugin
  (oder der App), einzeln per `Disposable` oder gesammelt per `unregisterAll` abmeldbar, beobachtbar als `StateFlow`.
  Befehle, Menüeinträge und Ereignis-Empfänger der Plugins laufen jetzt darüber.
- Plugin-API 3: `context.logger(tag)` (Protokoll je Plugin, im Plugins-Bildschirm unter „Protokoll“, zusätzlich im
  App-Log als `plugin/<id>/<tag>`) und `context.register(point, value)` mit Berechtigungsprüfung je Andockstelle.
- `dependsOn`: Laden in Abhängigkeitsreihenfolge; Deaktivieren/Entfernen entlädt Abhängige zuerst, Einschalten lädt
  wartende nach. Neue Gründe im Plugins-Bildschirm: „benötigtes Plugin kann selbst nicht geladen werden“, „Zyklus“.

### Behoben
- Store: Karten installierter Plugins waren übermäßig hoch, „Entfernen“ brach um. Die drei Knöpfe standen in einer
  festen Zeile; der letzte bekam keine Breite und sein Text brach zeichenweise um. Jetzt `FlowRow` (Umbruch in die
  nächste Zeile) und einzeilige Knopftexte.

## [3.0.8] - 2026-11-15

### Highlights
- **Befehlspalette** (`Strg+Umschalt+P`): alle Befehle, die gerade funktionieren – eingebaut, vom Sprachserver, von Plugins.
- **Refactoring-Menü** (`Strg+Umschalt+R`): Extrahieren, Inline, Umschreiben, Imports – direkt vom Sprachserver.
- **Package umbenennen im Dateibaum:** `package`- und `import`-Zeilen werden angepasst.
- **Absturz in „String-Ressource extrahieren“ (3.0.7) behoben.**

### Hinzugefügt
- Befehlspalette im Editor (⌘-Symbol, `Strg+Umschalt+P`): eingebaute Aktionen je nach Server-Fähigkeiten und Dateityp,
  die vom Sprachserver gemeldeten Befehle (`executeCommandProvider.commands`, ohne interne wie `*.apply*`/`_…`) und
  Plugin-Befehle. Unscharfe Suche („imp org“, „gzz“), ohne Suchtext nach Gruppen; Enter führt den ersten Treffer aus.
- Refactoring-Menü (Werkzeug-Symbol, `Strg+Umschalt+R`): Code-Actions `refactor.*`/`source.*` für Cursor bzw. Auswahl
  (`context.only`), sortiert nach Art, dazu „String-Ressource extrahieren“.
- Palette: „Imports organisieren (Sprachserver)“ (`source.organizeImports`) und „Alle behebbaren Probleme beheben“
  (`source.fixAll`); liefert der Server genau eine Aktion, wird sie direkt angewendet. `Umschalt+F6` = Umbenennen.
- Umbenennen im Dateibaum passt Verweise an: zuerst `workspace/willRenameFiles` der Sprachserver; liefern sie nichts,
  ändert CodeForge bei Ordnern in `src/*/java|kotlin` selbst `package`- und `import`-Zeilen (auch `import static`) sowie
  voll qualifizierte Klassennamen in Manifest und Layouts. Vorher Dialog mit Anzahl, Package `alt → neu` und Dateiliste
  („Umbenennen und anpassen“ / „Nur umbenennen“); danach `workspace/didRenameFiles`. Nicht erfasst: voll qualifizierte
  Namen im Code ohne `import`.
- `scripts/check_android_regex.py`: findet Regex-Literale, die auf Android abstürzen; läuft im Workflow „Build Debug APK“.

### Geändert
- LSP-Client liest `codeActionKinds`, `executeCommandProvider.commands` und `workspace.fileOperations` und meldet selbst
  `workspace.fileOperations`/`executeCommand`. Server-Befehle gehen an den Server, der sie gemeldet hat.

### Behoben
- Absturz `PatternSyntaxException` beim Öffnen von „String-Ressource extrahieren“: Der Regex `\$\{[^}]*}` enthielt ein
  unescaptes `}` – die JVM akzeptiert das (Tests grün), Androids ICU-Regex nicht. Jetzt `\}`, als Konstante.
- Gleicher Fehler in `GradleBuildParser` (Abhängigkeits-Updates bei Versionen wie `${kotlinVersion}`).
- CHANGELOG: doppelter, aus Commits erzeugter Abschnitt `[3.0.7]` entfernt.

## [3.0.7] - 2026-11-15

### Highlights
- **Editor:** Wortauswahl per ICU, Schriftart-Ligaturen, Soft-Tab und neue Backspace-Optionen.
- **Compose-Vorschau läuft wieder in Release-Builds** („Failed resolution of: Landroidx/compose/runtime/Composer;“).
- **„String-Ressource extrahieren“ repariert:** keine doppelten Schlüssel und keine Platzhalter-/Pfad-Texte mehr.

### Hinzugefügt
- Editor: Schalter „ICU-Bibliothek für die Wortauswahl“ (Standard an) – Doppeltippen und langes Drücken bestimmen
  Wortgrenzen über `android.icu.text.BreakIterator` (`props.useICULibToSelectWords`), korrekt auch bei CJK/Thai,
  Zahlen und Emojis; ohne Zusatzbibliothek.
- Editor: „Schriftart-Ligaturen“, „Soft-Tab benutzen“ (Leerzeichen statt `\t`, für TextMate, Tree-sitter und Klartext
  über die Hülle `TabPolicyLanguage`), „Leere Zeilen mit Backspace löschen“, „Tab mit Backspace löschen“ – alle
  standardmäßig an. Proto speichert invertiert (`icu_word_selection_disabled`, `font_ligatures_disabled`, `hard_tabs`,
  `delete_empty_line_fast_disabled`, `backspace_deletes_tab_disabled`).
- Build: `tasks --all` in der Task-Auswahl (Gruppe „Help“, auch vor dem ersten Sync); aktualisiert zugleich die Task-Liste.

### Geändert
- Editor: Texte für Lupe, Zeilenumbruch, Sticky Scroll und „Zeilennummern anheften“ überarbeitet.

### Behoben
- Compose-Vorschau in Release-Builds: `feature/composepreview/consumer-rules.pro` behält Compose (runtime, ui,
  foundation, animation, material3, ripple), Standard-Symbole, `androidx.lifecycle`, `androidx.activity.compose`,
  `kotlin` und `kotlinx.coroutines` vollständig; erweiterte Symbole nur dem Namen nach. Die APK wird dadurch größer.
- Vorschau-Fehler landen mit Stacktrace im App-Log (Tag `ComposePreview`); doppelte Hilt-Bindung von `CfmLogger`
  (`core:data`) entfernt.
- kmp-lsp (Plugin 1.0.1): JVM-Optionen in Einstellungen → Sprachserver; sie gelten für den Java-Helfer
  `kmp-jar-indexer.jar` (über `JDK_JAVA_OPTIONS`). Vorgabe `-Xmx384m -XX:+UseSerialGC -XX:-UsePerfData`.
- „String-Ressource extrahieren“:
  - keine doppelten Einträge in `strings.xml`: gleicher Text → ein Schlüssel (auch ein vorhandener),
    gleicher Schlüssel mit anderem Text → `_2`, `_3` …;
  - geprüft wird der sichtbare Text ohne `${…}`/`$name`: reine Platzhalter-Texte, Pfade (`"${dir}/.cfm/crash"`) und
    einzelne kleingeschriebene Wörter (`"crash"`) werden nicht mehr vorgeschlagen;
  - Argumente von `File(…)`, `getExternalFilesDir`, `getSharedPreferences`, `putExtra`, `Uri.parse`,
    `getSystemService`, SQL-Aufrufen, `getProperty`/`getenv` u. a. gelten als technisch;
  - Texte in Dateien ohne UI (z. B. `Application`, Repositories) sind nicht mehr vorausgewählt;
  - Schlüssel-Präfix aus ganzen Wörtern (`CodeForgeApplication` → `code_forge_…` statt `codeforgeapplic_…`).
- Test `testRunRequestBridgeTriggersTestsTabAndExecution` wartet auf den Tab-Wechsel statt fester 250 ms.

## [3.0.6] - 2026-11-14

### Highlights
- **Sprachserver nur noch als Plugins:** Der eingebaute Server-Katalog ist entfernt. Alle Server kommen aus dem Store
  (clangd, Pyright, Ruff, Bash, Taplo, YAML, HTML/CSS/JSON, TypeScript, gopls, rust-analyzer, Dart, neocmakelsp,
  Kotlin LS, JDT LS, LemMinX, kmp-lsp). Neue Server oder Versionen brauchen kein App-Release mehr.
- **Projektvorlagen als Plugins:** Der Projekt-Assistent zeigt neben den neun eingebauten Vorlagen auch Plugin-Vorlagen.
  Neu im Store: „Compose · Clean Architecture“ (Multi-Modul, MVI, Hilt) und „Konsolenprogramm (JVM)“ (Kotlin/Java).
- **KI:** Neue Anbieter Grok und OpenRouter, neu gestaltete KI-Einstellungen, Websuche für den Agenten als Plugin.
- **Projektinfo:** Sprachen, Codezeilen, Module, Build-System, Git-Daten und Diagramme zum geöffneten Projekt.

### Hinzugefügt
- Plugins: `requires` mit `manager: "download"` (HTTPS, SHA-256 Pflicht, zip/tar.gz/Datei, je CPU-Architektur,
  Update über neue Prüfsumme), `lspServers.env`, Platzhalter `${deps}`, `${jvmArg}`, `${jvmArgs}`.
- Plugins: `contributes.projectTemplates` (Ebenen common/Sprache/DSL, Platzhalter `{{packageName}}` u. a.),
  Store-Kategorie „Projektvorlagen“, Autoren-Vorlage `templates/project-template`.
- Einstellungen → Sprachserver: Server der aktiven Plugins mit Schalter, Fähigkeiten (Vervollständigung, Diagnosen,
  Hover …), JVM-Optionen und „Programme installieren“; Hinweis zum Löschen alter Server-Dateien.
- Installation von Plugin-Voraussetzungen läuft app-weit weiter (Vordergrunddienst, Fortschrittsleiste).
- Fortschrittsleiste für Indexierung, Gradle-Läufe und Installationen.
- Einstellungen: Build & Run (Gradle-Flags als Chips, eigene Gradle-Installation, Daemon-Leerlauf),
  Paketmanager (APT-Repo), Projektverzeichnis (eigener Projektstamm).
- Speicher freigeben: manuell und automatisch bei Speicherdruck (ungenutzte Sprachserver, Vorschau-Caches, Daemons).
- Dependency-Updates: „Alle später“ und „Alle ignorieren“.
- Editor-Einstellungen: J2K (Java → Kotlin) und X2C (XML → Compose) einzeln abschaltbar.
- Externer LSP und eigene Formatierer (Editor-Einstellungen).
- Plugins: `minHostVersion`, `dependsOn`, `agentTools`, `mcpServers`; PT-Werkzeug `readme`.
- build-logic: detekt-Konvention, Baselines je Modul, streng in CI.

### Geändert
- KI-Einstellungen in Abschnitten (Anbieter, Modell, API-Schlüssel, Endpunkte, Datenschutz) mit automatischem Speichern.
- SDK-Manager: Kategorie-Chips, Versionsliste, Aktionsleiste.
- Debug-Logs: `cfm-JJJJMMTT-HHMMSS.log`, Höchstzahl, ZIP-Ablage, Export als HTML/XML.
- Store: eine Liste mit Filter-Chips (Alle · Installiert · Kategorien); installiert bei LSP-Plugins fehlende Programme mit.
- Compose-Vorlagen: Unit-Tests über `hostTests[UNIT_TEST_TYPE]` (AGP 9), Groovy mit Selektor.
- Compose-Preview deutlich schneller: warmer kotlinc/d8-Daemon, Cache der Nachbardateien, Bündeln beim Tippen.
- Ersteinrichtung: Gesamtfortschritt, zusätzlich Python, Node.js, TypeScript.
- Beispiel-Plugins: alte LSP-Code-Plugins entfernt (ersetzt durch Store-Plugins); Vorlage Code-Plugin mit JDK 21.

### Behoben
- Klonen: Zielordner wieder `/storage/emulated/0/CodeForgeMobileProjects`.
- Kotlin Language Server startete mit installiertem JDK 25 nicht (JAVA_HOME bevorzugt JDK 21).
- Startseite: Projekte lassen sich wieder löschen; „Projekt schließen“ führt nicht mehr zurück ins Projekt.
- Groovy-Compose-Vorlage brach mit „Could not find method beforeVariants()“ ab.
- `store-site/publish.py` lief unter Termux nicht (Icon-Schrift, fehlende Übersetzung im Sprachpaket).

### Hinweis zum Update
- Bisher eingebaute Sprachserver werden nicht mehr verwendet: gewünschte LSP-Plugins im Store installieren und danach
  unter Einstellungen → Sprachserver „Alte Dateien löschen“.

## [3.0.5] - 2026-11-07

### Hinzugefügt (KI-Agent, Grundlage)
- Neues Modul `:libs:agent`: provider-neutrale Agentenschleife (`AgentLoop`, `Flow<AgentEvent>`) mit Werkzeugen (`read_file`, `list_dir`, `search_text`, `create_file`, `edit_file`, `delete_path`, `get_diagnostics`, `todo_write`), Berechtigungsmodi (Nachfragen / Automatisch / Nur Plan), Checkpoints je Turn mit Revert (`CheckpointWorkspace`) und Verlaufskompaktierung (`HistoryCompactor`). Reine JVM-Logik, 26 Unit-Tests.
- `:libs:ai-client`: `OpenAiAgentClient` (Chat Completions, `max_completion_tokens` nur gegen api.openai.com) und `GeminiAgentClient` (Funktionsaufrufe; `thoughtSignature` von Gemini 3 wird in der Aufruf-ID mitgeführt) auf gemeinsamer SSE-Transportschicht, je mit Wire-Tests.
- `:libs:ai-client`: `AnthropicAgentClient` (Streaming-Werkzeugaufrufe der Anthropic-Messages-API, Retry bei 429/5xx) plus testbare `AnthropicAgentWire` (Request-Body, SSE-Zusammensetzung inkl. `input_json_delta`). 
### Behoben (Onboarding)
- „Loslegen“ sprang zum Onboarding zurück: Android beendet die App, sobald „Zugriff auf alle Dateien“ erteilt wird, und der Zustand ging verloren. Seite und Schritt überleben jetzt den Prozesstod.
- Die Berechtigungen sind die letzte Seite der Einführung. Die letzte Infoseite zeigt „Weiter zu den Berechtigungen“, „Loslegen“ gibt es erst dort und nur mit Speicherzugriff und App-Installation (Benachrichtigungen bleiben optional). „Überspringen“ entfällt.

### Behoben (Projektvorlagen)
- Compose-Vorlagen setzen `testOptions.unitTests.isIncludeAndroidResources = true`, sonst bricht AGP 9 beim Ausführen von `tasks` mit „Compose Preview failed … Android resources are excluded from unit tests“ ab.

### Geändert (Terminal-Setup)
- Die Ersteinrichtung hat keine Auswahl mehr: `codeforge-env setup` installiert fest JDK 21, Android-SDK (cmdline-tools, platform-tools, build-tools 37, Plattform 36), NDK r29 und CMake 4.1.2. Der Bildschirm zeigt nur noch Text und „Einrichtung starten“.

### Hinzugefügt (KI-Agent, Projektkontext)
- Der Agent lädt Projektregeln aus `AGENTS.md`, `CLAUDE.md` oder `.codeforge/AGENT.md` (max. 8000 Zeichen) in den System-Prompt.
- Skills: `.codeforge/skills/<name>/SKILL.md` und `.claude/skills/<name>/SKILL.md` (Frontmatter `name`/`description`). Der Prompt listet nur Name und Beschreibung, der volle Text kommt über das lesende Werkzeug `use_skill`. Wird bei jeder Nachricht neu gelesen. Regeln und Skills eines Projekts gelten erst nach Freigabe im Panel (an den Inhalt gebunden; bei Änderung erneut).

### Hinzugefügt (KI-Agent, Editor)
- Editor-Schnellaktion „Im Agenten fragen“: Auswahl (oder ganze Datei) wird als Anhang-Chip an die nächste Agent-Nachricht gehängt, das Agent-Panel öffnet sich automatisch.

### Hinzugefügt (KI-Agent, MCP)
- `:libs:mcp`: MCP-Client (Streamable HTTP, Legacy-SSE mit Fallback, stdio über Termux), `.mcp.json`/`mcpServers`-Format kompatibel mit Claude Code und Cursor.
- Agent-Panel: Verbindungsdialog zum Hinzufügen, Aktivieren, Entfernen und Freigeben von MCP-Servern. MCP-Tools laufen durch dieselbe Freigabe-Pipeline (Standard: Rückfrage, `readOnlyHint` = lesend). Projekt-Server aus `.mcp.json` brauchen eine Freigabe. Kein OAuth; Token nur als Header.

### Hinzugefügt (KI-Agent, App)
- Neues Modul `:feature:agent` und Drawer-Bereich „Agent“: Chat-Panel mit Werkzeugstatus, Aufgabenliste, Berechtigungsmodus (Fragen / Auto / Plan), Freigabe-Karte für schreibende Aktionen und „Änderungen zurücknehmen“ pro Zug. Läuft mit Anthropic, OpenAI (und kompatiblen Servern, auch lokal ohne Schlüssel) und Gemini (API-Schlüssel unter Einstellungen → KI); respektiert das Tageslimit.
- `FileAgentWorkspace` (`:libs:agent`): Dateizugriff nur innerhalb des Projekts (Pfad- und Symlink-Schutz, atomares Schreiben, Größenlimit, Suche ohne Build-Ordner/Binärdateien). `SyncingAgentWorkspace` speichert offene Editor-Puffer vor dem Lesen und meldet Änderungen an den Editor; `get_diagnostics` liefert die LSP-Diagnosen offener Dateien.
- Werkzeug `run_gradle` (Art „Ausführen“, braucht im Modus „Fragen“ Freigabe): führt Gradle-Tasks über die vorhandene Build-Anbindung aus und liefert Erfolg bzw. die Compilerfehler mit Datei und Zeile zurück; Task-Argumente werden gegen Shell-Zeichen geprüft, Zeitlimit 20 min, Abbruch des Agenten beendet auch den Gradle-Lauf.
- Diff-Vorschau: Die Freigabe-Karte zeigt bei `create_file`/`edit_file` den Unified-Diff der geplanten Änderung (`TextDiff`, `AgentTool.preview`), die Änderungskarte klappbare Diffs je Datei.
- Der Chat-Verlauf wird je Projekt gespeichert (`AgentHistoryStore`, alte Werkzeugergebnisse gekürzt) und beim Öffnen wiederhergestellt; „Neuer Chat“ löscht ihn. Änderungs-/Revert-Karten werden nicht wiederhergestellt (Checkpoints leben nur im Speicher).

## [3.0.4] - 2026-11-05

### Behoben (Release-Build / Editor)
- TextMate-Highlighting fiel in der R8-Release-APK auf Klartext zurück („Abstract classes can't be instantiated … Class name: de.b“, „Language with … scope name not found“): sora-editor liest `languages.json` per Gson-Reflection, R8 hatte die Klassen umbenannt. Keep-Regeln für `io.github.rosemoe.sora.langs.textmate`, `org.eclipse.tm4e`, `org.joni`, `org.jcodings` in `feature/editor/consumer-rules.pro`.

### Behoben (SDK / Compose-Vorschau)
- Mehrere Platforms gleichzeitig installieren (Mehrfachauswahl im SDK-Manager) startete parallele `sdkmanager`-Läufe im selben SDK-Verzeichnis; es blieben Platform-Ordner ohne `android.jar` zurück und die Compose-Vorschau meldete „Android-Plattform fehlt“. Jetzt: Installationen laufen nacheinander (`TermuxScriptSdkRepository`, wartende Pakete zeigen „Wartet auf andere Installation …“), `codeforge-env` sperrt den `sdkmanager` (mkdir-Sperre), wertet eine Platform nur mit `android.jar` als installiert und entfernt halbe Reste vor der Installation.
- Compose-Vorschau nimmt die neueste Platform, die eine lesbare `android.jar` hat, statt nur die neueste installierte.
- `codeforge-env`: **eine** Installationssperre für alle Komponenten (Platforms, platform-tools, build-tools, NDK, CMake) statt nur für den `sdkmanager`; parallel gestartete Installationen warten aufeinander (Test: `scripts/test_codeforge_env_lock.sh`).
- `codeforge-env setup` bricht nicht mehr beim ersten Fehler ab: die übrigen Komponenten (Platforms, NDK, CMake …) werden trotzdem installiert, am Ende steht eine Liste der fehlgeschlagenen und der Exit-Code 1 (Platforms entfallen nur, wenn die cmdline-tools fehlen). Vorher blieb nach einem Fehler bei platform-tools alles Weitere uninstalliert.
- Das vollständige SDK-Archiv (`ghsdkfull`) schreibt beim Kopieren der platform-tools die Versionsmarke `.cf-version`; ohne sie galten platform-tools als „nicht installiert“ und das mehrere hundert MB große Archiv wurde im Setup ein zweites Mal geladen.

## [3.0.3] - 2026-11-04

### Geändert
- release: Version 3.0.2
- changelog: Unreleased um Bump-Workflow-Änderungen ergänzt
- Revert "chore(release): Version 3.0.2"
- Revert "chore(release): Version 3.0.3"
- bump-version: Berechtigung actions: write zum Anstoßen der Build-Workflows
- release: Version 3.0.3
- release: Version 3.0.2
- bump-version: Auswahl none|debug|release für den anschließenden Build
- Convention-Plugin codeforge.android.signing, Signing-Block aus :app entfernt
- Workflow release-release-apk.yml (signierte Release-APK aus GitHub-Secrets), Signatur-Doku
- release: Version 3.0.1, Release Notes und Release-Automatik

### Behoben
- release: bump_version.py fasst keine Workflow-Dateien mehr an (GITHUB_TOKEN darf sie nicht pushen)

## [3.0.2] - 2026-11-04

### Geändert (Release-Automatik)
- Workflow `bump-version.yml`: Auswahl `build` (`none` | `debug` | `release`) startet nach dem Bump den Debug- bzw. den signierten Release-Build (inkl. Schalter `prerelease`); Berechtigung `actions: write` ergänzt, damit `gh workflow run` funktioniert.
- `scripts/release/bump_version.py` ändert keine Dateien unter `.github/workflows/` mehr (der `GITHUB_TOKEN` darf sie nicht pushen).

## [3.0.1] - 2026-11-04

### Hinzugefügt (Release-Automatik)
- `scripts/release/bump_version.py`: zählt `versionName`/`versionCode` hoch (patch/minor/major/explizit, Code = MAJOR*10000 + MINOR*100 + PATCH), verschiebt `[Unreleased]` nach `[X.Y.Z]`, erzeugt `docs/release-notes/X.Y.Z.md` und `.en.md` und trägt sie in `mkdocs.yml` ein; fehlen Einträge, werden sie aus den Commits seit dem letzten Tag erzeugt. Workflow `bump-version.yml` führt das per Knopfdruck aus; `release-debug-apk.yml` übernimmt die Release Notes als Release-Text. Beschreibung: `docs/dev/ReleaseProcess.md`.
- Workflow `release-release-apk.yml`: signierte Release-APK (`assembleRelease`) mit Schlüssel aus den GitHub-Secrets `CODEFORGE_KEYSTORE_BASE64`/`_STORE_PASSWORD`/`_KEY_ALIAS`/`_KEY_PASSWORD`, Signaturprüfung mit `apksigner` (bricht bei Debug-Schlüssel ab), Tag muss zum `versionName` passen, Pre-release oder öffentlicher Release (Eingabe bzw. Variable `RELEASE_IS_PUBLIC`). Anleitung CI/lokal und Checkliste zum ersten öffentlichen Release: `docs/dev/Signing.md`. `bump_version.py --public` erzeugt Notes ohne Vorabhinweis.
- Convention-Plugin `codeforge.android.signing` (`build-logic`): Release-Signatur aus `keystore.properties`/`CODEFORGE_*`-Variablen; unvollständige Angaben brechen ab, ohne Schlüssel Debug-Fallback mit Warnung, bei `CI=true` oder `-Pcodeforge.signing.required=true` harter Fehler. Der Signing-Block in `app/build.gradle.kts` entfällt.

### Hinzugefügt (Widmung an Basti)
- Das Projekt ist Basti gewidmet, dem Golden Retriever des Autors. Pixelfigur (32×32) als erwachsener Basti und als Welpe, erzeugt von `scripts/basti/gen_sprites.py` (GIFs für die Webseite, Sprite-Sheets für die App).
- App: `BastiSprite` (`:core:designsystem`, animiert, Nearest-Neighbor, bei abgeschalteten Systemanimationen still), eigener Bildschirm „Über Basti“ (Einstellungen → Über Basti; Heute/Welpe, Antippen = „Wuff!“, Widmung), Basti neben dem App-Logo im Über-Bildschirm und auf der Startseite.
- Webseite: Basti neben dem Logo in der Kopfzeile, Widmung auf der Startseite, Seite `/basti/`, Fußzeile auf allen Seiten (auch Store und APT-Übersicht).

### Hinzugefügt (Plugin-Leitfaden)
- Entwicklerhandbuch „Plugins entwickeln – von A bis Z“ (`docs/dev/PluginDevelopment.md`): Plugin-Arten, Manifest, Berechtigungen, Entwicklungsumgebung, sechs Beispiele, Testen, Store-Veröffentlichung, Fehlersuche.
- Lauffähige Beispiele unter `examples/guide/`: `nord-night` (Farbschema), `zig-support` (Grammatik, Snippets, Formatierer, LSP), `todo-report` (PT-Werkzeug mit Python), `commit-notes` (Code-Plugin, Modul `:examples:guide-commit-notes`). `GuidePluginsValidTest` prüft sie mit den echten Parsern.
- `templates/build.py` baut jetzt auch Plugin-Ordner außerhalb von `templates/` (Pfad als Argument).

### Hinzugefügt (zentrale Seite)
- `scto.github.io/CodeForgeMobile` ist jetzt die zentrale Seite: Start (App-Vorstellung, Screenshots hell/dunkel), Store, APT-Repo, Dokumentation und API-Referenz in einem Menü. Store und APT-Repo werden live aus `store.json` bzw. `dists/stable/main/binary-*/Packages` angezeigt. Die Maschinen-URLs von Katalog und APT-Repo bleiben unverändert (in App und Bootstrap fest eingetragen). Store- und APT-Seite verlinken zurück.

### Hinzugefügt (Dokumentation)
- **KDoc für die gesamte öffentliche API** (Klassen, Schnittstellen, Funktionen, Properties) in allen Modulen unter `core`, `libs`, `feature` und `app`; die Abdeckung misst `scripts/kdoc-gap.py` (Stand in `docs/dev/kdoc-status.md`: 0 von 3902 offen). Nicht erfasst: `build-logic`, `examples`, Tests.
- **Dokka 2 + Mermaid** im Versionskatalog (`dokka`, `dokka-mermaid-plugin`); `./gradlew dokkaGenerate` erzeugt die API-Referenz (`build/dokka/html`), `scripts/gen-module-graph.py` den Modulgraphen.
- **Projektdokumentation** als MkDocs-Seite: Anwenderhandbuch (DE), User Guide (EN), Entwicklerhandbuch, APK-Dokumentation, Modulgraph, Release Notes 3.0.0 (DE/EN); Workflow `docs-pages.yml` veröffentlicht Handbücher (`/`) und API-Referenz (`/api/`) auf GitHub Pages.
- Doku-Seite und API-Referenz im Design des CodeForge Stores (Material-3-Violett, hell/dunkel, Pillen-Navigation, Karten): `docs/stylesheets/store.css`, `docs/dokka/store-dokka.css`.
- **App-Screenshots** (hell/dunkel) als Compose-Screenshot-Tests (Roborazzi 1.50 + Robolectric 4.17): `./gradlew :app:recordRoborazziDebug` schreibt nach `docs/screenshots/`; README (DE/EN) zeigt sie.
- Englische Release Notes: `docs/release-notes/3.0.0.en.md`.

### Behoben (Release-Build)
- R8-Release-Build (`:app:minifyReleaseWithR8`) brach mit „Missing class java.lang.ProcessHandle“ ab: `ProcessX2cBuildChecker` rief `Process.descendants()` auf (Java 9, auf Android nicht vorhanden – hätte auch zur Laufzeit mit `NoSuchMethodError` geendet). Kindprozesse werden jetzt best effort per `pkill -P <pid>` beendet. Der Lauf von `minifyReleaseWithR8` ist damit erfolgreich; das Verhalten der Release-APK auf einem Gerät ist weiterhin ungeprüft.

### Geändert (Beispiel-Plugins)
- `kmp-lsp-plugin` 2.1.0: lädt das fertige Termux-Binary (aarch64/x86_64) aus dem Release `termux-1` von `scto/kmp-lsp`, prüft die SHA-256-Summe und legt Server und `kmp-jar-indexer.jar` unter `~/.local/share/kmp-lsp/bin` ab. Die Pakete `rust` und `clang` und der `cargo install`-Build entfallen.

### Hinzugefügt (LSP)
- Diagnose-Logging der LSP-Sitzung (Logcat-Tag `CF-LSP`): Serverstart mit Kommando, jede stderr-Zeile des Servers, Exit-Code und Laufzeit bei unerwartetem Ende (Status `FAILED`, mit den letzten 40 stderr-Zeilen). stderr wird nun fortlaufend gelesen (ein voller Pipe-Puffer konnte den Server blockieren).
- Neues Beispiel-Plugin `kmp-lsp-plugin` (`com.example.kmp-lsp`): kmp-lsp (Rust/tree-sitter) für Kotlin, Java und Swift als Alternative zu Kotlin Language Server/JDT LS; Build beim ersten Laden per `cargo install` (Pakete `rust`, `clang`). `LspServerSpec` kennt dafür `installScript`.

### Hinzugefügt (Build)
- Gradle-Task-Liste beim Öffnen eines Projekts: Für Gradle-Projekte läuft einmal je Sitzung automatisch `tasks --all`. Der Task-Dialog (Pfeil neben dem Task-Namen in der Build-Leiste) ist eine durchsuchbare Liste mit Symbol je Task (clean, install, bundle, compile, generate, test/lint, build), Task-Name, Beschreibung bzw. Gruppe, Häkchen für die Auswahl und Ladeanzeige. `GradleTaskListParser.parseDetailed` liefert Gruppe und Beschreibung.

### Behoben (Absturz)
- Absturz „java.io.IOException: Stream closed“ beim Tippen/Zeilenbefehl im Editor, wenn der Language-Server-Prozess inzwischen beendet war: `didOpen`/`didChange`/`didClose` schrieben ungeschützt in den geschlossenen Eingabestrom (Hauptthread, `viewModelScope.launch`). Die Session fängt den Fehler jetzt ab, markiert den Server als ausgefallen (Status `FAILED`) und sendet danach nichts mehr. Regressionstest `LspServerDeathTest`.

### Behoben (Abhängigkeiten)
- `codeforge-env pkg clang` scheiterte mit „libllvm (= 21.1.8-3) is not installable“: `clang` und `libllvm` sind große Pakete (GitHub-Release, nicht im APT-Index), die Abhängigkeit wurde nicht mitinstalliert. `install_repo_pkg` installiert Abhängigkeiten, die selbst große Pakete sind, jetzt vorher aus dem Manifest (rekursiv, zyklensicher); normale Abhängigkeiten (lld, llvm) löst apt danach aus dem Index auf. Test in `large-pkg-snippet.test.sh`.

### Hinzugefügt (LSP)
- LSP-Client unterstützt `textDocument/foldingRange` und `textDocument/inlayHint`: Modelle `LspFoldingRange`/`LspInlayHint`, `LspClientRepository.requestFoldingRanges`/`requestInlayHints` (Standard: leere Liste), Server-Fähigkeiten `foldingRangeProvider`/`inlayHintProvider`, Client-Capabilities beim `initialize`. Die Darstellung im Editor folgt, sobald sora-editor Faltung/Inlay-Hints rendert; Anregung: ACSIDE-Editor-Modelle.

### Geändert (Über die App / Willkommen)
- Über-Bildschirm neu gegliedert: Kopfkarte (Icon, Name, Untertitel, Version mit Build-Nummer und Art „release/debug“), Karte „Links“ (Internetseite, Problem melden, Veröffentlichungen) und Karte „Weiteres“ (Entwickler, Quellcode, verwendete Software ausklappbar).
- Willkommensbildschirm zeigt die tatsächliche App-Version (`versionName`) statt der fest eingetragenen „v1.0.0“.

### Hinzugefügt (KI)
- Neuer Bildschirm **Einstellungen → KI-Anbieter** (`AiSettingsScreen`): API-Schlüssel je Anbieter (verschlüsselt, ein-/ausblendbar, entfernbar), Modell und Basis-URL je Anbieter, Verbindungstest, „Modelle laden“ (Live-Liste des Anbieters, vor den Vorschlägen einsortiert), aktiven Anbieter wählen, Datenschutz-Richtlinie und Tageslimit. `AiRepository` um `getProviderOptions`/`saveProviderOptions` erweitert (Schlüssel gehen beim Anbieterwechsel nicht mehr verloren).
- Modelllisten aktualisiert: Gemini nach ai.google.dev (Gemini 4/3.x, 2.0 und 3-Pro-Preview sind abgeschaltet, 2.5 nur für Bestandsnutzer), Standard `gemini-3.6-flash`; Anthropic (Claude 5.x/4.x) und OpenAI (GPT-5-Reihe, 4.1, o-Serie) erweitert. Gespeicherte Modellwahlen bleiben unverändert.

### Geändert (Beispiel-Plugins)
- `examples/`: Kotlin- und Java-LSP-Plugin samt `lsp-plugin-common` auf das neue Plugin-Modell migriert (Manifest v2 mit `contributes.lspServers`, Berechtigung `shell`; Serverstart über den App-Resolver statt `lspClientRepository.start`, aktives Projekt als Workspace). Funktion erhalten: JDK-17-Prüfung, Installation nach `~/.local/share`, Entfernen bei Deinstallation.
- Neu: XML-(LemMinX), C/C++-(clangd), Bash-, YAML-, TOML-(Taplo) und Python-(Pyright)-LSP-Plugin nach demselben Schema; gemeinsame Basisklasse `LspServerPlugin`, gemeinsames Packaging (`examples/plugin-packaging.gradle.kts`), Ergebnis je Plugin in `examples/out/<name>/` (ZIP für Einstellungen → Plugins → „+“).
- Neu: `docs/plugin-modelle-vergleich.md` (Unterschiede, Vor-/Nachteile, Diagnose, wann das Code-Modell besser passt); `ExamplePluginsValidTest` prüft die Manifeste mit den echten Parsern.

### Behoben (Abhängigkeiten)
- Fehlende Laufzeit-Pakete (z. B. `python` für JDT, `clang` für clangd) wurden mit einem nackten `apt-get install -y` installiert und brachen mit Exit-Code 134 ab. Jetzt läuft die Installation wie im Terminal über `codeforge-env pkg <paket>` (Paketlisten-Update, große Pakete des CodeForge-Repos, apt-Einstellungen der App); ohne das Skript bleibt der alte Weg als Rückfall. Bei einem Fehler enthält die Meldung die letzten Zeilen der Installer-Ausgabe.

### Behoben (Erweiterungen/Store)
- Store-Einträge der Kategorie „Sprachserver“ zeigten „Installiert“, obwohl nur das Plugin (die Anbindung) installiert war und das Server-Programm fehlte; der Reiter „Sprachserver“ prüft das Programm und meldete deshalb „Nicht installiert“. Der Store gleicht jetzt beides ab (`LspPluginLink`): „Plugin installiert, aber Server fehlt“ mit Button „Server installieren“ (nutzt denselben Installationsweg wie der Reiter), „Plugin und Server installiert“ bzw. „Server schon vorhanden“.

### Behoben (Editor/Completion)
- Das Completion-Fenster wurde von der Tastatur verdeckt: sora begrenzt es nur auf die Editorhöhe. Neue `ImeAwareAutoCompletion` ermittelt die sichtbare Höhe aus den IME-Insets, scrollt den Editor bei Bedarf und zeigt die Liste bei zu wenig Platz über der Cursorzeile.

### Behoben (Debugger)
- JVM-Debugging/Attach scheiterte, weil der Client DAP direkt an den JDWP-Port (5005) schickte; dort läuft kein DAP-Adapter. Neu: mitgelieferter DAP-Adapter auf JDI (`CodeForgeDapAdapter.java`, wird beim ersten Start mit `javac` aus der Termux-Umgebung übersetzt) mit launch/attach, Breakpoints (inkl. Bedingung und Logpoint), Step/Continue/Pause, Stack, Variablen, einfacher Auswertung. Er verbindet sich per `127.0.0.1` (oder `adb forward`) und braucht ein JDK mit `jdk.jdi`.
- Neuer Dialog für den JVM-Modus: Programm starten oder an einen im Terminal gestarteten JDWP-Port anhängen.
- Getestet auf dem Host-JDK 21 (Launch und Attach, Breakpoint, Variablen, Evaluate, Step); nicht getestet: Termux/Gerät und Android-Attach über `adb forward`.

### Hinzugefügt (Editor/TextMate)
- 35 zusätzliche TextMate-Grammatiken inkl. Language-Configs (Dart, Python, JS/TS/TSX/JSX, C/C++, C#, Go, Rust, PHP, HTML/HTMX, CSS, YAML, TOML, INI, Shell, Groovy/Gradle, SQL, Markdown, LaTeX, Lua, Lisp, Smali u. a.); Zuordnung über Dateiendung in `BundledGrammars`. Themes wurden bewusst nicht übernommen.
- `keywords.json` (Schlüsselwort-Vorschläge je Scope) und `words.json` (englisches Wörterbuch für Text/Markdown/LaTeX) als Auto-Vervollständigung (`WordCatalog`, `WordListLanguage`).

### Behoben (Editor)
- Farbvorschau: Overlay-Positionen werden pro Frame mit dem Editor-Layout abgeglichen und in der Platzierungsphase gesetzt (kein „Herumfliegen“ mehr bei Scroll/Fling/Zoom/Zeilenumbruch); nur sichtbare Zeilen werden komponiert.

## [3.0.0 Nachträge] - 2026-11-02

Änderungen, die vor dem Tag `v3.0.0` auf `main` landeten (in den Release Notes 3.0.0 enthalten).

### Geändert (Release/R8)
- `:app`: Release-Block mit `isMinifyEnabled = true`, `isShrinkResources = true`, `isDebuggable = false`, Release-Signatur aus
  `keystore.properties` bzw. `CODEFORGE_*`-Umgebungsvariablen (sonst Debug-Schlüssel) und nativen Debug-Symbolen.
- R8-Dateien (`consumer-rules.pro` + `proguard-rules.pro`) für alle Android-Module ergänzt, denen sie fehlten
  (`feature:build/debug/dependencies/hardcodedstrings/j2k/projectsettings/signing/x2c`, `libs:ai-client`, `libs:debug-client`, `feature:assetstudio`).
- Neue Regeln: Sora-Editor-Komponenten und Tree-sitter-Sprachen (Reflection), Plugin-Laufzeit, Compose-Preview, BuildConfig/JNI/Enums in `:app`.
- Hinweis: Der Release-Build mit R8 wurde noch nicht erfolgreich gebaut (fehlende Klassen/Warnungen sind möglich).

### Hinzugefügt (Asset Studio)
- Neues Modul `:feature:assetstudio` und neuer Drawer-Eintrag **Asset Studio** (Icon-Leiste neben Dateien/Suche/Git/Module/Layouts):
  Panel mit „Launch Studio“ und Schnellaktionen (Create Drawable, Create Icon, Import Image, M3 Icons).
- Studio-Screen mit Vorschau, Quelle (Bild, XML-Vektor, M3-Icon), Icon-Einstellungen (Name, Form, Hintergrund-/Icon-Farbe, Größe).
  Erzeugt Adaptive Icons (`mipmap-anydpi-v26`, Foreground/Background) plus Legacy-PNGs (alle Dichten, mit Form) bzw. einfache Drawables im `res`-Ordner des Projekts.
- M3-Icon-Browser mit Suche über alle ~2080 Material-Icons (Filled); Auswahl wird als Vector-Drawable exportiert (Compose-`ImageVector` → XML).
- Fix: Projektliste auf der Startseite einspaltig (siehe unten).

### Hinzugefügt (Editor)
- **Imports organisieren / Unbenutzte Imports entfernen** (Kotlin, Toolbar-Menü „Imports“): sortiert alphabetisch,
  entfernt Duplikate (und optional ungenutzte Imports), läuft sofort im Editor und lässt den Dateiinhalt
  auch ohne `package`-Zeile unangetastet (`KotlinImportOrganizer`, Tests in `:libs:code-tools`).
- **Annotation-Completion** (`@Preview`, `@Composable`, Hilt/Room/JUnit …) mit automatischem Import – unabhängig vom
  Language Server, also auch in Dateien, die vor dessen Start geöffnet wurden.
- **Hover-Dokumentation**: Signatur, Parameter (mit Default-Werten), Rückgabetyp, Paket und `val`/`var`
  in den Farben des aktiven Editor-Themes (`KotlinSignatureParser`, Tests).
- **Klammerpaare** werden immer deutlich hervorgehoben (Hintergrund, Unterstreichung, fett), unabhängig vom Rainbow-Schalter.
- Offen: **Code Folding** – sora-editor 0.23.4 kann eingeklappte Bereiche nicht darstellen.

### Behoben
- `codeforge-env`/SDK-Manager: build-tools und platform-tools aus den Mirror-Releases `v36.1.0` (flache Archive `buildtools_*`/`platformtools_*`) und `android-sdk-37.0.0` (`android-sdk.tar.gz`, vollständiges SDK, nur aarch64) werden jetzt gelistet und installiert (neue Typen `ghsdkfull`, `ghptfull`). Bisher erkannte der Mirror nur Assets mit Namen `*-aarch64-linux-android.*`.

### Hinzugefügt
- Benachrichtigung „CodeForgeMobile“ (Vordergrunddienst `IdeKeepAliveService`), solange ein Build, Git-Clone oder eine SDK-Installation läuft, ein Terminal offen ist oder der Wakelock gehalten wird. Sie zeigt die Anzahl geöffneter Terminals und die laufenden Vorgänge und bietet **Wakelock aktivieren/freigeben**, **Beenden** (und bei Builds **Build abbrechen**). Die Vorgänge melden sich über `IdeActivityRegistry` (:core:domain) an; der Dienst endet von selbst. Der Wakelock ist ein Partial-Wakelock mit 6 h Zeitlimit. Der bisherige `BuildForegroundService` wird nicht mehr gestartet.

### Geändert
- Terminal: Begrüßung (MOTD) von Termux durch die von CodeForgeMobile ersetzt (`etc/motd`, wird beim Start vom `ScriptInstaller` geschrieben). `codeforge-env` hat neue Paket-Befehle `update`, `upgrade`, `search`, `remove` (statt `pkg update/upgrade/search/uninstall`); die MOTD nennt nur diese.

### Behoben
- KI-Einstellungen: Anbieter- und Modell-Chips umbrechen (FlowRow) statt seitlich zu scrollen, der Gemini-Chip war verdeckt; Testergebnis steht unter dem Button; der Anbieter wird am Schlüssel-Präfix erkannt (`AIza…` = Gemini, `sk-ant-…` = Anthropic).
- Gemini: Standardmodell `gemini-2.5-flash` (2.0/1.5 sind abgekündigt), Schlüssel im Header statt in der URL, Fehlermeldung nennt die echte API-Antwort (400/404 gelten nicht mehr pauschal als „ungültiger Schlüssel“).

### Hinzugefügt
- Build: Gradle-Sync (Sync-Button im Build-Panel, `gradlew tasks --all`). Die gefundenen Projekt-Tasks erscheinen in der Task-Auswahl, die jetzt ein filterbares Dropdown ist.

### Geändert
- **Projekt-Templates auf Gradle 9.6.0 / AGP 9.5.0 / Kotlin 2.3.21**: Wrapper und Versionskatalog (`libs/template-engine/assets/gradle`) angehoben. AGP 9 bringt Kotlin eingebaut mit – Templates (Root- und App-Build) und der Modul-Maker (`ModuleMaker`, erkennt AGP ≥ 9 am Katalog) erzeugen kein `org.jetbrains.kotlin.android`-Plugin und kein `kotlinOptions` mehr; das Compose-Compiler-Plugin bleibt. AndroidX-Bibliotheksversionen und `compileSdk 35` bleiben unverändert. Ungebaut/ungetestet auf dem Gerät.

### Hinzugefügt
- **Info-Dialog für alle Language Server** (Erweiterungen und LSP-Plugins): Button „Info“ an der Karte öffnet einen Dialog mit drei Tabs – **Zustand** (Installationspfad, Startbefehl, Diagnose), **Laufzeit** (Speicherverbrauch inkl. Kindprozessen, Version, Laufzeit, Startzeit, letzte Verwendung, Sitzungen, offene Dokumente, PIDs; aktualisiert live) und **Allgemein** (Entwickler, Homepage, Repository, Lizenz, Quelle, Voraussetzungen). Neu: `LspRuntimeStatsProvider` (:core:domain, Implementierung in :libs:lsp-client über /proc), gemeinsamer `LspInfoDialog` in :core:ui.
- **PT-Werkzeuge mit Dropdown**: `tools[].prompt.options` zeigt eine Auswahlliste statt Freitext (Prüfen/Anwenden bzw. Prüfen/Korrigieren bei AndroidX-, Catalog-Migration, Ressourcen, Formatieren, Bereinigen). Der LICENSE-Generator wählt die Lizenz per Dropdown und kennt jetzt GPL-2.0 und GPL-3.0 (Volltext wird von gnu.org geladen). Plugin-Manifest: `ToolOption`, `textLabel`/`textHint`.
- **LSP-Server installieren ihre Laufzeit-Abhängigkeiten mit**: Beim Installieren eines Servers in „Erweiterungen“ werden fehlende Voraussetzungen (JDK für Kotlin/Java/XML, Python für jdtls, Node.js/npm für Pyright/YAML/Bash/HTML-CSS-JSON, clang, rust-analyzer, taplo) per APT nachinstalliert (`LspDependencies`, `ExtensionsManager.dependencyInstaller`); optionale (shellcheck) best effort. Termux-Pakete (clangd, rust-analyzer, taplo) werden dabei selbst per APT installiert. Schlägt eine Pflicht-Abhängigkeit fehl, wird nichts heruntergeladen.
- **Projekt importieren – lokal öffnen**: neue Auswahl „Lokal öffnen (ohne Kopie)“ oder „In CodeForgeMobileProjects kopieren“. Der SAF-Baum wird auf den echten Pfad im externen Speicher aufgelöst (`SafTreePath`, primär und SD-Karte); setzt „Zugriff auf alle Dateien“ voraus.
- **Willkommensseite**: alle Ordner in `CodeForgeMobileProjects` erscheinen automatisch in der Projektliste (Aktualisierung bei jedem Zurückkehren); solche Projekte sind nicht aus der Liste entfernbar.

### Geändert
* `codeforge-env setup` ist jetzt das **Basis-Setup** für Android-Entwicklung: ohne Optionen werden JDK, cmdline-tools, build-tools, platform-tools, Plattform, NDK, CMake/Ninja, **Gradle**, **Kotlin-Compiler** (`kotlinc`, für die Compose-Vorschau) sowie **git/zip/unzip** installiert. Neue Optionen: `--no-gradle`, `--no-kotlin`, `--no-extras`, `--minimal` (altes Verhalten); `--gradle`/`--kotlin`/`--extras` schalten einzelne Teile wieder zu. Bereits vorhandene Werkzeuge werden übersprungen. Ungebaut/auf Gerät nicht getestet (nur `bash -n` und `scripts/test_codeforge_env_repair.sh`).

### 📦 APK-Analyse & APK-Vergleich (Task 35)

* **Reine JVM-Größenanalyse ohne Zusatzwerkzeuge (`:core:domain`, `ApkZipAnalyzer`)**:
  * Vollständige Berechnung komprimierter und unkomprimierter Dateigrößen über `ZipFile` ohne externe Tools (`aapt` oder `apksigner` nicht zwingend erforderlich).
  * Gruppierung nach Bereichen: `classes*.dex`, `res/`, `resources.arsc`, `lib/<abi>/`, `assets/`, `META-INF/`, `AndroidManifest.xml`, Sonstiges.
  * Ermittlung der Top-N größten Dateien und prozentualer Anteil an Gesamtgröße.
  * Pro-ABI-Aufschlüsselung nativer Bibliotheken mit automatischer Erkennung und Warnung bei Multi-ABI-APKs.
  * Robuster Schutz vor Zip-Slip (`..` und führende Pfadtrenner) sowie sicheres Abfangen beschädigter Archive (`ApkAnalysisException`).
* **Metadaten, Komponenten & Signatur (`ApkDetailedMetadata`, `ApkAnalyzerRepositoryImpl`)**:
  * Dreistufige Metadaten-Erkennung: `aapt` / `aapt2` (`AaptBadgingParser`, `AaptPermissionsParser`) → `PackageManager.getPackageArchiveInfo` → Reines Kotlin Binary XML Parsing (`AxmlManifestParser`).
  * Paketname, Versionen (`versionName`, `versionCode`), Min-, Target- und Compile-SDK.
  * Sicherheitswarnungen bei `FLAG_DEBUGGABLE` und `android:allowBackup="true"`.
  * Komponenten-Statistik für Aktivitäten, Dienste, Empfänger und Provider mit Zählung exportierter Komponenten.
  * Deklarierte Berechtigungen mit automatischer Kennzeichnung gefährlicher Runtime-Berechtigungen (`AndroidDangerousPermissions`).
  * Signaturprüfung über `apksigner verify --verbose --print-certs` (`ApksignerOutputParser`) für Schemas v1–v4 und Zertifikat-Fingerabdrücke (SHA-1, SHA-256), mit informativem Hinweis bei fehlendem `apksigner`.
* **Zwei-APK-Vergleichsmodus (`ApkComparator`)**:
  * Gegenüberstellung zweier APKs (z. B. vorheriger und aktueller Build).
  * Gesamtdifferenz in Bytes und Prozent.
  * Delta je Bereich und je Datei (neu, entfernt, größer, kleiner, unverändert).
* **UI & Integration (`:feature:build`, `:feature:filetree`, `:app`)**:
  * Material 3 Bildschirm `ApkAnalyzerScreen` mit gestapeltem Größenbalken, 6 Reitern (Übersicht, Dateien mit Suche/Filtern/Sortierung, Berechtigungen, Komponenten, Signatur, Vergleich).
  * „Als Markdown teilen“-Funktion (`ApkReportFormatter`) via Android Share Sheet.
  * Integration in den Dateibaum (`FileTreeRoute` / `FileTreeContextMenuDialog` auf `.apk`-Dateien) und in die Build-Ausgabe (`ApkInstallSection`).
  * 39 neue zweisprachige String-Ressourcen in `:core:resources` (Englisch Standard, Deutsch in `values-de`), String-Check grün.
* **Umfassende JVM-Tests**:
  * Unit-Tests in `:core:domain` (`ApkZipAnalyzerTest`, `ApkComparatorTest`, `AaptPermissionsParserTest`, `AaptBadgingParserTest`, `ApkReportFormatterTest`) und `:feature:build` (`ApkAnalyzerViewModelTest`).

### 🔐 Signatur-Verwaltung & Release-Signierung (Task 34)

* **Sichere Schlüsselspeicher-Verwaltung (`:feature:signing`, `:core:domain`, `:core:data`)**:
  * Neues Modul `:feature:signing` mit Material 3 UI (`SigningScreen`), MVI (`SigningViewModel`, `SigningContract`) und Hilt-DI.
  * Keystore-Dateien werden ausschließlich im privaten App-Speicher (`filesDir/keystores/`) abgelegt; Passwörter werden niemals im Klartext oder in Projektdateien gespeichert.
  * Verschlüsselter Passwortspeicher `SecretStorage` (`SecretStorageImpl` in `:core:data`) mit AES-256-GCM und hardware-gestütztem Android Keystore Schlüssel (`codeforge_secrets_key`).
  * Strikte Prozesssicherheit: Passwörter werden nie in Befehlszeilen-Argumenten an Kindprozesse übergeben (Schutz vor `ps`/`/proc/$PID/cmdline`-Inspektion), sondern ausschließlich über Umgebungsvariablen (`-storepass:env CF_STORE_PASS`, `--ks-pass env:CF_STORE_PASS`).
* **Erstellung, Import und Export**:
  * Neuer Keystore Dialog mit Live-Passwortstärkeanzeige (`PasswordStrengthEvaluator`), Algorithmus-Auswahl (RSA 4096, RSA 2048, EC 256, EC 384) und X.500 DN-Konfiguration via `keytool -genkeypair` im PKCS12-Format.
  * Import-Dialog mit Vorab-Passwortprüfung über `keytool -list`.
  * Export-Funktion mit verpflichtendem Bestätigungsdialog und Verlust-Warnung.
  * Detailansicht mit Anzeige und Kopierfunktion für SHA-1- und SHA-256-Fingerabdrücke (Google Play / Firebase).
  * Automatische Erkennung und Warnbadge bei Debug-Schlüsseln (`CN=Android Debug`, `androiddebugkey`).
* **APK-Signierung & Verifikation**:
  * Signieren von APKs über `apksigner sign` mit anpassbaren Signaturschemata (v1, v2, v3, v4).
  * Automatische Verifikation via `apksigner verify --verbose --print-certs` und Anzeige der Zertifikats- und Schema-Details.
  * Ausgabe als `*-signed.apk` neben der Quell-APK.
* **Gradle-Build-Integration (`:libs:gradle-tooling-bridge`)**:
  * Ein-Klick-Aktivierung: Setzt `CODEFORGE_KEYSTORE_*`-Umgebungsvariablen isoliert für den `./gradlew`-Buildprozess.
  * Kopierfertiger `signingConfigs`-Block für `app/build.gradle.kts`.
* **Pure Kotlin Parser & Tests**:
  * `KeytoolOutputParser`: Robust für englische und deutsche `keytool -list -v` Ausgaben.
  * `ApksignerOutputParser`: Parst Verifikationsergebnisse, Schemas und Zertifikats-DNs.
  * `SigningProcessSecurityTest`: Verifiziert, dass kein Argument Passwörter enthält.
  * 1085 Strings zweisprachig (en/de) synchronisiert.

### ⚡ Code-Snippets & Live-Templates (Task 33)

* **Editor-Integration & Autovervollständigung (`:feature:editor`)**:
  * Tastatur-Kürzel (`fun`, `main`, `composable`, `preview`, `lazycolumn`, `state`, `vm`, `fori`, `psvm`, `sout`, `linearlayout`, `textview` etc.) erscheinen in der Autovervollständigung (`LspAwareLanguage`).
  * Nutzung der vorhandenen sora-editor-Snippet-Infrastruktur (`io.github.Rosemoe.sora-editor:editor:0.23.4`, `SimpleSnippetCompletionItem`, `SnippetDescription`, `SnippetController`).
  * Tabstopp-Navigation per Tastatur: `Tab` wechselt zum nächsten Tabstopp, `Shift + Tab` zum vorherigen, `Esc` beendet das Template (`snippetController.isInSnippet()`).
  * Dynamische Variablenauflösung (`FileBasedSnippetVariableResolver`, `WorkspaceBasedSnippetVariableResolver`) für `$TM_FILENAME`, `$TM_FILENAME_BASE`, `$PACKAGE`, `$CLASSNAME`, `$CURRENT_YEAR` und `$CLIPBOARD`.
* **Reiner Kotlin-Parser & Validierung (`:core:domain`)**:
  * `SnippetParser`: Vollständige syntaktische Prüfung von VS-Code-/TextMate-/LSP-Syntax (`$0`, `$1`, `${1:default}`, `${1|a,b,c|}`, `${VAR:default}`) ohne Android-Runtime-Abhängigkeiten.
  * Exakte Fehlerlokalisierung mit Zeilen- und Spaltenangaben (`SnippetValidationResult.Invalid(error, line, column)`).
  * `VsCodeSnippetJsonSerializer`: Pure Kotlin Im-/Export-Serialisierung im Standard-VS-Code-Snippet-Format.
* **Snippet-Verwaltung & UI (`:feature:settings`, `:core:data`, `:core:resources`)**:
  * Neuer Einstellungsbildschirm unter **Einstellungen > Editor > Snippets & Live-Templates** (`SnippetSettingsScreen`).
  * Sprach-Filterchips (All, Kotlin, Java, XML...), Suchleiste, Scope- und Builtin-Badges, Aktivieren/Deaktivieren-Schalter.
  * Erstellungs- und Bearbeitungsdialog mit Live-Validierung, Schnell-Einfügechips für Tabstopps und Variablen.
  * Import- und Export-Dialog für VS-Code-Snippet-JSON mit Zwischenablage-Unterstützung.
  * Built-in Snippet-Bibliothek (`assets/snippets/builtin_snippets.json`) mit Rücksetzfunktion auf Standardwerte (`resetToDefaults`).
  * 29 zweisprachige Strings (`snippets_*`, `settings_editor_snippets*`) in Englisch und Deutsch.
  * Dokumentation in [`docs/snippets-live-templates-report.md`](docs/snippets-live-templates-report.md).

### 🧹 Einheitlicher Code-Formatter (Task 32)

* **Zentraler Formatierungs-Befehl & 3-Stufen-Strategie (`:core:domain`, `:core:data`)**:
  * Zusammenführung aller Formatier-Pfade zu einem einheitlichen Befehl „Datei formatieren“ und „Auswahl formatieren“ für Kotlin, Java, XML und JSON.
  * Stufe 1: LSP-Formatierung (`textDocument/formatting` bzw. `textDocument/rangeFormatting`), wenn Server läuft und fähig.
  * Stufe 2: Termux-CLI-Prozesse (`ktlint --format` für Kotlin, `google-java-format` für Java) mit 10s Timeout und Syntax-Sicherheitsabfrage (Datei bleibt bei Fehlern unverändert).
  * Stufe 3: Eingebauter `CodeFormatter` (`:libs:code-tools`) als robuster, syntaxtoleranter Offline-Fallback mit sichtbarem UI-Hinweis „Vereinfachte Formatierung (integriert)“.
* **Cursor- und Scroll-Erhalt (`:feature:editor`)**:
  * Differenz-Anwendung (`applyTextChange`) via `mapCursorOffset` – unberührte Teile (gemeinsames Präfix/Suffix) bleiben unverändert.
  * Cursor und Scrollposition bleiben exakt relativ zum Code erhalten.
  * Ein einziger atomarer Undo-Schritt pro Formatierung.
* **Einstellungen & Format-on-Save (`:core:datastore`, `:feature:settings`)**:
  * Einstellungs-Optionen für automatisches Formatieren beim Speichern je Sprache (`format_on_save_kotlin`, `_java`, `_xml`, `_json`).
  * `.editorconfig`-Parser (`EditorConfigResolver`) berücksichtigt Einrückung (`indent_size`, `indent_style`), Zeilenlänge und Whitespace-Optionen aus dem Projekt.
* **UI & Lokalisierung**:
  * Bereinigung: Veraltete redundante LSP-Format-Buttons entfernt, ein einziger kontextsensitiver Aktions-Button (`AutoFixHigh`) für Dokument- und Auswahlformatierung.
  * 16 zweisprachige Strings (`editor_format_*`, `settings_format_on_save_*`) in Deutsch und Englisch.
  * Dokumentation in [`docs/unified-formatter-report.md`](docs/unified-formatter-report.md).

### 💡 LSP Code-Aktionen, Umbenennen & Struktur (Task 31)

* **LSP-Protokoll & Modelle (`:core:domain`)**:
  * Modelle `LspSymbolKind`, `LspDocumentSymbol`, `LspLocation`, `LspTextEdit`, `LspTextDocumentEdit`, `LspFileOperation`, `LspDocumentChange`, `LspWorkspaceEdit`, `LspCommand`, `LspCodeAction`, `LspPrepareRenameResult`, `LspServerCapabilities`.
  * Erweiterte Methoden in `LspClientRepository`: `requestCodeActions`, `requestPrepareRename`, `requestRename`, `requestDocumentSymbols`, `requestDefinition`, `requestReferences`, `executeCommand`.
  * Reaktivität auf `serverCapabilities` aus `initializeResult` und `applyEditHandler`-Callback.
* **JSON-RPC & WorkspaceEdit-Engine (`:libs:lsp-client`)**:
  * `LspRpcConnection`: Beantwortung eingehender `workspace/applyEdit` Server-Requests mit bidirektionalem JSON-RPC `{ applied: true }`.
  * `LspJsonMapper`: UTF-16 Code-Unit-zu-Offset-Umrechnung (validiert für Emojis/Surrogate-Pairs und Umlaute), Validierung und absteigende Ausführung von `LspTextEdit`s.
  * `LspWorkspaceEditApplier`: Atomares Anwenden von WorkspaceEdits über mehrere Dateien mit In-Memory-Rollback-Sicherung bei Fehlern und Undo-Funktion.
* **UI im Editor (`:feature:editor`)**:
  * **Quick-Fix Glühbirne:** Icon in der Toolbar am Cursor/bei Diagnosen, Shortcut Alt+Eingabe, `QuickFixSheet` mit CodeAction-Details.
  * **Umbenennen (Rename):** Dialog mit Vorbelegung des aktuellen Namens (`prepareRename`), Vorschau ("n Änderungen in m Dateien") mit Sicherheitsabfrage vor dem Anwenden und Undo-Snackbar.
  * **Struktur-Ansicht (Outline):** Hierarchischer Symbolbaum mit `SymbolKind`-Icons im BottomSheet, Suchfeld zur Symbolfilterung und Klick-Navigation zur Position; `SymbolOutlineExtractor` als Fallback für Kotlin, Java, Python, Rust und JSON.
  * **Navigation:** „Gehe zu Definition“ mit automatischem Öffnen und Sprung über `OpenFileRequestBridge` sowie „Verwendungen finden“ mit interaktivem `ReferencesSheet`.
  * Dynamische Steuerung aller LSP-UI-Elemente anhand der vom Server gemeldeten `ServerCapabilities`.
* **Lokalisierung & Tests**:
  * 24 neue zweisprachige Strings (`lsp_*`) in `values/` und `values-de/`.
  * Umfassende JVM-Unit-Tests in `LspJsonMapperTest`, `LspWorkspaceEditApplierTest`, `LspFakeServerTest` (Piped Streams) und `EditorViewModelLspTest`.
  * Dokumentation in [`docs/lsp-code-actions-rename-report.md`](docs/lsp-code-actions-rename-report.md).

* **Spike & Quellen-Transparenz**:
  * Vor- und Nachteile der Log-Quellen `OWN_PROCESS` (Standard-Fallback), `READ_LOGS_PERMISSION` (per ADB gewährt) und `ADB_LOOPBACK` (Wireless ADB via Termux) analysiert.
  * `android.permission.READ_LOGS` im Manifest deklariert.
  * Interaktiver Quell-Auswahldialog `LogcatSourceDialog` mit Status-Icons und exakten Befehlen zur Rechtevergabe (`pm grant com.codeforge.app android.permission.READ_LOGS`).
* **Domain & Parser (`:core:domain`)**:
  * Modelle `LogLevel`, `LogEntry`, `StackFrame`, `LogcatFilter`, `LogcatSource`, `LogcatSourceAvailability`.
  * Pure Kotlin `LogcatParser` für `-v threadtime` Format mit Multi-Line Fortsetzungszeilen, `AndroidRuntime`-Crash-Gruppierung und Stacktrace-Regex.
  * Thread-sicherer Ringpuffer `LogcatRingBuffer` mit 50.000 Einträgen Kapazität und O(1) Überlauf-Handling.
  * Repository-Schnittstelle `LogcatRepository`.
* **Repository-Implementierung (`:core:data`)**:
  * `LogcatRepositoryImpl` mit Prozess-Streaming auf `Dispatchers.IO`, automatischer Subprozess-Zerstörung bei Flow-Abbruch und PID-Auflösung für Pakete.
* **UI & Workflow-Integration (`:feature:build`)**:
  * Neuer dritter Tab `BuildTab.LOGCAT` neben *Ausgabe* und *Probleme* mit dynamischem roten Crash-Badge im Tab-Header.
  * `LogcatFilterBar` mit Paket-Dropdown (inkl. automatischer Übernahme des Zielpakets aus Task 29), Level-Dropdown, Tag-Filter, Volltextsuche und „Nur Abstürze“-Chip.
  * `LogcatActionBar` mit Pause/Resume, Puffer leeren, Auto-Scroll-Toggle, Quell-Badge, Log-Zähler, „Alle kopieren“ und Systemweitem „Teilen“.
  * Farbkodierte Level-Badges (V/D/I/W/E/F), PID/TID und formatierter Nachrichtentext in Monospace-Schrift.
* **Stacktrace-Navigation in den Sora Editor**:
  * Erkennung von Crash-Stacktrace-Zeilen (`at pkg.Class.method(File.kt:123)`).
  * Automatische Dateiauflösung im Projektverzeichnis (`resolveStackFrameFile`).
  * Klickbare Zeilen mit Sprung-Icon navigieren über `OpenFileRequestBridge` direkt zur entsprechenden Quellcodedatei und Zeile im Sora Editor.
* **Lokalisierung & Tests**:
  * 32 neue zweisprachige Strings (`logcat_*`) in `values/` und `values-de/`.
  * Umfassende JVM-Unit-Tests in `LogcatParserTest`, `LogcatRingBufferTest`, `LogcatRepositoryImplTest` und `BuildViewModelTest`.
  * Dokumentation in [`docs/logcat-viewer-report.md`](docs/logcat-viewer-report.md).

### 📲 APK installieren und starten (Task 29)

* **APK-Erkennung & Pure-Kotlin-Parser (`ApkMetadataParser`)**:
  * Parser für AGP `output-metadata.json` mit Erkennung von Varianten, Versionen und ABI-Splits.
  * Automatische ABI-Split-Auswahl passend zu `Build.SUPPORTED_ABIS`.
  * Fallback-Scanner für die neueste `*.apk` unter `build/outputs/apk/`.
  * Erkennung unssignierter Release-APKs (`*-unsigned.apk`) mit Verweis auf Signatur-Task 34.
  * 3 JSON-Fixtures und Unit-Tests in `ApkMetadataParserTest`.
* **PackageInstaller-Repository (`:core:data`, `:core:domain`)**:
  * `ApkInstallerRepository` Schnittstelle in `:core:domain` und `ApkInstallerRepositoryImpl` in `:core:data`.
  * Installation via Android `PackageInstaller.Session` (`MODE_FULL_INSTALL`) mit Bytes-Streaming, `fsync()` und Status-BroadcastReceiver.
  * Weiterleitung des Systemdialogs bei `STATUS_PENDING_USER_ACTION` via `Intent`.
  * `ApkInstallStatusMapper`: Vollständige Übersetzung aller Statuscodes auf lokalisierte Meldungen (Signaturkonflikt `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, Downgrade, unzureichender Speicherplatz).
  * Berechtigungsprüfung für `canRequestPackageInstalls()` mit direkter Navigation zu `ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
* **App-Start & Schutzmaßnahmen**:
  * Start der installierten App über `PackageManager.getLaunchIntentForPackage`.
  * Warnung und Bestätigungsdialog bei Selbstaktualisierung (`packageName == context.packageName`).
  * Option „Nach Installation automatisch starten“ (Standard: aus).
  * Angebot zur Deinstallation & Neuinstallation bei inkompatibler Signatur.
* **UI & Workflow-Integration (`:feature:build`)**:
  * Neue Direktaktion „Bauen & Starten“ (`StartBuildAndRun`) in der Statusleiste.
  * `ApkInstallSection`: Übersichtskarte mit Paket-Info (`com.beispiel.app 1.2 (14)`), Statusanzeige, Auto-Start-Checkbox, Schnellinstallations- und Start-Buttons.
  * Abfangen von Fehlschlägen: Kein Installationsversuch bei fehlerhaftem Build.
* **Wireless-ADB Spike (29.5)**:
  * Prüfung von `android-tools 37.0.0p1-1` in Termux; `adb`-Serverstart und Koppelungsworkflow dokumentiert.
* **Lokalisierung & Tests**:
  * 28 neue zweisprachige Strings (`install_*`, `build_bauen_und_starten`) in `values/` und `values-de/`.
  * 10 Unit-Tests in `BuildViewModelTest` für alle Zustandsübergänge, 9 Tests in `ApkInstallStatusMapperTest`, 3 Tests in `ApkMetadataParserTest`.
  * Dokumentation in [`docs/install-and-run-apk-report.md`](docs/install-and-run-apk-report.md).

### 🔨 Gradle-Build-Ausgabe und Problemfenster (Task 28)

* **Entscheidung 28.0 (Option A Termux-Prozess)**:
  * Ausführung von `./gradlew <task> --console=plain` über `ProcessGradleBuildRepository` mit `TermuxEnvironment.environment()`.
  * Verwaiste Tooling-API-Bridge (`GradleToolingBridgeRepositoryImpl`, `GradleBridgeService`) als `@Deprecated` markiert.
* **Domain-Erweiterungen (`:core:domain`)**:
  * Modelle `BuildProblem` (Severity, Source, Path, Line, Column, Message, Task), `BuildSession`, `BuildStatus`.
  * Ereignis `BuildEvent.Problem(val problem: BuildProblem)` und `currentSession: StateFlow<BuildSession?>` in `GradleBuildRepository`.
* **Reiner Kotlin-Parser (`GradleOutputParser`)**:
  * ANSI-Sequenzen bereinigen (`\u001B[...]`).
  * Erkennung von Kotlin-Compiler-Fehlern (`e:` / `w:`), Java-javac-Mehrzeilern (Zusammenfassung von Symbol, Location und Caret), AAPT2-Fehlern und Gradle-Execution-Failures (`* What went wrong:`).
  * 5 Fixture-Logs unter `core/domain/src/test/resources/fixtures/` und JVM-Tests in `GradleOutputParserTest`.
* **Prozess-Repository & Ringpuffer (`:libs:gradle-tooling-bridge`)**:
  * `CircularLineBuffer`: Thread-sicherer Ringpuffer mit 20.000 Zeilen Kapazitätsgrenze zur Verhinderung von Speicherüberläufen.
  * `ProcessGradleBuildRepository`: Start, Abbruch, atomarer Schutz vor Mehrfachstarts, Prüfung auf vorhandenes `gradlew`.
  * `BuildForegroundService`: Android Foreground Service mit Statusbar-Benachrichtigung und Direktaktion „Abbrechen“.
* **UI-Modul `:feature:build`**:
  * `BuildViewModel` und `BuildContract` (MVI) mit 100-ms-Batching für ruckelfreie Compose-Aktualisierung.
  * `OutputTab`: Monospace-Ausgabe, Auto-Scroll, Suchfilter, Log kopieren & löschen, Syntax-Einfärbung.
  * `ProblemsTab`: Gruppierung nach Datei, Filter (Alle/Fehler/Warnungen), Klick-Navigation via `OpenFileRequestBridge` an die exakte `line:column` im Sora Code Editor.
  * `TaskSelectorDialog`: Task-Auswahl (`assembleDebug`, `assembleRelease`, `clean`, `test`, `lint`) und benutzerdefinierte Tasks.
* **Integration & Lokalisierung (`:app` & `:core:resources`)**:
  * „Bauen“-Button und Lade-Spinner in der `TopAppBar` von `ProjectWorkspaceRoute.kt`.
  * Snackbar mit Schnellaktion „Probleme anzeigen“ bei fehlgeschlagenen Builds.
  * 19 neue zweisprachige Strings (`build_*`) in `values/` und `values-de/`.
  * Ausführlicher Bericht in [`docs/gradle-build-output-problems-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/gradle-build-output-problems-report.md).

### 🎨 Compose-Preview: Offscreen-Rendering mit GraphicsLayer (Task 27b)

* **Reproduktion des leeren Bitmaps (`27b.0`)**:
  * Ursache analysiert: Unmittelbares synchrones `measure/layout/draw` auf einer unangehängten `ComposeView` traf auf einen noch unvollständigen Recomposer-Zyklus (0 % nicht-transparente Pixel).
  * Instrumentierter Test in `feature/composepreview/src/androidTest` (`ComposePreviewRenderTest.kt`) belegt das Problem unabhängig vom Compiler.
* **Umbau auf GraphicsLayer & Frame-Synchronisation (`27b.1`)**:
  * Aufnahme innerhalb der Komposition via `rememberGraphicsLayer()` und `drawWithContent { graphicsLayer.record { drawContent() } }`.
  * Warten auf den Frame via `withFrameNanos` und Auslesen über `graphicsLayer.toImageBitmap().asAndroidBitmap()`.
  * Absicherung gegen Einfrieren durch 5-Sekunden-Timeout mit lokalisierter Meldung `composepreview_zeitlimit_ueberschritten`.
* **Fehlerisolation & Schutz der Host-UI (`27b.1`)**:
  * Vorschau läuft in einer eigenen `ComposeView` mit separatem Lebenszyklus, um Composer-Slot-Table-Korruption der Host-App zu verhindern.
  * `ReflectiveComposableHost` fängt `InvocationTargetException` ab und meldet Fehler sauber an `PreviewRenderState.Failed(message)`.
* **Signatur-Validierung (`27b.1`)**:
  * `ReflectiveComposableValidator.validateParameterless` prüft auf `(androidx.compose.runtime.Composer, Int)`.
  * Funktionen mit Parametern werden ausdrücklich mit `composepreview_funktion_hat_parameter` abgewiesen, statt mit fehlerhafter Argumentanzahl abzustürzen.
* **Dynamische Größe (`27b.1`)**:
  * `ComposePreviewSizeResolver` berechnet Dimensionen dynamisch anhand von `displayMetrics`, Seitenverhältnis und `MeasureSpec.AT_MOST`-Wrapping statt starrer 1080×1920 Pixel.
* **Tests & Dokumentation (`27b.2`)**:
  * Instrumentierte Tests (`ComposePreviewRenderTest.kt`, `Sample.kt`) mit Vorab-Kompilierung von `RedSquareSample`, `ThrowingSample` und `ParameterizedSample`.
  * Tests kompilieren erfolgreich (`assembleDebugAndroidTest`).
  * Ausführlicher technischer Bericht in [`docs/compose-preview-render-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/compose-preview-render-report.md).

### 🎨 Compose-Preview: Kotlin-Compiler als Prozess in Termux (Task 27a)

* **Spike auf dem Gerät & Bytecode-Verifikation (`27a.0`)**:
  * Skript `scripts/compose-preview-spike.sh` in der Termux-Umgebung auf dem Gerät ausgeführt: `plain` in 4 s, `compose` in 5–6 s mit Exit-Code 0.
  * `javap`-Inspektion verifiziert die synthetische Signatur `public static final void SpikePreview(androidx.compose.runtime.Composer, int);`.
  * Verifikation der Versionskompatibilität: Termux `kotlinc` 2.4.21 erzeugt vollständig kompatiblen Bytecode für Compose BOM `2025.09.00` (kein Downgrade auf 2.1.21 nötig).
* **Compiler-Prozessarchitektur & Entkoppelung (`27a.1`)**:
  * Interface `PreviewCompiling` mit `CompileResult.Success` und `CompileResult.Failure` definiert.
  * `KotlincProcessCompiler` implementiert: Startet `$PREFIX/opt/kotlin/bin/kotlinc` mit `TermuxEnvironment.environment()`, `JAVA_OPTS=-Xmx768m`, 120 s Timeout und `destroyForcibly()`.
  * `KotlincOutputParser` parst Fehlermeldungen (`file:line:col error: ...`) und filtert plattformspezifisches JLine/Jansi-Rauschen (`dlopen failed: library "libc.so.6" not found`) heraus.
  * Vorabprüfung auf `kotlinc`, `java` und `compose-compiler-plugin.jar` mit klarer Fehlermeldung (`composepreview_kotlin_compiler_fehlt`).
  * `kotlin-compiler-embeddable` und `kotlin-compose-compiler-plugin-embeddable` vollständig aus `:feature:composepreview` entfernt (Netto-APK-Ersparnis: ~4,67 MiB komprimiert / ~80 MiB unkomprimiert).
  * Task 26 Bundle auf 30 Runtime-JARs ohne Plugin angepasst (Plugin kommt aus Termux-Distribution).
* **UI-Fortschrittsanzeige & Lokalisierung (`27a.2`)**:
  * `composepreview_kompilierung_laeuft` (*„Kompiliere Compose-Vorschau …“*) mit `CircularProgressIndicator` während des Kompiliervorgangs.
  * Zweisprachige Strings (DE/EN) in `:core:resources` ergänzt.
* **Unit-Tests & Dokumentation (`27a.3`)**:
  * JVM-Unit-Tests in `KotlincProcessCompilerTest` für Fehlerparsing, Jansi-Filterung, Befehlsaufbau, fehlenden Compiler und Prozess-Timeout.
  * Technischer Bericht in [`docs/compose-preview-kotlinc-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/compose-preview-kotlinc-report.md).

### 🎨 Compose-Preview: Jar-Bundle für den On-Device-Compiler bereitstellen (Task 26)

* **Gradle-Task `packCompilerRuntime` (`26.1`)**:
  * In `:feature:composepreview`: Compose-BOM- (`2025.09.00`) und Kotlin- (`2.1.21`) Artefakte aufgelöst, `classes.jar` aus allen AARs extrahiert und kollisionsfrei als `.jar` benannt.
  * Standard-Bundle umfasst **31 JARs** mit 23,18 MB (22,10 MiB) unkomprimiert bzw. 20,52 MiB (21,52 MB) als ZIP (`compiler-runtime-2025.09.00-k2.1.21.zip`).
  * `material-icons-extended` (allein 35,69 MiB `classes.jar`) bleibt aus Performance- und Speichergründen ausgeschlossen (optional über `-PwithExtendedIcons=true`).
  * Erzeugt `manifest.json` und `.sha256`-Prüfsumme nach vollständiger Verifikation aller JARs.
* **Release-Workflow & BuildConfig (`26.2`)**:
  * GitHub Actions Workflow `.github/workflows/build-compiler-runtime.yml` zum Erstellen und Veröffentlichen des Runtime-Pakets im Repository `scto/codeforge-tools` (Release-Tag `compiler-runtime-<bom>-k<kotlin>`); mit `actionlint` geprüft.
  * `BuildConfig`-Felder (`COMPOSE_BOM_VERSION`, `KOTLIN_VERSION`, `COMPILER_RUNTIME_TAG`, `COMPILER_RUNTIME_ZIP_NAME`, `COMPILER_RUNTIME_BASE_URL`) als Single Source of Truth.
* **`CompilerRuntimeProvider` & UI (`26.3`)**:
  * Interface `CompilerRuntimeProvider` in `:core:domain`, Implementierung `CompilerRuntimeProviderImpl` in `:feature:composepreview`.
  * Lokale Integritätsprüfung gegen `manifest.json`; bei Mismatch oder Erststart sicherer Download mit SHA-256-Validierung, Zip-Slip-Schutz und atomarem Austausch des Installationsverzeichnisses (`filesDir/compiler-runtime`).
  * `PreviewRenderState.PreparingRuntime(progress)` mit `LinearProgressIndicator` und "Erneut versuchen"-Button bei `Failed`.
* **Classpath & SDK-Plattform (`26.4`)**:
  * `kotlin-compose-compiler-plugin-embeddable.jar` wird strikt aus dem User-Classpath (`runtimeClasspathJars`) gefiltert und nur als Compiler-Plugin übergeben.
  * Dynamische Einbindung von `android.jar` der höchsten installierten Android-SDK-Plattform (`platforms;android-N`) über `SdkRepository`; klare Fehlermeldung (`composepreview_android_plattform_fehlt`), wenn keine Plattform installiert ist.
* **Lokalisierung, Tests & Dokumentation (`26.5` / `26.6` / `26.7`)**:
  * Fehlermeldung `composepreview_compose_compiler_plugin_jar_fehlt` korrigiert und neue Strings zweisprachig (DE/EN) hinzugefügt.
  * Umfassende JVM-Unit-Tests (`CompilerRuntimeProviderTest`) für Manifest-Parser, SHA-256-Prüfung, Zip-Slip-Schutz, Versions-Mismatch, Build-Manifest-Verifikation und Versions-Sortierung.
  * Ausführlicher technischer Bericht in [`docs/compose-preview-runtime-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/compose-preview-runtime-report.md).

### 📦 Große Pakete (> 100 MB) per Release-Asset installieren (Task 25)

* **`codeforge-env` & `large-pkg-snippet.sh` (`25.1` / `25.2`)**:
  * `apt_base_url()` und `install_repo_pkg()` in `libs/terminal-engine/snippets/large-pkg-snippet.sh` und direkt nach `download()` in `libs/terminal-engine/src/main/assets/codeforge-env` integriert.
  * `pkg_install()` (aus Task 24.5) ruft in einer Schleife `install_repo_pkg` für jedes Paket auf: Pakete aus `<apt-url>/large-packages.txt` werden vom GitHub-Release `large-packages` geladen, per SHA-256 verifiziert und mit `apt install -y` installiert; normale Pakete fallen auf `pkg install -y` zurück (inkl. Logdatei und Fehlerdiagnose).
  * Neue CLI-Befehle `codeforge-env pkg <paket…>` und `codeforge-env setup --gradle` sowie direkte Paketnamen in `codeforge-env install <paket>`.
* **Extensions-Manager & Sicherheit (`25.3` / `25.4`)**:
  * Terminal-Installationshinweis für Termux-LSP-Pakete (`clang`, `rust-analyzer`) in `ExtensionsManager.kt` und `strings.xml` (DE/EN) auf `codeforge-env pkg <paket>` umgestellt.
  * URL-Prüfung auf `https://github.com/`, 64-stellige SHA-256-Prüfung sowie detachte GPG-Signatur `large-packages.txt.asc` in `.github/workflows/build-bootstrap-repo.yml` samt `gpgv`-Prüfung gegen `$PREFIX/share/termux-keyring/codeforge.gpg` in `install_repo_pkg()`.
* **Dokumentation & Bericht (`25.5` / `25.6`)**:
  * Abschnitt „Große Pakete (> 100 MB)“ in `docs/BOOTSTRAP-WORKFLOW.md`, `README.md` und `README_DE.md` ergänzt; Bericht in [`docs/task-25-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/task-25-report.md).

### 🛠️ Onboarding-Farben, Rechte, Launcher-Icon, volle Termux-UI & sichtbare Setup-Fehler (Task 24)

* **Onboarding-Farben, Surfaces & Previews (`24.1`)**:
  * `OnboardingRoute` und `GitCloneScreen` in `Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground)` eingebettet, sodass Texte und Icons im Dark-Mode nicht mehr auf Schwarz zurückfallen.
  * Intro-Seiten-Icon auf `64.dp` und `tint = MaterialTheme.colorScheme.primary` gesetzt; Light- und Dark-`@Preview`-Funktionen für `IntroPagerScreen`, `PermissionScreen` und `SetupScreen` ergänzt.
* **Berechtigungen im Onboarding (`24.2`)**:
  * `MANAGE_EXTERNAL_STORAGE` (API 30+ via `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`, API 26–29 `READ/WRITE_EXTERNAL_STORAGE` mit `maxSdkVersion="29"`), `REQUEST_INSTALL_PACKAGES` (`ACTION_MANAGE_UNKNOWN_APP_SOURCES`) und `REQUEST_DELETE_PACKAGES` (Info-Zeile) ergänzt.
  * Automatische Neuauswertung aller Berechtigungen bei `Lifecycle.Event.ON_RESUME` nach Rückkehr aus den Systemeinstellungen; ganze Karten klickbar (sofern noch nicht erteilt).
* **Original-Launcher-Icon & Vektor-Logo (`24.3`)**:
  * `ic_launcher_background.xml`, `ic_launcher_foreground.xml` und `icon.xml` aus Commit `de2caf0` wiederhergestellt (`@author Thomas Schmid`) und in `IntroPagerScreen` sowie `WelcomeScreen` eingebunden.
* **Volle Termux-UI als Standard (`24.4` / Task 06)**:
  * `:libs:termux-app` (`TermuxActivity`, `TermuxService`, `HelpActivity`) in `:app` integriert und `TermuxApplication.initTermuxApplication(this)` in `CodeForgeApplication.onCreate()` aufgerufen.
  * `TermuxActivity.EXTRA_INITIAL_COMMAND` für die Übergabe des `codeforge-env setup ...`-Befehls nach dem Start der ersten Session implementiert.
  * Einstellung „Terminal-Ansicht: Termux-UI (Standard) / Kompakt“ (`use_compact_terminal` in `settings.proto`) in `TerminalSettingsScreen` ergänzt.
* **Sichtbare Fehler in `codeforge-env` (`24.5`)**:
  * `pkg_update_once()` und `pkg_install()` protokollieren in `$HOME/.codeforge/logs/setup-<datum>.log`, geben bei Fehlern die letzten 20 Zeilen sowie `apt-cache policy` auf der Konsole aus und melden fehlende APT-Pakete („Unable to locate package“) mit Repository-URL aus `sources.list`.
  * Lesbare Komponenten-Namen (`JDK 17` statt `jdk;17`) und Wiederholungshinweis bei Fehler-Exit.
* **Bootstrap Second-Stage Zeile 290 & regulärer Aufruf (`24.6`)**:
  * `fix_bootstrap_second_stage()` in `build_codeforge_repo.sh` und `scripts/fix-fork.sh` ergänzt (Quoting von `"${TERMUX_PACKAGE_MANAGER}"` in Zeile 290, Vorbelegung `TERMUX_PACKAGE_MANAGER=apt` und Übergabe von `$TERMUX_ARCH` in `build-bootstraps.sh`).
  * `TermuxInstaller.java` repariert bestehende Second-Stage-Skripte beim Entpacken in-place und führt `termux-bootstrap-second-stage.sh` direkt nach dem Entpacken aus, sodass der `profile.d`-Fallback beim ersten Shell-Start entfällt.
  * Bericht in [`docs/task-24-report.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/task-24-report.md).

### 🧩 Extensions-Manager Reparatur & LSP-Client-Anbindung (Task 23)

* **Katalog-Korrektur & Verifikation (`LspExtensionPackage.kt`)**:
  * Alle SHA-256-Prüfsummen anhand realer Original-Downloads neu berechnet und validiert (`kotlin-language-server`, `jdtls`, `pyright`, `vscode-langservers-extracted`).
  * npm-Pakete zusätzlich gegen Registry-`dist.integrity` (SHA-512) gegengeprüft.
  * Korrektur von Eclipse JDT.LS auf den funktionierenden Milestone 1.45.0.
  * Umstellung von `clangd` und `rust-analyzer` auf native Termux-Pakete (`ExtensionSource.TermuxPackage`), da Upstream-Binaries (x86_64/glibc) auf Android/Bionic inkompatibel sind.
  * Ergänzung von Laufzeitvoraussetzungen (`requires`) mit automatischer Erkennung und zweisprachigen Hinweisen in der UI.
* **Sicheres Archiv-Entpacken (`ArchiveUtils.kt`)**:
  * Unterstützung für `TAR_GZ` (`.tar.gz`/`.tgz`) mittels `GZIPInputStream` und integriertem ustar/GNU-Tar-Reader ohne externe Abhängigkeiten.
  * Unterstützung für `GZ`-Einzeldateien.
  * Durchgängiger Schutz vor Zip-Slip, Pfad-Traversal und Symlink-Ausbrüchen.
  * Erhalt der Ausführungsrechte (Tar-Modusbits und Heuristik für `.sh`/`bin`).
  * Atomares Aufräumen bei Download- oder Extraktionsfehlern; automatisches Löschen des Quellarchivs nach erfolgreicher Installation.
  * `HttpFileDownloader` mit Unterstützung für Redirects (bis zu 5 Hops über Protokollgrenzen) und Prüfung der `Content-Length`.
* **Architektur-konforme Anbindung an den Editor**:
  * Saubere Schichtentrennung ohne Feature-zu-Feature-Abhängigkeiten: `LspServerResolver` in `:core:domain`, implementiert in `:feature:settings` (`LspServerResolverImpl`), gebunden in `:app` (`LspModule`).
  * Lebenszyklus-Steuerung im Editor über `LspSessionController`: genau ein Server pro Workspace und Sprache, automatischer Wechsel und Beenden.
  * Visuelle Anzeige des Serverzustands (`LspStatusBadge`) in der Editor-Toolbar.
  * Veraltete PRoot-TODOs in der KDoc von `LspClientRepositoryImpl` auf die native Termux-Umgebung aktualisiert.
* **Testabdeckung & Skripte**:
  * Neue Testsuite `LspExtensionCatalogTest` zur Offline-Integritätsprüfung aller Katalogeinträge.
  * Erweiterte Tests in `ArchiveUtilsTest` und `ExtensionsManagerTest` für alle Archivtypen und Schutzmechanismen.
  * `LspSessionControllerTest` in `:feature:editor`.
  * Verifikationsskript `scripts/verify-extension-catalog.sh` (ShellCheck-geprüft).
* **Repository-Bereinigung**:
  * Duplikat `plan-apt-build.sh` im Root entfernt, Verweise auf `.github/scripts/` aktualisiert.
  * `mirror-integration.patch` aus Git entfernt.
  * Veraltete `values-en`-Doku-Referenzen bereinigt.
  * Stringanzahl in allen Dokumenten auf den aktuellen Stand von 834 Strings je Sprache synchronisiert.

### 🔍 Folgepunkte aus den Verifikationsberichten (Task 22)

* **Projekt-Wizard Speicherort-Auswahl (`ProjectDirectoryPickerDialog`)**:
  * Technische Klärung des SAF- vs. Termux-Dateisystemmodells: Native Linux-Syscalls (`open()`, `execve()`) und Android `noexec`-Mounts auf externem Speicher verbieten das direkte Arbeiten auf externen SAF-URIs.
  * Ergänzung eines Ordner-Auswahl-Buttons (`trailingIcon`) in `ProjectWizardScreen.kt` und Implementierung von `ProjectDirectoryPickerDialog.kt` zum Navigieren und Anlegen von Verzeichnissen im app-privaten Bereich (`<filesDir>/projects`).
  * 7 neue Strings zweisprachig in `core/resources` ergänzt (`pw_choose_directory`, `pw_select_directory_title`, `pw_select_this_directory`, `pw_new_folder`, etc.).
* **Material 3 Expressive Stabilität**:
  * Analyse der Verfügbarkeit: Expressive APIs (`MaterialExpressiveTheme`, `MotionScheme.expressive()`) existieren erst in experimentellen Alpha-Versionen (`1.4.0-alpha+`).
  * Beibehaltung des stabilen `MaterialTheme` aus Compose BOM 2025.09.00 (`material3 1.3.2`) gemäß Projekt-Stabilitätsrichtlinien.
* **Gradle 9 & AGP-Vorbereitung**:
  * Analyse von `./gradlew help --warning-mode all`: 0 Gradle-Deprecation-Warnungen in eigenem Code/build-logic.
* **ktlint Code-Style Check**:
  * `./gradlew ktlintCheck` ausgeführt (225 Tasks) und Befunde (Package-Namen-Unterstriche in `template_engine`, Template-Funktionsnamen) rein berichtend in `docs/verification-followups-report.md` erfasst.
* **Manuelle Gerätetest-Checkliste**:
  * [`docs/device-test-checklist.md`](file:///data/data/com.termux/files/home/CodeForgeMobile/docs/device-test-checklist.md) mit 28 detaillierten Testfällen in 6 Kategorien (Bootstrap/W^X, Adaptive Layouts, IME/Input, Themes, Sora Editor, Filetree & Wizard) erstellt; Play-Store-Einschränkung bei `targetSdk = 28` dokumentiert.

### 📦 APT-Repo-Pipeline: Verifikation der Etappen & Paketliste (Task 21)

* **Skript-Bereinigung & Linter-Härtung**:
  * `build_codeforge_repo.sh`, `plan-apt-build.sh`, `.github/scripts/plan-apt-build.sh` und Workflow `.github/workflows/build-bootstrap-repo.yml` mit `shellcheck` und `actionlint` gehärtet und fehlerfrei gestellt (Exit Code 0).
  * Trennung von `GNUPGHOME` Deklaration und Assignment (SC2155), Ersetzung von `ls` durch `find` für Subpackage- und Deb-Prüfungen (SC2012).
* **Vollständiger Paketabgleich**:
  * Abgleich aller 12 Etappen in `apt-stages.conf` gegen den Fork `terminal-packages-codeforge` (100% Deckung der Elternpakete).
  * Traceability für Subpackages (`clang`, `aapt2`, `aidl`, `protobuf`/`protoc`, `xz`, `curl`) und Provides (`7zip` -> `p7zip`) validiert.
* **Lückenanalyse & Standalone-Entwürfe**:
  * 5 fehlende Termux-Rezepte (`flutter`, `typescript`, `jdtls`, `lemminx`, `kotlin-lsp`) im Stil von `packages/kotlin` (`TERMUX_PKG_PLATFORM_INDEPENDENT=true`) entworfen und im Fork unter `agy-output/packages/` abgelegt.
* **Speicher- & Laufzeitanalyse**:
  * Bestandsaufnahme von `gh-pages`: 420 Pakete mit 181,6 MB (17,7% des 1 GB Pages-Limits).
  * Risikobetrachtung für Langläufer (`libllvm`, `openjdk`, `dart`) und Ausführungsempfehlung dokumentiert in `docs/apt-stages-verification.md`.

### ⌨️ Editor: Wiederherstellung verlorener Editor-Funktionen (Task 19)

* **Symbolleiste (`EditorSymbolBar`)**:
  * Vollwertiges Compose-Composable in `:feature:editor/ui` mit Presets für Kotlin, Java, Python, HTML/XML, Bash und allgemeine Programmiersymbole.
  * Dynamische Einblendung in `EditorScreen` über der Bildschirmtastatur (`WindowInsets.isImeVisible`) bei geöffneter Textdatei.
  * Undo-fähiger Text-Einschub über `EditorController.insertText` und MVI-Event `EditorUiEvent.InsertText`.
  * Zweisprachig mit `editor_symbol_bar` und `editor_symbol_tab` in `values/strings.xml` und `values-de/strings.xml`.
* **Sora-Aktionsleiste & Suchen/Ersetzen**:
  * `SoraEditorTextActionWindow` durch natives Sora 0.23.x `EditorTextActionWindow` und Compose `EditorToolbar` abgedeckt.
  * `EditorSearchPanel` durch vollwertige `EditorSearchBar` (Regex, Groups, Case/Word) abgedeckt.
  * Dokumentation in `docs/restore-lost-editor-features.md`.

### 🌐 Internationalisierung: Englisch als Standard, vollständige deutsche Übersetzung (Task 18)

* **Standardsprache Englisch (`values/strings.xml`)**:
  * Vollständige Übersetzung aller 816 Strings der App in natürliches, professionelles technisches Englisch.
  * Sentence case für UI-Titel/Labels, Imperativ für Aktionen/Buttons.
  * Exakte Beibehaltung aller Format-Platzhalter (`%1$s`, `%2$d`, `%%`), Escapes (`\n`, `\'`, `\"`) und Gruppierungskommentare.
* **Deutsche Übersetzung (`values-de/strings.xml`)**:
  * 100 % Parität mit dem deutschen Original-Stand (Baseline `321c81707d363995f29360d4a88d13143744c637`).
  * Redundantes Teil-Verzeichnis `values-en/` entfernt.
* **Locale-Validierung & Tests**:
  * Validierungsskript `scripts/check_string_locales.py` verifiziert XML-Wohlgeformtheit, Duplikatfreiheit, Parität der Schlüsselmengen und Identität aller Platzhalter/Escapes (Exit 0).
  * `find_hardcoded_strings.py --check` meldet 0 hartcodierte Strings (Exit 0).
  * `TestRes.kt` in `:core:testing` auf englische Standardauflösung umgestellt mit optionalem `TestRes.install("de")`.
  * Alle Unit-Tests und Android-Builds (`testDebugUnitTest`, `:core:resources:assembleDebug`, `assembleDebug`) erfolgreich.

* **Hintergrundbefehle & Service-Architektur (Item 5)**:
  * Analyse und Verifikation der Hintergrundausführung: `TermuxService` (`:libs:termux-app`) deckt als vollwertiger Foreground-Service mit Notification, Wakelock und Wifilock alle langen Terminal- und Compiler-Sessions ab.
  * WorkManager-basierter `RunCommandWorker` als redundantes Altredundanz-Konstrukt identifiziert und entfallen. Dokumentiert in `docs/fluent2-and-background-services-decision.md`.
* **Fluent 2 Design-Tokens (`:core:designsystem`, Item 6)**:
  * Eigenständiges, leichtgewichtiges Token-Set `FluentTokens` nach Microsoft Fluent 2 Spezifikation (Brand-Palette, Neutrals, CornerRadii, Elevation Levels 0–4, Strokes, `FluentColorScheme`) ohne fehleranfällige Alpha-Bibliotheken.
  * Vollständig typisiert und verifiziert durch 4 Unit-Tests in `FluentTokensTest`.

### 🧩 Extensions-Manager: LSP-Server-Pakete, SHA-256-Prüfung & Navigation (Task 16 Item 4)

* **Extensions-Manager (`:feature:settings`)**:
  * `ExtensionsManager` zur Verwaltung von Language-Server-Paketen unter dem Termux-Prefix (`/data/data/com.codeforge.app/files/usr/opt/extensions`) bzw. Anwendungs-`filesDir`.
  * Unterstützung für Download, SHA-256-Prüfsummen-Verifizierung und sicheres Entpacken (Zip mit Schutz vor Zip-Slip, Jar, Binaries mit automatischer `chmod +x` Ausführbarkeit).
  * Katalog mit 6 vorkonfigurierten LSP-Servern: Kotlin Language Server, Eclipse JDT LS (Java), Clangd (C/C++), Pyright (Python), Rust Analyzer, HTML/CSS/JSON Language Server.
* **UI & Navigation (`ExtensionsScreen`)**:
  * `ExtensionsScreen` mit Sprachserver-Karten, Statusanzeige (Installiert, Nicht installiert, Fehler), Live-Download-Fortschrittsbalken und Aktionen (Installieren, Deinstallieren).
  * Route `Routes.EXTENSIONS` in `CodeForgeNavHost` und Verknüpfung im `SettingsHubScreen`.
* **Lokalisierung & Tests**:
  * Vollständig lokalisierte String-Ressourcen (de / en); 0 hartcodierte Strings.
  * 10 Unit-Tests in `Sha256UtilsTest`, `ArchiveUtilsTest` und `ExtensionsManagerTest` für Hash-Prüfung, Zip-Slip-Schutz und Installations-Lebenszyklus.

### 🎨 Theme Studio: 15 Presets, horizontale Live-Vorschau & RGB-Colorpicker (Task 16 Item 3)

* **15 Theme-Presets**: Erweiterung von 5 auf 15 vordefinierte Farbschemata in `ThemePresets` (Monokai, Darcula, Quiet Light, Ayu Dark, Solarized Dark, GitHub Light, VS Code Dark+, Notepad++, Eclipse, Cyberpunk Neon, Forest, Ocean, Sunset, Monochrome, Violet) mit Labels als `@StringRes`.
* **Horizontale Live-Vorschau (`LazyRow`)**: Wischbare Preset-Karten mit Farbpalette (Primär, Sekundär, Tertiär), Kontraststreifen und interaktiver Auswahlmarkierung; dynamische Vorschau im `ThemePreviewCard`.
* **RGB-Colorpicker-Dialog**: Modal mit Live-Farbfläche, RGB-Schiebereglern (0–255), Hex-Eingabefeld und 10 Schnell-Auswahlfarben (Material Swatches) zur feinen Justierung von Primär-, Sekundär- und Tertiärfarben.
* **Lokalisierung & Tests**: Vollständig lokalisierte String-Ressourcen (de / en); 0 hartcodierte Strings; 6 Unit-Tests in `RgbColorUtilsTest` erfolgreich ausgeführt.

### 📂 Dateibaum-Verbesserungen & Eigenschaften-Dialog (Task 16 Item 2)

* **Theme-adaptive durchgehende Einrückungslinien**: Kontinuierliche vertikale Führungslinien (`drawBehind`) für jede Hierarchiestufe, dynamisch adaptiert an das aktive Theme (`MaterialTheme.colorScheme.outlineVariant`).
* **2-zeilige Dateiinfo**: Zeile 1 für den Datei- bzw. Verzeichnisnamen; Zeile 2 für Dateigröße (B / KB / MB / GB) bzw. Eintragsanzahl und das Datum der letzten Änderung (`FileTreeFormatters.formatSubtitle`).
* **Voll-Zeilen-Tap-Target**: Vollflächiger Klick- und Long-Click-Bereich über die gesamte Zeilenbreite (`fillMaxWidth()`, `combinedClickable`) zur komfortablen Bedienung auf Mobilgeräten; separater Chevron-Button zur Ordner-Expansion.
* **Eigenschaften-Dialog (`FileTreePropertiesDialog`)**: Detaillierte Dateiinformationen im Kontextmenü (Name, Pfad, Typ, Byte-/Formatgröße, Änderungszeitstempel, Lese-/Schreib-/Ausführungsrechte).
* **Lösch-Bestätigungsdialog (`FileTreeDeleteConfirmDialog`)**: Sicherheitsabfrage mit Bestätigung (`Löschen` / `Abbrechen`) vor der Dateisystem-Löschung.
* **Lokalisierung & Tests**: Vollständig lokalisierte String-Ressourcen (de / en); 0 hartcodierte Strings; 7 Unit-Tests in `FileTreeFormattersTest` erfolgreich ausgeführt.

### 📝 Editor Ultimate Setup, Bildvorschau & Desktop-Navigation (Task 16 Item 1)

* **Erweiterte Editor-Funktionen**:
  * **Minimap**: Optionale Miniatur-Codeübersicht am rechten Bildschirmrand via sichere Reflection (`EditorMinimap`).
  * **Rainbow Brackets**: Farbliches Hervorheben und Fetten zusammengehöriger Klammerpaare (`isHighlightBracketPair`, `boldMatchingDelimiters`, `BracketPairs`).
  * **Pinch-to-Zoom**: Stufenloses Skalieren der Schriftgröße per Zwei-Finger-Geste (`setScaleTextSizes(8f * density, 40f * density)`).
  * **Desktop-Shortcuts & PC-Navigation**: Aktivierung des PC-Navigationsmodus (`navigationMode = 1`) für Tastatur-Navigation und Shortcuts.
  * **Diagnose-UI**: Aktivierung von `EditorDiagnosticTooltipWindow` für Tooltip-Anzeige bei LSP-Diagnosen.
* **Bild- und Vektor-Vorschau (`ImageFilePreview`)**:
  * Unterstützung für Raster- und Vektor-Formate: PNG, JPG, JPEG, WEBP, GIF, SVG, BMP sowie Android XML `<vector>` und `<adaptive-icon>`.
  * Zoom & Pan via `pointerInput(detectTransformGestures)`, Detail-Header mit Dateigröße und Pixel-Dimensionen, Vektor-Strukturanzeige bei XML-Dateien.
  * Umschaltung im `EditorScreen` bei Bilddateien unter Deaktivierung nicht anwendbarer Aktionen (Undo, Redo, Cut, Copy, Formatting).
* **Einstellungen & Proto-Schema**:
  * `core/datastore/src/main/proto/settings.proto` um 4 Felder erweitert (`minimap_enabled = 12`, `rainbow_brackets_enabled = 13`, `pinch_to_zoom_enabled = 14`, `desktop_shortcuts_enabled = 15`), standardmäßig aktiv in `AppSettingsSerializer`.
  * Toggles in `EditorSettingsContract`, `EditorSettingsViewModel` und `EditorSettingsScreen` integriert.
* **Lokalisierung & Tests**:
  * Vollständige englische und deutsche Ressourcen in `values/` und `values-en/`; 0 hartcodierte Strings (`python3 scripts/find_hardcoded_strings.py --check`).
  * 4 Unit-Tests in `ImageFilePreviewTest` erfolgreich; `:feature:editor:testDebugUnitTest`, `:feature:settings:testDebugUnitTest` und `:app:assembleDebug` erfolgreich ausgeführt.

### 🌳 Tree-sitter Core-Library, native Sprachbibliotheken & Query-Assets (Task 02)

* **Core-Library & Maven-Integration**: Tree-sitter Core-Runtime (`com.itsaky.androidide.treesitter:android-tree-sitter:4.3.1`) und native Parser-AARs für Kotlin, Java, JSON, XML, C++ sowie C in `gradle/libs.versions.toml` und `feature/editor/build.gradle.kts` eingebunden.
* **Query-Assets**: Vollständige `highlights.scm`-Query-Dateien aus den offiziellen Upstream-Repositories für alle 10 Ziel-Sprachen (Kotlin, Java, JSON, XML, C++, C, Bash, CMake, TOML, YAML) unter `feature/editor/src/main/assets/treesitter/<sprache>/highlights.scm` bereitgestellt und im erzeugten Debug-AAR verifiziert.
* **Resiliente Ladelogik**: `TreeSitterGrammar` um Sprachbezeichner `langName` erweitert; `TreeSitterLanguageSupport` instanziiert vorkompilierte Grammatiken vorrangig über deren typisierte Wrapper-Klasse (`TSLanguage<Lang>.getInstance()`) und fällt bei dynamischen Bibliotheken transparent auf `TSLanguage.loadLanguage(context, langName)` bzw. TextMate/Plaintext zurück.
* **Verifikation**: Alle 9 Unit-Tests in `:feature:editor` erfolgreich ausgeführt; `:feature:editor:assembleDebug` fehlerfrei gebaut; 0 hartcodierte Strings.

### 🎨 TextMate-Grammatiken, Konfigurationen & Themes (Task 01)

* **Vollständige Grammatiken & Sprachkonfigurationen**: Offizielle MIT-lizenzierte TextMate-Grammatiken und Sprachkonfigurationen (Bracket-Pairs, Auto-Closing, Kommentare) für Kotlin (`fwcd/vscode-kotlin`), Java, XML und JSON (`microsoft/vscode`) in `feature/editor/src/main/assets/textmate/` hinterlegt.
* **Autarke Themes**: Vollständige `dark_plus.json` und `light_plus.json` durch Zusammenführung der VS-Code-Basisfarben (`dark_vs`/`light_vs`) und Plus-Tokens generiert; sora-editor und tm4e laden die Themes ohne unaufgelöste `include`-Referenzen autark.
* **JSON-Validierung**: Alle 10 Dateien als valides Standard-JSON ohne JSONC-Kommentare oder trailing commas verifiziert.
* **Lizenz & Dokumentation**: `feature/editor/src/main/assets/textmate/docs/sub/NOTICE.md` angelegt und `feature/editor/ASSETS.md` aktualisiert.

### 🔍 TreeSitter & CMakeLists.txt-Erkennung (Task 07)

* **Dateinamen-Erkennung**: `TreeSitterGrammar.fromPath` erkennt `CMakeLists.txt` (auch in Unterverzeichnissen, Windows-Pfaden und unabhängig von Groß-/Kleinschreibung) als `CMAKE`-Grammatik, obwohl die Datei keine klassische Dateiendung besitzt.
* **Unit-Tests erweitert**: `TreeSitterGrammarTest` in `:feature:editor` hinzugefügt (3 Tests für `CMakeLists.txt`, Standard-Endungen und nicht unterstützte Dateien). Alle 8 Tests in `:feature:editor` grün.
* **Build & Doku**: `:feature:editor:assembleDebug` erfolgreich gebaut; TODO in `TreeSitterLanguageSupport.kt` auf gelöst aktualisiert und Verifikationsbericht hinterlegt.

### 🛠️ Editor-Werkzeuge, Git-Panel & Drawer (Task 10)

* **Unit-Tests vollständig grün**: Alle 118 Tests in `:libs:code-tools` (53 Tests: Formatierung für Kotlin/Java/C/Gradle/JSON/XML, Zeilenbefehle, Regex-Suche/Ersetzen), `:core:domain` (24 Tests: Git-Modelle, Hunk-Patching, Eingabevalidierung) und `:core:data` (41 Tests gegen JGit: Stash inkl. untracked, Tags, Rebase, Cherry-Pick, Revert, Reset, Amend, Hunk-Staging mit `DirCacheEditor`, Blame, Verlauf, 3-Wege-Konflikt-Editor) erfolgreich ausgeführt.
* **sora-editor 0.23.4 API**: `EditorController` vollständig verifiziert (`Content.replace`, `indexer.getCharPosition`, `cursor.left/right`, `setSelectionRegion`). Batch-Edits fassen Ersetzen und Formatieren atomar in `beginBatchEdit()`/`endBatchEdit()` zusammen, sodass Undo exakt einen Schritt zurücknimmt.
* **Workspace-Drawer & Navigation**: `WorkspaceDrawer` mit adaptiver Breite `min(92%, 420 dp)` und horizontal wischbarer `LazyRow` für Tabs (Files, Suche, Git, Module, Terminal, Settings).
* **Editor- und Dateisynchronisation**: `FileSyncBridge` speichert ungespeicherte Puffer vor Git-Aktionen (Checkout, Pull, Stash) und Projektersetzungen atomar ab und lädt betroffene Tabs nach externen Dateiänderungen neu.
* **Dokumentation**: Risikosektion in `docs/editor-tools-git-drawer.md` aktualisiert und Verifikationsbericht erstellt.

### 🧙 Project Wizard & Template Engine (Task 09)

* **Wrapper-Harmonisierung & Sofort-Build**: Template-Wrapper von `gradle-9.0.0` auf `gradle-8.14.3-bin.zip` vereinheitlicht; `RootBuildGradle.kt` verwendet nun `rootProject.layout.buildDirectory` (Groovy & KTS). Ein erzeugtes Android-Projekt (`SampleApp`, EmptyActivity, Kotlin, KTS) wurde im realen Dateisystem mit `./gradlew assembleDebug` in 3m 48s erfolgreich und fehlerfrei gebaut.
* **Schlanker Versionskatalog**: `libs/template-engine/src/main/assets/gradle/libs.versions.toml` von 228 auf 35 relevante Zeilen bereinigt (AGP 8.13.0, Kotlin 2.1.0, Vorlagen-Bibliotheken). Verhindert irrelevante Warnungen im Dependency-Updater.
* **Unit-Tests vollständig grün**: Alle 7 Tests in `ProjectGeneratorTest` (alle 9 Vorlagen × Kotlin/Java × KTS/Groovy, Quelltext-Endungen, Layout- und ViewBinding-Auflösung, XML-Escaping, String-Referenzen) und alle 6 Tests in `ProjectInputValidatorTest` erfolgreich.
* **Formular & Persistenz**: Vorlagenwahl mit 9er-Raster; automatische Package-Vorschläge; Compose erzwingt Kotlin; Benutzereinstellungen (Speicherort, Sprache, minSdk, DSL) werden in `WizardConfig` (`settings.proto`) gespeichert; automatischer Eintrag in `RecentProjectsRepository` und Navigation in den Editor.
* **Audit-Notizen**: SAF-Ordnerauswahl für den Speicherort und Flutter-Wizard (aus ZIP nicht portiert) planmäßig als offen dokumentiert.

### 📦 Indexierung, Dependency-Updater & Editor-Overlays (Task 08)

* **Unit-Tests vollständig grün**: Alle 34 Tests in `:libs:indexing-impl` (8 Tests: Gradle-Repositories, Settings, Index-Builder), `:libs:dependency-updater-impl` (21 Tests: Gradle-Build-Parser, Repository-Flow, TOML-Katalog-Parser, Update-Flow, Versionsvergleich) und `:feature:editor` (5 Tests: Hex-/Kotlin-Farbliteral-Scanner) erfolgreich ausgeführt.
* **Builds & Integration verifiziert**: `:feature:dependencyupdates:assembleDebug`, `:feature:editor:assembleDebug` und `:app:assembleDebug` erfolgreich kompiliert und assembliert.
* **Editor-Overlays (sora-editor 0.23.4)**: `EditorOverlayGeometry` korrigiert den sora-Versatz (`getCharOffsetY` liefert Unterkante; `rowHeight` wird subtrahiert) für zeilenbündige Platzierung; Farbkästchen mit 2x2-Schachbrett für Alphatransparenz; reaktives Re-Layout über `overlayTick` bei Scroll- und Content-Events.
* **Update-Flow & FileSyncBridge**: Update-Chips in `libs.versions.toml` mit Dialog (Update / Update All); atomares Speichern und automatischer Tab-Reload via `FileSyncBridge.requestFlush()` und `notifyExternalChange()`.
* **Projekt-Öffnen & Dialog-Optionen**: `DependencyUpdatesHost` prüft Abhängigkeiten im Hintergrund; persistentes `Dismiss` (überlebt Neustarts via `DismissalStore`), sitzungsweises `Ask later` (`snooze`) und direkte Aktualisierung verifiziert.
* **Sprachanalyse**: Prüfung der `.toml`-Erkennung dokumentiert (derzeit `PLAIN`; Erweiterung für Task 01/02 empfohlen).

### 💻 Termux-Umgebung, SDK-Setup & W^X Exec (Task 11)

* **Exec-Entscheidung & W^X-Lösung**: `targetSdk` in `build-logic/convention/.../BuildConfig.kt` und Dokumentation auf `28` festgelegt. Dies weist Android 10+ (API 29+) an, die App im `untrusted_app_28`-SELinux-Domain ohne W^X-Restriktionen auszuführen, sodass `bash`, `java`, `apt`, `aapt2` etc. direkt aus `/data/data/com.codeforge.app/files/usr/bin` gestartet werden können (identisch zur offiziellen Termux-App).
* **Build & Namespace-Kollisionsprüfung**: `./gradlew assembleDebug` fehlerfrei gebaut (1279 Tasks). Namespace-Koexistenz von `:libs:termux-app` und `:app` (`com.codeforge.app`) ohne Konflikte bestätigt.
* **Unit-Tests vollständig grün**: Alle 4 Tests in `SdkScriptProtocolTest` (`:libs:terminal-engine`) erfolgreich (Status-Parsing, Fortschrittsextraktion `PROGRESS:`, Fehleranalyse `ERROR:` und Warnungen). Alle 849 Unit-Test-Tasks im Gesamtlauf (`testDebugUnitTest`) fehlerfrei.
* **codeforge-env & Architektur**: Installationsskript in `libs/terminal-engine/src/main/assets/codeforge-env` verifiziert (Multi-Arch `aarch64`/`arm`, GitHub-Mirror-Fallback `scto/codeforge-tools`, Extraktion und Maschinenprotokoll).
* **Plugin-API**: `PluginHostServices.buildShellCommand` und `$HOME`-Pfadkonsistenz im Termux-Prefix verifiziert.

### 🎨 Layout-Designer (`:feature:layoutdesigner`) (Task 15)

* **Unit-Tests vollständig grün**: Alle 14 Tests (`LayoutModelTest`: 11, `LayoutScannerTest`: 3) erfolgreich ausgeführt (Roundtrip-XML, Widget-Palette, Attribut-Filterung nach Eltern-Typ, Duplizieren/Verschieben/Einrücken, XXE-Schutz, Einheiten/Farben, Datei-Scanner).
* **Compose-UI & Material 3 verifiziert**: `ModalBottomSheet`, `VerticalDivider`, `HorizontalDivider`, `CircularProgressIndicator` und spezifische Icons (`SpaceBar`, `TouchApp`, `HourglassEmpty`, `AutoMirrored.*`) fehlerfrei im Debug-Build kompiliert.
* **Workflow & Näherungsdarstellung**: Palette-Einfügen mit freier ID-Generierung, 100 Schritte Undo/Redo mit Eingabe-Coalescing, XML-Draft/Apply/Revert mit Fehlerprüfung, atomares Speichern (.tmp) und Benachrichtigung via `FileSyncBridge`. Erkennung von `ConstraintLayout`/`RelativeLayout` mit Hinweistext `layout_approx_note`.
* **Adaptives Layout**: Split-Panel ab 600 dp (Vorschau links, Eigenschaften/Struktur/XML rechts); Tab-Navigation auf kompakten Bildschirmen.

### 📱 Adaptive Layouts, Edge-to-Edge & Material 3 (Task 14)

* **Toolchain & Bibliotheken verifiziert**: Compose BOM `2025.09.00` (Material 3 `1.3.2`) und `material3-adaptive:1.1.0` auf Google Maven verifiziert. Veralteten Eintrag `composeCompiler = "1.5.15"` aus `libs.versions.toml` bereinigt.
* **WelcomeScreen (Adaptive 1.1.0)**: `NavigableListDetailPaneScaffold`, `AnimatedPane` und `rememberListDetailPaneScaffoldNavigator` verifiziert; `navigator.navigateTo` korrekt als Suspend-Funktion in Coroutine-Scope gebunden.
* **Edge-to-Edge & Insets**: `WindowSizeUtils` Breakpoints (Compact <600dp, Medium <840dp, Expanded >=840dp), permanenter Workspace-Drawer ab 840dp, `consumeWindowInsets(padding)` gegen doppeltes Scaffold-Padding und `imePadding()` für Tastatur im Editor/Terminal verifiziert.
* **Statusleisten-Synchronisation**: `MainActivity` schaltet Status- und Navigationsleisten dynamisch per `SystemBarStyle.auto(...) { isDark }` passend zum App-Theme (auch bei invertiertem System-Modus lesbar).
* **AutoMirrored-Icons**: Deprecated Icons in `ProjectImportRoute`, `EditorScreen`, `ChangesTab`, `CommitViews`, `DiffViewer` und `TerminalScreen` auf `Icons.AutoMirrored.Filled.*` (`ArrowBack`, `Undo`, `Redo`, `Send`, `CallSplit`, `FormatAlignLeft`, `Comment`, `FormatIndentIncrease`, `FormatIndentDecrease`) migriert.

### 🌐 Lokalisierung & Ressourcen (`:core:resources`) (Task 13)

* **Zentrale Strings verifiziert**: AAPT2-Validierung, R-Codegenerierung und `TestRes`-Reflection erfolgreich auf Gradle/Termux ausgeführt.
* **Harte UI-Strings migriert**: 25 verbliebene sichtbare UI-Literale in `feature/` (`EditorScreen`, `BranchesTab`, `ChangesTab`, `CommitViews`, `ConflictEditor`, `DiffViewer`, `GitCloneScreen`, `GitPanel`, `LayoutXml`, `ModuleMakerScreen`, `PluginsScreen`, `EditorSettingsScreen`, `ThemeBuilderScreen`) nach `core:resources` ausgelagert. `find_hardcoded_strings.py --check` ist sauber (Exit 0).
* **Multi-Prozess-Unterstützung**: `Res.init(this)` in `GradleBridgeService.onCreate()` integriert, sodass auch im isolierten `:gradletooling`-Prozess String-Ressourcen korrekt aufgelöst werden.
* **JVM-Unit-Tests**: Type-Mismatch-Warnung in `TestRes.locateStringsXml()` und `parentFile`-Warnungen in Git-Tests behoben; alle Test-Tasks im Gesamtlauf grün.

### ➕ Tooling

* `scripts/find_hardcoded_strings.py` (Suche nach harten UI-Texten, `--check`/`--json`/Allowlist) und `agy-tasks/17-externalize-hardcoded-strings.md` (wiederkehrende Auslagerung nach `:core:resources`).

### 📦 Terminal-Bootstrap (`bootstrap-2026.10.11`) (Task 04)

* **Neuer Bootstrap-Release eingebunden**: Release `bootstrap-2026.10.11` (`scto/terminal-packages-codeforge`) mit Präfix `/data/data/com.codeforge.app/files/usr` für `aarch64` und `arm` verifiziert und in `gradle.properties` konfiguriert.
* **Architektur-Fokus**: `TerminalBootstrapPackagesPlugin` auf `aarch64` und `arm` angepasst (Standard für Pixel 9 Pro XL / ARM-Zielgeräte), defekten x86_64-Release `2026.10.08` vollständig entfernt.
* **Native Einbettung verifiziert**: Task `:libs:termux-app:embedTerminalBootstrap` lädt die Zips und generiert `termux-bootstrap-zip.S` mit `.incbin`. `:app:assembleDebug` baut erfolgreich mit `libtermux-bootstrap.so` (128 MB für aarch64, 120 MB für arm).

### 🐛 Fixes nach dem ersten echten On-Device-Build (`error2.log`)

* **`:app:processDebugResources` (AAPT „resource … not found")**: Die vendorten Termux-Module hatten keine `res/values`. Ergänzt:
  `:libs:termux-shared` → `strings.xml` (+`values-de`), `colors.xml` (`black`, `red_400`, `background_markdown_code_block/_inline`),
  `dimens.xml` (`content_padding`, `content_padding_half`), `styles.xml` (`TextAppearance.Widget.BaseToolbar.Title/Subtitle`),
  `attrs.xml` (`termuxActivityDrawerBackground`, `extraKeys*`), Drawables `ic_share`, `ic_copy`;
  `:libs:termux-app` → `strings.xml` (+`values-de`).
* **Theme**: `Theme.CodeForge` setzt die Termux-Attribute (`termuxActivityDrawerBackground`, `extraKeys*`).
* **Doppelter Namespace**: `:libs:termux-app` hat jetzt `com.codeforge.termux` (vorher wie `:app` `com.codeforge.app` → doppelte `R`/`BuildConfig`).
  Java-Imports `com.codeforge.R` (existierte nicht) → `com.codeforge.termux.R`; Manifest-Komponentennamen voll qualifiziert.
* `BuildConfig.TERMUX_PACKAGE_VARIANT` liegt jetzt in `:app` (Reflection von `:libs:termux-shared` liest `com.codeforge.app.BuildConfig`).
* `R.raw.bell` und `R.style.Theme_AppCompat_Light_Dialog` über die richtigen (nicht-transitiven) R-Klassen angesprochen.
* Bewusste Ausnahme: Termux-Strings stehen in den jeweiligen Libs, nicht in `:core:resources` (Java-Code greift per eigener R darauf zu).

## [3.0.0] - 2026-10-08

### 🏗️ Termux statt Rootfs, zentrale Strings, Build-Logic, Adaptive/Expressive, Layout-Designer

Breaking: Die Rootfs-/PRoot-/Multi-Distro-Umgebung ist entfernt; die Shell läuft im Termux-Prefix
(`/data/data/com.codeforge.app/files/usr`). Die Version springt von der 2.x-Linie auf 3.0.0
(vorher im Repository noch `0.1.0`/`versionCode 1`).

#### Added
- **Termux-Vendoring** (GPLv3): `:libs:termux-emulator`, `:libs:termux-view`, `:libs:termux-shared`, `:libs:termux-app` (aus `scto/AndroidIDE`, auf `com.codeforge` umgeschrieben, JNI-Symbole angepasst). `TerminalSessionRepositoryImpl` startet echte Termux-Shells; Lizenzfolge in `docs/sub/NOTICE.md`.
- **`codeforge-env`** (`:libs:terminal-engine`, Asset): einziges Setup-Skript für JDK 17/21, Android-SDK (`$PREFIX/opt/android-sdk`), cmdline-tools, platform-tools, CMake, NDK; `--machine`-Protokoll `CFSDK|…` für den SDK-Manager (GUI). Onboarding: Bootstrap → Skript → Terminal mit Autostart-Kommando. `ScriptInstaller` als Fallback.
- **`:core:resources`**: ~720 Texte zentral in `strings.xml`; Zugriff `Res.string(…)` (Nicht-UI) / `stringRes(…)` (Compose), Enum-/Listen-Labels als `@StringRes`; `TestRes` für JVM-Tests in `:core:testing`. Doku `docs/resources-and-strings.md`.
- **build-logic** mit Convention-Plugins (`codeforge.android.application|library|library.compose|hilt`, `codeforge.kotlin.library`, `codeforge.quality`, `codeforge.terminal.bootstrap`), Version-Catalog, Gradle 8.14.3 / AGP 8.13.2. Doku `docs/build-logic.md`.
- **Modul-Pflichtdateien** für alle 43 Module (`.gitignore`, `consumer-rules.pro`, `proguard-rules.pro`, Manifeste) sowie `:app`-Ressourcen (Theme, Farben, Launcher-Icons, Backup-/Extraktionsregeln). Doku `docs/module-files-and-app-resources.md`.
- **Adaptive Layouts, Edge-to-Edge, Material 3 Expressive**: `WidthClass` (`:core:ui`), dauerhafter Drawer ab 840 dp, `NavigableListDetailPaneScaffold` im Welcome-Screen, `enableEdgeToEdge` mit themenabhängigen Systemleisten, Inset-Behandlung, `MaterialExpressiveTheme` + `MotionScheme.expressive()`. Doku `docs/adaptive-edge-to-edge-expressive.md`.
- **Layout-Designer** (`:feature:layoutdesigner`): visueller Editor für Android-Layout-XML (Palette, Compose-Vorschau, Baum, Eigenschaften, XML-Tab, Undo/Redo, Speichern), Drawer-Bereich „Layouts“. Doku `docs/layout-designer.md`.
- **Git-Panel** (`:feature:git`, JGit): Diff, Merge, Commit, Push/Pull, Graph, Stash, Tags, Rebase, Cherry-Pick, Revert, Reset, Amend, Blame, Hunk-weises Stage, Konflikt-Editor; Git-Einstellungen. Doku `docs/editor-tools-git-drawer.md`.
- **Suche & Ersetzen** (`:feature:search`), **Submodule Maker** (`:feature:modulemaker`), `:libs:code-tools` (reine JVM-Logik, 53 Tests).
- **Indexierung und Dependency-Updater** (`:libs:indexing-*`, `:libs:dependency-updater-*`, `:feature:dependencyupdates`) mit Editor-Overlays (Versions-Hinweis im TOML, Farb-Kästchen). Doku `docs/indexing-and-dependency-updater.md`.
- **Projekt-Wizard und Template-Engine** komplett neu (9 Vorlagen, kein Freemarker-Einsatz mehr). Doku `docs/project-wizard-and-template-engine.md`.
- **Dokumentation/Betrieb:** `docs/architecture-decisions.md` (ADRs), `agy-tasks/01`–`16` (Prüf- und Umsetzungsaufträge für agy), `build_codeforge_repo.sh` (Bootstrap- und APT-Repo-Build).

#### Changed
- Toolchain: Kotlin 2.1.21, KSP 2.1.21-2.0.1, Hilt 2.56.2, Compose BOM 2025.09.00, material3-adaptive 1.1.0, activity-compose 1.10.1 (**nicht gegen Maven/Google verifiziert**).
- `versionName` `0.1.0` → `3.0.0`, `versionCode` `1` → `30000`.
- Termux-/Lizenzdokumente liegen unter `docs/sub/` (`TERMUX-PORTING.md`, `NOTICE.md`, `LICENSE.termux`); Referenzen im Code angepasst.
- `README.md`/`README_DE.md`, `STATUS.md` und dieses Changelog auf den tatsächlichen Repository-Stand gebracht (vorher teils Beschreibungen des lokalen Experimentzweigs).

#### Removed
- PRoot, Rootfs-Downloader, `DistroBootstrapRepository`, Multi-Distro-Auswahl, `setup-ide`/`xmltool.sh`/`tools/cfmide`/`codeforge-tools`.

#### Fixed
- Verschachtelte-Kommentar-Syntaxfehler in KDoc (`ComposePreviewRendererImpl.kt`, `TextMateAssetLoader.kt`).
- `$PREFIX` wurde im SDK-Manager-Text als Kotlin-Template interpretiert.
- Klartext-GPG-Passphrase in `build_codeforge_repo.sh`/`.md` durch Umgebungsvariable `CODEFORGE_GPG_PASSPHRASE` ersetzt (**die Passphrase gilt als kompromittiert, falls das Repository öffentlich war – rotieren**).

#### Known Issues
- Nichts davon wurde mit Gradle/Android gebaut. Offen: W^X-/Exec-Frage für Binaries unter `files/usr` (targetSdk 35), echter Bootstrap-Release für `com.codeforge.app`, Verifikation der angehobenen Versionen. Siehe `STATUS.md` und `agy-tasks/README.md`.
- Features aus dem lokalen Experimentzweig (u. a. Minimap, Rainbow Brackets, Extensions-Manager, 15 Theme-Presets, Datei-Eigenschaften im Dateibaum) sind in diesem Stand **nicht** enthalten – siehe `agy-tasks/16-port-local-experiment-features.md`.

---

> Die folgenden Einträge stammen aus der **lokalen Experimentlinie** (Termix/Nyamux-Terminal, Rootfs) und beschreiben
> Code, der in diesem Repository-Stand nicht vorhanden ist.

## [2.2.0] - 2026-09-24

### 🚀 FileTree, Theme Studio, Editor & Extensions Overhaul

#### Added
- **FileTree Features (`:feature:filetree`)**:
  - Dynamische, kontrastreiche & theme-adaptive Einrückungslinien (`start = Offset(lineX, 0f)`, `end = Offset(lineX, size.height)`), die sich zeilenübergreifend nahtlos verbinden.
  - 2-zeilige Datei-Informationen (Dateigröße & Änderungsdatum) unterhalb des Dateinamens in reduzierter Schriftgröße (`10.sp * uiScale`).
  - Ganzzeiliges Tap-Target (`fillMaxWidth()`) für alle Datei- und Ordnerzeilen im Drawer.
  - Kontextmenü-Erweiterung um **Eigenschaften (Properties)** (Name, Pfad, Typ, Größe, Änderungsdatum, Berechtigungen) und Bestätigungsdialog für **Löschen**.
- **Theme Studio Presets (`:feature:themebuilder`)**:
  - 15 integrierte Themes (Monokai, Darcula, Quiet Light, Ayu Dark, Solarized Dark, GitHub Light, VS Code Dark+, Notepad++, Eclipse, Cyberpunk Neon, Forest, Ocean, Sunset, Monochrome, Violet).
  - Horizontale scrollbare `LazyRow`-Vorschau mit Live-Farbkarten.
  - Interaktiver RGB-Colorpicker (`ColorPickerDialog`) mit 10 Custom Presets.
- **Erweiterungen (Extensions) Settings Screen (`:feature:settings`)**:
  - Neuer Screen `ExtensionsScreen.kt` & `ExtensionsManager.kt` unter `com.codeforge.feature.settings.extensions`.
  - Download, SHA-256 Checksummen-Verifizierung, Zip/Jar-Entpackung & Verwendungsprüfung für LSP Language Server.
  - Navigation über `Routes.EXTENSIONS` in `CodeForgeNavHost.kt`.

#### Fixed
- **SoraEditor Scrollbars (`:feature:editor`)**:
  - `editor.isVerticalScrollBarEnabled` und `editor.isHorizontalScrollBarEnabled` werden in `SoraEditorAppearance.kt` nun strikt über `config.scrollbarEnabled` geschaltet.

---

## [2.0.0] - 2026-09-03

### 🎯 Migration abgeschlossen: Clean Architecture Refactor (Termix → CodeForgeMobile)

Vollständige Migration der Codebasis auf ein Multi-Module Clean-Architecture-Setup
mit Jetpack Compose. Verifiziert und sign-off-erteilt gemäß strikter Audit-Prüfung
(siehe [`08_final_audit.md`](.agent/docs/migration-reports/08_final_audit.md)).

#### Added
- Neue Multi-Module-Struktur: `:app`, `:core`, `:feature`, `:libs`
- Terminal-Feature vollständig in Jetpack Compose (`TerminalScreen.kt`) mit
  Unidirectional Data Flow via `StateFlow`
- `TerminalForegroundService` mit `systemExempt`-Konfiguration in
  `AndroidManifest.xml` (`core/data`)
- `RunCommandWorker` für Hintergrund-Kommando-Ausführung

#### Changed
- Terminal-Session-Handling refaktoriert: `TerminalSessionRepositoryImpl.kt`
  ruft nun korrekt `finishIfRunning()` zum sauberen nativen Session-Abbau auf
- Settings-Feature auf neue Modulstruktur migriert
  (siehe `03_settings_feature_migration_report.md`)

#### Removed
- Legacy-Package `com.termix` vollständig aus allen produktiven Modulen
  (`app`, `core`, `feature`, `libs`) entfernt

#### Known Issues
- Verzeichnis `Termix-main-extract/` (Legacy-Backup) enthält weiterhin
  altes `com.termix`-Package. **Kein Einfluss auf Build/Runtime**, da nicht im
  Gradle-Include-Pfad. Empfehlung: Ordner archivieren oder via `.gitignore`
  ausschließen (Cleanup-Task, kein Blocker).

#### Verification
- Vollständige Code-Inspektion aller migrierten Module durchgeführt
- Historische Migrationsreports (`01`–`07`) gegen aktuellen Codebestand
  gegengeprüft — ein dokumentierter Widerspruch (s. o.), keine Blocker
- **Sign-off erteilt:** ✅ `.agent/docs/migration-reports/08_final_audit.md`

---

## [1.x.x] - Vorherige Migrationsphasen
<!-- Optional: Verlinke ältere Phasen, falls gewünscht -->
- Phase 3 Verifizierung: `PHASE_3_VERIFICATION_REPORT.md`
- Phase 2 Implementierung: `PHASE_2_IMPLEMENTATION_REPORT.md`
- Terminal-Feature-Migration: `02_terminal_feature_migration_report.md`
- Initiales Repo-Audit: `01_full_repo_audit_report.md`