# Code-Plugins (API 4 und 5)

Zweiundsechzig Code-Plugins nach dem Vorbild beliebter VS-Code-Extensions – zugleich Vorlagen für eigene. Acht laufen im
App-Prozess (nur Sideload, im Store als Download); `text-tools` und `session-stats` laufen in der Prozess-Sandbox und
sind direkt aus dem Store installierbar. `session-stats` und `ide-showcase` sind die Beispiele für API 5
(`docs/plugins/api-referenz.md`).

| Modul | Plugin-ID | Inhalt | Berechtigungen | Aktivierung |
|---|---|---|---|---|
| `markdown-preview` | `com.codeforge.plugin.markdown-preview.code` | Markdown-Vorschau (Tabellen, Aufgaben, Code, Links) | `ui` | `onLanguage:markdown` |
| `web-preview` | `com.codeforge.plugin.web-preview.code` | Web-Vorschau: HTML und Markdown (CommonMark/GFM, Bilder, verschachtelte Listen, Fußnoten) in einer WebView – ohne JS/Netz, nur Projektdateien | `ui` | `onLanguage:markdown`, `onLanguage:html` |
| `data-viewer` | `com.codeforge.plugin.data-viewer.code` | CSV/TSV als sortier-/filterbare Tabelle, JSON als Baum | `ui` | `onFileOpen:*.{csv,tsv,json,geojson}` |
| `sqlite-viewer` | `com.codeforge.plugin.sqlite-viewer.code` | SQLite-Datenbanken im Projekt, Tabellen, lesende Abfragen | `ui` | Start |
| `script-tasks` | `com.codeforge.plugin.script-tasks.code` | npm/pnpm/yarn/bun-Skripte, Make, Cargo, Go, just als „Ausführen: …“ | `run`, `shell`, `project`, `project-events` | `onProject:package.json` u. a. |
| `rest-client` | `com.codeforge.plugin.rest-client.code` | `.http`/`.rest`: Anfragen senden, Antwort ansehen | `ui`, `network` | `onFileOpen:*.{http,rest}` |
| `gradle-tasks` | `com.codeforge.plugin.gradle-tasks.code` | Module und Gradle-Aufgaben, Ausgabe live, Stand des letzten Builds | `ui`, `project`, `build` | `onProject:settings.gradle(.kts)` |
| `python-tests` | `com.codeforge.plugin.python-tests.code` | pytest-Tests mit Start-Knöpfen und Ergebnissen | `run`, `shell` | `onLanguage:python` |
| `text-tools` | `com.codeforge.plugin.text-tools.code` | 17 Textaktionen (Groß/klein, Sortieren, Base64, URL, Hash, Statistik …) – **Sandbox** | `editor` | Start |
| `session-stats` | `com.codeforge.plugin.session-stats.code` | API 5 in der Sandbox: Sitzungsstatistik in der Statusleiste, Befehle mit Menüs (Editor, Dateibaum, Palette), Tastenkürzel, `when`, Ereignisse, Einstellungen – **Sandbox** | `editor`, `commands`, `events`, `ui` | Start |
| `string-editor` | `com.codeforge.plugin.string-editor.code` | Visueller Editor für `strings.xml` (portiert aus StringEditor, GPL-3.0): Symbol in der Seitenleiste mit allen String-Dateien, Liste + XML, Suche, Sortieren, Übersetzungen | `ui`, `files.read`, `files.write`, `editor`, `commands`, `events` | Start |
| `ide-showcase` | `com.codeforge.plugin.ide-showcase.code` | API 5 komplett: Projektbaum mit Git-Status (Werkzeugfenster), Übersicht (Editor, Git, Befehle, Ereignisse, App-Einstellungen, Navigation), eigene Einstellungsseite, Statusleiste, Menüs, Tastenkürzel | alle API-5-Berechtigungen | Start |
| `hex-editor` | `com.codeforge.plugin.hex-editor.code` | Hex-Editor nach VS Code Hex Editor: Hex/Text, Daten-Inspektor, Suche (Text, Hex mit `??`), Gehe zu Offset, Ersetzen/Einfügen/Löschen, Rückgängig, Speichern; Vorschau „Hex-Ansicht“ | `ui`, `commands`, `editor`, `files.read`, `files.write` | Start (Dateibaum-Kontextmenü, Editor-Menü, Palette) |
| `error-lens` | `com.codeforge.plugin.error-lens.code` | Error Lens: Meldungen der Sprachserver am Zeilenende, Zeilen-/Bereichs-Hinterlegung, Cursor-Modus, Vorlage, Filter (API 8) | `editor` | Start |
| `git-blame` | `com.codeforge.plugin.git-blame.code` | Git Blame der Cursorzeile am Zeilenende (`git blame --contents -`, auch ungespeichert) | `editor`, `shell` | Start |
| `gitlens` | `com.codeforge.plugin.gitlens.code` | GitLens: Blame der Cursorzeile, Commit-Hover, geänderte Zeilen gegenüber HEAD, Seitenleiste mit Zeilen- und Dateiverlauf (API 8) | `editor`, `shell`, `ui`, `project-events` | Start |
| `todo-tree` | `com.codeforge.plugin.todo-tree.code` | TODO/FIXME/HACK/BUG/XXX/NOTE des Projekts in der Seitenleiste, Filter, Suche, Sprung | `ui`, `editor`, `files.read`, `commands`, `file-events`, `project-events` | Start |
| `composable-map` | `com.codeforge.plugin.composable-map.code` | Composable Map: Aufrufbaum aller `@Composable` des Projekts in der Seitenleiste (Suche, Modulfilter, Sprung), Export der Übersicht als SVG und PNG | `ui`, `editor`, `files.read`, `files.write`, `commands`, `file-events`, `project-events` | Start |
| `editorconfig` | `com.codeforge.plugin.editorconfig.code` | `.editorconfig` anwenden: Einrückung je Datei, Zeilenenden/Leerraum/letzte Zeile beim Speichern, Statusleiste | `ui`, `editor`, `files.read`, `files.write`, `settings.read`, `settings.write`, `commands`, `file-events`, `project-events` | Start |
| `local-history` | `com.codeforge.plugin.local-history.code` | Stand bei jedem Speichern, Seitenleiste „Historie“ mit Diff und Wiederherstellen | `ui`, `editor`, `files.read`, `files.write`, `commands`, `file-events` | Start |
| `bookmarks` | `com.codeforge.plugin.bookmarks.code` | Lesezeichen in Zeilen (🔖), Sprung vor/zurück über Dateien, Seitenleiste | `ui`, `editor`, `commands`, `project-events` | Start |
| `path-intellisense` | `com.codeforge.plugin.path-intellisense.code` | Pfad-Vervollständigung in Strings, Hover mit Typ und Größe | `editor`, `files.read` | Start |
| `auto-rename-tag` | `com.codeforge.plugin.auto-rename-tag.code` | Partner-Tag beim Umbenennen nachziehen (HTML, XML, Vue, Svelte, JSX) | `editor` | Start |
| `image-gallery` | `com.codeforge.plugin.image-gallery.code` | Bilder des Projekts als Raster, Suche, Format-Filter, Vorschau, Referenz einfügen | `ui`, `editor`, `files.read`, `commands`, `project-events` | Start |
| `git-graph` | `com.codeforge.plugin.git-graph.code` | Commit-Graph mit Spuren, Details und Aktionen | `ui`, `shell`, `files.read`, `commands`, `project-events` | Start |
| `code-runner` | `com.codeforge.plugin.code-runner.code` | Aktive Datei im Terminal ausführen | `editor`, `commands` | Start |
| `conventional-commits` | `com.codeforge.plugin.conventional-commits.code` | Commit-Nachricht per Formular | `ui`, `shell`, `commands`, `files.read` | Start |
| `recommendations` | `com.codeforge.plugin.recommendations.code` | Empfohlene Plugins für den Workspace (extensions.json, .vscode/extensions.json, erkannte Projektdateien), Seitenleiste „Empfohlen“, Store-Sprung, Statusleisten-Zähler | `ui`, `commands`, `files.read`, `files.write`, `project-events` | Start |
| `decompiler` | `com.codeforge.plugin.decompiler.code` | `.class`/`.jar` (CFR), `.dex`/`.apk`/`.aar`/`.aab` (JADX) dekompilieren, Ergebnis neben der Datei, Klassen im Editor öffnen; bringt CFR und JADX als `libs/runtime.jar` mit (Engines nach ZeroStudio) | `ui`, `commands`, `files.read`, `files.write`, `editor` | Start (Dateibaum-/Editor-Menü, Palette) |
| `archive-viewer` | `com.codeforge.plugin.archive-viewer.code` | ZIP/TAR durchsuchen und entpacken | `ui`, `commands`, `files.read`, `files.write`, `editor` | Start |
| `pdf-viewer` | `com.codeforge.plugin.pdf-viewer.code` | PDF ansehen (PdfRenderer) | `ui`, `commands`, `files.read` | Start |
| `office-viewer` | `com.codeforge.plugin.office-viewer.code` | DOCX, XLSX, PPTX lesen | `ui`, `commands`, `files.read` | Start |
| `media-viewer` | `com.codeforge.plugin.media-viewer.code` | Audio und Video abspielen | `ui`, `commands`, `files.read` | Start |
| `svg-tools` | `com.codeforge.plugin.svg-tools.code` | SVG-Studio: Vorschau, Zeichnen (grafischer Editor), KI-Auftrag, Code, Farben, Struktur, Export (Vector Drawable, ImageVector, PNG), neue Dateien | `ui`, `editor`, `commands`, `files.read`, `files.write`, `ai` | Start |
| `design-studio` | `com.codeforge.plugin.design-studio.code` | Design-Studio (wie Figma): Frames in festen Größen, Zeichnen, Bilder/SVG importieren, Vorschau, Quellcode (SVG, Vector Drawable, Compose, HTML), Export SVG/PDF/HTML/PNG, KI-Entwurf; Format `.cfdesign` (nutzt die Quellen von `svg-tools`) | `ui`, `editor`, `commands`, `files.read`, `files.write`, `ai` | Start |
| `plantuml-preview` | `com.codeforge.plugin.plantuml-preview.code` | PlantUML-Vorschau über Server | `ui`, `network` | Start |
| `flutter-generators` | `com.codeforge.plugin.flutter-generators.code` | Bloc, Cubit, Riverpod und Feature-Gerüst erzeugen | `ui`, `files.read`, `files.write`, `editor`, `commands` | Start |
| `arb-editor` | `com.codeforge.plugin.arb-editor.code` | Flutter-Übersetzungen (.arb) als Tabelle | `ui`, `files.read`, `files.write`, `commands` | Start |
| `pubspec-assist` | `com.codeforge.plugin.pubspec-assist.code` | pub.dev durchsuchen, Abhängigkeit eintragen | `ui`, `network`, `files.read`, `files.write`, `commands` | Start |
| `adb-wireless` | `com.codeforge.plugin.adb-wireless.code` | ADB über WLAN: Koppeln (Code), Verbinden, Geräte, APK installieren und starten, Logcat | `ui`, `shell`, `commands`, `files.read` | Start |
| `github-actions` | `com.codeforge.plugin.github-actions.code` | Workflow-Läufe, Jobs, Schritte, Logs; Neustart und Abbruch (Token) | `ui`, `network`, `files.read`, `commands` | Start |
| `mermaid-preview` | `com.codeforge.plugin.mermaid-preview.code` | Mermaid-Diagramme aus Markdown und .mmd (Mermaid 12.4.1, einmal geladen, SHA-256) | `ui`, `network` | `onLanguage:markdown`, `onFileOpen:*.{mmd,mermaid}` |
| `project-manager` | `com.codeforge.plugin.project-manager.code` | Favoriten, zuletzt geöffnete und gefundene Projekte; Antippen wechselt das Projekt (API 8) | `ui`, `files.read`, `commands`, `project-events` | Start |
| `better-comments` | `com.codeforge.plugin.better-comments.code` | Kommentare mit `!`, `?`, `//`, `TODO`, `*` farbig hinterlegt (API 8) | `editor` | Start |
| `todo-highlight` | `com.codeforge.plugin.todo-highlight.code` | TODO, FIXME, BUG, HACK, XXX, NOTE, REVIEW hinterlegt und umrahmt (API 8) | `editor` | Start |
| `rainbow-brackets` | `com.codeforge.plugin.rainbow-brackets.code` | Klammern je Tiefe gefärbt, Klammern ohne Partner rot (API 8) | `editor` | Start |
| `indent-rainbow` | `com.codeforge.plugin.indent-rainbow.code` | Einrückungsstufen abwechselnd gefärbt, falsche Einrückung rot (API 8) | `editor` | Start |
| `blockman` | `com.codeforge.plugin.blockman.code` | Mehrzeilige Blöcke als Kästen hinterlegt, Block am Cursor kräftiger (API 8) | `editor` | Start |
| `drawio-editor` | `com.codeforge.plugin.drawio-editor.code` | .drawio/.dio im eingebetteten draw.io-Editor bearbeiten und speichern (embed.diagrams.net) | `ui`, `network`, `files.read`, `files.write`, `commands` | Start |
| `version-lens` | `com.codeforge.plugin.version-lens.code` | Neuere Versionen an Abhängigkeiten (Katalog, Gradle, pubspec, Cargo, npm), Aktualisieren per Schnellkorrektur | `editor`, `network` | Start |
| `lint-reports` | `com.codeforge.plugin.lint-reports.code` | Funde aus Android Lint, Detekt, ktlint und SARIF als Zeilenhinweise und Seitenleiste | `ui`, `editor`, `files.read`, `commands`, `project-events` | Start |
| `proguard-rules` | `com.codeforge.plugin.proguard-rules.code` | ProGuard/R8-Regeln nach Gruppen mit Erklärung, Hinweisen, Ein/Aus-Schalter und Vorlagen | `ui`, `editor`, `files.read`, `files.write`, `commands`, `project-events` | Start |
| `coverage-gutters` | `com.codeforge.plugin.coverage-gutters.code` | Testabdeckung je Zeile aus Kover, JaCoCo und LCOV (API 8) | `editor`, `files.read`, `commands`, `project-events` | Start |
| `json-to-code` | `com.codeforge.plugin.json-to-code.code` | JSON → Kotlin (kotlinx/Moshi/Gson), Dart, TypeScript | `ui`, `editor`, `commands` | Start |
| `git-file-history` | `com.codeforge.plugin.git-file-history.code` | Commits der aktiven Datei mit Diff, Vergleich und Wiederherstellen | `ui`, `shell`, `editor`, `project-events` | Start |
| `log-helper` | `com.codeforge.plugin.log-helper.code` | Log-Zeile für die Variable am Cursor einfügen, alle wieder entfernen | `editor` | Start |
| `partial-diff` | `com.codeforge.plugin.partial-diff.code` | Zwei Auswahlen, Auswahl und Zwischenablage oder zwei Texte zeilenweise vergleichen | `ui`, `editor`, `commands` | Start |
| `regex-tester` | `com.codeforge.plugin.regex-tester.code` | Regulären Ausdruck live testen: Treffer, Gruppen, Ersetzen, Code für Kotlin/Java/Dart/JS | `ui`, `editor`, `commands` | Start |
| `markdown-tools` | `com.codeforge.plugin.markdown-tools.code` | Inhaltsverzeichnis, Tabellen ausrichten, Listen nummerieren, Aufgaben umschalten | `editor`, `commands`, `file-events` | Start |
| `project-colors` | `com.codeforge.plugin.project-colors.code` | Farbmarke je Projekt in der Statusleiste, gemerktes Farbschema je Projekt (Peacock) | `ui`, `commands`, `files.*`, `settings.*`, `project-events` | Start |
| `paste-image` | `com.codeforge.plugin.paste-image.code` | Bild aus Zwischenablage oder Auswahl im Projekt speichern und verlinken | `ui`, `editor`, `files.*`, `commands` | Start |
| `sftp-sync` | `com.codeforge.plugin.sftp-sync.code` | Datei, Ordner oder Projekt per SSH hoch- und herunterladen (rsync/scp) | `ui`, `commands`, `editor`, `files.read`, `shell`, `file-events`, `project-events` | Start |
| `github-prs` | `com.codeforge.plugin.github-prs.code` | Pull Requests und Issues: Liste, Details, Kommentare, Dateien, Auschecken | `ui`, `network`, `files.read`, `shell`, `commands`, `project-events` | Start |

