---
name: codeforge-architecture
description: Modulstruktur, Schichten, MVI-Muster, DI und Datenfluss von CodeForgeMobile. Laden bei neuen Features, neuen Modulen, ViewModels, Repositories oder wenn unklar ist, wo Code hingehört.
---

# Architektur

## Module (settings.gradle.kts)

```
:app                     MainActivity, NavHost (CodeForgeNavHost), WorkspaceDrawer, DI-Wiring
:core:designsystem       CodeForgeTheme, ColorSchemes, Typography, Shapes, ui3-Tokens/Bausteine
:core:ui                 gemeinsame Composables (SettingsComponents, TooltipIconButton, EmptyState, LspInfoDialog)
:core:resources          Strings (en/de), stringRes(), Icons-Ressourcen
:core:domain             Modelle, Repository-Interfaces, UseCases, IdeConfig/VsCodeMigration – ohne Android-UI
:core:data               Repository-Implementierungen (Git, PluginToolRunner, Formatter …)
:core:datastore          Proto-DataStore (AppSettings, ThemeConfig, EditorConfig, UpdatesConfig, WizardConfig)
:core:common             Dispatcher, IO (CatalogStore, CatalogSync), Erweiterungen
:core:navigation         Routen; :core:testing Fakes
:feature:*               je ein Bereich: editor, filetree, terminal, sdkmanager, settings (inkl. store/),
                         plugins, git, projectwizard, welcome, onboarding, agent, assetstudio, layoutdesigner,
                         themebuilder, build, signing, debug, search, composepreview, …
:libs:*                  Engines ohne Screens: terminal-engine (codeforge-env, SDK/Pakete), lsp-client,
                         gradle-tooling-bridge (Gradle/Flutter), plugin-api/-impl/-sandbox, ai-client, theme-kit,
                         command-palette-*, indexing-*, termux-*, template-engine, …
:plugins:code:*          mitgelieferte Code-Plugins; :plugins:templates:code-plugin Vorlage
```

Abhängigkeiten: `feature → core:domain/ui/designsystem/resources`; `libs` kennen keine Features.
Feature→Feature nur, wo bereits vorhanden (`feature:settings → feature:plugins`); sonst über Interfaces in
`core:domain` oder Routen.

## MVI je Screen

```kotlin
// Modul: :feature:<name>
@Immutable data class XUiState(val items: List<Item> = emptyList(), val isLoading: Boolean = false)
sealed interface XUiEvent { data class Select(val id: String) : XUiEvent; data object Reload : XUiEvent }
sealed interface XUiEffect { data class ShowSnackbar(val message: String) : XUiEffect }

@HiltViewModel
class XViewModel @Inject constructor(private val repo: XRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(XUiState())
    val uiState: StateFlow<XUiState> = _uiState.asStateFlow()
    private val _effect = MutableSharedFlow<XUiEffect>()
    val effect: SharedFlow<XUiEffect> = _effect.asSharedFlow()
    fun onEvent(event: XUiEvent) { /* when (event) … */ }
}
```

- `XRoute` (holt ViewModel per `hiltViewModel()`, sammelt Effekte) + `XScreen` (zustandslos, Vorschau-fähig).
- Reine Logik (Filter, Sortierung, Parser) in `object`/Top-Level-Funktionen → Unit-Tests ohne Android.
- Langläufer in `viewModelScope`, IO über injizierte Dispatcher; Datei-/Prozesszugriffe nie im Composable.
- Konfiguration: Proto-DataStore für App-Einstellungen; Datei-Konfiguration (`~/.codeforge/settings.json`,
  `lsp.json`, `<projekt>/.codeforge/workspace.json`) über `IdeConfigRepository` (Rangfolge Standard < Plugin-Seite <
  settings.json < workspace.json).
- Kataloge (`files/catalogs/`): store.json, sdk-manager.json, packages.json, update.json über `CatalogStore`/
  `CatalogSync` mit Intervall (Start/Täglich/Wöchentlich/Manuell).

## Projektdateien lesen (VFS)

Dateilisten und Inhalte des geöffneten Projekts kommen aus `ProjectVfs`/`ProjectIndexer` (`:libs:indexing-api`),
nicht aus eigenem `walkTopDown`/`listFiles`. Änderungen: `ProjectVfs.changes(root)`. Reine Kotlin-Libs nutzen
`ProjectFiles.list/readText` mit optionalem VFS. Schreiben direkt auf die Platte + `FileSyncBridge`-Meldung.
Details: `docs/dev/vfs-und-projektindex.md`.

## Neues Feature – Reihenfolge

1. Domain-Modell + Interface (`core:domain`), 2. Implementierung + Hilt-Binding, 3. UiState/Event/Effect,
4. ViewModel + Tests, 5. Composables (Skill `codeforge-compose-ui`), 6. Route im NavHost, 7. Strings, CHANGELOG.
