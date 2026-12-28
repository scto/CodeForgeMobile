# UI3-Inventar – alle Module mit Oberfläche

Automatisch erzeugt aus dem Stand `main` @ 9042af8; Stufe 0+1 umgesetzt am 2026-12-04, Stufe 2 (Seitenleiste) am 2026-12-04 (Zählung im Quelltext ohne Tests). Spalte **Stand** nach jedem
umgestellten Screen pflegen (`offen` → `teilweise` → `UI3`). Aufwand: S < 1 h, M 1–3 h, L ½–1 Tag, XL > 1 Tag.

| Modul | @Composable | Card | TopAppBar | ListItem | Chips | TextField | Dialog | Color-Literale | Aufwand | Stufe | Stand |
|---|---|---|---|---|---|---|---|---|---|---|---|
| `:app` | 25 | 0 | 3 | 1 | 0 | 0 | 3 | 0 | M | 4 (Shell) | UI3 (Shell, Kopfzeile, Plugin-Fenster, Dialoge) |
| `:plugins:code:data-viewer` | 2 | 0 | 0 | 0 | 0 | 1 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:gradle-tasks` | 1 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:ide-showcase` | 13 | 0 | 0 | 0 | 2 | 4 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:markdown-preview` | 3 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:rest-client` | 2 | 0 | 0 | 0 | 3 | 0 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:sqlite-viewer` | 2 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | S | Plugins | UI3 |
| `:plugins:code:string-editor` | 9 | 0 | 0 | 0 | 1 | 4 | 2 | 0 | S | Plugins | UI3 |
| `:core:designsystem` | 7 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 1 | UI3 |
| `:core:ui` | 45 | 0 | 4 | 0 | 1 | 0 | 1 | 3 | M | 1 | UI3 (Settings-Bausteine) |
| `:feature:agent` | 17 | 8 | 0 | 0 | 2 | 5 | 1 | 0 | M | 2 | UI3 (Panel, Verbindungen, „Mit Claude nutzen“) |
| `:feature:assetstudio` | 12 | 5 | 2 | 0 | 2 | 3 | 2 | 0 | M | 2 | UI3 (Seitenpanel und Vollbild) |
| `:feature:build` | 66 | 20 | 1 | 0 | 26 | 7 | 3 | 44 | XL | 4 | UI3 (Panel, Tabs, Tests, APK-Analyse/-Installation; Datenfarben bleiben) |
| `:feature:composepreview` | 37 | 0 | 1 | 0 | 3 | 0 | 0 | 2 | M | 3 (Vorschau-Inhalt ausnehmen) | UI3 (Rahmen; Vorschau-Inhalt ausgenommen) |
| `:feature:debug` | 13 | 1 | 0 | 0 | 2 | 8 | 3 | 7 | M | 4 | UI3 |
| `:feature:dependencies` | 8 | 0 | 1 | 0 | 4 | 3 | 0 | 0 | M | 3 | UI3 (Rahmen, Suche, Filter-Chips; Baum und Detail-Sheet unverändert) |
| `:feature:dependencyupdates` | 3 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | S | 3 | UI3 (Dialog: Panel, Versionen Mono, kompakte Buttons) |
| `:feature:editor` | 56 | 2 | 0 | 1 | 6 | 13 | 13 | 21 | L | 4 (Chrome) + Schritt 2 (Editor-Inhalt) | UI3 Chrome (Tabs, Symbolleiste, alle Sheets und Dialoge); Editor-Inhalt folgt in Schritt 2 |
| `:feature:filetree` | 18 | 0 | 0 | 7 | 0 | 4 | 9 | 9 | M | 2 | UI3 (Dateityp-Farben der Symbole bleiben) |
| `:feature:git` | 50 | 6 | 1 | 0 | 5 | 11 | 23 | 38 | L | 2 | UI3 (Diff-Farben im Inhalt bleiben) |
| `:feature:hardcodedstrings` | 5 | 1 | 1 | 0 | 5 | 2 | 1 | 0 | M | 3 | UI3 (Rahmen, Suche, Chips, Fundkarten, Aktionsleiste) |
| `:feature:j2k` | 8 | 2 | 0 | 0 | 1 | 0 | 1 | 3 | S | 3 | UI3 |
| `:feature:layoutdesigner` | 35 | 4 | 1 | 0 | 21 | 11 | 9 | 1 | L | 2 | UI3 (Rahmen, Panels, Dialoge; Designer-Fläche zeigt Nutzer-Layout) |
| `:feature:modulemaker` | 4 | 2 | 0 | 0 | 2 | 2 | 0 | 0 | S | 2 | UI3 |
| `:feature:onboarding` | 13 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | UI3 |
| `:feature:plugins` | 19 | 1 | 1 | 0 | 1 | 1 | 3 | 0 | M | 2 | UI3 |
| `:feature:projectsettings` | 24 | 1 | 0 | 0 | 1 | 0 | 0 | 8 | M | 3 | UI3 (Projekteinstellungen: Tabs, Gruppen; Projekt-Info: Rahmen, Blöcke, Kacheln; Diagrammfarben bleiben) |
| `:feature:projectwizard` | 17 | 1 | 1 | 0 | 0 | 3 | 3 | 0 | M | 3 | UI3 (Vorlagenkarten, Formular in Gruppen, CfField, Ordnerwahl-Dialog) |
| `:feature:sdkmanager` | 4 | 0 | 0 | 0 | 1 | 0 | 1 | 0 | S | 3 | UI3 (Tabs, Zeilen mit Badges, Kette als Sheet, CfDialog) |
| `:feature:search` | 7 | 0 | 0 | 0 | 3 | 4 | 1 | 0 | S | 2 | UI3 |
| `:feature:settings` | 180 | 35 | 1 | 2 | 25 | 44 | 20 | 1 | XL | 1 (automatisch) + 2 (Store, Hub-Feinschliff) | UI3 (Einstellungsseiten, Store, Suche, Hub, Dialoge) |
| `:feature:signing` | 13 | 10 | 0 | 0 | 1 | 20 | 6 | 4 | L | 3 | UI3 (Kopf, Hinweise, CfTabs, Keystore-Karten, Dialogflächen, Felder mit kleiner Form) |
| `:feature:terminal` | 2 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | S | Schritt 2 | UI3 (Kopfzeile 48 dp) |
| `:feature:themebuilder` | 20 | 3 | 0 | 0 | 3 | 4 | 2 | 0 | M | 3 (Vorschauen ausnehmen) | UI3 (Rahmen, Karten, Dialoge; Vorschauen ausgenommen) |
| `:feature:welcome` | 9 | 4 | 0 | 0 | 0 | 0 | 4 | 0 | M | 3 | UI3 (Aktionsgruppe, Projektkarten zweispaltig ab 600 dp, CfDialog) |
| `:feature:x2c` | 13 | 0 | 0 | 0 | 1 | 1 | 2 | 0 | S | 3 | UI3 |
| `:libs:agent` | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 2 | – (keine Oberfläche, nur Code-Generierung) |
| `:libs:hardcoded-strings` | 2 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | – (keine Oberfläche, nur Code-Generierung) |
| `:libs:plugin-ui-api` | 6 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 1 (API)  | UI3 (ui3-kit per api) |
| `:libs:theme-kit` | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | – (Farben bleiben) | – (Farben bleiben) |
| `:libs:x2c` | 5 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | – (keine Oberfläche, nur Code-Generierung) |
| `:plugins/project-templates` | 138 | 6 | 3 | 4 | 1 | 5 | 3 | 64 | L | – (Nutzer-Vorlagen, nicht ändern) | – |
| `:libs:termux-app` (XML: activity_termux, extra_keys, sessions_list, text_input) | – | – | – | – | – | – | – | – | M | Schritt 2 | UI3 (Sitzungs-Tabs, Drawer, Extra-Tasten-Kacheln, Eingabefeld; Terminal-Text unverändert) |
| `app/src/main/res/values*/themes.xml` (XML-Theme, Termux-Attribute) | – | – | – | – | – | – | – | – | S | Schritt 2 | UI3 (CodeForge-Schema als XML-Farben, Formen 8/12/16, Termux-Attribute) |
| `templates:code-plugin`, Plugin-SDK (`scripts/build_plugin_sdk.py`) | – | – | – | – | – | – | – | – | S | Plugins | UI3 (Vorlage „Code mit Oberfläche“, UI-SDK `codeforge-plugin-ui-sdk.jar`) |
| Web-Store `store-site/` + Doku-Seite (`docs-pages`) | – | – | – | – | – | – | – | – | M | Web | UI3 (Store und Doku-Seite: stylesheets/store.css, CodeForge-Farben, Haarlinien) |

Hinweis: `:feature:settings` hat 180 Composables, aber fast alle Seiten laufen über `SettingsScaffold`/
`SettingsGroup`/`SettingsLinkRow` aus `:core:ui` – diese sind im Vorschlag bereits umgestellt, damit werden
rund 30 Einstellungsseiten ohne eigene Änderung UI3. Color-Literale in Editor-, Terminal-, Theme-Builder- und
Vorschau-Code bleiben bewusst.

## Screens je Modul (Funktionen *Screen/*Route/*Panel/*Sheet/*Dialog/*Tab/*Bar)

- `:app`: PluginFullScreen, PluginToolWindowSheet, ProjectImportRoute, ProjectWorkspaceRoute
- `:core:ui`: EmbeddedActionsBar, LspInfoDialog, SettingsTopBar
- `:feature:agent`: AgentRoute, AgentScreen, UseWithClaudeRoute
- `:feature:assetstudio`: AssetStudioPanel, AssetStudioRoute, AssetStudioScreen
- `:feature:build`: ApkAnalyzerRoute, ApkAnalyzerScreen, BuildBottomSheet, BuildPanel, LogcatTab, OutputTab, ProblemsTab, TaskRunnerSheet, TestDetailSheet, TestsTab
- `:feature:composepreview`: ComposePreviewRoute
- `:feature:debug`: AttachAndroidDialog, BreakpointsTab, CallStackTab, DebugBottomSheet, DebugRoute, DebugScreen, EvaluateTab, JvmDebugDialog, VariablesTab
- `:feature:dependencies`: DependenciesRoute, DependenciesScreen, DependencyDetailBottomSheet
- `:feature:dependencyupdates`: DependencyUpdateDialog
- `:feature:editor`: AiAssistantSheet, AiDiffDialog, AiQuickActionsSheet, AiSettingsDialog, BreakpointsOverviewSheet, CommandPaletteSheet, ConflictBar, DocumentOutlineSheet, EditBreakpointDialog, EditorRoute, EditorSearchBar, EditorSymbolBar, HoverSheet, PluginPanelSheet, PluginRunSheet, QuickFixSheet, ReferencesSheet, RenameDialog, SaveOnCloseDialog, SignatureHelpBar, TestActionsSheet, UpdateChipDialog
- `:feature:filetree`: FileTreeRoute, RenamePlanDialog, RenamePlanningDialog
- `:feature:git`: BlameDialog, BranchesTab, ChangesTab, CommitDetailDialog, ConflictEditorDialog, DiffViewerDialog, FileHistoryDialog, GitCloneRoute, GitPanel, GitRoute, GraphTab, StashTab
- `:feature:hardcodedstrings`: HardcodedStringsRoute, HardcodedStringsScreen
- `:feature:j2k`: J2kDialog, J2kProgressScreen, J2kResultScreen
- `:feature:layoutdesigner`: BreadcrumbBar, CanvasConfigBar, LayoutDesignerRoute, LayoutFilesPanel, PalettePanel, ProblemsPanel, PropertiesPanel, SelectionBar, TreePanel, XmlPanel
- `:feature:modulemaker`: ModuleMakerRoute, ModuleMakerScreen
- `:feature:onboarding`: IntroPagerScreen, OnboardingRoute, PermissionScreen, SetupScreen
- `:feature:plugins`: DeclaredPluginSettingsRoute, InstalledPluginsPanel
- `:feature:projectsettings`: ProjectInfoRoute, ProjectInfoScreen, ProjectSettingsScreen, StackedBar
- `:feature:projectwizard`: ProjectDirectoryPickerDialog, ProjectWizardRoute, ProjectWizardScreen
- `:feature:sdkmanager`: SdkManagerRoute
- `:feature:search`: SearchRoute, SearchScreen
- `:feature:settings`: AboutBastiRoute, AboutBastiScreen, AboutSettingsRoute, AboutSettingsScreen, AiSettingsRoute, AiSettingsScreen, AppearanceRoute, BuildRunRoute, BuildRunScreen, CodeStyleSettingsRoute, ColorSchemeSettingsRoute, ComposePreviewSettingsRoute, ComposePreviewSettingsScreen, DataPrivacyRoute, DebugSettingsRoute, DebugSettingsScreen, EditorSettingsRoute, ExternalLspDialog, FormatterDialog, FormattersRoute, FormattersScreen, GitSettingsRoute, HelpRoute, HelpScreen, JvmOptionsSheet, KeymapSettingsRoute, LspFeatureSheet, LspServersRoute, LspServersScreen, PackageManagerRoute, PackageManagerScreen, ProjectsRootRoute, ProjectsRootScreen, SettingsHubRoute, SnippetSettingsRoute, SnippetSettingsScreen, StorageRoute, StoreDetailSheet, StorePackChoiceDialog, StoreRoute, StoreScreen, StoreSidebarPanel, StoreToolConfirmDialog, SymbolBarSettingsRoute, SystemInfoRoute, SystemInfoScreen, TerminalSettingsRoute, UpdatesSettingsRoute
- `:feature:signing`: SigningRoute, SigningScreen
- `:feature:terminal`: TerminalRoute
- `:feature:themebuilder`: ColorPickerDialog, ThemeBuilderRoute
- `:feature:welcome`: WelcomeRoute
- `:feature:x2c`: X2cDialog, X2cProgressScreen, X2cResultScreen

## Nachlauf 2026-12-28

Letzte Material-Bausteine ersetzt: `ListItem` → `CfListRow` (Dateibaum-Kontextmenü, Plugin-Abfragen, Test-Aktionen,
Git-Zugänge, Über-Seite), einfache `FilterChip` → `CfChip` (KI-Einstellungen, Snippets, Layout-Designer-Flags,
Compose-Vorschau, Theme-Builder-Export), vier Kopfzeilen → `SettingsTopBar` (Projekt importieren, Asset Studio,
Material-Icons, Plugin-Einstellungen), fünf Dialoge mit `CfColors.panel`.

Begründete Ausnahmen (bereits UI3-gestylt: 48 dp, `CfColors.panel`): `TopAppBar` mit eigenem Titel bzw. ohne Zurück
in Arbeitsbereich (Projektname ▾), Terminal, Layout-Designer (Varianten-Menü), APK-Analyse (Untertitel),
Compose-Vorschau, Termux-Eigenschaften (Schließen + Speichern); `FilterChip` mit Symbol oder Sperrzustand im
Layout-Designer, in der Compose-Vorschau (★-Kandidaten) und im Theme-Builder (Schlösser); Demo-Bausteine in
Theme-Builder-Vorschauen.

