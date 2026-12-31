# Plugin-Liste

Alle 335 Plugins, die das Repository baut (erzeugt von `store-site/catalog_doc.py`; nicht von Hand ändern).
Deklarative Plugins gibt es im [Store](../store.md), Code-Plugins als Sideload-ZIP. Kategorien und Tags wie im Store.

## Code-Plugins (API 4; Sideload, Sandbox-Plugins auch im Store) (62)

Quelle: `plugins/code/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| ADB über WLAN | `com.codeforge.plugin.adb-wireless.code` | 1.1.0 | Werkzeuge, Werkzeuge › Android-Ressourcen | Nach dem Vorbild von Android ADB over WLAN (HanWang.android-adb-wlan, MIT): koppelt ADB über „Kabelloses Debugging“ (Android 11+) – auch … |
| ARB-Editor (Flutter-Übersetzungen) | `com.codeforge.plugin.arb-editor.code` | 1.0.0 | Werkzeuge, Werkzeuge › I18N | Nach dem Vorbild von Flutter Intl / ARB Editor: alle .arb-Dateien des Projekts (arb-dir aus l10n.yaml, sonst lib/l10n) als Tabelle Schlüs … |
| Archiv-Browser | `com.codeforge.plugin.archive-viewer.code` | 1.0.0 | Viewers, Viewers › Archives | Nach dem Vorbild von ZipFS und VSCode Archive: ZIP, JAR, APK, AAR, AAB, VSIX, WAR, TAR, TAR.GZ/TGZ und GZ durchsuchen – Einträge mit Größ … |
| Auto Rename Tag | `com.codeforge.plugin.auto-rename-tag.code` | 1.0.0 | Editors, Editors › Refactoring | Nach dem Vorbild von Auto Rename Tag (formulahendry.auto-rename-tag, MIT): ändert man den Namen eines öffnenden oder schließenden Tags, z … |
| Better Comments | `com.codeforge.plugin.better-comments.code` | 1.0.0 | Editors, Editors › Appearance | Nach dem Vorbild von Better Comments (aaron-bond.better-comments, MIT): Kommentare werden nach ihrem Kennzeichen farbig hinterlegt – `!` … |
| Bild einfügen | `com.codeforge.plugin.paste-image.code` | 1.0.0 | Editors, Editors › Productivity | Nach dem Vorbild von Paste Image: speichert ein Bild aus der Zwischenablage oder aus der Galerie/Dateiauswahl im Projekt (Standard: docs/ … |
| Bilder-Galerie | `com.codeforge.plugin.image-gallery.code` | 1.0.1 | Werkzeuge, Werkzeuge › Assets | Nach dem Vorbild von Image Asset Manager (svg-icon-manager) und Flutter Asset Viewer: zeigt alle Bilder des Projekts (PNG, JPG, WebP, GIF … |
| Blockman | `com.codeforge.plugin.blockman.code` | 1.0.0 | Editors, Editors › Appearance | Nach dem Vorbild von Blockman (leodevbro.blockman, MIT): mehrzeilige Code-Blöcke werden als zart hinterlegte Kästen ab der Einrückung der … |
| Code Runner | `com.codeforge.plugin.code-runner.code` | 1.0.0 | Werkzeuge, Werkzeuge › Run | Nach dem Vorbild von Code Runner (formulahendry.code-runner): führt die aktive Datei mit einem Tipp im Terminal aus – Python, JavaScript, … |
| Composable Map | `com.codeforge.plugin.composable-map.code` | 1.0.1 | Werkzeuge, Werkzeuge › Diagrams | Visuelle Übersicht aller @Composable-Funktionen eines Projekts: Seitenleiste mit Aufrufbaum (Wurzeln oben, aufklappbar), Suche, Filter na … |
| Conventional Commits | `com.codeforge.plugin.conventional-commits.code` | 1.0.0 | Werkzeuge, Werkzeuge › Vcs | Nach dem Vorbild von Conventional Commits (vivaxy.vscode-conventional-commits): Commit-Nachrichten per Formular – Typ (feat, fix, docs, r … |
| Coverage Gutters | `com.codeforge.plugin.coverage-gutters.code` | 1.0.0 | Werkzeuge, Werkzeuge › Tests | Nach dem Vorbild von Coverage Gutters (ryanluker.vscode-coverage-gutters): färbt nach einem Testlauf jede Zeile nach ihrer Testabdeckung … |
| Dateiverlauf | `com.codeforge.plugin.git-file-history.code` | 1.0.1 | Git, Git › History | Nach dem Vorbild von Git History und dem Dateiverlauf von GitLens: Seitenleiste mit allen Commits der aktiven Datei – auch über Umbenennu … |
| Daten-Betrachter (CSV, TSV, JSON) | `com.codeforge.plugin.data-viewer.code` | 1.0.0 | Werkzeuge, Werkzeuge › Vorschauen › Daten | Zeigt CSV/TSV als sortierbare Tabelle und JSON als aufklappbaren Baum – direkt aus dem Editor-Inhalt. |
| Decompiler | `com.codeforge.plugin.decompiler.code` | 1.0.0 | Werkzeuge, Werkzeuge › Android-Ressourcen | Java-Bytecode und Android-DEX zurück in Quelltext: .class, .jar (CFR), .dex, .apk, .aar, .aab (JADX). Läuft vollständig auf dem Gerät, Er … |
| Design-Studio | `com.codeforge.plugin.design-studio.code` | 1.0.0 | Editors, Editors › Visual | Designs wie in Figma direkt auf dem Smartphone: Frames in festen Größen (Smartphone, Tablet, Desktop, Web, App-Icon, Social-Post, Story, … |
| draw.io-Editor | `com.codeforge.plugin.drawio-editor.code` | 1.1.0 | Werkzeuge, Werkzeuge › Diagrams | Nach dem Vorbild von Draw.io Integration (hediet.vscode-drawio): .drawio/.dio sowie bearbeitbare Bilder .drawio.svg und .drawio.png im ei … |
| EditorConfig | `com.codeforge.plugin.editorconfig.code` | 1.0.0 | Editors, Editors › Formatting | Nach dem Vorbild von EditorConfig for VS Code (EditorConfig.EditorConfig, MIT): liest die .editorconfig-Dateien des Projekts (Glob-Muster … |
| Empfehlungen | `com.codeforge.plugin.recommendations.code` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Wie „Empfohlene Erweiterungen“ in VS Code: schlägt für den geöffneten Workspace passende Plugins vor – aus .codeforge/extensions.json, au … |
| Error Lens | `com.codeforge.plugin.error-lens.code` | 1.2.0 | Editors, Editors › Diagnostics | Nach dem Vorbild von Error Lens (usernamehw.errorlens, MIT): zeigt Fehler, Warnungen und Hinweise der Sprachserver direkt am Ende der bet … |
| Flutter-Generatoren (Bloc, Cubit, Riverpod) | `com.codeforge.plugin.flutter-generators.code` | 1.0.0 | Werkzeuge, Werkzeuge › Generators | Nach dem Vorbild von bloc (FelixAngelov.bloc) und Flutter Riverpod Snippets: erzeugt Dateien für Bloc (bloc/event/state, wahlweise mit Eq … |
| Git Blame | `com.codeforge.plugin.git-blame.code` | 1.0.0 | Git, Git › History | Nach dem Vorbild von Git Blame (waderyan.gitblame, MIT) und der Blame-Zeile von GitLens: zeigt am Ende der Cursorzeile, wer sie zuletzt g … |
| Git Graph | `com.codeforge.plugin.git-graph.code` | 1.0.2 | Werkzeuge, Werkzeuge › Vcs | Nach dem Vorbild von Git Graph (mhutchie.git-graph): Commit-Graph des Repositorys mit farbigen Spuren für Branches und Merges, Schildchen … |
| GitHub Actions | `com.codeforge.plugin.github-actions.code` | 1.1.2 | Git, Git › Github | Nach dem Vorbild von GitHub Actions (GitHub.vscode-github-actions, MIT): zeigt die Workflow-Läufe des Repositorys (aus dem Git-Remote „or … |
| GitHub Pull Requests und Issues | `com.codeforge.plugin.github-prs.code` | 1.1.2 | Git, Git › Github | Nach dem Vorbild von GitHub Pull Requests and Issues: Seitenleiste mit den offenen oder geschlossenen Pull Requests und Issues des Reposi … |
| GitLens | `com.codeforge.plugin.gitlens.code` | 1.0.1 | Git, Git › History | Nach dem Vorbild von GitLens (eamodio.gitlens): zeigt am Ende der Cursorzeile, wer sie wann mit welchem Commit geändert hat („Autor, vor … |
| Gradle-Aufgaben | `com.codeforge.plugin.gradle-tasks.code` | 1.0.0 | Werkzeuge, Werkzeuge › Build › Gradle | Bereich mit allen Modulen des Projekts und ihren üblichen Gradle-Aufgaben (assemble, test, lint, clean, dependencies) plus freier Eingabe … |
| Hex-Editor | `com.codeforge.plugin.hex-editor.code` | 1.1.0 | Editors, Editors › Binary | Hex-Editor nach dem Vorbild von VS Code Hex Editor: Binärdateien als Hex und Text ansehen und bearbeiten (Ersetzen, Einfügen, Löschen, Rü … |
| IDE-Werkzeugkasten (API 5) | `com.codeforge.plugin.ide-showcase.code` | 1.0.0 | Werkzeuge, Werkzeuge › Beispiele (Plugin-API) | Referenz-Plugin für die komplette Plugin-API 5: Projektbaum mit Git-Status als Werkzeugfenster, Übersicht als eigener Bildschirm (Editor, … |
| Indent Rainbow | `com.codeforge.plugin.indent-rainbow.code` | 1.0.0 | Editors, Editors › Appearance | Nach dem Vorbild von indent-rainbow (oderwat.indent-rainbow, MIT): jede Einrückungsstufe am Zeilenanfang erhält eine eigene, zarte Hinter … |
| JSON → Code | `com.codeforge.plugin.json-to-code.code` | 1.0.0 | Werkzeuge, Werkzeuge › Generators | Nach dem Vorbild von „Paste JSON as Code“ (quicktype): macht aus JSON fertige Datenklassen – Kotlin mit kotlinx.serialization, Moshi, Gso … |
| Lesezeichen | `com.codeforge.plugin.bookmarks.code` | 1.0.1 | Werkzeuge, Werkzeuge › Navigation | Nach dem Vorbild von Bookmarks (alefragnani.Bookmarks): Zeilen markieren und zwischen den Markierungen springen – auch über Dateien hinwe … |
| Lint-Berichte | `com.codeforge.plugin.lint-reports.code` | 1.0.1 | Werkzeuge, Werkzeuge › Quality | Nach dem Vorbild des SARIF Viewer: liest die Berichte von Android Lint (lint-results*.xml), Detekt und ktlint (Checkstyle-XML) sowie SARI … |
| Log-Helfer | `com.codeforge.plugin.log-helper.code` | 1.0.0 | Editors, Editors › Productivity | Nach dem Vorbild von Turbo Console Log: fügt für die Variable am Cursor oder die Auswahl eine Log-Zeile mit Datei, Zeile und Wert unter d … |
| Lokale Historie | `com.codeforge.plugin.local-history.code` | 1.0.1 | Werkzeuge, Werkzeuge › Vcs | Nach dem Vorbild von Local History (xyz.local-history, MIT): legt bei jedem Speichern automatisch einen Stand der Datei an – außerhalb de … |
| Markdown-Vorschau | `com.codeforge.plugin.markdown-preview.code` | 1.0.0 | Werkzeuge, Werkzeuge › Vorschauen › Markdown | Vorschau für Markdown-Dateien (Überschriften, Listen, Aufgaben, Code, Zitate, Tabellen, Links) direkt aus dem Editor-Inhalt. |
| Markdown-Werkzeuge | `com.codeforge.plugin.markdown-tools.code` | 1.0.0 | Editors, Editors › Productivity | Nach dem Vorbild von Markdown All in One: erzeugt und aktualisiert ein Inhaltsverzeichnis mit GitHub-Ankern zwischen <!-- toc --> und <!- … |
| Medien-Viewer | `com.codeforge.plugin.media-viewer.code` | 1.0.0 | Viewers, Viewers › Media | Nach dem Vorbild von omni-viewer: spielt Audio (MP3, WAV, OGG, M4A, AAC, FLAC, OPUS) und Video (MP4, WEBM, MKV, 3GP, MOV) direkt in der A … |
| Mermaid-Vorschau | `com.codeforge.plugin.mermaid-preview.code` | 1.0.0 | Werkzeuge, Werkzeuge › Vorschauen › Diagrams | Nach dem Vorbild von Markdown Preview Mermaid Support (bierner.markdown-mermaid, MIT): zeigt Mermaid-Diagramme (Flussdiagramm, Sequenz, K … |
| Office-Viewer | `com.codeforge.plugin.office-viewer.code` | 1.0.0 | Viewers, Viewers › Documents | Nach dem Vorbild von Office Viewer (cweijan.vscode-office): DOCX (Absätze, Überschriften, Listen, Tabellen als Text), XLSX (Tabellenblätt … |
| Path Intellisense | `com.codeforge.plugin.path-intellisense.code` | 1.0.0 | Editors, Editors › Completion | Nach dem Vorbild von Path Intellisense (christian-kohler.path-intellisense, MIT): ergänzt Datei- und Ordnernamen beim Tippen in Strings – … |
| PDF-Viewer | `com.codeforge.plugin.pdf-viewer.code` | 1.0.0 | Viewers, Viewers › Documents | Nach dem Vorbild von vscode-pdf (tomoki1207.pdf): zeigt PDF-Dateien mit dem eingebauten PDF-Renderer von Android – Seiten untereinander, … |
| PlantUML-Vorschau | `com.codeforge.plugin.plantuml-preview.code` | 1.0.0 | Viewers, Viewers › Diagrams | Nach dem Vorbild von PlantUML (jebbs.plantuml): Vorschau von .puml/.plantuml/.pu und von @startuml-Blöcken in Markdown – gerendert als SV … |
| Project Manager | `com.codeforge.plugin.project-manager.code` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Nach dem Vorbild von Project Manager (alefragnani.project-manager, MIT): Seitenleiste und Bildschirm „Projekte“ mit angehefteten Favorite … |
| Projekt-Skripte (npm, Make, Cargo, Go, just) | `com.codeforge.plugin.script-tasks.code` | 1.0.0 | Werkzeuge, Werkzeuge › Build › Aufgaben | Findet Aufgaben im geöffneten Projekt – npm/pnpm/yarn-Skripte aus package.json, Makefile-Ziele, Cargo, Go-Module und justfile-Rezepte – u … |
| Projektfarben | `com.codeforge.plugin.project-colors.code` | 1.0.0 | Themes, Themes › Workbench | Nach dem Vorbild von Peacock: jedes Projekt bekommt eine eigene Farbe, damit man mehrere offene Projekte nicht verwechselt. Die Statuslei … |
| Pubspec Assist | `com.codeforge.plugin.pubspec-assist.code` | 1.0.0 | Werkzeuge, Werkzeuge › Dependencies | Nach dem Vorbild von Pubspec Assist (jeroen-meijer.pubspec-assist): Pakete auf pub.dev suchen (Beliebtheit, Likes, neueste Version, Besch … |
| Python-Tests (pytest) | `com.codeforge.plugin.python-tests.code` | 1.0.0 | Werkzeuge, Werkzeuge › Tests › Python | Erkennt pytest-Tests (test_*-Funktionen, Test*-Klassen) in test_*.py und *_test.py, zeigt Start-Knöpfe an jeder Testzeile und meldet best … |
| Rainbow Brackets | `com.codeforge.plugin.rainbow-brackets.code` | 1.0.0 | Editors, Editors › Appearance | Nach dem Vorbild von Bracket Pair Colorizer / Rainbow Brackets: runde, eckige und geschweifte Klammern werden je Verschachtelungstiefe in … |
| Regex-Tester | `com.codeforge.plugin.regex-tester.code` | 1.0.0 | Werkzeuge, Werkzeuge › Text | Nach dem Vorbild von Regex Previewer und regex101: testet einen regulären Ausdruck live an Beispieltext (vorbelegt mit der Auswahl im Edi … |
| REST-Client (.http) | `com.codeforge.plugin.rest-client.code` | 1.1.0 | Werkzeuge, Werkzeuge › HTTP/APIs | Sendet HTTP-Anfragen aus .http/.rest-Dateien (Format wie REST Client für VS Code: ### als Trenner, @variable = wert, {{variable}}) und ze … |
| SFTP-Sync | `com.codeforge.plugin.sftp-sync.code` | 1.0.0 | Werkzeuge, Werkzeuge › Deployment | Nach dem Vorbild von SFTP (Natizyskunk): lädt die aktuelle Datei, ihren Ordner oder das ganze Projekt per SSH auf einen Server hoch und h … |
| Sitzungsstatistik (Sandbox) | `com.codeforge.plugin.session-stats.code` | 1.0.0 | Werkzeuge, Werkzeuge › Produktivität | Zählt in der Statusleiste, wie oft du in dieser Sitzung gespeichert, Dateien geöffnet, gebaut und committet hast. Beispiel für API 5 in d … |
| SQLite-Betrachter | `com.codeforge.plugin.sqlite-viewer.code` | 1.0.0 | Werkzeuge, Werkzeuge › Datenbanken | Findet SQLite-Datenbanken im Projekt (.db, .sqlite, .sqlite3), zeigt Tabellen, Schema und Zeilen und führt lesende Abfragen aus (SELECT, … |
| String-Editor | `com.codeforge.plugin.string-editor.code` | 1.0.1 | Werkzeuge, Werkzeuge › Android-Ressourcen | Visueller Editor für strings.xml: alle String-Dateien des Projekts in der Seitenleiste (nach Modul und Sprache), Bearbeiten in Listenansi … |
| SVG-Studio | `com.codeforge.plugin.svg-tools.code` | 2.1.0 | Werkzeuge, Werkzeuge › Assets | SVG ansehen, bearbeiten und anlegen – mit KI-Auftrag („Erzeuge ein SVG …“) und grafischem Editor (Auswahl, Verschieben, Größe, Rechteck, … |
| Teilvergleich | `com.codeforge.plugin.partial-diff.code` | 1.0.0 | Editors, Editors › Compare | Nach dem Vorbild von Partial Diff: vergleicht zwei Textstellen statt ganzer Dateien – eine gemerkte Auswahl mit der aktuellen Auswahl (au … |
| Text-Werkzeuge (Sandbox) | `com.codeforge.plugin.text-tools.code` | 1.0.0 | Werkzeuge, Werkzeuge › Text | Schreibweisen umwandeln (camelCase, snake_case, kebab-case, PascalCase, KONSTANTE, Groß/klein), Zeilen sortieren/umkehren/entdoppeln/zähl … |
| TODO Highlight | `com.codeforge.plugin.todo-highlight.code` | 1.0.0 | Editors, Editors › Appearance | Nach dem Vorbild von TODO Highlight (wayou.vscode-todo-highlight, MIT): TODO, FIXME, BUG, HACK, XXX, NOTE und REVIEW werden im Editor far … |
| Todo Tree | `com.codeforge.plugin.todo-tree.code` | 1.0.1 | Werkzeuge, Werkzeuge › Navigation | Nach dem Vorbild von Todo Tree (Gruntfuggly.todo-tree, MIT): sammelt TODO, FIXME, HACK, BUG, XXX und NOTE aus allen Kommentaren des Proje … |
| Version Lens | `com.codeforge.plugin.version-lens.code` | 1.0.0 | Werkzeuge, Werkzeuge › Dependencies | Nach dem Vorbild von Version Lens (pflannery.vscode-versionlens): zeigt an jeder Abhängigkeit, ob es eine neuere Version gibt – in Gradle … |
| Web-Vorschau | `com.codeforge.plugin.web-preview.code` | 1.0.0 | Werkzeuge, Werkzeuge › Vorschauen › Web | Zeigt HTML-Dateien und Markdown (CommonMark und GFM: Bilder, verschachtelte Listen, Tabellen, Fußnoten, eingebettetes HTML) in einer WebV … |

## Bundles und Sprachpakete (15)

Quelle: `plugins/tools/`, `plugins/content/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Alle Formatierer (Bundle) | `com.codeforge.plugin.all-formatters.bundle` | 1.1.0 | Bundles, Bundles › Sammlungen | Alle Formatierer von CodeForge als Bundle. Die Programme selbst müssen installiert werden. |
| Alle Grammatiken (Bundle) | `com.codeforge.plugin.all-grammars.bundle` | 1.1.0 | Bundles, Bundles › Sammlungen | Alle Grammatiken von CodeForge als Bundle (37 Pakete). |
| Alle Icon-Pakete (Bundle) | `com.codeforge.plugin.all-icons.bundle` | 1.1.0 | Bundles, Bundles › Sammlungen | Alle Icon-Pakete von CodeForge als Bundle (3 klassisch hell, 3 klassisch dunkel, 3 modern hell, 2 modern dunkel) und das Material Icon Th … |
| Alle Snippets (Bundle) | `com.codeforge.plugin.all-snippets.bundle` | 1.1.0 | Bundles, Bundles › Sammlungen | Alle Snippets von CodeForge als Bundle (23 Pakete). |
| Alle Sprachpakete (Bundle) | `com.codeforge.plugin.all-languages.bundle` | 1.1.0 | Bundles, Bundles › Sammlungen | Alle Sprachpakete von CodeForge als Bundle (18 Pakete). |
| Alle Terminal-Farbschemata (Bundle) | `com.codeforge.plugin.all-terminal-themes.bundle` | 1.0.0 | Bundles, Bundles › Sammlungen | Installiert alle 10 Terminal-Farbschemata des Stores. |
| C/C++ (Bundle) | `com.codeforge.plugin.cpp-pack.bundle` | 1.0.0 | Bundles, Bundles › Programmiersprachen | C/C++-Unterstützung: clangd und neocmakelsp für CMake. |
| Flutter Full (Bundle) | `com.codeforge.plugin.flutter-full.bundle` | 1.0.0 | Bundles, Bundles › Sammlungen | Alles für Flutter in einem Schritt: Flutter SDK (Flutter 3.47.8 + Dart), Dart Analysis Server, Dart-Grammatik und -Snippets sowie 7 Flutt … |
| Go (Bundle) | `com.codeforge.plugin.go-pack.bundle` | 1.0.0 | Bundles, Bundles › Programmiersprachen | Go-Unterstützung: gopls und gofmt. |
| Konfigurationsdateien (YAML, TOML, XML) (Bundle) | `com.codeforge.plugin.config-pack.bundle` | 1.0.0 | Bundles, Bundles › Programmiersprachen | YAML-, TOML- (Taplo) und XML-Server (LemMinX) samt Taplo-Formatierer. |
| Kotlin und Java (Bundle) | `com.codeforge.plugin.jvm-pack.bundle` | 1.2.0 | Bundles, Bundles › Programmiersprachen | Kotlin- und Java-Unterstützung mit ktfmt und google-java-format. Bei der Installation wählst du den Java-Sprachserver (Eclipse JDT LS ode … |
| Python (Bundle) | `com.codeforge.plugin.python-pack.bundle` | 1.0.0 | Bundles, Bundles › Programmiersprachen | Python-Unterstützung: Pyright (Typen, Navigation), Ruff (Linting) und Ruff Format. |
| Rust Full (Bundle) | `com.codeforge.plugin.rust-pack.bundle` | 1.1.0 | Bundles, Bundles › Programmiersprachen | Alles für Rust: Rust-Toolchain 1.99.1 (rustc, cargo, rustfmt, rust-analyzer, clang als Linker), rust-analyzer, rustfmt und Taplo für Carg … |
| Shell (Bundle) | `com.codeforge.plugin.shell-pack.bundle` | 1.1.0 | Bundles, Bundles › Programmiersprachen | Shell-Skripte: Bash Language Server, shfmt und ShellCheck. |
| Web (TypeScript, JavaScript, HTML, CSS) (Bundle) | `com.codeforge.plugin.web-pack.bundle` | 1.0.0 | Bundles, Bundles › Programmiersprachen | Web-Entwicklung: TypeScript/JavaScript-Server, HTML/CSS/JSON-Server und Prettier. |

## Sprachserver (25)

Quelle: `plugins/tools/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Angular Language Service (Language Server) | `com.codeforge.plugin.angular.lsp` | 1.0.0 | Sprachserver | Bindet Angular Language Service ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g typescript @angular/l … |
| Bash Language Server (Language Server) | `com.codeforge.plugin.bash-language-server.lsp` | 1.0.0 | Sprachserver | Bindet Bash Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g bash-language-server (opt … |
| clangd (C/C++) (Language Server) | `com.codeforge.plugin.clangd.lsp` | 1.0.0 | Sprachserver | Bindet clangd (C/C++) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install clang). |
| Dart Analysis Server (Language Server) | `com.codeforge.plugin.dart.lsp` | 1.0.0 | Sprachserver | Bindet Dart Analysis Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install dart). |
| Eclipse JDT LS (Java) (Language Server) | `com.codeforge.plugin.jdtls.lsp` | 1.1.0 | Sprachserver | Bindet Eclipse JDT LS (Java) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download jdt-language-server 1.45.0 von … |
| gopls (Go) (Language Server) | `com.codeforge.plugin.gopls.lsp` | 1.0.0 | Sprachserver | Bindet gopls (Go) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install gopls). |
| GraphQL Language Server (Language Server) | `com.codeforge.plugin.graphql-lsp.lsp` | 1.0.0 | Sprachserver | Bindet GraphQL Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g graphql-language-servi … |
| Harper (Englisch: Grammatik und Rechtschreibung) | `com.codeforge.plugin.harper.lsp` | 1.0.1 | Sprachserver | Nach der VS-Code-Extension Harper (elijah-potter.harper, Apache-2.0): schnelle Grammatik- und Rechtschreibprüfung für englische Texte in … |
| HTML/CSS/JSON Language Servers (Language Server) | `com.codeforge.plugin.web-langservers.lsp` | 1.0.0 | Sprachserver | Bindet HTML/CSS/JSON Language Servers ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g vscode-langserv … |
| java-language-server (Java) (Language Server) | `com.codeforge.plugin.java-language-server.lsp` | 1.0.1 | Sprachserver | Bindet java-language-server (Java) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download java-language-server 0.2 … |
| kmp-lsp (Kotlin/Java/Swift) (Language Server) | `com.codeforge.plugin.kmp-lsp.lsp` | 1.2.0 | Sprachserver | Bindet kmp-lsp (Kotlin/Java/Swift) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download kmp-lsp termux-8 von Git … |
| Kotlin Language Server (Language Server) | `com.codeforge.plugin.kotlin-language-server.lsp` | 1.2.0 | Sprachserver | Bindet Kotlin Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download server.zip 1.3.15 (Android Co … |
| LemMinX (XML) (Language Server) | `com.codeforge.plugin.lemminx.lsp` | 1.0.1 | Sprachserver | Bindet LemMinX (XML) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download lemminx-uber.jar 0.31.2 von eclipse.or … |
| light-json-lsp (JSON) (Language Server) | `com.codeforge.plugin.light-json-lsp.lsp` | 1.0.0 | Sprachserver | Bindet light-json-lsp (JSON) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download light-json-lsp von GitHub (aar … |
| marksman (Markdown) (Language Server) | `com.codeforge.plugin.marksman.lsp` | 1.0.0 | Sprachserver | Bindet marksman (Markdown) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install marksman). |
| neocmakelsp (CMake) (Language Server) | `com.codeforge.plugin.neocmakelsp.lsp` | 1.0.0 | Sprachserver | Bindet neocmakelsp (CMake) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install neocmakelsp). |
| Pyright (Python) (Language Server) | `com.codeforge.plugin.pyright.lsp` | 1.0.1 | Sprachserver | Bindet Pyright (Python) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g pyright). |
| Ruff (Python-Linting) (Language Server) | `com.codeforge.plugin.ruff.lsp` | 1.0.0 | Sprachserver | Bindet Ruff (Python-Linting) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install ruff). |
| rust-analyzer (Rust) (Language Server) | `com.codeforge.plugin.rust-analyzer.lsp` | 1.0.1 | Sprachserver | Bindet rust-analyzer (Rust) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: codeforge-env install rust;1.99.1). |
| Tailwind CSS IntelliSense (Language Server) | `com.codeforge.plugin.tailwindcss.lsp` | 1.0.0 | Sprachserver | Bindet Tailwind CSS IntelliSense ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g @tailwindcss/languag … |
| Taplo (TOML) (Language Server) | `com.codeforge.plugin.taplo.lsp` | 1.0.0 | Sprachserver | Bindet Taplo (TOML) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install taplo). |
| TypeScript/JavaScript Language Server (Language Server) | `com.codeforge.plugin.typescript-language-server.lsp` | 1.0.0 | Sprachserver | Bindet TypeScript/JavaScript Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g typescri … |
| typos (Rechtschreibung im Code) | `com.codeforge.plugin.typos.lsp` | 1.0.1 | Sprachserver | Nach der VS-Code-Extension typos (tekumara.typos-vscode, MIT): findet bekannte Tippfehler in Code, Kommentaren, Strings und Bezeichnern ( … |
| YAML Language Server (Language Server) | `com.codeforge.plugin.yaml-language-server.lsp` | 1.0.0 | Sprachserver | Bindet YAML Language Server ein. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g yaml-language-server). |
| ZLS (Zig) (Language Server) | `com.codeforge.plugin.zls.lsp` | 1.0.0 | Sprachserver | Bindet ZLS (Zig) ein. Fehlende Programme installiert die App nach Bestätigung (sonst: Download Zig 0.17.1 von ziglang.org und ZLS 0.17.0 … |

## Formatierer (8)

Quelle: `plugins/tools/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| gofmt (Formatierer) | `com.codeforge.plugin.gofmt.formatter` | 1.0.0 | Formatierer | Formatiert go mit gofmt. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install golang). |
| google-java-format (Formatierer) | `com.codeforge.plugin.google-java-format.formatter` | 1.0.2 | Formatierer | Formatiert Java mit google-java-format 1.37.0 (Google- oder AOSP-Stil). Einstellungsseite für alle Optionen der Kommandozeile. |
| ktfmt (Formatierer) | `com.codeforge.plugin.ktfmt.formatter` | 1.0.2 | Formatierer | Formatiert Kotlin mit ktfmt 0.65 (Kotlinlang-, Google- oder Meta-Stil). Einstellungsseite für Stil, Importe, .editorconfig (Breite/Einzüg … |
| Prettier (Formatierer) | `com.codeforge.plugin.prettier.formatter` | 1.0.0 | Formatierer | Formatiert js, jsx, mjs, cjs, ts, tsx … mit Prettier. Fehlende Programme installiert die App nach Bestätigung (sonst: npm install -g pret … |
| Ruff Format (Formatierer) | `com.codeforge.plugin.ruff-format.formatter` | 1.0.0 | Formatierer | Formatiert py, pyi mit Ruff Format. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install ruff). |
| rustfmt (Formatierer) | `com.codeforge.plugin.rustfmt.formatter` | 1.0.1 | Formatierer | Formatiert rs mit rustfmt. Fehlende Programme installiert die App nach Bestätigung (sonst: codeforge-env install rust;1.99.1). |
| shfmt (Formatierer) | `com.codeforge.plugin.shfmt.formatter` | 1.0.0 | Formatierer | Formatiert sh, bash, zsh mit shfmt. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install shfmt). |
| Taplo Format (Formatierer) | `com.codeforge.plugin.taplo-format.formatter` | 1.0.0 | Formatierer | Formatiert toml mit Taplo Format. Fehlende Programme installiert die App nach Bestätigung (sonst: pkg install taplo). |