## Bauen

```bash
export ANDROID_HOME=/pfad/zum/sdk
./gradlew :plugins:code:packageAll                      # alle → plugins/code/out/<modul>/<id>.zip
./gradlew :plugins:code:markdown-preview:packagePlugin  # eines
./gradlew :plugins:code:markdown-preview:testDebugUnitTest
CF_PLUGIN_SIGNING_KEY=~/key.pem ./gradlew :plugins:code:packageAll   # signiert (docs/plugins/signaturen.md)
```

## Eigenes Plugin anlegen

1. Ordner kopieren (UI: `markdown-preview`, ohne UI: `python-tests`), `namespace`, Paket und `plugin.json` anpassen.
2. In `settings.gradle.kts` unter „Code-Plugins“ eintragen.
3. SDK, Compose und Coroutines nur `compileOnly` bzw. über die Compose-Konvention einbinden – sie kommen zur Laufzeit
   aus der App. `gradle/code-plugin.gradle.kts` (gemeinsam für alle Code-Plugins) dext nur die eigenen Klassen.
4. Logik in reine Kotlin-Dateien legen und testen; Compose-Code klein halten (Ausnahmen in der Komposition beenden die App).

Sandbox-Plugin: Vorlage `text-tools` (API 4) bzw. `session-stats` (API 5), `"sandbox": true`, keine UI; erlaubt sind
`editor`, `commands`, `events`, `ui` (nur Statusleiste). Regeln in Kapitel 10a.1 und `docs/plugins/api-referenz.md` 6.1.

Volle API 5 (App-Prozess): Vorlage `ide-showcase` – jede Fähigkeit kommt dort mindestens einmal vor.

Leitfaden: `docs/plugins/beispiele.md` (Kapitel 9.13, 10a, 10a.1, 10b).

## Geprüft / offen

- Gebaut, gedext und mit Unit-Tests der Plugin-Logik geprüft; Manifeste mit dem App-Parser (`CodePluginsValidTest`).
- Sandbox: Protokoll per Loopback-Test, Messenger-Transport per Robolectric geprüft.
- **Nicht auf einem Gerät** installiert und ausprobiert (auch der isolierte Prozess nicht).

Jedes Plugin hat eine eigene `README.md` (Funktionen, Bedienung, Einstellungen, Voraussetzungen), erzeugt mit
`python3 scripts/generate_plugin_readmes.py` aus `plugin.json`; eigene Abschnitte kommen in `README.extra.md`.
Die README landet im Paket und erscheint im Store als Langbeschreibung.
