# UI3-Inventar – alle Module mit Oberfläche

Automatisch erzeugt aus dem Stand `main` @ 9042af8; Stufe 0+1 umgesetzt am 2026-12-04, Stufe 2 (Seitenleiste) am 2026-12-04 (Zählung im Quelltext ohne Tests). Spalte **Stand** nach jedem
umgestellten Screen pflegen (`offen` → `teilweise` → `UI3`). Aufwand: S < 1 h, M 1–3 h, L ½–1 Tag, XL > 1 Tag.

| Modul | @Composable | Card | TopAppBar | ListItem | Chips | TextField | Dialog | Color-Literale | Aufwand | Stufe | Stand |
|---|---|---|---|---|---|---|---|---|---|---|---|
| `:app` | 25 | 0 | 3 | 1 | 0 | 0 | 3 | 0 | M | 4 (Shell) | teilweise (Stufe 2: Rail + Panel-Rahmen; Stufe 4: 48-dp-Kopfzeile) |
| `:code-plugins:data-viewer` | 2 | 0 | 0 | 0 | 0 | 1 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:gradle-tasks` | 1 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:ide-showcase` | 13 | 0 | 0 | 0 | 2 | 4 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:markdown-preview` | 3 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:rest-client` | 2 | 0 | 0 | 0 | 3 | 0 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:sqlite-viewer` | 2 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | S | Plugins | offen |
| `:code-plugins:string-editor` | 9 | 0 | 0 | 0 | 1 | 4 | 2 | 0 | S | Plugins | offen |
| `:core:designsystem` | 7 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 1 | UI3 |
| `:core:ui` | 45 | 0 | 4 | 0 | 1 | 0 | 1 | 3 | M | 1 | UI3 (Settings-Bausteine) |
| `:feature:agent` | 17 | 8 | 0 | 0 | 2 | 5 | 1 | 0 | M | 2 | UI3 (Panel; Verbindungsdialog teilweise) |
| `:feature:assetstudio` | 12 | 5 | 2 | 0 | 2 | 3 | 2 | 0 | M | 2 | teilweise (Seitenpanel UI3, Vollbild Stufe 3) |
| `:feature:build` | 66 | 20 | 1 | 0 | 26 | 7 | 3 | 44 | XL | 4 | teilweise (Panel-Kopf, Griff, Tabs, Ausgabe/Probleme/Logcat, APK-Installation) |
| `:feature:composepreview` | 37 | 0 | 1 | 0 | 3 | 0 | 0 | 2 | M | 3 (Vorschau-Inhalt ausnehmen) | offen |
| `:feature:debug` | 13 | 1 | 0 | 0 | 2 | 8 | 3 | 7 | M | 4 | offen |
| `:feature:dependencies` | 8 | 0 | 1 | 0 | 4 | 3 | 0 | 0 | M | 3 | UI3 (Rahmen, Suche, Filter-Chips; Baum und Detail-Sheet unverändert) |
| `:feature:dependencyupdates` | 3 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | S | 3 | UI3 (Dialog: Panel, Versionen Mono, kompakte Buttons) |
| `:feature:editor` | 56 | 2 | 0 | 1 | 6 | 13 | 13 | 21 | L | 4 (Chrome) + Schritt 2 (Editor-Inhalt) | UI3 Chrome (Tabs, Symbolleiste, alle Sheets und Dialoge); Editor-Inhalt folgt in Schritt 2 |
| `:feature:filetree` | 18 | 0 | 0 | 7 | 0 | 4 | 9 | 9 | M | 2 | teilweise (Kopf, Zeilen, Git-Farben; Dialoge offen) |
| `:feature:git` | 50 | 6 | 1 | 0 | 5 | 11 | 23 | 38 | L | 2 | teilweise (Panel, Tabs, Commit-Box; Dialoge offen) |
| `:feature:hardcodedstrings` | 5 | 1 | 1 | 0 | 5 | 2 | 1 | 0 | M | 3 | UI3 (Rahmen, Suche, Chips, Fundkarten, Aktionsleiste) |
| `:feature:j2k` | 8 | 2 | 0 | 0 | 1 | 0 | 1 | 3 | S | 3 | teilweise (Ergebnis-Rahmen, Karten, Buttons, Dialogfläche) |
| `:feature:layoutdesigner` | 35 | 4 | 1 | 0 | 21 | 11 | 9 | 1 | L | 2 | teilweise (Dateipanel UI3, Designer offen) |
| `:feature:modulemaker` | 4 | 2 | 0 | 0 | 2 | 2 | 0 | 0 | S | 2 | UI3 |
| `:feature:onboarding` | 13 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | teilweise (ToolchainScreen UI3, Berechtigungskarten) |
| `:feature:plugins` | 19 | 1 | 1 | 0 | 1 | 1 | 3 | 0 | M | 2 | teilweise (Seitenleiste kompakt; Store-Vollansicht in :feature:settings UI3) |
| `:feature:projectsettings` | 24 | 1 | 0 | 0 | 1 | 0 | 0 | 8 | M | 3 | UI3 (Projekteinstellungen: Tabs, Gruppen; Projekt-Info: Rahmen, Blöcke, Kacheln; Diagrammfarben bleiben) |
| `:feature:projectwizard` | 17 | 1 | 1 | 0 | 0 | 3 | 3 | 0 | M | 3 | UI3 (Vorlagenkarten, Formular in Gruppen, CfField, Ordnerwahl-Dialog) |
| `:feature:sdkmanager` | 4 | 0 | 0 | 0 | 1 | 0 | 1 | 0 | S | 3 | UI3 (Tabs, Zeilen mit Badges, Kette als Sheet, CfDialog) |
| `:feature:search` | 7 | 0 | 0 | 0 | 3 | 4 | 1 | 0 | S | 2 | UI3 |
| `:feature:settings` | 180 | 35 | 1 | 2 | 25 | 44 | 20 | 1 | XL | 1 (automatisch) + 2 (Store, Hub-Feinschliff) | teilweise (Stufe 1: Einstellungsseiten über :core:ui; Store-Vollansicht und Seitenleisten-Suche UI3; Hub-Feinschliff offen) |
| `:feature:signing` | 13 | 10 | 0 | 0 | 1 | 20 | 6 | 4 | L | 3 | UI3 (Kopf, Hinweise, CfTabs, Keystore-Karten, Dialogflächen, Felder mit kleiner Form) |
| `:feature:terminal` | 2 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | S | Schritt 2 | offen |
| `:feature:themebuilder` | 20 | 3 | 0 | 0 | 3 | 4 | 2 | 0 | M | 3 (Vorschauen ausnehmen) | teilweise (Rahmen, Dialogflächen) |
| `:feature:welcome` | 9 | 4 | 0 | 0 | 0 | 0 | 4 | 0 | M | 3 | UI3 (Aktionsgruppe, Projektkarten zweispaltig ab 600 dp, CfDialog) |
| `:feature:x2c` | 13 | 0 | 0 | 0 | 1 | 1 | 2 | 0 | S | 3 | teilweise (Dialogflächen) |
| `:libs:agent` | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 2 | offen |
| `:libs:hardcoded-strings` | 2 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | offen |
| `:libs:plugin-ui-api` | 6 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 1 (API)  | UI3 (ui3-kit per api) |
| `:libs:theme-kit` | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | – (Farben bleiben) | offen |
| `:libs:x2c` | 5 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | S | 3 | offen |
| `:project-templates` | 138 | 6 | 3 | 4 | 1 | 5 | 3 | 64 | L | – (Nutzer-Vorlagen, nicht ändern) | offen |
| `:libs:termux-app` (XML: activity_termux, extra_keys, sessions_list, text_input) | – | – | – | – | – | – | – | – | M | Schritt 2 | offen |
| `app/src/main/res/values*/themes.xml` (XML-Theme, Termux-Attribute) | – | – | – | – | – | – | – | – | S | Schritt 2 | offen |
| `templates:code-plugin`, Plugin-SDK (`scripts/build_plugin_sdk.py`) | – | – | – | – | – | – | – | – | S | Plugins | offen |
| Web-Store `store-site/` + Doku-Seite (`docs-pages`) | – | – | – | – | – | – | – | – | M | Web | offen |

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