## Werkzeuge (PT-Menü) (52)

Quelle: `plugins/tools/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| .gitignore-Generator (Tool) | `com.codeforge.plugin.gitignore.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Ergänzt .gitignore um fehlende Einträge für Android, Kotlin, Node, Python, Rust oder Go. Erscheint im PT-Menü des Dateibaums. Führt Skrip … |
| actionlint (GitHub-Actions-Workflows prüfen) | `com.codeforge.plugin.actionlint.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Nach der VS-Code-Extension actionlint (arahata.linter-actionlint, MIT): prüft die GitHub-Actions-Workflows des Projekts – Syntax, Ausdrüc … |
| AGP-9-Migration (Tool) | `com.codeforge.plugin.agp9-migrate.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Stellt ein Android-Projekt auf Android Gradle Plugin 9.0 um: AGP-, Gradle- (9.1) und Kotlin-Version (2.2.10), eingebautes Kotlin (Plugin … |
| AIDL Suite | `com.codeforge.plugin.aidl-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | AIDL komplett: eigener Sprachserver aidl-lsp (Rust, im Plugin für arm64-v8a, armeabi-v7a und x86_64 enthalten) mit Fehlerprüfung (Richtun … |
| Alles formatieren (Tool) | `com.codeforge.plugin.format-all.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Formatiert oder prüft das ganze Projekt mit den installierten Formatierern (ktlint, shfmt, ruff, gofmt, rustfmt, taplo, prettier). Ersche … |
| AndroidX-Migration (Tool) | `com.codeforge.plugin.androidx-migrate.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Ersetzt android.support.* / android.arch.* durch AndroidX (Imports, Layout-XML, Gradle) und setzt useAndroidX/Jetifier. Erscheint im PT-M … |
| Astro Suite | `com.codeforge.plugin.astro-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Astro komplett: der Astro Language Server aus den Astro Language Tools (Frontmatter, Komponenten, TypeScript inklusive), Tree-sitter-Pars … |
| Bash Suite | `com.codeforge.plugin.bash-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Bash komplett: bash-language-server mit ShellCheck, Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets (Skriptkopf, Schleifen, … |
| C/C++ Suite | `com.codeforge.plugin.cpp-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | C und C++ komplett: clangd (Sprachserver), Tree-sitter-Parser und Queries für beide Sprachen, TextMate-Grammatiken, Snippets, clang-forma … |
| Compose-Multiplatform-Migration (Tool) | `com.codeforge.plugin.cmp-migrate.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Migriert ein Jetpack-Compose-Projekt nach Compose Multiplatform: ordnet die Kotlin-Dateien eines Android-Moduls ein (portabel oder Androi … |
| CSS Suite | `com.codeforge.plugin.css-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | CSS, SCSS und Less komplett: der CSS-Sprachserver aus VS Code (vscode-langservers-extracted), Tree-sitter-Parser für CSS und SCSS, TextMa … |
| Dart Suite | `com.codeforge.plugin.dart-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Dart und Flutter komplett: Dart Analysis Server, Tree-sitter-Parser und Queries, TextMate-Grammatik, Flutter-Snippets, dart format, Befeh … |
| Debugger | `com.codeforge.plugin.debugger.feature` | 1.0.0 | Werkzeuge, Werkzeuge › Debugger | Schaltet den eingebauten Debugger frei: Haltepunkte in der Randspalte (mit Bedingung und Log-Meldung), Haltepunkt-Übersicht, Debug-Leiste … |
| Dockerfile Suite | `com.codeforge.plugin.dockerfile-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Dockerfile komplett: der Dockerfile-Sprachserver aus VS Code (dockerfile-language-server-nodejs: Vervollständigung, Prüfung, Formatierung … |
| Flutter SDK | `com.codeforge.plugin.flutter-sdk.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Toolchains (Flutter, Rust) | Installiert Flutter 3.47.8 mit Dart für Android-arm64 (nullij/flutter-sdk-android-arm64, gespiegelt in scto/codeforge-tools, rund 340 MB) … |
| Flutter Suite | `com.codeforge.plugin.flutter-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Alles für Flutter in einem Schritt: Flutter SDK (Flutter 3.47.8 + Dart), Dart Analysis Server, Tree-sitter-Bibliothek und Queries, TextMa … |
| Go Suite | `com.codeforge.plugin.go-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Go komplett: gopls (wie in VS Code), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, gofmt als Formatierer, Befehle für go … |
| Gradle Suite | `com.codeforge.plugin.gradle-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Gradle-Build-Skripte (.gradle) komplett: der Gradle Language Server aus VS Code (Vervollständigung von Plugins, Abhängigkeiten und DSL, D … |
| Groovy Suite | `com.codeforge.plugin.groovy-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Groovy komplett: Groovy Language Server (wie in VS Code, mit Groovy 4 – führt auch Skripte aus), Tree-sitter-Parser und Queries, TextMate … |
| HTML Suite | `com.codeforge.plugin.html-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | HTML komplett: der HTML-Sprachserver aus VS Code (vscode-langservers-extracted, mit CSS und JavaScript in <style>/<script>), Tree-sitter- … |
| Java Suite | `com.codeforge.plugin.java-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Java komplett: Sprachserver nach Wahl (Eclipse JDT LS oder java-language-server – die App fragt nach der Installation), Tree-sitter-Parse … |
| JSON Suite | `com.codeforge.plugin.json-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | JSON komplett: light-json-lsp (Schemas, Formatierung), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets (package.json, JSON-S … |
| Kotlin Suite | `com.codeforge.plugin.kotlin-suite` | 1.6.6 | Werkzeuge, Werkzeuge › Sprach-Suiten | Kotlin komplett: Sprachserver nach Wahl (kmp-lsp, Kotlin Language Server oder Kotlin LSP von JetBrains – die App fragt nach der Installat … |
| ktlint | `com.codeforge.plugin.ktlint.tool` | 1.1.0 | Werkzeuge, Werkzeuge › Projekt | Prüft Kotlin-Quellen und Gradle-Skripte (*.kt, *.kts) des Projekts mit ktlint (offizieller Kotlin-Stil, Einstellungen aus .editorconfig) … |
| LICENSE-Generator (Tool) | `com.codeforge.plugin.license.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Schreibt eine LICENSE-Datei (MIT, BSD-2, BSD-3, ISC, GPL-2.0, GPL-3.0, Unlicense) – Auswahl per Dropdown. Der GPL-Volltext wird von gnu.o … |
| Log Suite | `com.codeforge.plugin.log-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Logs komplett: eigener Sprachserver log-lsp (Rust, im Plugin enthalten, für große Dateien gebaut) für Logcat, Stacktraces, Tombstones, AN … |
| Lua Suite | `com.codeforge.plugin.lua-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Lua komplett: EmmyLua Analyzer (emmylua_ls, schneller Sprachserver in Rust) und luafmt – beide für Android gebaut und im Plugin enthalten … |
| Markdown Suite | `com.codeforge.plugin.markdown-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Markdown komplett: marksman als Sprachserver (Links, Überschriften, Wiki-Links, Verweise prüfen und umbenennen; wahlweise der Markdown-Se … |
| markdownlint | `com.codeforge.plugin.markdownlint.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Prüft alle Markdown-Dateien des Projekts mit markdownlint-cli2 (Regeln MD001–MD059, Konfiguration aus .markdownlint.json/.markdownlint-cl … |
| PHP Suite | `com.codeforge.plugin.php-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | PHP komplett: Intelephense (der verbreitete PHP-Sprachserver aus VS Code), PHP aus den Paketen, Tree-sitter-Parser und Queries, TextMate- … |
| Projekt bereinigen (Tool) | `com.codeforge.plugin.project-clean.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Löscht Build-Artefakte (build/, .gradle/, .kotlin/, .cxx/, captures/, *.iml) und zeigt die freigegebene Größe. Erscheint im PT-Menü des D … |
| Properties Suite | `com.codeforge.plugin.properties-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Java-/Android-Properties komplett: eigener Sprachserver properties-lsp (Rust, im Plugin enthalten) mit Fehlerprüfung nach java.util.Prope … |
| Protobuf Suite | `com.codeforge.plugin.protobuf-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Protocol Buffers komplett: Sprachserver protols (Rust, im Plugin für arm64-v8a, armeabi-v7a und x86_64 enthalten) mit Vervollständigung, … |
| Python Suite | `com.codeforge.plugin.python-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Python komplett: Pyright (Sprachserver mit Typprüfung), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets (main, Klassen, data … |
| README-Generator (Tool) | `com.codeforge.plugin.readme.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Erzeugt eine README.md aus dem Projekt (Name, Module, Technik, SDK-Werte, Build-Befehle, Lizenz) auf Deutsch oder Englisch. Eine vorhande … |
| Rechtschreibung Deutsch (cspell) | `com.codeforge.plugin.cspell-de.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Prüft Rechtschreibung in Code, Kommentaren und Texten mit cspell – Englisch plus Deutsch (Deutschland oder Schweiz, ohne ß). Erkennt came … |
| Rust Suite | `com.codeforge.plugin.rust-suite` | 1.6.1 | Werkzeuge, Werkzeuge › Sprach-Suiten | Rust komplett: Rust-Toolchain 1.99.1 (rustc, cargo, rustfmt, rust-analyzer, clang als Linker), rust-analyzer, Tree-sitter-Parser und Quer … |
| Rust-Toolchain | `com.codeforge.plugin.rust-toolchain.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Toolchains (Flutter, Rust) | Installiert Rust 1.99.1 nativ für Android (nullij/android-rust-toolchain, gespiegelt in scto/codeforge-tools): rustc, cargo, rustdoc, rus … |
| ShellCheck | `com.codeforge.plugin.shellcheck.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Prüft alle Shell-Skripte des Projekts (*.sh, *.bash, *.ksh, gradlew) mit ShellCheck und meldet Fehler und Warnungen mit Zeile und Code (S … |
| Smali Suite | `com.codeforge.plugin.smali-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Smali komplett: eigener Sprachserver smali-lsp (Rust, im Plugin enthalten) mit statischer Prüfung des Dalvik-Registermodells (.registers/ … |
| SQL Suite | `com.codeforge.plugin.sql-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | SQL komplett: sql-language-server (Vervollständigung, SQLite/MySQL/PostgreSQL über .sqllsrc.json), Tree-sitter-Parser und Queries, TextMa … |
| Svelte Suite | `com.codeforge.plugin.svelte-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Svelte komplett: der Svelte Language Server aus den Svelte Language Tools (Markup, Skript und Stil, TypeScript inklusive), Tree-sitter-Pa … |
| TOML Suite | `com.codeforge.plugin.toml-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | TOML komplett: Taplo als Sprachserver (Schemas z. B. für Cargo.toml und pyproject.toml) und Formatierer, Tree-sitter-Parser und Queries, … |
| TypeScript Suite | `com.codeforge.plugin.typescript-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | TypeScript und JavaScript komplett: typescript-language-server, Tree-sitter für TypeScript und TSX/JSX, TextMate-Grammatiken, Snippets, P … |
| Unbenutzte Ressourcen (Tool) | `com.codeforge.plugin.unused-resources.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Findet nicht referenzierte Drawables, Layouts, Strings, Farben und mehr; löscht auf Wunsch Dateien. Erscheint im PT-Menü des Dateibaums. … |
| Version-Catalog-Migration (Tool) | `com.codeforge.plugin.catalog-migrate.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Umbau | Verschiebt hartcodierte Abhängigkeiten aus build.gradle(.kts) in gradle/libs.versions.toml. Erscheint im PT-Menü des Dateibaums. Führt Sk … |
| VS Code Import (Tool) | `com.codeforge.plugin.vscode-import.tool` | 1.1.0 | Werkzeuge, Werkzeuge › Import | Konvertiert VS-Code-Extensions (.vsix, Ordner, Theme-JSON oder direkt von Open VSX) in ein CodeForge-Plugin: Farbschemata, Icon-Themes, G … |
| Vue Suite | `com.codeforge.plugin.vue-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Vue komplett: der Vue Language Server aus den Vue Language Tools (Volar; Vorlagen, Skript und Stil in Single-File-Components, TypeScript … |
| XML Suite | `com.codeforge.plugin.xml-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | XML komplett: LemMinX (Sprachserver mit Schemas), Tree-sitter-Parser und Queries, TextMate-Grammatik, Android-Snippets (Layouts, Ressourc … |
| YAML Suite | `com.codeforge.plugin.yaml-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | YAML komplett: yaml-language-server (Schemas für GitHub Actions, Docker Compose, Kubernetes u. a. über `# yaml-language-server: $schema=… … |
| yamllint | `com.codeforge.plugin.yamllint.tool` | 1.0.0 | Werkzeuge, Werkzeuge › Projekt | Prüft alle YAML-Dateien des Projekts (*.yml, *.yaml – Workflows, docker-compose, Konfigurationen) mit yamllint: Syntax, doppelte Schlüsse … |
| Zig Suite | `com.codeforge.plugin.zig-suite` | 1.6.0 | Werkzeuge, Werkzeuge › Sprach-Suiten | Zig komplett: ZLS 0.17.0 und Zig 0.17.1 (werden geladen), Tree-sitter-Parser und Queries, TextMate-Grammatik, Snippets, zig fmt als Forma … |

## Projektvorlagen (40)

Quelle: `plugins/project-templates/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Basic Activity (Projektvorlage) | `com.codeforge.plugin.android-basic-activity.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Toolbar, FAB und Inhaltsbereich. |
| Bottom Navigation (Projektvorlage) | `com.codeforge.plugin.android-bottom-navigation.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Untere Navigationsleiste mit drei Zielen. |
| Compose Clean Architecture (Projektvorlage) | `com.codeforge.plugin.compose-clean.template` | 1.2.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage: Jetpack Compose, MVI mit StateFlow, Hilt und Clean Architecture in mehreren Modulen (:app, :core:domain, :core:data, :fea … |
| Compose · Leere Activity (Projektvorlage) | `com.codeforge.plugin.compose-empty.template` | 1.0.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage wie „Empty Activity“ in Android Studio: ein Modul :app mit Jetpack Compose (BOM 2026.09, Compose 1.12), Material 3, Edge-t … |
| Compose · Navigationsmenü (Drawer) (Projektvorlage) | `com.codeforge.plugin.compose-drawer.template` | 1.2.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage: Jetpack Compose mit ModalNavigationDrawer und drei Bildschirmen (Start, Notizen, Einstellungen); MVI mit StateFlow, Hilt, … |
| Compose · Notizen-App (Projektvorlage) | `com.codeforge.plugin.compose-notes.template` | 1.1.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage: Notizen-App mit eigenem Designsystem (:core:designsystem – Theme hell/dunkel, Akzentfarben, Formen, Verläufe, Komponenten … |
| Compose · Podcast-App (Projektvorlage) | `com.codeforge.plugin.compose-podcast.template` | 1.1.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage: Podcast-App mit eigenem Designsystem (:core:designsystem – Theme hell/dunkel, Akzentfarben, Formen, Verläufe, Komponenten … |
| Compose · Untere Navigationsleiste (Projektvorlage) | `com.codeforge.plugin.compose-bottomnav.template` | 1.2.1 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage: Jetpack Compose mit NavigationBar und drei Bildschirmen (Heute, Aufgaben, Profil); MVI mit StateFlow, Hilt, typsichere Na … |
| Flutter · Banking-Wallet (Projektvorlage) | `com.codeforge.plugin.flutter-banking-wallet.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Konten, Karten, Überweisungen, Verlauf. |
| Flutter · Essenslieferung (Projektvorlage) | `com.codeforge.plugin.flutter-food-delivery.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Restaurants, Menü, Warenkorb, Bestellung verfolgen. |
| Flutter · Kassensystem (Projektvorlage) | `com.codeforge.plugin.flutter-retail-pos.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Produkte, Warenkorb, Kasse, Belege. |
| Flutter · Login-Ablauf (Projektvorlage) | `com.codeforge.plugin.flutter-auth-flow.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Anmelden, Registrieren, E-Mail-Bestätigung, Passwort zurücksetzen, Einstellungen. |
| Flutter · Team-Chat (Projektvorlage) | `com.codeforge.plugin.flutter-team-chat.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Kanäle, Direktnachrichten, Threads. |
| Flutter · Widget-Katalog (Projektvorlage) | `com.codeforge.plugin.flutter-widget-catalog.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Rund 250 Screens und Widgets in 38 Kategorien zum Ausprobieren und Übernehmen. |
| Flutter · Zähler-App (Projektvorlage) | `com.codeforge.plugin.flutter-counter.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Flutter | Flutter-Projektvorlage: Einfache Flutter-App (Material 3) mit Widget-Test. |
| Jetpack Compose (Projektvorlage) | `com.codeforge.plugin.android-compose-empty.template` | 1.1.1 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Leere Compose-Activity mit Material 3. |
| Keine Activity (Projektvorlage) | `com.codeforge.plugin.android-no-activity.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Nur Gradle-Grundgerüst ohne Quellcode. |
| Konsolenprogramm JVM (Projektvorlage) | `com.codeforge.plugin.jvm-cli.template` | 1.2.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage: Konsolenprogramm für die JVM in Kotlin oder Java, Gradle mit Kotlin- oder Groovy-DSL, application-Plugin und JUnit-Test; … |
| Kotlin Multiplatform · Compose (Projektvorlage) | `com.codeforge.plugin.kmp-compose-app.template` | 1.0.0 | Projektvorlagen, Projektvorlagen › Android | Projektvorlage nach dem KMP-Assistenten von Android Studio (AGP 9): :shared mit gemeinsamer Compose-Multiplatform-Oberfläche und ViewMode … |
| Leere Activity (Projektvorlage) | `com.codeforge.plugin.android-empty-activity.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Eine Activity mit einfachem Layout. |
| Native C++ (Projektvorlage) | `com.codeforge.plugin.android-native-cpp.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Activity mit JNI-Anbindung an C++. |
| Navigation Drawer (Projektvorlage) | `com.codeforge.plugin.android-navigation-drawer.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Seitenmenü mit Fragmenten und Navigation. |
| Ohne AndroidX (Projektvorlage) | `com.codeforge.plugin.android-no-androidx.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Klassische Activity ohne AndroidX. |
| Plugin · Agent-Werkzeug (Projektvorlage) | `com.codeforge.plugin.plugin-agent-tool.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Werkzeuge für den KI-Agenten (nur Sideload). Anpassen, mit ./gradlew packagePlugin bauen, installieren … |
| Plugin · Bundle (Projektvorlage) | `com.codeforge.plugin.plugin-extension-pack.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Paket, das mehrere Plugins gemeinsam installiert. Anpassen, mit ./gradlew packagePlugin bauen, install … |
| Plugin · Code (Sandbox) (Projektvorlage) | `com.codeforge.plugin.plugin-code-sandbox.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Kotlin-Plugin (API 5) mit Editor-Aktion, Befehl, Menüs, Tastenkürzel und Statusleiste, läuft isoliert … |
| Plugin · Code (voll) (Projektvorlage) | `com.codeforge.plugin.plugin-code-plugin.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Kotlin-Plugin mit Befehl, Menü und Ereignissen (nur Sideload). Anpassen, mit ./gradlew packagePlugin b … |
| Plugin · Code mit Oberfläche (UI3) (Projektvorlage) | `com.codeforge.plugin.plugin-code-ui.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Kotlin-Plugin mit Compose-Oberfläche im UI3-Stil: Seitenleisten-Ansicht „TODOs“ mit Kopf, Suche, Zeile … |
| Plugin · Farbschema (Projektvorlage) | `com.codeforge.plugin.plugin-color-theme.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: App-Farbschema (Material-3-Rollen) mit TextMate-Editor-Theme. Anpassen, mit ./gradlew packagePlugin ba … |
| Plugin · Formatierer (Projektvorlage) | `com.codeforge.plugin.plugin-formatter.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Externer Code-Formatierer (stdin → stdout). Anpassen, mit ./gradlew packagePlugin bauen, installieren … |
| Plugin · Grammatik (Projektvorlage) | `com.codeforge.plugin.plugin-grammar.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: TextMate-Grammatik: Syntaxfarben für einen eigenen Dateityp. Anpassen, mit ./gradlew packagePlugin bau … |
| Plugin · Icon-Theme (Projektvorlage) | `com.codeforge.plugin.plugin-icon-theme.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Datei- und Ordner-Icons nach Endung, Name und Ordner. Anpassen, mit ./gradlew packagePlugin bauen, ins … |
| Plugin · Projektvorlage (Projektvorlage) | `com.codeforge.plugin.plugin-project-template.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Eigene Vorlage für den Projekt-Assistenten. Anpassen, mit ./gradlew packagePlugin bauen, installieren … |
| Plugin · Snippets (Projektvorlage) | `com.codeforge.plugin.plugin-snippets.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Code-Bausteine mit Kürzel und Platzhaltern. Anpassen, mit ./gradlew packagePlugin bauen, installieren … |
| Plugin · Sprachpaket (Projektvorlage) | `com.codeforge.plugin.plugin-language-pack.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Übersetzung der App-Oberfläche. Anpassen, mit ./gradlew packagePlugin bauen, installieren und im Store … |
| Plugin · Sprachserver (Projektvorlage) | `com.codeforge.plugin.plugin-lsp-server.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Anbindung eines Language Servers (LSP) inklusive Installation. Anpassen, mit ./gradlew packagePlugin b … |
| Plugin · Terminal-Farbschema (Projektvorlage) | `com.codeforge.plugin.plugin-terminal-theme.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Farben des Terminals (Termux colors.properties). Anpassen, mit ./gradlew packagePlugin bauen, installi … |
| Plugin · Werkbank (API 9) (Projektvorlage) | `com.codeforge.plugin.plugin-code-workbench.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Kotlin-Plugin mit Werkbank-Beiträgen: Befehl mit Bedingung, Kontextmenü, Farbschema mit Schrift und Fo … |
| Plugin · Werkzeug (Projektvorlage) | `com.codeforge.plugin.plugin-tool.template` | 1.6.0 | Projektvorlagen, Projektvorlagen › JVM | Projektvorlage für Plugin-Autoren: Befehl im PT-Menü des Dateibaums (Skript, Eingabe, Zeitlimit). Anpassen, mit ./gradlew packagePlugin b … |
| Tabs (Projektvorlage) | `com.codeforge.plugin.android-tabs.template` | 1.1.0 | Projektvorlagen, Projektvorlagen › Android | Eingebaute Projektvorlage: Tabs mit ViewPager und Fragmenten. |

## Grammatiken (37)

Quelle: `plugins/content/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| C (Grammatik) | `com.codeforge.plugin.c.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für C (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| C# (Grammatik) | `com.codeforge.plugin.csharp.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für C# (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| C++ (Grammatik) | `com.codeforge.plugin.cpp.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für C++ (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| CMake (Grammatik) | `com.codeforge.plugin.cmake.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für CMake (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| CSS (Grammatik) | `com.codeforge.plugin.css.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für CSS (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| CSV (Rainbow) (Grammatik) | `com.codeforge.plugin.rainbow-csv.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für CSV (Rainbow) (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Dart (Grammatik) | `com.codeforge.plugin.dart.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Dart (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Dockerfile (Grammatik) | `com.codeforge.plugin.dockerfile.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Dockerfile (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Elixir (Grammatik) | `com.codeforge.plugin.elixir.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Elixir (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Gleam (Grammatik) | `com.codeforge.plugin.gleam.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Gleam (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Go (Grammatik) | `com.codeforge.plugin.go.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Go (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| GraphQL (Grammatik) | `com.codeforge.plugin.graphql.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für GraphQL (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Groovy / Gradle (Grammatik) | `com.codeforge.plugin.groovy.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Groovy / Gradle (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Haskell (Grammatik) | `com.codeforge.plugin.haskell.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Haskell (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| HTML (Grammatik) | `com.codeforge.plugin.html.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für HTML (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| JavaScript (Grammatik) | `com.codeforge.plugin.javascript.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für JavaScript (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Julia (Grammatik) | `com.codeforge.plugin.julia.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Julia (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Lua (Grammatik) | `com.codeforge.plugin.lua.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Lua (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Makefile (Grammatik) | `com.codeforge.plugin.makefile.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Makefile (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Markdown (Grammatik) | `com.codeforge.plugin.markdown.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Markdown (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Nix (Grammatik) | `com.codeforge.plugin.nix.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Nix (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| OCaml (Grammatik) | `com.codeforge.plugin.ocaml.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für OCaml (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| PHP (Grammatik) | `com.codeforge.plugin.php.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für PHP (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Properties / INI (Grammatik) | `com.codeforge.plugin.properties.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Properties / INI (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Protocol Buffers (Grammatik) | `com.codeforge.plugin.protobuf.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Protocol Buffers (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Python (Grammatik) | `com.codeforge.plugin.python.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Python (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Ruby (Grammatik) | `com.codeforge.plugin.ruby.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Ruby (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Rust (Grammatik) | `com.codeforge.plugin.rust.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Rust (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Shell (Grammatik) | `com.codeforge.plugin.shellscript.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Shell (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Solidity (Grammatik) | `com.codeforge.plugin.solidity.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Solidity (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| SQL (Grammatik) | `com.codeforge.plugin.sql.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für SQL (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Swift (Grammatik) | `com.codeforge.plugin.swift.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Swift (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| Terraform / HCL (Grammatik) | `com.codeforge.plugin.terraform.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für Terraform / HCL (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| TOML (Grammatik) | `com.codeforge.plugin.toml.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für TOML (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| TSV (Rainbow) (Grammatik) | `com.codeforge.plugin.rainbow-tsv.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für TSV (Rainbow) (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| TypeScript (Grammatik) | `com.codeforge.plugin.typescript.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für TypeScript (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |
| YAML (Grammatik) | `com.codeforge.plugin.yaml.grammar` | 1.0.0 | Grammatiken | Syntaxfärbung für YAML (vereinfachte TextMate-Grammatik, gilt für Dateien ohne eingebaute Grammatik). |

## Snippets (23)

Quelle: `plugins/content/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Android XML (Snippets) | `com.codeforge.plugin.xml.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für Android XML. |
| C (Snippets) | `com.codeforge.plugin.c.snippets` | 1.0.0 | Snippets | 6 Code-Snippets für C. |
| C# (Snippets) | `com.codeforge.plugin.csharp.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für C#. |
| C++ (Snippets) | `com.codeforge.plugin.cpp.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für C++. |
| Dart (Snippets) | `com.codeforge.plugin.dart.snippets` | 1.0.0 | Snippets | 7 Code-Snippets für Dart. |
| Elixir (Snippets) | `com.codeforge.plugin.elixir.snippets` | 1.0.0 | Snippets | 7 Code-Snippets für Elixir. |
| Gleam (Snippets) | `com.codeforge.plugin.gleam.snippets` | 1.0.0 | Snippets | 5 Code-Snippets für Gleam. |
| Go (Snippets) | `com.codeforge.plugin.go.snippets` | 1.0.0 | Snippets | 9 Code-Snippets für Go. |
| GraphQL (Snippets) | `com.codeforge.plugin.graphql.snippets` | 1.0.0 | Snippets | 6 Code-Snippets für GraphQL. |
| Haskell (Snippets) | `com.codeforge.plugin.haskell.snippets` | 1.0.0 | Snippets | 6 Code-Snippets für Haskell. |
| Java (Snippets) | `com.codeforge.plugin.java.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für Java. |
| JavaScript (Snippets) | `com.codeforge.plugin.javascript.snippets` | 1.0.0 | Snippets | 9 Code-Snippets für JavaScript. |
| Jetpack Compose (Snippets) | `com.codeforge.plugin.compose.snippets` | 1.0.0 | Snippets | 11 Code-Snippets für Jetpack Compose. |
| Julia (Snippets) | `com.codeforge.plugin.julia.snippets` | 1.0.0 | Snippets | 5 Code-Snippets für Julia. |
| Kotlin (Snippets) | `com.codeforge.plugin.kotlin.snippets` | 1.0.0 | Snippets | 12 Code-Snippets für Kotlin. |
| Nix (Snippets) | `com.codeforge.plugin.nix.snippets` | 1.0.0 | Snippets | 5 Code-Snippets für Nix. |
| OCaml (Snippets) | `com.codeforge.plugin.ocaml.snippets` | 1.0.0 | Snippets | 5 Code-Snippets für OCaml. |
| Python (Snippets) | `com.codeforge.plugin.python.snippets` | 1.0.0 | Snippets | 10 Code-Snippets für Python. |
| Rust (Snippets) | `com.codeforge.plugin.rust.snippets` | 1.0.0 | Snippets | 9 Code-Snippets für Rust. |
| Shell (Snippets) | `com.codeforge.plugin.shellscript.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für Shell. |
| Solidity (Snippets) | `com.codeforge.plugin.solidity.snippets` | 1.0.0 | Snippets | 6 Code-Snippets für Solidity. |
| Terraform (Snippets) | `com.codeforge.plugin.terraform.snippets` | 1.0.0 | Snippets | 6 Code-Snippets für Terraform. |
| TypeScript (Snippets) | `com.codeforge.plugin.typescript.snippets` | 1.0.0 | Snippets | 8 Code-Snippets für TypeScript. |

## Sprachpakete der Oberfläche (18)

Quelle: `plugins/content/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Dansk (Sprachpaket) | `com.codeforge.plugin.lang-da.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (77 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Español (Sprachpaket) | `com.codeforge.plugin.lang-es.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (80 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Français (Sprachpaket) | `com.codeforge.plugin.lang-fr.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (79 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Italiano (Sprachpaket) | `com.codeforge.plugin.lang-it.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (80 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Magyar (Sprachpaket) | `com.codeforge.plugin.lang-hu.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Nederlands (Sprachpaket) | `com.codeforge.plugin.lang-nl.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (74 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Norsk bokmål (Sprachpaket) | `com.codeforge.plugin.lang-nb.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (78 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Polski (Sprachpaket) | `com.codeforge.plugin.lang-pl.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Português (Brasil) (Sprachpaket) | `com.codeforge.plugin.lang-pt-br.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (80 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Suomi (Sprachpaket) | `com.codeforge.plugin.lang-fi.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Svenska (Sprachpaket) | `com.codeforge.plugin.lang-sv.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Türkçe (Sprachpaket) | `com.codeforge.plugin.lang-tr.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (82 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Čeština (Sprachpaket) | `com.codeforge.plugin.lang-cs.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (80 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Русский (Sprachpaket) | `com.codeforge.plugin.lang-ru.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (82 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| Українська (Sprachpaket) | `com.codeforge.plugin.lang-uk.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| 日本語 (Sprachpaket) | `com.codeforge.plugin.lang-ja.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (82 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| 简体中文 (Sprachpaket) | `com.codeforge.plugin.lang-zh-cn.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (82 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |
| 한국어 (Sprachpaket) | `com.codeforge.plugin.lang-ko.language` | 1.0.0 | App-Sprachen | Teilübersetzung der Oberfläche (81 Texte: Allgemeines und Dateibaum); übrige Texte bleiben in der App-Sprache. |

## Farbschemata (43)

Quelle: `plugins/themes/`, `plugins/textmate/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Android Studio (Werkbank-Stil) | `com.codeforge.plugin.android-studio.style` | 1.0.0 | Themes, Themes › Dunkel | Stellt CodeForgeMobile auf einen Schlag auf Android Studio um: Flächen, Editor-Farben, Schrift und Seitenleiste. |
| Ayu (Editor-Theme) | `com.codeforge.plugin.ayu.theme` | 1.0.0 | Themes, Themes › Dunkel | Ayu als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Ayu Dark (Farbschema) | `com.codeforge.plugin.ayu-dark.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Ayu Dark“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Catppuccin (Editor-Theme) | `com.codeforge.plugin.catppuccin.theme` | 1.0.0 | Themes, Themes › Dunkel | Catppuccin als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Catppuccin Mocha (Terminal) | `com.codeforge.plugin.catppuccin-mocha.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Catppuccin Mocha“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Cyberpunk Neon (Farbschema) | `com.codeforge.plugin.cyberpunk-neon.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Cyberpunk Neon“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Darcula (Farbschema) | `com.codeforge.plugin.darcula.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Darcula“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Dracula (Editor-Theme) | `com.codeforge.plugin.dracula.theme` | 1.0.0 | Themes, Themes › Dunkel | Dracula als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Dracula (Terminal) | `com.codeforge.plugin.dracula.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Dracula“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Eclipse (Farbschema) | `com.codeforge.plugin.eclipse.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Eclipse“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Everforest (Editor-Theme) | `com.codeforge.plugin.everforest.theme` | 1.0.0 | Themes, Themes › Dunkel | Everforest als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Feslake (Editor-Theme) | `com.codeforge.plugin.feslake.theme` | 1.0.0 | Themes, Themes › Dunkel | Feslake von KiquarSL (Xed-Editor-Theme, https://github.com/KiquarSL/xed-feslake) als Farbschema mit TextMate-Editor-Theme, Dunkel- und He … |
| Forest (Farbschema) | `com.codeforge.plugin.forest.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Forest“ aus CodeForge, als Dunkel- und Hell-Variante. |
| GitHub (Editor-Theme) | `com.codeforge.plugin.github.theme` | 1.0.0 | Themes, Themes › Dunkel | GitHub als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| GitHub Light (Farbschema) | `com.codeforge.plugin.github-light.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „GitHub Light“ aus CodeForge, als Dunkel- und Hell-Variante. |
| GitHub Light (Terminal) | `com.codeforge.plugin.github-light.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „GitHub Light“ (hell). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Gruvbox (Editor-Theme) | `com.codeforge.plugin.gruvbox.theme` | 1.0.0 | Themes, Themes › Dunkel | Gruvbox als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Gruvbox Dark (Terminal) | `com.codeforge.plugin.gruvbox-dark.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Gruvbox Dark“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Kanagawa (Editor-Theme) | `com.codeforge.plugin.kanagawa.theme` | 1.0.0 | Themes, Themes › Dunkel | Kanagawa als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Material (Editor-Theme) | `com.codeforge.plugin.material.theme` | 1.0.0 | Themes, Themes › Dunkel | Material als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Monochrome (Farbschema) | `com.codeforge.plugin.monochrome.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Monochrome“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Monokai (Farbschema) | `com.codeforge.plugin.monokai.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Monokai“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Monokai (Terminal) | `com.codeforge.plugin.monokai.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Monokai“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Night Owl (Editor-Theme) | `com.codeforge.plugin.night-owl.theme` | 1.0.0 | Themes, Themes › Dunkel | Night Owl als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Nord (Editor-Theme) | `com.codeforge.plugin.nord.theme` | 1.0.0 | Themes, Themes › Dunkel | Nord als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Nord (Terminal) | `com.codeforge.plugin.nord.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Nord“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Notepad++ (Farbschema) | `com.codeforge.plugin.notepad-plus-plus.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Notepad++“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Ocean (Farbschema) | `com.codeforge.plugin.ocean.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Ocean“ aus CodeForge, als Dunkel- und Hell-Variante. |
| One (Editor-Theme) | `com.codeforge.plugin.one.theme` | 1.0.0 | Themes, Themes › Dunkel | One als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| One Dark (Terminal) | `com.codeforge.plugin.one-dark.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „One Dark“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Quiet Light (Farbschema) | `com.codeforge.plugin.quiet-light.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Quiet Light“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Rosé Pine (Editor-Theme) | `com.codeforge.plugin.rose-pine.theme` | 1.0.0 | Themes, Themes › Dunkel | Rosé Pine als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Solarized (Editor-Theme) | `com.codeforge.plugin.solarized.theme` | 1.0.0 | Themes, Themes › Dunkel | Solarized als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Solarized Dark (Farbschema) | `com.codeforge.plugin.solarized-dark.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Solarized Dark“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Solarized Dark (Terminal) | `com.codeforge.plugin.solarized-dark.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Solarized Dark“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Solarized Light (Terminal) | `com.codeforge.plugin.solarized-light.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Solarized Light“ (hell). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Sunset (Farbschema) | `com.codeforge.plugin.sunset.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Sunset“ aus CodeForge, als Dunkel- und Hell-Variante. |
| Tokyo Night (Editor-Theme) | `com.codeforge.plugin.tokyo-night.theme` | 1.0.0 | Themes, Themes › Dunkel | Tokyo Night als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Tokyo Night (Terminal) | `com.codeforge.plugin.tokyo-night.terminal` | 1.0.0 | Themes, Themes › Terminal | Terminal-Farbschema „Tokyo Night“ (dunkel). Auswahl unter Einstellungen → Terminal → Farbschema. |
| Tomorrow (Editor-Theme) | `com.codeforge.plugin.tomorrow.theme` | 1.0.0 | Themes, Themes › Dunkel | Tomorrow als Farbschema mit TextMate-Editor-Theme, Dunkel- und Hell-Variante (Palette nachempfunden). |
| Violet (Farbschema) | `com.codeforge.plugin.violet.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „Violet“ aus CodeForge, als Dunkel- und Hell-Variante. |
| VS Code (Werkbank-Stil) | `com.codeforge.plugin.vscode.style` | 1.0.0 | Themes, Themes › Dunkel | Stellt CodeForgeMobile auf einen Schlag auf VS Code um: Flächen, Editor-Farben, Schrift und Seitenleiste. |
| VS Code Dark+ (Farbschema) | `com.codeforge.plugin.vscode-dark-plus.theme` | 1.0.0 | Themes, Themes › Dunkel | Farbschema „VS Code Dark+“ aus CodeForge, als Dunkel- und Hell-Variante. |

## Icon-Pakete (12)

Quelle: `plugins/icons/`

| Name | ID | Version | Kategorien | Beschreibung |
|---|---|---|---|---|
| Aurora (Icons) | `com.codeforge.plugin.aurora.icons` | 1.0.0 | Icon-Pakete | Modernes helles Icon-Paket: runde Kacheln, violette Ordner. |
| Coral (Icons) | `com.codeforge.plugin.coral.icons` | 1.0.0 | Icon-Pakete | Modernes helles Icon-Paket: runde Kacheln, korallenrote Ordner. |
| Ember (Icons) | `com.codeforge.plugin.ember.icons` | 1.0.0 | Icon-Pakete | Klassisches dunkles Icon-Paket mit glutroten Ordnern. |
| Frost (Icons) | `com.codeforge.plugin.frost.icons` | 1.0.0 | Icon-Pakete | Klassisches dunkles Icon-Paket mit eisblauen Ordnern. |
| Lagoon (Icons) | `com.codeforge.plugin.lagoon.icons` | 1.0.0 | Icon-Pakete | Modernes helles Icon-Paket: runde Kacheln, türkise Ordner. |
| Material Icon Theme | `com.codeforge.plugin.material-icon-theme.icons` | 5.41.0 | Icon-Pakete | Material Icon Theme (Material Extensions, MIT) für den Dateibaum: über 1100 Datei- und Ordnersymbole nach Dateiname, Endung und Ordnernam … |
| Meadow (Icons) | `com.codeforge.plugin.meadow.icons` | 1.0.0 | Icon-Pakete | Klassisches helles Icon-Paket mit grünen Ordnern. |
| Neon (Icons) | `com.codeforge.plugin.neon.icons` | 1.0.0 | Icon-Pakete | Modernes dunkles Icon-Paket: Neon-Konturen auf dunklen Kacheln. |
| Obsidian (Icons) | `com.codeforge.plugin.obsidian.icons` | 1.0.0 | Icon-Pakete | Modernes dunkles Icon-Paket: ruhige Graustufen mit Akzenten. |
| Paper (Icons) | `com.codeforge.plugin.paper.icons` | 1.0.0 | Icon-Pakete | Klassisches helles Icon-Paket: warme Ordner, weiße Seiten. |
| Sky (Icons) | `com.codeforge.plugin.sky.icons` | 1.0.0 | Icon-Pakete | Klassisches helles Icon-Paket mit blauen Ordnern. |
| Slate (Icons) | `com.codeforge.plugin.slate.icons` | 1.0.0 | Icon-Pakete | Klassisches dunkles Icon-Paket mit grauen Ordnern. |
