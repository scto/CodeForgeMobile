@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)

/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor

import com.codeforge.core.domain.extension.ide.availableIn
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.datastore.proto.AppSettings
import com.codeforge.core.domain.editor.SymbolBarConfig
import com.codeforge.core.domain.extension.ActivationEvents
import com.codeforge.core.domain.extension.hasFeature
import com.codeforge.core.domain.model.CfmOpenFile
import com.codeforge.core.domain.model.LspCodeAction
import com.codeforge.core.domain.model.LspCommand
import com.codeforge.core.domain.model.LspDocumentSymbol
import com.codeforge.core.domain.model.LspLocation
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.model.LspWorkspaceEdit
import com.codeforge.core.domain.model.UnifiedFormatOptions
import com.codeforge.core.domain.repository.BreakpointRepository
import com.codeforge.core.domain.repository.CodeFormatterRepository
import com.codeforge.core.domain.repository.ComposeSourceAnalyzer
import com.codeforge.core.domain.repository.DebugRepository
import com.codeforge.core.domain.repository.FileSystemRepository
import com.codeforge.core.domain.repository.LspClientRepository
import com.codeforge.core.domain.repository.WorkspaceRepository
import com.codeforge.core.domain.usecase.OpenFileUseCase
import com.codeforge.core.navigation.ActiveComposableFile
import com.codeforge.core.navigation.ActiveComposablePreviewBridge
import com.codeforge.core.navigation.FileSyncBridge
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.core.navigation.TestRunRequestBridge
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.feature.editor.lsp.LspCompletionProvider
import com.codeforge.feature.editor.lsp.LspSessionController
import com.codeforge.feature.editor.outline.SymbolOutlineExtractor
import com.codeforge.feature.editor.overlay.TestActionsState
import com.codeforge.feature.editor.overlay.TestCommands
import com.codeforge.feature.editor.overlay.TestGutterAction
import com.codeforge.feature.editor.overlay.TestModuleResolver
import com.codeforge.feature.editor.overlay.TestTarget
import com.codeforge.feature.editor.palette.codeActionKindRank
import com.codeforge.feature.editor.plugin.BuiltInEditorActions
import com.codeforge.feature.editor.plugin.PluginEditorBridge
import com.codeforge.feature.editor.plugin.PreviewAsPanel
import com.codeforge.feature.editor.plugin.definitions
import com.codeforge.feature.editor.plugin.discoverTests
import com.codeforge.feature.editor.plugin.references
import com.codeforge.feature.editor.plugin.rename
import com.codeforge.feature.editor.plugin.runTests
import com.codeforge.feature.editor.textmate.TextMateAssetLoader
import com.codeforge.libs.command_palette_api.PaletteAction
import com.codeforge.libs.command_palette_api.PaletteCategory
import com.codeforge.libs.command_palette_api.PaletteContext
import com.codeforge.libs.command_palette_api.PaletteItem
import com.codeforge.libs.command_palette_api.PalettePluginCommand
import com.codeforge.libs.dependency_updater_api.DependencyUpdate
import com.codeforge.libs.dependency_updater_api.DependencyUpdateRepository
import com.codeforge.libs.indexing_api.FileNameMatcher
import com.codeforge.libs.indexing_api.ProjectVfs
import com.codeforge.libs.lsp_client.LspWorkspaceEditApplier
import com.codeforge.libs.lsp_client.WorkspaceEditException
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.PluginDiagnostic
import com.codeforge.libs.plugin_api.RunConsole
import com.codeforge.libs.plugin_ui_api.PluginPanel
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ViewModel des Editors: Tabs, Speichern, LSP, Suche, Haltepunkte, KI und Plugins. */
@HiltViewModel
class EditorViewModel @Inject constructor(
    private val openFileUseCase: OpenFileUseCase,
    private val lspClient: LspClientRepository,
    private val lspSessionController: LspSessionController,
    private val composeSourceAnalyzer: ComposeSourceAnalyzer,
    private val previewBridge: ActiveComposablePreviewBridge,
    private val settingsRepository: SettingsRepository,
    private val openFileRequestBridge: OpenFileRequestBridge,
    private val fileSystemRepository: FileSystemRepository,
    private val updateRepository: DependencyUpdateRepository,
    private val fileSyncBridge: FileSyncBridge,
    private val codeFormatterRepository: CodeFormatterRepository,
    private val snippetRepository: com.codeforge.core.domain.repository.SnippetRepository = com.codeforge.core.domain.repository.NoOpSnippetRepository,
    private val testRunRequestBridge: TestRunRequestBridge? = null,
    private val breakpointRepository: BreakpointRepository? = null,
    private val debugRepository: DebugRepository? = null,
    private val aiRepository: com.codeforge.core.domain.repository.AiRepository? = null,
    private val aiProvider: com.codeforge.core.domain.ai.AiProvider? = null,
    private val workspaceRepository: WorkspaceRepository? = null,
    private val gitRepository: com.codeforge.core.domain.repository.GitRepository? = null,
    private val pluginEvents: com.codeforge.core.domain.extension.PluginEventSink = com.codeforge.core.domain.extension.NoOpPluginEventSink,
    private val pluginUi: com.codeforge.core.domain.extension.PluginUiRepository? = null,
    private val extensionRegistry: com.codeforge.core.domain.extension.registry.ExtensionRegistry? = null,
    private val pluginLogs: com.codeforge.core.domain.extension.PluginLogRepository? = null,
    private val contributionRepository: com.codeforge.core.domain.extension.ContributionRepository? = null,
    private val ideEditor: com.codeforge.core.domain.extension.ide.IdeEditorBridge? = null,
    private val ideCommands: com.codeforge.core.domain.extension.ide.IdeCommandRegistry? = null,
    private val ideStatusBar: com.codeforge.core.domain.extension.ide.IdeStatusBar? = null,
    // Befehlspalette (Anbieter je Bereich, :libs:command-palette-impl); leer in Tests ohne Hilt.
    private val commandPalette: com.codeforge.libs.command_palette_api.CommandPalette =
        com.codeforge.libs.command_palette_api.CommandPalette.EMPTY,
    // Virtuelles Dateisystem: Projektindex für „Datei schnell öffnen“, ungespeicherte Puffer für Suche/Agent.
    private val projectVfs: ProjectVfs? = null,
    // Fehlende Programme der Plugins: deren Befehle bleiben aus der Palette.
    private val pluginToolRunner: com.codeforge.core.domain.extension.PluginToolRunner? = null,
    private val ideConfig: com.codeforge.core.domain.config.IdeConfigRepository? = null,
) : ViewModel() {

    // Plugins, deren Programme (`requires`) fehlen; neu berechnet bei geänderten Beiträgen und beim Öffnen der Palette.
    private val pluginsMissingTools = MutableStateFlow<Set<String>>(emptySet())

    // Ungespeicherte Puffer offener Tabs für Suche, Agent und Scanner sichtbar machen (VFS-Überlagerung).
    private val bufferRegistration: AutoCloseable? = projectVfs?.registerBufferSource { path ->
        _uiState.value.openFiles.firstOrNull { it.isDirty && File(it.path).absoluteFile.normalize().path == path }?.content
    }
    private var quickOpenJob: Job? = null
    private var hoverPopupJob: Job? = null

    // Ressourcenwerte je res-Ordner: Stempel (jüngste Änderung) und Index.
    private val resourceIndexCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, com.codeforge.core.domain.android.AndroidResources.Index>>()

    // Plugin-API 5: Editor-Zustand, Aufträge und Befehle `cfm.editor.*`; `null` ohne Plugin-System (Tests).
    private val ideConnector: com.codeforge.feature.editor.plugin.EditorIdeConnector? = ideEditor?.let {
        com.codeforge.feature.editor.plugin.EditorIdeConnector(viewModelScope, it, ideCommands, IdeEditorActions())
    }
    private val caretFlow = MutableStateFlow<CaretSnapshot?>(null)

    /**
     * WICHTIG: Eigenschaften, auf die in Coroutinen zugegriffen wird, die im `init`-Block gestartet
     * werden (wie z. B. in [observeUpdateAnnotations]), MÜSSEN VOR dem `init`-Block deklariert werden!
     *
     * Grund: `viewModelScope.launch` verwendet zur Laufzeit `Dispatchers.Main.immediate`. Läuft der
     * Aufrufer auf dem Main-Thread (wie bei der Instanziierung des ViewModels via Hilt/Compose),
     * wird der Coroutinen-Block SOFORT synchron innerhalb des Konstruktors ausgeführt.
     * Da Kotlin Eigenschaften streng in Deklarationsreihenfolge initialisiert, sind Eigenschaften,
     * die unterhalb von `init` deklariert sind, zu diesem Zeitpunkt noch `null` im Java-Bytecode.
     */
    private val projectRoot = MutableStateFlow<String?>(null)

    // Editor-Aktionen aus dem Register (eingebaute und von Plugins); `null` ohne Plugin-System (Tests).
    private val editorActions: PluginEditorBridge? = extensionRegistry?.let { registry ->
        BuiltInEditorActions.ensureRegistered(registry)
        PluginEditorBridge(registry, pluginLogs)
    }
    private var lastCaret: CaretSnapshot? = null

    private val _uiState = MutableStateFlow(EditorUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    /** Eingebaute Konverter J2K/X2C an/aus (Editor-Einstellungen → Projekt-Indexierung). */
    val converters: StateFlow<ConverterToggles> = settingsRepository.appSettings
        .map { ConverterToggles(j2k = !it.editor.j2KDisabled, x2c = !it.editor.x2CDisabled) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(CONVERTER_STOP_TIMEOUT_MS), ConverterToggles())

    /** Debugger (Haltepunkte, Debug-Leiste) nur mit installiertem und aktiviertem Debugger-Plugin. */
    val debuggerEnabled: StateFlow<Boolean> = contributionRepository?.contributions
        ?.map { it.hasFeature(com.codeforge.core.domain.extension.AppFeature.DEBUGGER) }
        ?.distinctUntilChanged()
        ?.stateIn(
            viewModelScope,
            kotlinx.coroutines.flow.SharingStarted.Eagerly,
            contributionRepository.contributions.value.hasFeature(com.codeforge.core.domain.extension.AppFeature.DEBUGGER)
        )
        ?: MutableStateFlow(false)

    private val _effect = MutableSharedFlow<EditorUiEffect>()

    private val callHierarchy by lazy {
        com.codeforge.feature.editor.callhierarchy.CallHierarchyController(
            scope = viewModelScope,
            lsp = lspClient,
            read = { _uiState.value.callHierarchy },
            write = { change -> _uiState.update { it.copy(callHierarchy = change(it.callHierarchy)) } },
            onMissing = { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.call_hierarchy_none))) },
        )
    }
    /** Einmalige Effekte. */
    val effect: SharedFlow<EditorUiEffect> = _effect.asSharedFlow()

    /** Von Code-Plugins registrierte Befehle bzw. Menüeinträge (leer ohne Plugin-System). */
    val pluginCommands: StateFlow<List<com.codeforge.core.domain.extension.PluginCommandInfo>> =
        pluginUi?.commands ?: MutableStateFlow(emptyList())
    /** Menüeinträge, die Plugins beisteuern. */
    val pluginMenuEntries: StateFlow<List<com.codeforge.core.domain.extension.PluginMenuEntry>> =
        pluginUi?.menuEntries ?: MutableStateFlow(emptyList())

    init {
        // Nachrichten von Plugins (showMessage) als Snackbar zeigen.
        pluginUi?.let { ui -> viewModelScope.launch { ui.messages.collect { _effect.emit(EditorUiEffect.ShowSnackbar(it)) } } }
    }

    init {
        editorActions?.let(::observeLineAnnotations)
    }

    init {
        // Fehlende Programme neu bestimmen, sobald Plugins dazukommen oder wegfallen.
        contributionRepository?.let { repo ->
            viewModelScope.launch { repo.contributions.map { c -> c.requires.size }.distinctUntilChanged().collect { refreshMissingTools() } }
        }
    }

    init {
        // Ergebnis der genauen Vorschau (gerendert/fehlgeschlagen) an den @Preview-Randsymbolen zeigen.
        viewModelScope.launch {
            previewBridge.renderStatus.collect { all ->
                _uiState.update { state ->
                    val status = state.activeFile?.path?.let(all::get).orEmpty()
                    val gutter = state.previewGutter.map { it.copy(status = status[it.functionName]) }
                    if (gutter == state.previewGutter) state else state.copy(previewGutter = gutter)
                }
            }
        }
    }

    init {
        // Plugin-API 5: Zustand an die Brücke, Aufträge bearbeiten, Statusleiste der Plugins zeigen.
        ideConnector?.let { connector ->
            connector.start()
            viewModelScope.launch {
                kotlinx.coroutines.flow.combine(_uiState, caretFlow) { s, caret ->
                    com.codeforge.core.domain.extension.ide.IdeEditorSnapshot(
                        path = s.activeFile?.path,
                        text = s.activeFile?.content.orEmpty(),
                        caret = caret?.cursor ?: 0,
                        selectionStart = caret?.selectionStart ?: 0,
                        selectionEnd = caret?.selectionEnd ?: 0,
                        dirty = s.activeFile?.isDirty == true,
                        openFiles = s.openFiles.map { it.path }
                    )
                }.distinctUntilChanged().collect(connector::publish)
            }
        }
        ideStatusBar?.let { bar -> viewModelScope.launch { bar.items.collect { items -> _uiState.update { it.copy(statusItems = items) } } } }
        // contributes.menus/keybindings: je aktive Datei und Auswahl nach `when` filtern.
        contributionRepository?.let { repo ->
            viewModelScope.launch {
                kotlinx.coroutines.flow.combine(
                    repo.contributions,
                    _uiState.map { it.activeFile?.path }.distinctUntilChanged(),
                    caretFlow.map { it != null && it.selectionStart != it.selectionEnd }.distinctUntilChanged()
                ) { c, path, hasSelection ->
                    val root = projectRoot.value
                    val ctx = com.codeforge.core.domain.extension.ide.IdeMenus.fileContext(
                        path, projectOpen = root != null, gitRepo = root != null && File(root, ".git").exists(), hasSelection = hasSelection
                    )
                    val items = com.codeforge.core.domain.extension.ide.IdeMenus.items(
                        com.codeforge.core.domain.extension.ide.MenuPlaces.EDITOR_CONTEXT, c.menus, c.commands
                    )
                    com.codeforge.core.domain.extension.ide.IdeMenus.visible(items, ctx) to
                        com.codeforge.core.domain.extension.ide.IdeMenus.keybindings(c.keybindings, ctx)
                }.collect { (menu, keys) -> _uiState.update { it.copy(pluginMenuItems = menu, pluginKeybindings = keys) } }
            }
        }
    }

    private var syncWorkspaceJob: Job? = null
    private var pluginRunJob: Job? = null
    // Ergebnis des letzten Laufs je Plugin-Test: "Pfad|Name" → bestanden.
    private val pluginTestResults = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private var pendingCloseAction: (() -> Unit)? = null

    /** Dokumentversion je Pfad, für LSP `textDocument/didChange` (versionierte Syncs). */
    private val documentVersions = mutableMapOf<String, Int>()

    /** Zuletzt angewendete Rückgängig-Aktion (z. B. für Rename). */
    private var lastUndoAction: (suspend () -> Unit)? = null

    /** Gecachte AppSettings für Format on Save etc. */
    private var currentAppSettings: AppSettings? = null
    // Editor-Darstellung je Ordner: App-Einstellungen als Basis, darüber `editor` der Ordner-Ebene der aktiven Datei.
    @Volatile private var baseDisplay: EditorDisplaySettings? = null
    @Volatile private var folderEditor: Map<String, String> = emptyMap()


    /** Zuletzt gemeldete, nicht dismissed Updates des Projekts (Basis für „Update All“). */
    private var pendingUpdates: List<DependencyUpdate> = emptyList()

    /** Vom Composable konsumiert, um LSP- und Snippet-Completion-Vorschläge in [LspAwareLanguage] einzuspeisen. */
    val completionProvider = LspCompletionProvider(
        lspClient,
        snippetRepository,
        activePathProvider = { _uiState.value.activeFile?.path },
        extraCompletions = { path, line, col ->
            val bridge = editorActions
            val ctx = editorContextAt(path, line, col)
            if (bridge == null || ctx == null) emptyList() else bridge.completions(ctx)
        }
    )

    private var breakpointObservationJob: Job? = null
    private var aiStreamJob: Job? = null
    private val aiFileBackups = mutableMapOf<String, String>()

    init {
        // Dateiänderungen außerhalb des Editors (Terminal, Git, Agent …) aus dem Projektindex an die Sprachserver.
        val vfs = projectVfs
        if (vfs != null) {
            viewModelScope.launch {
                projectRoot.filterNotNull().flatMapLatest { root -> vfs.changes(root).map { root to it } }.collect { (root, change) ->
                    val changes = change.added.map { it to WATCHED_CREATED } + change.modified.map { it to WATCHED_CHANGED } +
                        change.removed.map { it to WATCHED_DELETED }
                    runCatching { lspClient.didChangeWatchedFiles(root, changes) }
                }
            }
        }
    }

    init {
        observeGitGutter()
        observeSavedFiles()
        setupOpenDocumentsProvider()
        observeSettings()
        observeDiagnostics()
        observeLspSession()
        observeLspSessions()
        observeOpenFileRequests()
        observeJumpRequests()
        observeFlushRequests()
        observeExternalChanges()
        observeDirectoryChanges()
        observeUpdateAnnotations()
        observePluginTests()
        observeInlayHints()
        observeSemanticTokens()
        observeFolderEditor()
        observeLspExtras()
        observeServerCapabilities()
        setupApplyEditHandler()
        observeBreakpoints()
        observeDebugState()
        observeAiSettings()
    }

    private fun setupOpenDocumentsProvider() {
        lspSessionController.setOpenDocumentsProvider(object : com.codeforge.core.domain.repository.OpenDocumentsProvider {
            override fun getOpenDocuments(): List<com.codeforge.core.domain.repository.OpenDocumentInfo> {
                return _uiState.value.openFiles.map { file ->
                    com.codeforge.core.domain.repository.OpenDocumentInfo(
                        path = file.path,
                        languageId = languageIdFor(file.path),
                        content = file.content
                    )
                }
            }
        })
    }

    private fun observeLspSessions() = viewModelScope.launch {
        lspSessionController.sessionInfos.collect { list ->
            _uiState.update { it.copy(runningLspSessions = list) }
        }
    }

    private fun observeServerCapabilities() = viewModelScope.launch {
        lspClient.serverCapabilities.collect { caps ->
            _uiState.update { it.copy(serverCapabilities = caps) }
        }
    }

    private fun setupApplyEditHandler() {
        lspClient.applyEditHandler = { edit ->
            handleWorkspaceEditFromLsp(edit)
        }
    }

    private suspend fun handleWorkspaceEditFromLsp(edit: LspWorkspaceEdit): Boolean {
        val applier = createApplier()
        return applier.apply(edit).fold(
            onSuccess = { result ->
                fileSyncBridge.notifyExternalChange(result.changedFiles)
                lastUndoAction = result.undo
                _effect.emit(
                    EditorUiEffect.ShowSnackbar(
                        message = Res.string(R.string.lsp_rename_applied, result.totalEdits, result.changedFiles.size),
                        actionLabel = Res.string(R.string.lsp_rename_undo),
                        onAction = {
                            viewModelScope.launch {
                                lastUndoAction?.invoke()
                                _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_rename_undone)))
                            }
                        }
                    )
                )
                true
            },
            onFailure = { e ->
                _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_edit_rollback_failed, e.message.orEmpty())))
                false
            }
        )
    }

    private fun createApplier(): LspWorkspaceEditApplier {
        return LspWorkspaceEditApplier(
            getOpenFileContent = { path ->
                val norm = normalize(path)
                _uiState.value.openFiles.firstOrNull { normalize(it.path) == norm }?.content
            },
            updateOpenFileContent = { path, newContent ->
                updateBufferForPath(path, newContent)
            }
        )
    }

    private fun updateBufferForPath(path: String, newContent: String) {
        val norm = normalize(path)
        _uiState.update { s ->
            val updated = s.openFiles.map { f ->
                if (normalize(f.path) == norm) {
                    f.copy(content = newContent, isDirty = true)
                } else f
            }
            s.copy(openFiles = updated)
        }
        val nextVer = (documentVersions[path] ?: 1) + 1
        documentVersions[path] = nextVer
        viewModelScope.launch { lspClient.didChange(path, newContent, nextVer) }
        if (_uiState.value.activeFile?.let { normalize(it.path) == norm } == true) {
            publishActiveFileToBridge()
        }
    }

    /**
     * Berechnet die Update-Chips für die aktive Datei aus dem LIVE-Puffer (leicht verzögert, damit
     * nicht jeder Tastendruck neu geparst wird) und dem Update-Zustand des Projekts.
     */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private fun observeUpdateAnnotations() = viewModelScope.launch {
        projectRoot.filterNotNull().flatMapLatest { root ->
            combine(
                updateRepository.observe(root),
                _uiState.map { s -> s.activeFile?.let { it.path to it.content } }.distinctUntilChanged().debounce(250)
            ) { state, active -> Triple(root, state, active) }
        }.collect { (root, state, active) ->
            pendingUpdates = state.pending
            val annotations = if (active == null) emptyList()
            else withContext(Dispatchers.Default) { updateRepository.annotate(root, active.first, active.second) }
            _uiState.update {
                it.copy(
                    updateAnnotations = annotations,
                    updateAnnotationsPath = active?.first,
                    pendingUpdateCount = state.pending.size
                )
            }
        }
    }

    /** Fremdmodul (Update-Dialog) bittet vor einer Dateiänderung darum, ungespeicherte Puffer zu sichern. */
    private fun observeFlushRequests() = viewModelScope.launch {
        fileSyncBridge.flushRequests.collect { request ->
            val wanted = request.paths.map(::normalize).toSet()
            val targets = if (request.directory) {
                _uiState.value.openFiles.map { normalize(it.path) }.filter { f -> wanted.any { dir -> isUnder(f, dir) } }.toSet()
            } else wanted
            persistDirty(targets)
            request.done.complete(Unit)
        }
    }

    /** Dateien wurden extern geändert (z. B. Version aktualisiert) → betroffene offene Tabs neu laden. */
    private fun observeExternalChanges() = viewModelScope.launch {
        fileSyncBridge.externalChanges.collect { changed ->
            val normalized = changed.map(::normalize).toSet()
            _uiState.value.openFiles.filter { normalize(it.path) in normalized }.forEach { reloadFile(it.path) }
        }
    }

    /** Ordner wurde extern verändert (Git) → alle offenen Tabs darunter neu laden; gelöschte Dateien bleiben unverändert offen. */
    private fun observeDirectoryChanges() = viewModelScope.launch {
        fileSyncBridge.directoryChanges.collect { dir ->
            val root = normalize(dir)
            _uiState.value.openFiles.filter { isUnder(normalize(it.path), root) && File(it.path).isFile }.forEach { reloadFile(it.path) }
        }
    }

    private fun isUnder(path: String, dir: String): Boolean = path == dir || path.startsWith(dir.trimEnd('/') + "/")

    private suspend fun reloadFile(path: String) {
        openFileUseCase(path).onSuccess { file ->
            _uiState.update { s ->
                s.copy(openFiles = s.openFiles.map { if (it.path == path) it.copy(content = file.content, isDirty = false) else it })
            }
            val nextVersion = (documentVersions[path] ?: 1) + 1
            documentVersions[path] = nextVersion
            lspClient.didChange(path, file.content, nextVersion)
            if (_uiState.value.activeFile?.path == path) publishActiveFileToBridge()
        }
    }

    /** Schreibt ungespeicherte Puffer der [normalizedPaths] auf die Platte. `false`, wenn ein Schreibvorgang scheiterte. */
    private suspend fun persistDirty(normalizedPaths: Set<String>): Boolean {
        var ok = true
        for (file in _uiState.value.openFiles.filter { it.isDirty && normalize(it.path) in normalizedPaths }) {
            fileSystemRepository.writeFile(file.path, file.content)
                .onSuccess {
                    _uiState.update { s ->
                        s.copy(openFiles = s.openFiles.map { f ->
                            if (f.path == file.path && f.content == file.content) f.copy(isDirty = false) else f
                        })
                    }
                    pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.FileSaved(file.path))
                }
                .onFailure {
                    ok = false
                    _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_speichern_fehlgeschlagen, it.message.orEmpty())))
                }
        }
        if (ok) {
            scheduleWorkspaceSync()
        }
        return ok
    }

    private fun saveActive() = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val ext = active.path.substringAfterLast('.', "").lowercase()
        val editorSettings = currentAppSettings?.editor
        val shouldFormat = when (ext) {
            "kt", "kts" -> editorSettings?.formatOnSaveKotlin == true
            "java" -> editorSettings?.formatOnSaveJava == true
            "xml" -> editorSettings?.formatOnSaveXml == true
            "json" -> editorSettings?.formatOnSaveJson == true
            else -> false
        }
        if (shouldFormat) {
            // Formatierung darf das Speichern nie blockieren (Timeout/Fehler -> trotzdem speichern).
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(5_000) {
                    formatCodeInternal(range = null, silentIfUnchanged = true)
                }
            }
        }
        val currentActive = _uiState.value.activeFile ?: return@launch
        if (persistDirty(setOf(normalize(currentActive.path)))) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_gespeichert)))
        }
    }

    private fun applyUpdates(updates: List<DependencyUpdate>) {
        val root = projectRoot.value ?: return
        if (updates.isEmpty() || _uiState.value.isApplyingUpdate) return
        _uiState.update { it.copy(isApplyingUpdate = true) }
        viewModelScope.launch {
            val paths = updates.flatMap { u -> u.locations.map { normalize(it.filePath) } }.toSet()
            if (!persistDirty(paths)) {
                _uiState.update { it.copy(isApplyingUpdate = false) }
                return@launch
            }
            updateRepository.apply(root, updates)
                .onSuccess { result ->
                    fileSyncBridge.notifyExternalChange(result.changedFiles)
                    val message = if (result.failed.isEmpty()) Res.string(R.string.editor_update_angewendet, result.applied.size)
                    else Res.string(R.string.editor_angewendet_fehlgeschlagen, result.applied.size, result.failed.size, result.failed.first().second)
                    _effect.emit(EditorUiEffect.ShowSnackbar(message))
                }
                .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_update_fehlgeschlagen, it.message.orEmpty()))) }
            _uiState.update { it.copy(isApplyingUpdate = false, updateDialog = null) }
        }
    }

    private fun normalize(path: String): String = File(path).absoluteFile.normalize().path

    private fun observeOpenFileRequests() = viewModelScope.launch {
        openFileRequestBridge.openRequests.collect { path -> openFile(path) }
    }

    private fun observeBreakpoints() = viewModelScope.launch {
        projectRoot.collect { root ->
            breakpointObservationJob?.cancel()
            if (root != null && breakpointRepository != null) {
                breakpointObservationJob = viewModelScope.launch {
                    breakpointRepository.getBreakpoints(root).collect { bpsMap ->
                        _uiState.update { it.copy(breakpointsByPath = bpsMap) }
                    }
                }
            } else {
                _uiState.update { it.copy(breakpointsByPath = emptyMap()) }
            }
        }
    }

    private fun observeDebugState() = viewModelScope.launch {
        debugRepository?.state?.collect { sessionState ->
            when (sessionState) {
                is com.codeforge.core.domain.model.DebugSessionState.Paused -> {
                    val topFrame = sessionState.frames.firstOrNull()
                    _uiState.update {
                        it.copy(
                            pausedLine = topFrame?.line,
                            pausedPath = topFrame?.path
                        )
                    }
                }
                else -> {
                    _uiState.update {
                        it.copy(
                            pausedLine = null,
                            pausedPath = null
                        )
                    }
                }
            }
        }
    }

    private fun observeJumpRequests() = viewModelScope.launch {
        openFileRequestBridge.jumpRequests.collect { target ->
            _uiState.update { it.copy(pendingJump = target) }
        }
    }

    /** Aktueller Stand der Konverter-Schalter (für den Auto-Scan beim Öffnen). */
    suspend fun converterToggles(): ConverterToggles =
        settingsRepository.appSettings.first().editor.let { ConverterToggles(j2k = !it.j2KDisabled, x2c = !it.x2CDisabled) }

    /** `false`, wenn der Nutzer die automatische Projekt-Indexierung abgeschaltet hat (Editor-Einstellungen). */
    suspend fun isProjectIndexingEnabled(): Boolean =
        !settingsRepository.appSettings.first().editor.projectIndexingDisabled

    private fun observeSettings() = viewModelScope.launch {
        settingsRepository.appSettings.collect { settings ->
            currentAppSettings = settings
            _uiState.update {
                it.copy(
                    gitGutterEnabled = !settings.git.gutterMarkersDisabled,
                    conflictDetectionEnabled = !settings.git.conflictDetectionDisabled,
                    keymapOverrides = settings.editor.keymapOverridesMap,
                    doubleShiftPalette = settings.editor.doubleShiftPalette,
                    symbolBarEntries = SymbolBarConfig.decode(settings.editor.symbolBarJson),
                    symbolBarEnabled = !settings.editor.symbolBarHidden,
                    symbolBarLanguageExtras = !settings.editor.symbolBarLanguageExtrasDisabled,
                    displaySettings = withFolderOverrides(EditorDisplaySettings(
                        tabSize = settings.editor.tabSize.takeIf { v -> v > 0 } ?: 4,
                        useTreeSitter = settings.editor.useTreeSitter,
                        textmateTheme = settings.editor.textmateTheme.ifBlank { TextMateAssetLoader.DEFAULT_DARK_THEME },
                        fontSizeSp = settings.editor.fontSize.takeIf { v -> v > 0 }?.toFloat() ?: 14f,
                        fontFamilyAssetPath = settings.editor.fontFamily,
                        wordWrap = settings.editor.wordWrap,
                        showNonPrintableChars = settings.editor.showNonPrintableChars,
                        stickyScrollEnabled = settings.editor.stickyScrollEnabled,
                        magnifierEnabled = settings.editor.magnifierEnabled,
                        icuWordSelection = !settings.editor.icuWordSelectionDisabled,
                        fontLigatures = !settings.editor.fontLigaturesDisabled,
                        softTabs = !settings.editor.hardTabs,
                        deleteEmptyLineFast = !settings.editor.deleteEmptyLineFastDisabled,
                        backspaceDeletesTab = !settings.editor.backspaceDeletesTabDisabled,
                        symbolPairAutocompleteEnabled = settings.editor.symbolPairAutocompleteEnabled,
                        codeFoldingEnabled = !settings.editor.codeFoldingDisabled,
                        minimapEnabled = settings.editor.minimapEnabled,
                        rainbowBracketsEnabled = settings.editor.rainbowBracketsEnabled,
                        pinchToZoomEnabled = settings.editor.pinchToZoomEnabled,
                        desktopShortcutsEnabled = settings.editor.desktopShortcutsEnabled,
                        showLineNumbers = !settings.editor.lineNumbersHidden,
                        pinLineNumbers = settings.editor.pinLineNumbers,
                        cursorAnimationEnabled = !settings.editor.cursorAnimationDisabled,
                        lineSpacingPercent = settings.editor.lineSpacingPercent.takeIf { v -> v > 0 } ?: 100,
                        highlightCurrentLine = !settings.editor.currentLineHighlightDisabled,
                        indentGuides = !settings.editor.indentGuidesDisabled,
                        cursorBlink = !settings.editor.cursorBlinkDisabled,
                        cursorAnimationStyle = settings.editor.cursorAnimationStyle,
                        scrollbars = !settings.editor.scrollbarsHidden,
                        stickyScrollMaxLines = settings.editor.stickyScrollMaxLines.takeIf { v -> v > 0 }
                            ?: EditorDisplaySettings.DEFAULT_STICKY_LINES,
                        lineNumberSelectsLine = settings.editor.lineNumberClickSelectsLine,
                        diagnosticStyle = settings.editor.diagnosticStyle,
                        inlayHints = !settings.editor.inlayHintsDisabled,
                        hoverOnTap = !settings.editor.hoverOnTapDisabled,
                        engine = EditorEngines.parse(settings.editor.engine),
                        mouseMode = settings.editor.mouseMode,
                        selectionHandleStyle = settings.editor.selectionHandleStyle,
                        fastScrollLineTip = !settings.editor.fastScrollTipHidden,
                        foldMarksAsLines = settings.editor.foldMarksAsLines,
                        foldIconSizePercent = settings.editor.foldIconSizePercent.takeIf { it > 0 } ?: 95,
                        foldPaddingPercent = settings.editor.foldPaddingStored.takeIf { it > 0 }?.minus(1) ?: 35,
                        letterSpacingPercent = settings.editor.letterSpacingPercent,
                        rulerColumn = settings.editor.rulerColumn,
                        formatOnPaste = settings.editor.formatOnPaste,
                        readOnlyDefault = settings.editor.readOnlyDefault,
                        txtWordWrap = settings.editor.txtWordWrap,
                        colorPreviewsEnabled = !settings.editor.colorPreviewsDisabled,
                        disableSoftKeyboardWithHardwareKeyboard = settings.editor.disableSoftKeyboardWithHardwareKeyboard,
                        keyboardSuggestions = settings.editor.keyboardSuggestions
                    ))
                )
            }
        }
    }

    private fun withFolderOverrides(base: EditorDisplaySettings): EditorDisplaySettings {
        baseDisplay = base
        return FolderEditorOverrides.apply(base, folderEditor)
    }

    private fun observeFolderEditor() = viewModelScope.launch {
        val repo = ideConfig ?: return@launch
        combine(_uiState.map { it.activeFile?.path }.distinctUntilChanged(), repo.config) { path, _ -> path }
            .map { path -> withContext(Dispatchers.IO) { repo.configFor(path).editor } }
            .distinctUntilChanged()
            .collect { values ->
                folderEditor = values
                val base = baseDisplay ?: return@collect
                _uiState.update { it.copy(displaySettings = FolderEditorOverrides.apply(base, values)) }
            }
    }

    /**
     * Aktualisiert die Git-Gutter-Markierungen, sobald die aktive Datei wechselt oder nach dem Speichern
     * wieder sauber ist (Vergleich Platte ↔ HEAD).
     */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun observeGitGutter() = viewModelScope.launch {
        combine(
            _uiState.map { s -> s.activeFile?.takeIf { !it.isDirty }?.path }.distinctUntilChanged(),
            _uiState.map { it.gitGutterEnabled }.distinctUntilChanged(),
            projectRoot
        ) { path, enabled, root -> Triple(path, enabled, root) }
            .debounce(150)
            .collect { (path, enabled, root) ->
                val repo = gitRepository ?: return@collect
                if (!enabled || path == null || root == null) return@collect
                if (!File(root, ".git").exists()) return@collect
                repo.lineChanges(root, path).onSuccess { changes ->
                    _uiState.update { it.copy(gitChangesByPath = it.gitChangesByPath + (path to changes)) }
                }
            }
    }

    /** Meldet gespeicherte Dateien (dirty → sauber) an den Dateibaum (Git-Status). */
    private fun observeSavedFiles() = viewModelScope.launch {
        var previous = emptySet<String>()
        _uiState.map { s -> s.openFiles.filter { it.isDirty }.map { it.path }.toSet() }
            .distinctUntilChanged()
            .collect { dirty ->
                val stillOpen = _uiState.value.openFiles.map { it.path }.toSet()
                (previous - dirty).filter { it in stillOpen }.forEach { fileSyncBridge.notifyFileSaved(it) }
                previous = dirty
            }
    }

    private fun observeDiagnostics() = viewModelScope.launch {
        lspClient.diagnostics.collect { (path, diagnostics) ->
            _uiState.update { s ->
                s.copy(diagnosticsByPath = s.diagnosticsByPath + (path to diagnostics))
            }
            pluginEvents.publish(
                com.codeforge.core.domain.extension.HostEvent.DiagnosticsChanged(
                    path,
                    errors = diagnostics.count { it.severity == com.codeforge.core.domain.model.DiagnosticSeverity.ERROR },
                    warnings = diagnostics.count { it.severity == com.codeforge.core.domain.model.DiagnosticSeverity.WARNING }
                )
            )
        }
    }

    private fun observeLspSession() {
        viewModelScope.launch {
            lspSessionController.serverState.collect { state ->
                _uiState.update { it.copy(lspServerState = state) }
            }
        }
        viewModelScope.launch {
            lspSessionController.notices.collect { _effect.emit(EditorUiEffect.ShowSnackbar(it)) }
        }
        viewModelScope.launch {
            lspSessionController.errors.collect {
                _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_lsp_start_failed)))
            }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: EditorUiEvent) {
        when (event) {
            is EditorUiEvent.OpenFile -> {
                dismissHoverPopup()
                openFile(event.path)
            }
            is EditorUiEvent.RunPluginCommand -> viewModelScope.launch {
                pluginUi?.runCommand(event.pluginId, event.commandId, _uiState.value.activeFile?.path)
                    ?.onFailure {
                        _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_befehl_fehlgeschlagen, it.message.orEmpty())))
                    }
            }
            is EditorUiEvent.CloseTab -> closeTab(event.index)
            is EditorUiEvent.CloseOtherTabs -> closeTabs(keepIndex = event.keepIndex)
            EditorUiEvent.CloseAllTabs -> closeTabs(keepIndex = null)
            is EditorUiEvent.SelectTab -> {
                dismissHoverPopup()
                selectTab(event.index)
            }
            is EditorUiEvent.TextChanged -> {
                dismissHoverPopup()
                updateBuffer(event.text)
            }
            is EditorUiEvent.FormatCode -> formatCode(event.range)
            EditorUiEvent.RunLspFormat -> formatCode(null)
            EditorUiEvent.Save -> saveActive()
            is EditorUiEvent.SetProjectRoot -> {
                val oldRoot = projectRoot.value
                projectRoot.value = event.rootPath
                if (oldRoot != event.rootPath) {
                    oldRoot?.let { pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.ProjectClosed(it)) }
                    event.rootPath?.let { pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.ProjectOpened(it)) }
                }
                if (event.rootPath == null && oldRoot != null) {
                    viewModelScope.launch { lspSessionController.onProjectClosed() }
                } else if (event.rootPath != null) {
                    val rootDir = File(event.rootPath)
                    viewModelScope.launch {
                        val workspace = workspaceRepository?.loadWorkspace(rootDir)
                        if (workspace != null && _uiState.value.openFiles.isEmpty()) {
                            val restoredFiles = mutableListOf<OpenFile>()
                            var activeIndex = 0
                            for (openFile in workspace.openFiles) {
                                val target = if (openFile.path.startsWith("/")) File(openFile.path) else File(rootDir, openFile.path)
                                if (target.exists() && target.isFile) {
                                    fileSystemRepository.readFile(target.absolutePath).onSuccess { handle ->
                                        restoredFiles.add(OpenFile(path = handle.path, content = handle.content, isDirty = false))
                                        if (openFile.active) {
                                            activeIndex = restoredFiles.size - 1
                                        }
                                    }
                                }
                            }
                            if (restoredFiles.isNotEmpty()) {
                                val safeActive = activeIndex.coerceIn(0, restoredFiles.size - 1)
                                _uiState.update { s ->
                                    s.copy(openFiles = restoredFiles, activeFileIndex = safeActive)
                                }
                                val active = restoredFiles.getOrNull(safeActive)
                                if (active != null) {
                                    lspClient.setActiveDocument(active.path)
                                    val langId = languageIdFor(active.path)
                                    lspSessionController.onFileOpened(langId, event.rootPath, active.path)
                                    lspClient.didOpen(active.path, langId, active.content)
                                    publishActiveFileToBridge()
                                }
                            }
                            if (workspace.modifiedFiles.isNotEmpty()) {
                                _uiState.update { it.copy(recoveredUnsavedFilesNotice = true) }
                                _effect.emit(EditorUiEffect.ShowSnackbar(
                                    Res.string(R.string.save_on_close_dirty_recovered_notice)
                                ))
                            }
                        } else {
                            val active = _uiState.value.activeFile
                            if (active != null) {
                                val langId = languageIdFor(active.path)
                                lspSessionController.onFileOpened(langId, event.rootPath, active.path)
                            }
                        }
                        workspaceRepository?.scanProjectFiles(rootDir)
                    }
                }
            }
            is EditorUiEvent.UpdateChipClicked -> _uiState.update { it.copy(updateDialog = event.update) }
            EditorUiEvent.UpdateDialogCancel -> _uiState.update { it.copy(updateDialog = null) }
            is EditorUiEvent.ApplyUpdate -> applyUpdates(listOf(event.update))
            EditorUiEvent.ApplyAllUpdates -> applyUpdates(pendingUpdates)

            EditorUiEvent.ToggleSearchBar -> _uiState.update { it.copy(isSearchBarVisible = !it.isSearchBarVisible) }
            is EditorUiEvent.SearchQueryChanged -> _uiState.update { it.copy(searchQuery = event.value) }
            is EditorUiEvent.ReplaceQueryChanged -> _uiState.update { it.copy(replaceQuery = event.value) }
            EditorUiEvent.ToggleCaseSensitiveSearch ->
                _uiState.update { it.copy(isCaseSensitiveSearch = !it.isCaseSensitiveSearch) }
            EditorUiEvent.ToggleRegexSearch -> _uiState.update { it.copy(isRegexSearch = !it.isRegexSearch) }
            EditorUiEvent.ToggleWholeWordSearch -> _uiState.update { it.copy(isWholeWordSearch = !it.isWholeWordSearch) }
            EditorUiEvent.JumpHandled -> _uiState.update { it.copy(pendingJump = null) }
            is EditorUiEvent.InsertText -> { }

            // LSP Task 31 Events
            is EditorUiEvent.TriggerQuickFix -> {
                lastCaret = event.caret ?: lastCaret
                triggerQuickFix(event.line, event.col)
            }
            EditorUiEvent.DismissQuickFix -> _uiState.update { it.copy(isCodeActionsSheetVisible = false) }
            is EditorUiEvent.OpenCommandPalette -> {
                lastCaret = event.caret ?: lastCaret
                openCommandPalette(event.pluginCommands)
            }
            is EditorUiEvent.RunPluginTask -> {
                _uiState.update { it.copy(commandPalette = null) }
                runPluginTask(event.ref)
            }
            EditorUiEvent.CancelPluginRun -> pluginRunJob?.cancel()
            EditorUiEvent.DismissPluginRun -> {
                pluginRunJob?.cancel()
                _uiState.update { it.copy(pluginRun = null) }
            }
            is EditorUiEvent.SetPluginPanel -> _uiState.update { it.copy(openPanelRef = event.ref, commandPalette = null) }
            is EditorUiEvent.ShowPluginMessage -> viewModelScope.launch { _effect.emit(EditorUiEffect.ShowSnackbar(event.text.take(MAX_ACTION_MESSAGE))) }
            is EditorUiEvent.RunEditorAction -> {
                _uiState.update { it.copy(commandPalette = null) }
                runEditorAction(event.ref, event.caret ?: lastCaret)
            }
            is EditorUiEvent.CommandPaletteQueryChanged -> _uiState.update { s ->
                s.copy(commandPalette = s.commandPalette?.let { commandPalette.query(it, event.query) })
            }
            EditorUiEvent.DismissCommandPalette -> _uiState.update { it.copy(commandPalette = null) }
            EditorUiEvent.OpenQuickOpen -> {
                _uiState.update { it.copy(commandPalette = null, quickOpen = QuickOpenState()) }
                updateQuickOpen("")
            }
            is EditorUiEvent.QuickOpenQueryChanged -> updateQuickOpen(event.query)
            is EditorUiEvent.QuickOpenPick -> {
                _uiState.update { it.copy(quickOpen = null) }
                openFile(event.path)
            }
            EditorUiEvent.DismissQuickOpen -> {
                quickOpenJob?.cancel()
                _uiState.update { it.copy(quickOpen = null) }
            }
            is EditorUiEvent.RunServerCommand -> runServerCommand(event.command)
            EditorUiEvent.ExtractStringResource -> _uiState.value.activeFile?.path?.let(::extractStringAction)?.let(::applyCodeAction)
            is EditorUiEvent.TriggerRefactor -> {
                lastCaret = event.caret ?: lastCaret
                triggerRefactor(event.line, event.col, event.range)
            }
            is EditorUiEvent.RunSourceAction -> runSourceAction(event.kind)
            is EditorUiEvent.ApplyCodeAction -> applyCodeAction(event.action)

            is EditorUiEvent.TriggerRename -> triggerRename(event.line, event.col, event.fallbackName)
            is EditorUiEvent.RenameNameChanged -> _uiState.update { s ->
                s.copy(renameDialog = s.renameDialog?.copy(newName = event.newName))
            }
            EditorUiEvent.RequestRenamePreview -> requestRenamePreview()
            EditorUiEvent.ConfirmRename -> confirmRename()
            EditorUiEvent.DismissRename -> _uiState.update { it.copy(renameDialog = null) }
            EditorUiEvent.UndoLastRename -> undoLastRename()

            EditorUiEvent.ToggleOutline -> toggleOutline()
            is EditorUiEvent.OutlineFilterChanged -> _uiState.update { it.copy(outlineFilter = event.query) }
            is EditorUiEvent.SelectOutlineSymbol -> {
                _uiState.update { it.copy(isOutlineVisible = false) }
                val active = _uiState.value.activeFile
                if (active != null) {
                    viewModelScope.launch {
                        openFileRequestBridge.requestOpenAt(
                            active.path,
                            event.symbol.selectionRange.start.line + 1,
                            event.symbol.selectionRange.start.character + 1
                        )
                    }
                }
            }

            is EditorUiEvent.GoToDefinition -> goToDefinition(event.line, event.col)
            is EditorUiEvent.FindReferences -> findReferences(event.line, event.col, event.symbolName)
            EditorUiEvent.DismissReferences -> _uiState.update { it.copy(isReferencesSheetVisible = false) }
            is EditorUiEvent.ShowHover -> showHover(event.line, event.col)
            EditorUiEvent.DismissHover -> _uiState.update { it.copy(hoverText = null) }
            is EditorUiEvent.TapAt -> requestHoverPopup(event.line, event.col)
            EditorUiEvent.DismissHoverPopup -> dismissHoverPopup()
            is EditorUiEvent.CodeLensClicked -> onCodeLens(event.lens)
            is EditorUiEvent.CallHierarchy -> callHierarchy.onAction(event.action)
            EditorUiEvent.ExpandHoverPopup -> expandHoverPopup()
            is EditorUiEvent.InlayHintTapped -> onInlayHintTapped(event.hint)
            EditorUiEvent.InsertHoverEdits -> insertHoverEdits()
            is EditorUiEvent.GoToTypeDefinition -> goToLocations(event.line, event.col, null, R.string.lsp_type_definition_not_found) { path, pos ->
                lspClient.requestTypeDefinition(path, pos)
            }
            is EditorUiEvent.GoToImplementation -> goToLocations(event.line, event.col, event.symbolName, R.string.lsp_implementation_not_found) { path, pos ->
                lspClient.requestImplementation(path, pos)
            }
            is EditorUiEvent.RequestSignatureHelp -> requestSignatureHelp(event.line, event.col)
            EditorUiEvent.DismissSignatureHelp -> _uiState.update { it.copy(signatureHelp = null) }
            is EditorUiEvent.SelectLocation -> {
                _uiState.update { it.copy(isReferencesSheetVisible = false) }
                val path = event.location.uri.removePrefix("file://")
                viewModelScope.launch {
                    openFileRequestBridge.requestOpenAt(
                        path,
                        event.location.range.start.line + 1,
                        event.location.range.start.character + 1
                    )
                }
            }
            is EditorUiEvent.RunTestTarget -> {
                val ref = event.target.pluginRef
                if (ref != null) runPluginTests(ref, listOf(event.target)) else openTestActions(event.target)
            }
            is EditorUiEvent.TestActionChosen -> onTestAction(event.action)
            is EditorUiEvent.ShowComposePreview -> previewBridge.requestShow(event.functionName)
            is EditorUiEvent.CaretChanged -> {
                lastCaret = event.caret
                caretFlow.value = event.caret
            }
            is EditorUiEvent.RunIdeCommand -> runIdeCommand(event.id)
            EditorUiEvent.DismissTestActions -> _uiState.update { it.copy(testActions = null) }
            is EditorUiEvent.OpenTestResultImage -> {
                _uiState.update { it.copy(testActions = null) }
                viewModelScope.launch { openFileRequestBridge.requestOpen(event.path) }
            }
            EditorUiEvent.RunPluginFileTests -> {
                _uiState.update { it.copy(commandPalette = null) }
                // Je Quelle ein Lauf; mehrere Quellen für dieselbe Datei sind die Ausnahme – die erste gewinnt.
                _uiState.value.activePluginTests.firstOrNull()?.pluginRef?.let { runPluginTests(it, emptyList()) }
            }
            EditorUiEvent.ToggleLspSessionsDialog -> {
                _uiState.update { it.copy(isLspSessionsDialogVisible = !it.isLspSessionsDialogVisible) }
            }
            is EditorUiEvent.RestartLspSession -> {
                viewModelScope.launch {
                    lspSessionController.restartSession(event.sessionId)
                }
            }
            is EditorUiEvent.StopLspSession -> {
                viewModelScope.launch {
                    lspSessionController.stopSession(event.sessionId)
                }
            }

            // Task 37b Breakpoints
            is EditorUiEvent.ToggleBreakpoint -> {
                val active = _uiState.value.activeFile ?: return
                val root = projectRoot.value ?: File(active.path).parentFile?.absolutePath ?: return
                viewModelScope.launch {
                    breakpointRepository?.toggleBreakpoint(root, active.path, event.line)
                }
            }
            is EditorUiEvent.EditBreakpoint -> {
                val active = _uiState.value.activeFile ?: return
                val bp = _uiState.value.breakpointsByPath[active.path]?.find { it.line == event.line }
                    ?: com.codeforge.core.domain.model.Breakpoint(
                        id = "bp-" + java.util.UUID.randomUUID().toString().take(8),
                        path = active.path,
                        line = event.line
                    )
                _uiState.update { it.copy(editingBreakpoint = bp) }
            }
            is EditorUiEvent.SaveBreakpoint -> {
                val root = projectRoot.value ?: File(event.breakpoint.path).parentFile?.absolutePath
                if (root != null) {
                    viewModelScope.launch {
                        breakpointRepository?.updateBreakpoint(root, event.breakpoint)
                    }
                }
                _uiState.update { it.copy(editingBreakpoint = null) }
            }
            is EditorUiEvent.DeleteBreakpoint -> {
                val root = projectRoot.value
                if (root != null) {
                    viewModelScope.launch {
                        breakpointRepository?.removeBreakpoint(root, event.breakpointId)
                    }
                }
                _uiState.update { it.copy(editingBreakpoint = null) }
            }
            EditorUiEvent.DeleteAllBreakpoints -> {
                val root = projectRoot.value
                if (root != null) {
                    viewModelScope.launch {
                        breakpointRepository?.removeAll(root)
                    }
                }
                _uiState.update { it.copy(isBreakpointsOverviewVisible = false) }
            }
            is EditorUiEvent.ShowBreakpointsOverview -> {
                _uiState.update { it.copy(isBreakpointsOverviewVisible = event.show) }
            }
            EditorUiEvent.DismissBreakpointEdit -> {
                _uiState.update { it.copy(editingBreakpoint = null) }
            }

            // Task 38 KI-Assistent Events
            is EditorUiEvent.ToggleAiAssistant -> {
                _uiState.update {
                    val next = event.open
                    val prepared = if (next) assembleContext(null) else it.aiPreparedContext
                    it.copy(isAiAssistantOpen = next, aiPreparedContext = prepared)
                }
            }
            is EditorUiEvent.ToggleAiSettings -> _uiState.update { it.copy(isAiSettingsOpen = event.open) }
            is EditorUiEvent.ToggleAiQuickActions -> _uiState.update { it.copy(isAiQuickActionsOpen = event.open) }
            is EditorUiEvent.ToggleAiContextSource -> {
                _uiState.update { s ->
                    val sources = s.aiSelectedContextSources.toMutableSet()
                    if (sources.contains(event.source)) sources.remove(event.source) else sources.add(event.source)
                    val newPrepared = assembleContext(null)
                    s.copy(aiSelectedContextSources = sources, aiPreparedContext = newPrepared)
                }
            }
            is EditorUiEvent.TriggerAiQuickAction -> triggerAiQuickAction(event.action, event.selectedText, event.cursorLine)
            is EditorUiEvent.SendAiPrompt -> sendAiPrompt(event.prompt, event.selectedText)
            EditorUiEvent.StopAiStream -> stopAiStream()
            EditorUiEvent.ClearAiHistory -> clearAiHistory()
            is EditorUiEvent.SaveAiOptions -> viewModelScope.launch { aiRepository?.saveAiOptions(event.options) }
            is EditorUiEvent.SaveAiPrivacyPolicy -> viewModelScope.launch { aiRepository?.savePrivacyPolicy(event.policy) }
            is EditorUiEvent.SaveAiDailyLimit -> viewModelScope.launch { aiRepository?.saveDailyLimit(event.limit) }
            EditorUiEvent.ConfirmAiPrivacyWarning -> {
                val prompt = _uiState.value.pendingAiPrompt
                _uiState.update { it.copy(isAiPrivacyWarningVisible = false, pendingAiPrompt = null) }
                if (!prompt.isNullOrBlank()) {
                    executeAiPrompt(prompt, null)
                }
            }
            EditorUiEvent.DismissAiPrivacyWarning -> _uiState.update { it.copy(isAiPrivacyWarningVisible = false, pendingAiPrompt = null) }
            EditorUiEvent.ConfirmAiDailyLimit -> {
                val prompt = _uiState.value.pendingAiPrompt
                _uiState.update { it.copy(isAiDailyLimitWarningVisible = false, pendingAiPrompt = null) }
                if (!prompt.isNullOrBlank()) {
                    executeAiPrompt(prompt, null)
                }
            }
            EditorUiEvent.DismissAiDailyLimit -> _uiState.update { it.copy(isAiDailyLimitWarningVisible = false, pendingAiPrompt = null) }
            is EditorUiEvent.ShowAiDiff -> _uiState.update { it.copy(aiProposedDiff = event.change) }
            is EditorUiEvent.AcceptAiProposedChange -> acceptAiProposedChange(event.change, event.forceOverwrite)
            EditorUiEvent.DismissAiDiff -> _uiState.update { it.copy(aiProposedDiff = null) }
            EditorUiEvent.DismissAiFileConflict -> _uiState.update { it.copy(aiFileConflictChange = null) }

            // Task 55 Speichern beim Schließen
            is EditorUiEvent.RequestClose -> requestClose(event.onProceed)
            EditorUiEvent.SaveAllAndClose -> executeSaveAllAndClose()
            EditorUiEvent.DiscardAllAndClose -> executeDiscardAllAndClose()
            EditorUiEvent.DismissSaveOnCloseDialog -> dismissSaveOnCloseDialog()
            EditorUiEvent.DismissRecoveredNotice -> _uiState.update { it.copy(recoveredUnsavedFilesNotice = false) }
        }
    }

    private fun observeAiSettings() {
        val repo = aiRepository ?: return
        viewModelScope.launch {
            repo.getAiOptions().collect { opts ->
                _uiState.update { it.copy(aiChatOptions = opts) }
            }
        }
        viewModelScope.launch {
            repo.getPrivacyPolicy().collect { pol ->
                _uiState.update { it.copy(aiPrivacyPolicy = pol) }
            }
        }
        viewModelScope.launch {
            repo.getDailyLimit().collect { lim ->
                _uiState.update { it.copy(aiDailyLimit = lim) }
            }
        }
        viewModelScope.launch {
            repo.getTodayRequestCount().collect { cnt ->
                _uiState.update { it.copy(aiTodayRequestCount = cnt) }
            }
        }
        viewModelScope.launch {
            projectRoot.filterNotNull().distinctUntilChanged().flatMapLatest { root ->
                repo.getHistory(root)
            }.collect { hist ->
                _uiState.update { it.copy(aiHistory = hist) }
            }
        }
    }

    private fun triggerAiQuickAction(action: com.codeforge.feature.editor.ui.AiQuickActionType, selectedText: String?, cursorLine: Int?) {
        _uiState.update { it.copy(isAiQuickActionsOpen = false, isAiAssistantOpen = true) }
        val active = _uiState.value.activeFile
        val fileName = active?.path?.substringAfterLast('/') ?: "Code"

        val prompt = when (action) {
            com.codeforge.feature.editor.ui.AiQuickActionType.EXPLAIN -> {
                if (!selectedText.isNullOrBlank()) {
                    "Erkläre den folgenden Code-Abschnitt in $fileName verständlich und präzise:\n```\n$selectedText\n```"
                } else {
                    "Erkläre die Datei $fileName und ihren Aufbau."
                }
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.FIX_ERROR -> {
                val diagnostics = _uiState.value.activeDiagnostics
                val diagInfo = diagnostics.joinToString("\n") { d ->
                    "[Zeile ${d.range.start.line + 1}] ${d.message}"
                }
                "Analysiere und behebe folgende Fehler in $fileName:\n$diagInfo\nGib den korrigierten Code bzw. ein Unified Diff an."
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.WRITE_TESTS -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Schreibe aussagekräftige Unit-Tests (JUnit 4/Kotlin) für folgenden Code in $fileName:\n```\n$targetCode\n```"
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.REWRITE -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Überarbeite und verbessere folgenden Code in $fileName (Lesbarkeit, Idiomatik, Performance):\n```\n$targetCode\n```"
            }
            com.codeforge.feature.editor.ui.AiQuickActionType.GENERATE_KDOC -> {
                val targetCode = selectedText?.ifBlank { null } ?: active?.content.orEmpty()
                "Erstelle vollständige KDoc-/JavaDoc-Kommentare für alle Funktionen und Klassen in:\n```\n$targetCode\n```"
            }
        }
        sendAiPrompt(prompt, selectedText)
    }

    private fun sendAiPrompt(prompt: String, selectedText: String?) {
        val state = _uiState.value

        if (state.aiPrivacyPolicy == com.codeforge.core.domain.ai.AiPrivacyPolicy.ALWAYS_ASK) {
            _uiState.update { it.copy(isAiPrivacyWarningVisible = true, pendingAiPrompt = prompt) }
            return
        }

        if (state.aiDailyLimit > 0 && state.aiTodayRequestCount >= state.aiDailyLimit) {
            _uiState.update { it.copy(isAiDailyLimitWarningVisible = true, pendingAiPrompt = prompt) }
            return
        }

        executeAiPrompt(prompt, selectedText)
    }

    private fun executeAiPrompt(prompt: String, selectedText: String?) {
        val provider = aiProvider
        if (provider == null) {
            viewModelScope.launch {
                _effect.emit(EditorUiEffect.ShowSnackbar("KI-Anbieter nicht verfügbar"))
            }
            return
        }

        val prepContext = assembleContext(selectedText)
        val fullPromptWithContext = buildString {
            if (prepContext.fullPrompt.isNotBlank()) {
                append("=== KONTEXT ===\n")
                append(prepContext.fullPrompt)
                append("\n=== ANFRAGE ===\n")
            }
            append(prompt)
        }

        val userMsg = com.codeforge.core.domain.ai.AiChatMessage(
            id = java.util.UUID.randomUUID().toString(),
            role = com.codeforge.core.domain.ai.AiRole.USER,
            content = prompt
        )

        val currentHistory = _uiState.value.aiHistory.toMutableList()
        currentHistory.add(userMsg)

        _uiState.update {
            it.copy(
                aiHistory = currentHistory,
                isAiStreaming = true,
                aiStreamingText = "",
                aiPreparedContext = prepContext
            )
        }

        val systemMsg = com.codeforge.core.domain.ai.AiChatMessage(
            id = "system",
            role = com.codeforge.core.domain.ai.AiRole.SYSTEM,
            content = "Du bist ein erfahrener KI-Programmierassistent in CodeForge Mobile. " +
                "Antworte präzise auf Deutsch oder Englisch passend zur Nutzeranfrage. " +
                "Änderungsvorschläge immer als Markdown-Code-Block mit Dateipfad z. B. `// file: path/to/File.kt` oder als Unified Diff mit `--- a/...` und `+++ b/...` formatieren."
        )

        val messagesToSend = listOf(systemMsg) + currentHistory.dropLast(1) + userMsg.copy(content = fullPromptWithContext)

        aiStreamJob?.cancel()
        aiStreamJob = viewModelScope.launch {
            val textBuilder = StringBuilder()
            var lastUsage: com.codeforge.core.domain.ai.AiUsage? = null

            try {
                provider.streamChat(messagesToSend, _uiState.value.aiChatOptions).collect { event ->
                    when (event) {
                        is com.codeforge.core.domain.ai.AiEvent.TextDelta -> {
                            textBuilder.append(event.text)
                            _uiState.update { it.copy(aiStreamingText = textBuilder.toString()) }
                        }
                        is com.codeforge.core.domain.ai.AiEvent.Usage -> {
                            lastUsage = com.codeforge.core.domain.ai.AiUsage(event.promptTokens, event.completionTokens, event.totalTokens)
                            _uiState.update { it.copy(aiTokensUsage = lastUsage) }
                        }
                        is com.codeforge.core.domain.ai.AiEvent.Error -> {
                            _effect.emit(EditorUiEffect.ShowSnackbar(event.message))
                        }
                        com.codeforge.core.domain.ai.AiEvent.Done -> Unit
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // stream cancelled
            } catch (e: Exception) {
                _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.ai_error_generic, e.message.orEmpty())))
            } finally {
                val fullResponse = textBuilder.toString()
                _uiState.update { it.copy(isAiStreaming = false) }

                if (fullResponse.isNotBlank()) {
                    val activePath = _uiState.value.activeFile?.path
                    val activeContent = _uiState.value.activeFile?.content
                    val proposedChanges = com.codeforge.core.domain.ai.AiPatchParser.parseProposedChanges(
                        fullResponse,
                        activePath,
                        activeContent
                    )

                    val assistantMsg = com.codeforge.core.domain.ai.AiChatMessage(
                        id = java.util.UUID.randomUUID().toString(),
                        role = com.codeforge.core.domain.ai.AiRole.ASSISTANT,
                        content = fullResponse,
                        usage = lastUsage,
                        proposedChanges = proposedChanges
                    )
                    val updatedList = _uiState.value.aiHistory.toMutableList().apply { add(assistantMsg) }
                    _uiState.update {
                        it.copy(
                            aiHistory = updatedList,
                            aiProposedDiff = proposedChanges.firstOrNull()
                        )
                    }

                    val root = projectRoot.value ?: "default"
                    aiRepository?.saveHistory(root, updatedList)
                    aiRepository?.incrementTodayRequestCount()
                }
            }
        }
    }

    private fun stopAiStream() {
        aiStreamJob?.cancel()
        _uiState.update { it.copy(isAiStreaming = false) }
    }

    private fun clearAiHistory() {
        val root = projectRoot.value ?: "default"
        viewModelScope.launch {
            aiRepository?.clearHistory(root)
            _uiState.update { it.copy(aiHistory = emptyList(), aiProposedDiff = null) }
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.ai_history_cleared)))
        }
    }

    private fun acceptAiProposedChange(change: com.codeforge.core.domain.ai.AiProposedChange, forceOverwrite: Boolean) {
        val active = _uiState.value.openFiles.firstOrNull { it.path == change.filePath }
        val currentContent = active?.content ?: try {
            File(change.filePath).takeIf { it.exists() }?.readText()
        } catch (_: Exception) {
            null
        }

        if (!forceOverwrite && currentContent != null && change.originalContent.isNotBlank() && currentContent != change.originalContent) {
            _uiState.update { it.copy(aiFileConflictChange = change) }
            return
        }

        viewModelScope.launch {
            currentContent?.let { aiFileBackups[change.filePath] = it }

            fileSystemRepository.writeFile(change.filePath, change.proposedContent)
                .onSuccess {
                    if (active != null) {
                        updateBuffer(change.proposedContent)
                    }
                    _uiState.update {
                        it.copy(
                            aiProposedDiff = null,
                            aiFileConflictChange = null
                        )
                    }
                    _effect.emit(
                        EditorUiEffect.ShowSnackbar(
                            message = Res.string(R.string.ai_code_applied_success, change.filePath.substringAfterLast('/')),
                            actionLabel = Res.string(R.string.editor_rueckgaengig),
                            onAction = {
                                val backup = aiFileBackups[change.filePath]
                                if (backup != null) {
                                    viewModelScope.launch {
                                        fileSystemRepository.writeFile(change.filePath, backup)
                                        if (active != null) updateBuffer(backup)
                                    }
                                }
                            }
                        )
                    )
                }
                .onFailure { err ->
                    _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_speichern_fehlgeschlagen, err.message.orEmpty())))
                }
        }
    }

    private fun assembleContext(selectedText: String?): com.codeforge.core.domain.ai.AiPreparedContext {
        val state = _uiState.value
        val items = mutableListOf<com.codeforge.core.domain.ai.AiContextItem>()
        var totalRedacted = 0

        // Current file
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.CURRENT_FILE)) {
            state.activeFile?.let { file ->
                if (!com.codeforge.core.domain.ai.AiSanitizer.isPathExcluded(file.path)) {
                    val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(file.content)
                    totalRedacted += count
                    items.add(
                        com.codeforge.core.domain.ai.AiContextItem(
                            source = com.codeforge.core.domain.ai.AiContextSource.CURRENT_FILE,
                            title = file.path.substringAfterLast('/'),
                            content = sanitized,
                            path = file.path,
                            isRedacted = count > 0,
                            redactedSecretsCount = count
                        )
                    )
                }
            }
        }

        // Selection
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.SELECTION) && !selectedText.isNullOrBlank()) {
            val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(selectedText)
            totalRedacted += count
            items.add(
                com.codeforge.core.domain.ai.AiContextItem(
                    source = com.codeforge.core.domain.ai.AiContextSource.SELECTION,
                    title = state.activeFile?.path?.substringAfterLast('/') ?: "",
                    content = sanitized,
                    path = state.activeFile?.path,
                    isRedacted = count > 0,
                    redactedSecretsCount = count
                )
            )
        }

        // Open files
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.OPEN_FILES)) {
            for (file in state.openFiles) {
                if (file.path != state.activeFile?.path && !com.codeforge.core.domain.ai.AiSanitizer.isPathExcluded(file.path)) {
                    val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(file.content)
                    totalRedacted += count
                    items.add(
                        com.codeforge.core.domain.ai.AiContextItem(
                            source = com.codeforge.core.domain.ai.AiContextSource.OPEN_FILES,
                            title = file.path.substringAfterLast('/'),
                            content = sanitized,
                            path = file.path,
                            isRedacted = count > 0,
                            redactedSecretsCount = count
                        )
                    )
                }
            }
        }

        // LSP Diagnostics
        if (state.aiSelectedContextSources.contains(com.codeforge.core.domain.ai.AiContextSource.LSP_DIAGNOSTICS) && state.activeDiagnostics.isNotEmpty()) {
            val diagText = state.activeDiagnostics.joinToString("\n") { d ->
                "[Zeile ${d.range.start.line + 1}, Severity: ${d.severity}] ${d.message}"
            }
            val (sanitized, count) = com.codeforge.core.domain.ai.AiSanitizer.sanitizeText(diagText)
            totalRedacted += count
            items.add(
                com.codeforge.core.domain.ai.AiContextItem(
                    source = com.codeforge.core.domain.ai.AiContextSource.LSP_DIAGNOSTICS,
                    title = "",
                    content = sanitized,
                    isRedacted = count > 0,
                    redactedSecretsCount = count
                )
            )
        }

        val combinedText = buildString {
            for (item in items) {
                append("--- Kontext: ${item.title} (${item.source.name}) ---\n")
                append(item.content)
                append("\n\n")
            }
        }

        val (truncatedText, isTruncated) = com.codeforge.core.domain.ai.AiSanitizer.truncateWithNotice(combinedText, 40_000)

        return com.codeforge.core.domain.ai.AiPreparedContext(
            items = items,
            fullPrompt = truncatedText,
            totalCharacters = truncatedText.length,
            isTruncated = isTruncated,
            redactedCount = totalRedacted
        )
    }

    /** Testet die Verbindung mit den KI-Optionen. */
    suspend fun testAiConnection(options: com.codeforge.core.domain.ai.AiChatOptions): Result<String> {
        return aiProvider?.testConnection(options) ?: Result.failure(IllegalStateException("No AI provider"))
    }

    private fun triggerQuickFix(line: Int, col: Int) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val pos = LspPosition(line, col)
        val range = LspRange(pos, pos)
        val diagnosticsOnLine = _uiState.value.activeDiagnostics.filter {
            it.range.start.line <= line && line <= it.range.end.line
        }
        val actions = mutableListOf<LspCodeAction>()
        val result = lspClient.requestCodeActions(active.path, range, diagnosticsOnLine)
        result.onSuccess { lspActions ->
            actions.addAll(lspActions)
        }
        extractStringAction(active.path)?.let { actions.add(it) }
        editorContext(lastCaret)?.let { ctx ->
            editorActions?.quickFixActions(ctx, pluginDiagnostics(ctx.text, diagnosticsOnLine))?.let { actions.addAll(it) }
        }
        if (actions.isNotEmpty()) {
            _uiState.update {
                it.copy(codeActions = actions, isCodeActionsSheetVisible = true, codeActionsMode = CodeActionsMode.QUICK_FIX)
            }
        } else {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_no_code_actions)))
        }
    }

    // ---- Editor-Aktionen aus dem Register (Plugins und eingebaute) ----

    private fun editorContext(caret: CaretSnapshot?): EditorContext? {
        val active = _uiState.value.activeFile ?: return null
        val length = active.content.length
        val cursor = (caret?.cursor ?: 0).coerceIn(0, length)
        return EditorContext(
            filePath = active.path,
            languageId = languageIdFor(active.path),
            text = active.content,
            cursorOffset = cursor,
            selectionStart = (caret?.selectionStart ?: cursor).coerceIn(0, length),
            selectionEnd = (caret?.selectionEnd ?: cursor).coerceIn(0, length)
        )
    }

    private fun editorContextAt(path: String, line: Int, col: Int): EditorContext? {
        val active = _uiState.value.activeFile?.takeIf { it.path == path } ?: return null
        val offset = PluginEditorBridge.offsetOf(active.content, line, col)
        return EditorContext(active.path, languageIdFor(active.path), active.content, offset, offset, offset)
    }

    private suspend fun pluginHover(path: String, line: Int, col: Int): String? {
        val ctx = editorContextAt(path, line, col) ?: return null
        return editorActions?.hover(ctx)
    }

    // ---- Plugin-Aufgaben (Ausführen/Tests) und Bereiche ----


    /** Projektordner (für Plugin-Bereiche). */
    fun projectRootPath(): String? = projectRoot.value

    /**
     * Plugin-Bereiche: `pluginId/panelId` → Bereich. Vorschauen (API 4), die auf die aktive Datei passen, erscheinen
     * als Bereich `pluginId/preview:id` mit dem aktuellen Editor-Inhalt.
     */
    fun panels(): Map<String, PluginPanel> {
        val registry = extensionRegistry ?: return emptyMap()
        val base = registry.contributions(PluginUiExtensionPoints.PANEL).associate { "${it.pluginId}/${it.value.id}" to it.value }
        val active = _uiState.value.activeFile ?: return base
        val previews = registry.contributions(PluginUiExtensionPoints.PREVIEW)
            .filter { c -> c.value.filePatterns.any { ActivationEvents.globMatches(it, java.io.File(active.path).name) } }
            .associate { c ->
                "${c.pluginId}/preview:${c.value.id}" to PreviewAsPanel(c.value, active.path) {
                    _uiState.value.openFiles.firstOrNull { it.path == active.path }?.content
                }
            }
        return base + previews
    }

    private fun fileTestsItem(state: EditorUiState): List<PaletteItem> =
        if (state.activePluginTests.isEmpty()) emptyList()
        else listOf(PaletteItem(PaletteAction.PluginFileTests, Res.string(R.string.plugin_tests_file), PaletteCategory.BUILD_RUN))

    // Sucht nach Änderungen (entprellt) die Tests der aktiven Datei bei den Test-Quellen der Plugins.
    @OptIn(FlowPreview::class)
    private fun observePluginTests() = viewModelScope.launch {
        val bridge = editorActions ?: return@launch
        _uiState.map { s -> s.activeFile?.let { it.path to it.content } }.distinctUntilChanged().debounce(TEST_DISCOVERY_DEBOUNCE_MS)
            .collectLatest { active ->
                val found = if (active == null) emptyList()
                else bridge.discoverTests(EditorContext(active.first, languageIdFor(active.first), active.second, 0, 0, 0))
                _uiState.update { it.copy(pluginTests = withResults(active?.first, found), pluginTestsPath = active?.first) }
            }
    }

    // Fragt nach Änderungen (entprellt) die Inlay-Hints der aktiven Datei beim Sprachserver ab.
    @OptIn(FlowPreview::class)
    // Code-Lens und Links je Datei (nach Textänderungen entprellt); Hervorhebung und verknüpfte Bereiche je Cursor.
    private fun observeLspExtras() {
        viewModelScope.launch {
            _uiState.map { s -> s.activeFile?.let { it.path to it.content } }
                .distinctUntilChanged()
                .debounce(com.codeforge.feature.editor.overlay.LspExtrasRules.DOCUMENT_DEBOUNCE_MS)
                .collectLatest { active ->
                    val path = active?.first ?: return@collectLatest
                    val lenses = lspClient.requestCodeLenses(path).getOrDefault(emptyList())
                    val links = lspClient.requestDocumentLinks(path).getOrDefault(emptyList())
                    _uiState.update { s -> s.copy(lspExtras = s.lspExtrasFor(path).copy(lenses = lenses, links = links)) }
                }
        }
        viewModelScope.launch {
            caretFlow.debounce(com.codeforge.feature.editor.overlay.LspExtrasRules.CARET_DEBOUNCE_MS)
                .collectLatest { caret ->
                    val file = _uiState.value.activeFile ?: return@collectLatest
                    val noSelection = caret != null && caret.selectionStart == caret.selectionEnd
                    val pos = caret?.takeIf { noSelection }
                        ?.let { com.codeforge.feature.editor.overlay.LspExtrasRules.positionOf(file.content, it.cursor) }
                    val highlights = pos?.let { lspClient.requestDocumentHighlights(file.path, it).getOrNull() }.orEmpty()
                    val linked = pos?.let { lspClient.requestLinkedEditingRanges(file.path, it).getOrNull() }
                    _uiState.update { s ->
                        s.copy(lspExtras = s.lspExtrasFor(file.path).copy(highlights = highlights, linked = linked))
                    }
                }
        }
    }

    private fun EditorUiState.lspExtrasFor(path: String) =
        if (lspExtras.path == path) lspExtras else com.codeforge.feature.editor.overlay.LspExtrasState(path = path)

    // Verwendungen zeigt der Editor selbst (Liste wie bei „Verwendungen suchen“); andere Befehle führt der Server aus.
    private fun onCodeLens(lens: com.codeforge.core.domain.model.LspCodeLens) {
        if (com.codeforge.feature.editor.overlay.LspExtrasRules.isReferencesCommand(lens.command)) {
            findReferences(lens.range.start.line, lens.range.start.character, lens.title)
            return
        }
        viewModelScope.launch {
            lspClient.executeCodeLens(lens).onFailure { e ->
                _effect.emit(EditorUiEffect.ShowSnackbar(e.message ?: lens.title))
            }
        }
    }

    // Karte für einen Dokument-Link öffnet das Ziel (Datei im Editor, Web-Adresse im Browser) statt des Sheets.
    private fun expandHoverPopup() {
        val popup = _uiState.value.hoverPopup ?: return
        val link = popup.linkTarget
        if (link == null) {
            _uiState.update { s -> s.copy(hoverText = popup.text, hoverPopup = null) }
            return
        }
        dismissHoverPopup()
        val line = InlayHintRules.lineOf(link)
        if (link.startsWith("file://") && line != null) {
            val target = java.net.URI(link.substringBefore('#')).path ?: link.removePrefix("file://")
            viewModelScope.launch { openFileRequestBridge.requestOpenAt(target, line, 1) }
        } else if (link.startsWith("file://")) {
            openFile(java.net.URI(link.substringBefore('#')).path ?: link.removePrefix("file://"))
        } else {
            viewModelScope.launch { _effect.emit(EditorUiEffect.OpenUrl(link)) }
        }
    }

    // Inlay-Hinweise: Sprachserver (Typen, Parameter) und Ressourcenwerte des Moduls (wie Android Studio), gefiltert
    // nach settings.json → editor (inlayHints.types/.parameters/.resources); neu bei workspace/inlayHint/refresh.
    private fun observeInlayHints() = viewModelScope.launch {
        val refresh = kotlinx.coroutines.flow.merge(
            kotlinx.coroutines.flow.flowOf(0L),
            lspClient.inlayHintRefresh.map { System.nanoTime() },
        )
        // Ordner-Einstellungen (`<ordner>/.codeforge/workspace.json → editor`) gelten für Dateien darin.
        val config = ideConfig?.config ?: kotlinx.coroutines.flow.flowOf(null)
        combine(
            _uiState.map { s -> s.activeFile?.let { Triple(it.path, it.content, s.displaySettings.inlayHints) } }.distinctUntilChanged(),
            config,
            refresh,
        ) { active, _, _ ->
            active to (ideConfig?.configFor(active?.first)?.let { InlayHintRules.filterOf(it.editor) } ?: InlayHintRules.Filter())
        }
            .flowOn(kotlinx.coroutines.Dispatchers.IO)
            .debounce(INLAY_HINT_DEBOUNCE_MS)
            .collectLatest { (active, f) ->
                val hints = if (active == null || !active.third) emptyList() else collectInlayHints(active.first, active.second, f)
                _uiState.update { it.copy(inlayHints = hints, inlayHintsPath = active?.first) }
            }
    }

    // Semantic Tokens (Färbung nach Bedeutung): nach jeder Textänderung kurz warten, dann neu anfragen; neu auch bei
    // workspace/semanticTokens/refresh. Ohne Serverunterstützung bleibt die Liste leer (Tree-sitter/TextMate färben).
    private fun observeSemanticTokens() = viewModelScope.launch {
        val refresh = kotlinx.coroutines.flow.merge(
            kotlinx.coroutines.flow.flowOf(0L),
            lspClient.semanticTokensRefresh.map { System.nanoTime() },
        )
        combine(
            _uiState.map { s -> s.activeFile?.let { it.path to it.content } }.distinctUntilChanged(),
            refresh,
        ) { active, _ -> active }
            .debounce(SEMANTIC_TOKENS_DEBOUNCE_MS)
            .collectLatest { active ->
                val tokens = active?.let { lspClient.requestSemanticTokens(it.first).getOrNull() }.orEmpty()
                val folding = active?.let { lspClient.requestFoldingRanges(it.first).getOrNull() }.orEmpty()
                _uiState.update {
                    it.copy(semanticTokens = tokens, semanticTokensPath = active?.first, foldingRanges = folding, foldingRangesPath = active?.first)
                }
            }
    }

    private suspend fun collectInlayHints(path: String, text: String, filter: InlayHintRules.Filter): List<com.codeforge.core.domain.model.LspInlayHint> {
        val lastLine = text.count { it == '\n' }
        val range = LspRange(LspPosition(0, 0), LspPosition(lastLine, text.length - text.lastIndexOf('\n') - 1))
        val fromServer = lspClient.requestInlayHints(path, range).getOrDefault(emptyList())
        val resources = if (filter.resources) resourceHints(path, text) else emptyList()
        // Server ohne Parameternamen (kmp-lsp): aus der Signaturhilfe ergänzen, wie Android Studio
        val needParameters = filter.parameters && fromServer.none { it.kind == com.codeforge.core.domain.model.LspInlayHintKind.PARAMETER }
        val parameters = if (needParameters) parameterHints(path, text) else emptyList()
        return InlayHintRules.apply(fromServer + resources + parameters, filter)
    }

    // Parameternamen vor Argumenten über textDocument/signatureHelp; nur Kotlin/Java, Aufrufe nahe dem Cursor zuerst.
    private suspend fun parameterHints(path: String, text: String): List<com.codeforge.core.domain.model.LspInlayHint> {
        if (PARAMETER_HINT_EXTENSIONS.none { path.endsWith(it) }) return emptyList()
        val hints = com.codeforge.core.domain.android.ParameterHints
        val positionOf = hints.positions(text)
        val caret = lastCaret?.cursor ?: 0
        val labelsByCall = HashMap<String, List<String>?>()
        return hints.calls(text)
            .sortedBy { kotlin.math.abs(it.openParen - caret) }
            .take(hints.MAX_CALLS)
            .flatMap { call ->
                val labels = labelsByCall.getOrPut("${call.callee}/${call.args.size}") {
                    signatureLabels(path, positionOf(call.openParen + 1), call.args.size)
                }
                labels?.let { hints.hints(call, it, positionOf) }.orEmpty()
            }
    }

    private suspend fun signatureLabels(path: String, position: LspPosition, argCount: Int): List<String>? {
        val help = lspClient.requestSignatureHelp(path, position).getOrNull()
        val active = help?.signatures?.getOrNull(help.activeSignature)?.takeIf { it.parameters.size >= argCount }
        return (active ?: help?.signatures?.firstOrNull { it.parameters.size >= argCount })?.parameters
    }

    // Ressourcenwerte für XML, Kotlin und Java aus res/values* des Moduls (zwischengespeichert je res-Ordner).
    private suspend fun resourceHints(path: String, text: String): List<com.codeforge.core.domain.model.LspInlayHint> {
        val isXml = com.codeforge.core.domain.android.AndroidResources.sourceKind(path) ?: return emptyList()
        return resourceIndex(path)?.let { com.codeforge.core.domain.android.AndroidResources.hints(text, isXml, it) }.orEmpty()
    }

    private suspend fun resourceIndex(path: String): com.codeforge.core.domain.android.AndroidResources.Index? = withContext(Dispatchers.IO) {
        val res = com.codeforge.core.domain.android.AndroidResourceFiles.resDirOf(File(path)) ?: return@withContext null
        val stamp = com.codeforge.core.domain.android.AndroidResourceFiles.stamp(res)
        val cached = resourceIndexCache[res.path]
        if (cached != null && cached.first == stamp) return@withContext cached.second
        com.codeforge.core.domain.android.AndroidResourceFiles.load(res).also { resourceIndexCache[res.path] = stamp to it }
    }

    // Antippen eines Hinweises: fehlende Angaben nachladen, dann Karte mit Tooltip, Ziel und Einfügen-Knopf.
    private fun onInlayHintTapped(hint: com.codeforge.core.domain.model.LspInlayHint) {
        dismissHoverPopup()
        val path = _uiState.value.activeFile?.path ?: return
        hoverPopupJob = viewModelScope.launch {
            val full = if (InlayHintRules.needsResolve(hint)) lspClient.resolveInlayHint(path, hint).getOrDefault(hint) else hint
            val popup = InlayHintRules.popup(full) ?: return@launch
            _uiState.update { it.copy(hoverPopup = popup) }
        }
    }

    private fun insertHoverEdits() {
        val popup = _uiState.value.hoverPopup ?: return
        val path = _uiState.value.activeFile?.path ?: return
        if (popup.insertEdits.isEmpty()) return
        dismissHoverPopup()
        viewModelScope.launch {
            handleWorkspaceEditFromLsp(com.codeforge.core.domain.model.LspWorkspaceEdit(changes = mapOf("file://$path" to popup.insertEdits)))
        }
    }

    private fun withResults(path: String?, tests: List<TestTarget>): List<TestTarget> = tests.map { t ->
        t.copy(passed = pluginTestResults["$path|${t.filterTarget}"] ?: pluginTestResults["$path|${t.label}"])
    }

    // Modul und Screenshot-Werkzeug ermitteln; Unit-Tests laufen sofort, Screenshot-Tests zeigen das Aktionsblatt.
    private fun openTestActions(target: TestTarget) = viewModelScope.launch {
        val path = _uiState.value.activeFile?.path ?: return@launch
        val root = projectRoot.value?.let(::File)
        val module = withContext(Dispatchers.IO) { root?.let { TestModuleResolver.resolve(it, path) } }
        val actions = TestCommands.actionsFor(target, module)
        if (actions == listOf(TestGutterAction.RUN)) {
            testRunRequestBridge?.requestRunTest(moduleGradlePath = module?.gradlePath, testFilter = target.filterTarget)
        } else {
            _uiState.update { it.copy(testActions = TestActionsState(target, module, actions)) }
        }
    }

    private fun onTestAction(action: TestGutterAction) {
        val state = _uiState.value.testActions ?: return
        val module = state.module
        if (module == null) {
            viewModelScope.launch { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.test_gutter_no_module))) }
            return
        }
        when (action) {
            TestGutterAction.SHOW_RESULTS -> viewModelScope.launch {
                val images = withContext(Dispatchers.IO) { TestCommands.resultImages(module, state.target).map { it.absolutePath } }
                _uiState.update { s -> s.copy(testActions = s.testActions?.copy(images = images)) }
            }
            TestGutterAction.OPEN_REPORT -> viewModelScope.launch {
                val report = withContext(Dispatchers.IO) { TestCommands.report(module) }
                _effect.emit(
                    if (report != null) {
                        EditorUiEffect.OpenExternal(report.absolutePath, "text/html")
                    } else {
                        EditorUiEffect.ShowSnackbar(Res.string(R.string.test_gutter_no_report))
                    }
                )
            }
            else -> {
                val command = TestCommands.command(action, state.target, module) ?: return
                _uiState.update { it.copy(testActions = null) }
                viewModelScope.launch { testRunRequestBridge?.requestRunTest(gradleCommand = command) }
            }
        }
    }

    private fun runPluginTests(ref: String, targets: List<TestTarget>) {
        val bridge = editorActions ?: return
        val path = _uiState.value.activeFile?.path ?: return
        val title = targets.singleOrNull()?.label ?: Res.string(R.string.plugin_tests_file)
        launchPluginRun(title, onTest = { name, passed ->
            pluginTestResults["$path|$name"] = passed
            _uiState.update { s -> if (s.pluginTestsPath == path) s.copy(pluginTests = withResults(path, s.pluginTests)) else s }
        }) { console -> bridge.runTests(ref, path, targets, console) ?: -1 }
    }

    private fun runPluginTask(ref: String) {
        val bridge = editorActions ?: return
        val task = bridge.runTask(ref) ?: return
        launchPluginRun(task.value.title) { console -> bridge.execute(task, console) }
    }

    private fun launchPluginRun(title: String, onTest: (String, Boolean) -> Unit = { _, _ -> }, block: suspend (RunConsole) -> Int) {
        val root = projectRoot.value ?: _uiState.value.activeFile?.path?.let { File(it).parent } ?: return
        pluginRunJob?.cancel()
        _uiState.update { it.copy(pluginRun = PluginRunState(title)) }
        val console = object : RunConsole {
            override val projectRoot: String = root
            override val activeFilePath: String? = _uiState.value.activeFile?.path

            override fun println(line: String) = _uiState.update { s ->
                s.copy(pluginRun = s.pluginRun?.let { it.copy(lines = (it.lines + line.take(MAX_RUN_LINE)).takeLast(MAX_RUN_LINES)) })
            }

            override fun reportTest(name: String, passed: Boolean, message: String?) {
                _uiState.update { s ->
                    s.copy(pluginRun = s.pluginRun?.let { it.copy(tests = (it.tests + PluginTestResult(name, passed, message)).takeLast(MAX_RUN_LINES)) })
                }
                onTest(name, passed)
            }
        }
        pluginRunJob = viewModelScope.launch {
            val code = try {
                block(console)
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { s -> s.copy(pluginRun = s.pluginRun?.copy(exitCode = CANCELLED_EXIT)) }
                throw e
            }
            _uiState.update { s -> s.copy(pluginRun = s.pluginRun?.copy(exitCode = code)) }
        }
    }

    // Zeile (0-basiert) des Cursors in der aktiven Datei.
    private fun caretLine(caret: CaretSnapshot?): Int? {
        val text = _uiState.value.activeFile?.content ?: return null
        val cursor = caret?.cursor?.coerceIn(0, text.length) ?: return null
        return text.subSequence(0, cursor).count { it == '\n' }
    }

    // Zeilenhinweise aus Plugins (API 7): nach Text-, Diagnose- oder Cursorzeilen-Änderung, gebündelt.
    @OptIn(FlowPreview::class)
    private fun observeLineAnnotations(bridge: PluginEditorBridge) {
        viewModelScope.launch {
            combine(
                _uiState.map { Triple(it.activeFile?.path, it.activeFile?.content, it.activeDiagnostics) }.distinctUntilChanged(),
                caretFlow.map(::caretLine).distinctUntilChanged()
            ) { file, _ -> file }
                .debounce(ANNOTATION_DEBOUNCE_MS)
                .collectLatest { (path, text, diagnostics) -> refreshLineAnnotations(bridge, path, text, diagnostics) }
        }
    }

    private suspend fun refreshLineAnnotations(
        bridge: PluginEditorBridge,
        path: String?,
        text: String?,
        diagnostics: List<com.codeforge.core.domain.model.LspDiagnostic>
    ) {
        val context = if (path == null || text == null) null else editorContext(lastCaret)
        val annotations = if (context == null || !bridge.hasLineAnnotationProviders) {
            emptyList()
        } else {
            bridge.lineAnnotations(context, pluginDiagnostics(context.text, diagnostics))
        }
        val decorations = if (context == null || !bridge.hasTextDecorationProviders) emptyList() else bridge.textDecorations(context)
        _uiState.update {
            if (it.lineAnnotations == annotations && it.textDecorations == decorations && it.lineAnnotationsPath == path) {
                it
            } else {
                it.copy(lineAnnotations = annotations, textDecorations = decorations, lineAnnotationsPath = path)
            }
        }
    }

    private fun pluginDiagnostics(text: String, diagnostics: List<com.codeforge.core.domain.model.LspDiagnostic>): List<PluginDiagnostic> = diagnostics.map { d ->
        PluginDiagnostic(
            message = d.message,
            severity = d.severity.ordinal + 1,
            startOffset = PluginEditorBridge.offsetOf(text, d.range.start.line, d.range.start.character),
            endOffset = PluginEditorBridge.offsetOf(text, d.range.end.line, d.range.end.character),
            source = d.source
        )
    }

    private fun runEditorAction(ref: String, caret: CaretSnapshot?) = viewModelScope.launch {
        val bridge = editorActions ?: return@launch
        val context = editorContext(caret) ?: return@launch
        bridge.run(ref, context)
            .onSuccess { applyEditorEffects(context, it) }
            .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_action_failed, it.message.orEmpty()))) }
    }

    private suspend fun applyEditorEffects(context: EditorContext, effects: List<EditorEffect>) {
        var text: String? = null
        var selection: Pair<Int, Int>? = null
        for (effect in effects) {
            when (effect) {
                is EditorEffect.ApplyEdits -> text = runCatching { PluginEditorBridge.applyEdits(text ?: context.text, effect.edits) }
                    .getOrElse {
                        _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_action_failed, it.message.orEmpty())))
                        return
                    }
                is EditorEffect.MoveCaret -> selection = effect.offset to effect.offset
                is EditorEffect.Select -> selection = effect.start to effect.end
                is EditorEffect.CreateFile -> createFileFromAction(effect)
                is EditorEffect.OpenFile -> openFile(resolveProjectPath(effect.path))
                is EditorEffect.ShowMessage -> _effect.emit(EditorUiEffect.ShowSnackbar(effect.text.take(MAX_ACTION_MESSAGE)))
            }
        }
        if (text != null || selection != null) {
            val length = (text ?: context.text).length
            _effect.emit(
                EditorUiEffect.ApplyEditorText(
                    newText = text,
                    selectionStart = selection?.first?.coerceIn(0, length),
                    selectionEnd = selection?.second?.coerceIn(0, length)
                )
            )
        }
    }

    private fun resolveProjectPath(path: String): String =
        if (File(path).isAbsolute) path else File(projectRoot.value ?: File(_uiState.value.activeFile?.path.orEmpty()).parent.orEmpty(), path).path

    private suspend fun createFileFromAction(effect: EditorEffect.CreateFile) {
        val target = resolveProjectPath(effect.path)
        if (File(target).exists()) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_file_exists, target)))
            return
        }
        File(target).parentFile?.mkdirs()
        fileSystemRepository.writeFile(target, effect.content)
            .onSuccess { openFile(target) }
            .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_action_failed, it.message.orEmpty()))) }
    }

    private fun extractStringAction(path: String): LspCodeAction? {
        if (File(path).extension.lowercase() !in setOf("kt", "java", "xml")) return null
        val title = Res.string(R.string.hardcoded_strings_extract_action)
        return LspCodeAction(
            title = title,
            kind = "refactor.extract",
            command = LspCommand(title = title, command = "codeforge.extractStringResource", arguments = listOf(path))
        )
    }

    private fun refreshMissingTools() {
        val runner = pluginToolRunner ?: return
        val ids = contributionRepository?.contributions?.value?.requires.orEmpty().map { it.pluginId }.toSet()
        viewModelScope.launch(Dispatchers.IO) {
            pluginsMissingTools.value = ids.filterTo(HashSet()) { id ->
                runCatching { runner.missingRequirements(id).isNotEmpty() }.getOrDefault(false)
            }
        }
    }

    private fun openCommandPalette(pluginCommands: List<PalettePluginCommand>) {
        refreshMissingTools()
        val state = _uiState.value
        val root = projectRoot.value ?: state.activeFile?.path?.let { File(it).parent }
        // Fertige Einträge des Editors; alles Weitere leiten die Anbieter der Palette aus dem Kontext ab.
        val contributed = editorContext(lastCaret)?.let { editorActions?.paletteItems(it) }.orEmpty() +
            root?.let { editorActions?.runTaskItems(it, Res.string(R.string.plugin_run_prefix), Res.string(R.string.plugin_test_prefix)) }.orEmpty() +
            editorActions?.panelItems(panels().mapValues { it.value.title }).orEmpty() +
            fileTestsItem(state)
        val context = PaletteContext(
            filePath = state.activeFile?.path,
            isLspConnected = state.isLspConnected,
            capabilities = state.serverCapabilities,
            projectOpen = projectRoot.value != null,
            gitRepo = projectRoot.value?.let { File(it, ".git").exists() } == true,
            pluginCommands = pluginCommands,
            ideCommands = ideCommands?.commands?.value.orEmpty(),
            hiddenCommandIds = paletteHidden(state),
            commandKeywords = contributionRepository?.contributions?.value?.commands.orEmpty()
                .filter { it.item.keywords.isNotEmpty() }
                .associate { it.item.id to it.item.keywords },
            contributed = contributed
        )
        _uiState.update { it.copy(commandPalette = commandPalette.open(context)) }
    }

    // Befehle mit `contributes.menus.commandPalette`, deren `when` für die aktive Datei nicht gilt.
    private fun paletteHidden(state: EditorUiState): Set<String> {
        val c = contributionRepository?.contributions?.value ?: return emptySet()
        val items = com.codeforge.core.domain.extension.ide.IdeMenus.items(
            com.codeforge.core.domain.extension.ide.MenuPlaces.COMMAND_PALETTE, c.menus, c.commands
        )
        val root = projectRoot.value
        val ctx = com.codeforge.core.domain.extension.ide.IdeMenus.fileContext(
            state.activeFile?.path, projectOpen = root != null, gitRepo = root != null && File(root, ".git").exists()
        )
        val visible = com.codeforge.core.domain.extension.ide.IdeMenus.visible(items, ctx).mapTo(HashSet()) { it.commandId }
        val hasSelection = lastCaret?.let { it.selectionStart != it.selectionEnd } == true
        // API 6: `requiresActiveFile`/`requiresSelection` aus `contributes.commands`.
        val unavailable = c.commands.filterNot { it.item.availableIn(state.activeFile != null, hasSelection) }.map { it.item.id }
        // Tatsächliche Lage: Datei/Sprache, Projekt, Git, installierte Programme der Plugins.
        val scene = com.codeforge.core.domain.extension.ide.CommandScene(
            filePath = state.activeFile?.path,
            projectRoot = root,
            gitRepo = root != null && File(root, ".git").exists(),
            hasSelection = hasSelection,
            lspConnected = state.isLspConnected,
            canFormat = state.activeFile != null,
            pluginsMissingTools = pluginsMissingTools.value,
            projectHas = { name -> root != null && File(root, name).exists() },
        )
        val situational = com.codeforge.core.domain.extension.ide.CommandAvailability
            .hidden(ideCommands?.commands?.value.orEmpty(), c, scene)
        return items.map { it.commandId }.filterTo(HashSet()) { it !in visible } + unavailable + situational
    }

    private fun runIdeCommand(id: String) = viewModelScope.launch {
        _uiState.update { it.copy(commandPalette = null) }
        val registry = ideCommands ?: return@launch
        val args = _uiState.value.activeFile?.path?.let { mapOf("path" to it) }.orEmpty()
        registry.execute(id, args)
            .onSuccess { result ->
                result?.takeIf { it.isNotBlank() && it != "true" }?.let { _effect.emit(EditorUiEffect.ShowSnackbar(it.take(MAX_ACTION_MESSAGE))) }
            }
            .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_plugin_action_failed, it.message.orEmpty()))) }
    }

    /** Was Plugins über die API 5 im Editor tun dürfen (siehe [com.codeforge.feature.editor.plugin.EditorIdeConnector]). */
    private inner class IdeEditorActions : com.codeforge.feature.editor.plugin.EditorIdeConnector.Actions {
        override suspend fun open(path: String, line: Int, column: Int): Boolean {
            if (!File(path).isFile) return false
            openFileRequestBridge.requestOpenAt(path, line, column)
            return true
        }

        override suspend fun applyEdits(path: String?, edits: List<com.codeforge.core.domain.extension.ide.IdeTextEdit>): Boolean {
            val active = _uiState.value.activeFile
            val target = path?.let(::normalize) ?: active?.path?.let(::normalize)
            val file = _uiState.value.openFiles.firstOrNull { normalize(it.path) == target } ?: return false
            val text = PluginEditorBridge.applyEdits(file.content, edits.map { com.codeforge.libs.plugin_api.TextEdit(it.start, it.end, it.newText) })
            if (file.path == active?.path) {
                // Aktive Datei über den Editor ändern (Rückgängig bleibt möglich).
                _effect.emit(EditorUiEffect.ApplyEditorText(newText = text, selectionStart = null, selectionEnd = null))
            } else {
                _uiState.update { s -> s.copy(openFiles = s.openFiles.map { if (it.path == file.path) it.copy(content = text, isDirty = true) else it }) }
            }
            return true
        }

        override suspend fun select(start: Int, end: Int): Boolean {
            val length = _uiState.value.activeFile?.content?.length ?: return false
            _effect.emit(EditorUiEffect.ApplyEditorText(null, start.coerceIn(0, length), end.coerceIn(0, length)))
            return true
        }

        override suspend fun save(path: String?): Boolean {
            val targets = if (path == null) {
                _uiState.value.openFiles.filter { it.isDirty }.map { normalize(it.path) }.toSet()
            } else {
                setOf(normalize(path))
            }
            return targets.isEmpty() || persistDirty(targets)
        }

        override suspend fun close(path: String): Boolean {
            val index = _uiState.value.openFiles.indexOfFirst { normalize(it.path) == normalize(path) }
            if (index < 0) return false
            closeTab(index)
            return true
        }

        override suspend fun format(): Boolean {
            if (_uiState.value.activeFile == null) return false
            formatCodeInternal(range = null, silentIfUnchanged = true)
            return true
        }
    }

    override fun onCleared() {
        ideConnector?.dispose()
        runCatching { bufferRegistration?.close() }
        super.onCleared()
    }

    // Leere Suche: offene Tabs; sonst unscharfe Suche über den Index (ohne Ordner-Durchlauf).
    private fun updateQuickOpen(query: String) {
        _uiState.update { s -> s.copy(quickOpen = s.quickOpen?.copy(query = query) ?: return) }
        val root = projectRoot.value
        quickOpenJob?.cancel()
        quickOpenJob = viewModelScope.launch {
            val index = root?.let { projectVfs?.index(it)?.getOrNull() }
            val rootDir = root?.let(::File)
            fun item(path: String, rel: String) = QuickOpenItem(path, rel.substringAfterLast('/'), rel.substringBeforeLast('/', ""))
            val items = if (query.isBlank() || index == null) {
                _uiState.value.openFiles.map { f ->
                    item(f.path, rootDir?.let { File(f.path).relativeToOrNull(it)?.path } ?: File(f.path).name)
                }
            } else {
                withContext(Dispatchers.Default) {
                    FileNameMatcher.search(index.files, query, QUICK_OPEN_LIMIT).map { item(it.file.path, it.file.relativePath) }
                }
            }
            _uiState.update { s -> s.copy(quickOpen = s.quickOpen?.copy(items = items, isLoading = false)) }
        }
    }

    private fun runServerCommand(command: String) = viewModelScope.launch {
        _uiState.update { it.copy(commandPalette = null) }
        lspClient.executeCommand(command, emptyList())
            .onSuccess { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.palette_server_command_done, command))) }
            .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.palette_server_command_failed, it.message.orEmpty()))) }
    }

    // Refactorings (`refactor.*`, `source.*`) an Cursor/Auswahl, nach Art sortiert; dazu „String-Ressource extrahieren“.
    private fun triggerRefactor(line: Int, col: Int, selection: LspRange?) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val range = selection ?: LspPosition(line, col).let { LspRange(it, it) }
        val fromServer = if (_uiState.value.isLspConnected) {
            lspClient.requestCodeActionsOfKind(active.path, range, REFACTOR_KINDS).getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val fromRegistry = editorContext(lastCaret)?.let { editorActions?.refactorActions(it) }.orEmpty()
        val actions = (fromServer + listOfNotNull(extractStringAction(active.path)) + fromRegistry)
            .sortedWith(compareBy({ codeActionKindRank(it.kind) }, { !it.isPreferred }))
        if (actions.isEmpty()) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.refactor_none)))
            return@launch
        }
        _uiState.update {
            it.copy(codeActions = actions, isCodeActionsSheetVisible = true, codeActionsMode = CodeActionsMode.REFACTOR)
        }
    }

    // Quelltext-Aktion für die ganze Datei: genau eine → direkt anwenden, mehrere → Auswahl.
    private fun runSourceAction(kind: String) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val lastLine = active.content.count { it == '\n' }
        val range = LspRange(LspPosition(0, 0), LspPosition(lastLine + 1, 0))
        val actions = lspClient.requestCodeActionsOfKind(active.path, range, listOf(kind)).getOrDefault(emptyList())
        when (actions.size) {
            0 -> _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.refactor_no_organize_imports)))
            1 -> applyCodeAction(actions.single())
            else -> _uiState.update {
                it.copy(codeActions = actions, isCodeActionsSheetVisible = true, codeActionsMode = CodeActionsMode.REFACTOR)
            }
        }
    }

    private fun applyCodeAction(action: LspCodeAction) = viewModelScope.launch {
        _uiState.update { it.copy(isCodeActionsSheetVisible = false) }
        val active = _uiState.value.activeFile
        val command = action.command
        if (command != null && command.command == PluginEditorBridge.COMMAND) {
            (command.arguments.firstOrNull() as? String)?.let { runEditorAction(it, lastCaret) }
            return@launch
        }
        if (command != null && command.command == "codeforge.extractStringResource" && active != null) {
            val root = projectRoot.value ?: File(active.path).parentFile?.absolutePath ?: active.path
            val route = "hardcoded_strings?targetPath=${Uri.encode(active.path)}&projectRoot=${Uri.encode(root)}"
            _effect.emit(EditorUiEffect.NavigateTo(route))
            return@launch
        }
        var handled = false
        val edit = action.edit
        if (edit != null) {
            handleWorkspaceEditFromLsp(edit)
            handled = true
        }
        if (command != null) {
            lspClient.executeCommand(command.command, command.arguments)
            handled = true
        }
        if (!handled) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_no_code_actions)))
        }
    }

    private fun triggerRename(line: Int, col: Int, fallbackName: String) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val pos = LspPosition(line, col)
        var nameToPropose = fallbackName
        lspClient.requestPrepareRename(active.path, pos).onSuccess { prepareResult ->
            if (prepareResult != null && prepareResult.placeholder.isNotBlank()) {
                nameToPropose = prepareResult.placeholder
            }
        }
        _uiState.update {
            it.copy(
                renameDialog = RenameDialogState(
                    path = active.path,
                    position = pos,
                    currentName = nameToPropose,
                    newName = nameToPropose
                )
            )
        }
    }

    private fun requestRenamePreview() = viewModelScope.launch {
        val state = _uiState.value.renameDialog ?: return@launch
        if (state.newName.isBlank() || state.newName == state.currentName) return@launch

        val fromServer = lspClient.requestRename(state.path, state.position, state.newName)
        // Liefert der Sprachserver nichts (oder gibt es keinen): Umbenennen-Quellen der Plugins fragen.
        val edit = fromServer.getOrNull()?.takeIf { it.changes.isNotEmpty() || it.documentChanges.isNotEmpty() }
            ?: pluginRename(state)
        if (edit == null) {
            val reason = fromServer.exceptionOrNull()?.message ?: "No changes returned"
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_rename_failed, reason)))
            return@launch
        }
        val allEdits = edit.allTextEdits()
        _uiState.update { s ->
            s.copy(
                renameDialog = s.renameDialog?.copy(
                    pendingEdit = edit,
                    pendingFileCount = allEdits.keys.size,
                    pendingEditCount = allEdits.values.sumOf { it.size },
                    isPreview = true
                )
            )
        }
    }

    private suspend fun pluginRename(state: RenameDialogState): LspWorkspaceEdit? {
        val ctx = editorContextAt(state.path, state.position.line, state.position.character) ?: return null
        return editorActions?.rename(ctx, state.newName)
    }

    private fun confirmRename() = viewModelScope.launch {
        val state = _uiState.value.renameDialog ?: return@launch
        val edit = state.pendingEdit ?: return@launch
        _uiState.update { it.copy(renameDialog = null) }
        handleWorkspaceEditFromLsp(edit)
    }

    private fun undoLastRename() = viewModelScope.launch {
        val undo = lastUndoAction ?: return@launch
        undo.invoke()
        lastUndoAction = null
        _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_rename_undone)))
    }

    private fun toggleOutline() = viewModelScope.launch {
        val current = _uiState.value.isOutlineVisible
        if (current) {
            _uiState.update { it.copy(isOutlineVisible = false) }
            return@launch
        }

        val active = _uiState.value.activeFile ?: return@launch
        _uiState.update { it.copy(isLoadingOutline = true, isOutlineVisible = true) }

        var symbols: List<LspDocumentSymbol> = emptyList()
        val caps = _uiState.value.serverCapabilities
        if (caps?.documentSymbolProvider == true) {
            symbols = lspClient.requestDocumentSymbols(active.path).getOrDefault(emptyList())
        }

        if (symbols.isEmpty()) {
            symbols = SymbolOutlineExtractor.extract(active.path, active.content)
        }

        _uiState.update {
            it.copy(
                outlineSymbols = symbols,
                isLoadingOutline = false
            )
        }
    }

    private fun goToDefinition(line: Int, col: Int) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val pos = LspPosition(line, col)
        // Ohne Treffer vom Sprachserver: Definitions-Quellen der Plugins fragen.
        val locations = lspClient.requestDefinition(active.path, pos).getOrDefault(emptyList())
            .ifEmpty { pluginLocations(active.path, line, col) { bridge, ctx -> bridge.definitions(ctx) } }
        val first = locations.firstOrNull()
        if (first == null) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_definition_not_found)))
        } else {
            openFileRequestBridge.requestOpenAt(
                first.uri.removePrefix("file://"),
                first.range.start.line + 1,
                first.range.start.character + 1
            )
        }
    }

    private suspend fun pluginLocations(
        path: String,
        line: Int,
        col: Int,
        query: suspend (PluginEditorBridge, EditorContext) -> List<com.codeforge.core.domain.model.LspLocation>
    ): List<com.codeforge.core.domain.model.LspLocation> {
        val bridge = editorActions ?: return emptyList()
        val ctx = editorContextAt(path, line, col) ?: return emptyList()
        return query(bridge, ctx)
    }

    private fun dismissHoverPopup() {
        hoverPopupJob?.cancel()
        hoverPopupJob = null
        if (_uiState.value.hoverPopup != null) _uiState.update { it.copy(hoverPopup = null) }
    }

    // Tipp auf ein Symbol: nach kurzer Pause still nachfragen (kein Hinweis, wenn der Server nichts weiß). Ein
    // neuer Tipp oder eine Textänderung bricht ab; Antworten für eine überholte Position werden verworfen.
    private fun requestHoverPopup(line: Int, col: Int) {
        dismissHoverPopup()
        linkPopup(line, col)?.let { popup ->
            _uiState.update { it.copy(hoverPopup = popup) }
            return
        }
        // Meldungen der Stelle stehen oben in derselben Karte (das eigene Fenster von sora ist aus).
        val problems = com.codeforge.feature.editor.overlay.HoverPopupRules.diagnosticsText(_uiState.value.activeDiagnostics, line, col)
        val active = hoverTarget(line, col)
        val file = active ?: _uiState.value.activeFile?.takeIf { problems != null } ?: return
        hoverPopupJob = viewModelScope.launch {
            delay(com.codeforge.feature.editor.overlay.HoverPopupRules.DELAY_MS)
            // Plugin-Hover (z. B. Git-Blame) nur noch über „Dokumentation“ im Menü, nicht bei jedem Tipp.
            val docs = active?.let { hoverDocs(it.path, it.content, line, col) }
            val text = listOfNotNull(problems, docs).joinToString(InlayHintRules.HOVER_SEPARATOR).ifEmpty { return@launch }
            if (_uiState.value.activeFile?.path != file.path) return@launch
            _uiState.update { it.copy(hoverPopup = com.codeforge.feature.editor.overlay.HoverPopupState(line, col, text)) }
        }
    }

    // Ressourcenwert und Hover des Sprachservers an der Stelle (null, wenn beide nichts liefern).
    private suspend fun hoverDocs(path: String, content: String, line: Int, col: Int): String? {
        val resource = resourceHover(path, content, line, col)
        val server = lspClient.requestHover(path, LspPosition(line, col)).getOrNull()?.contents?.trim()?.takeIf { it.isNotEmpty() }
        return listOfNotNull(resource, server).joinToString(InlayHintRules.HOVER_SEPARATOR).ifEmpty { null }
    }

    // Tipp auf einen Dokument-Link: Karte mit dem Ziel (Antippen öffnet es).
    private fun linkPopup(line: Int, col: Int): com.codeforge.feature.editor.overlay.HoverPopupState? {
        val links = _uiState.value.activeLspExtras.links
        val link = com.codeforge.feature.editor.overlay.LspExtrasRules.linkAt(links, LspPosition(line, col))
        val target = link?.target ?: return null
        val text = listOfNotNull(link.tooltip, "🔗 ${target.removePrefix("file://")}").joinToString("\n\n")
        return com.codeforge.feature.editor.overlay.HoverPopupState(line, col, text, linkTarget = target)
    }

    // Aktive Datei, wenn die Karte eingeschaltet ist und an Zeile/Spalte ein Bezeichner steht; sonst null.
    private fun hoverTarget(line: Int, col: Int) = _uiState.value.takeIf { it.displaySettings.hoverOnTap }?.activeFile
        ?.takeIf { file ->
            val lineText = file.content.lineSequence().drop(line).firstOrNull().orEmpty()
            com.codeforge.feature.editor.overlay.HoverPopupRules.isOnIdentifier(lineText, col)
        }

    // Hover auf einem Ressourcenverweis (@string/x, R.string.x): Wert im Standard und in allen Sprachen.
    private suspend fun resourceHover(path: String, content: String, line: Int, col: Int): String? {
        val isXml = com.codeforge.core.domain.android.AndroidResources.sourceKind(path) ?: return null
        val ref = InlayHintRules.offsetOf(content, line, col)
            ?.let { com.codeforge.core.domain.android.AndroidResources.refAt(content, isXml, it) }
        return ref?.let { r -> resourceIndex(path)?.let { com.codeforge.core.domain.android.AndroidResources.hover(r.key, it) } }
    }

    private fun showHover(line: Int, col: Int) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val resource = resourceHover(active.path, active.content, line, col)
        lspClient.requestHover(active.path, LspPosition(line, col))
            .onSuccess { info ->
                val server = info?.contents?.trim().orEmpty()
                val text = listOfNotNull(resource, server.takeIf { it.isNotEmpty() }).joinToString(InlayHintRules.HOVER_SEPARATOR)
                    .ifEmpty { pluginHover(active.path, line, col).orEmpty() }
                if (text.isEmpty()) {
                    _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_hover_none)))
                } else {
                    _uiState.update { it.copy(hoverText = text) }
                }
            }
            .onFailure {
                val text = resource ?: pluginHover(active.path, line, col)
                if (text == null) {
                    _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_hover_none)))
                } else {
                    _uiState.update { it.copy(hoverText = text) }
                }
            }
    }

    /**
     * Gemeinsamer Sprung für Typ-Definition und Implementierungen: ein Treffer öffnet direkt,
     * mehrere erscheinen in der Verwendungen-Liste (mit [symbolName] als Titel).
     */
    private fun goToLocations(
        line: Int,
        col: Int,
        symbolName: String?,
        notFoundRes: Int,
        request: suspend (String, LspPosition) -> Result<List<com.codeforge.core.domain.model.LspLocation>>
    ) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        request(active.path, LspPosition(line, col))
            .onSuccess { locations ->
                when {
                    locations.isEmpty() -> _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(notFoundRes)))
                    locations.size == 1 || symbolName == null -> {
                        val first = locations.first()
                        openFileRequestBridge.requestOpenAt(
                            first.uri.removePrefix("file://"),
                            first.range.start.line + 1,
                            first.range.start.character + 1
                        )
                    }
                    else -> _uiState.update {
                        it.copy(referencesList = locations, referencesSymbol = symbolName, isReferencesSheetVisible = true)
                    }
                }
            }
            .onFailure { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(notFoundRes))) }
    }

    private var signatureJob: kotlinx.coroutines.Job? = null

    private fun requestSignatureHelp(line: Int, col: Int) {
        val active = _uiState.value.activeFile ?: return
        if (lspClient.capabilitiesFor(active.path)?.signatureHelpProvider == false) return
        signatureJob?.cancel()
        signatureJob = viewModelScope.launch {
            lspClient.requestSignatureHelp(active.path, LspPosition(line, col))
                .onSuccess { help -> _uiState.update { it.copy(signatureHelp = help) } }
                .onFailure { _uiState.update { s -> s.copy(signatureHelp = null) } }
        }
    }

    private fun findReferences(line: Int, col: Int, symbolName: String) = viewModelScope.launch {
        val active = _uiState.value.activeFile ?: return@launch
        val pos = LspPosition(line, col)
        val locations = lspClient.requestReferences(active.path, pos).getOrDefault(emptyList())
            .ifEmpty { pluginLocations(active.path, line, col) { bridge, ctx -> bridge.references(ctx) } }
        if (locations.isEmpty()) {
            _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.lsp_references_not_found)))
        } else {
            _uiState.update {
                it.copy(referencesList = locations, referencesSymbol = symbolName, isReferencesSheetVisible = true)
            }
        }
    }

    private fun selectTab(index: Int) {
        if (index !in _uiState.value.openFiles.indices) return
        _uiState.update { it.copy(activeFileIndex = index) }
        _uiState.value.activeFile?.path?.let { pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.EditorActivated(it)) }
        publishActiveFileToBridge()
        val file = _uiState.value.openFiles.getOrNull(index)
        if (file != null) {
            lspClient.setActiveDocument(file.path)
            val langId = languageIdFor(file.path)
            val workspaceRoot = projectRoot.value ?: File(file.path).parentFile?.absolutePath
            viewModelScope.launch {
                lspSessionController.onFileOpened(langId, workspaceRoot, file.path)
            }
        } else {
            lspClient.setActiveDocument(null)
        }
        scheduleWorkspaceSync()
    }

    private fun openFile(path: String) = viewModelScope.launch {
        val existingIndex = _uiState.value.openFiles.indexOfFirst { it.path == path }
        if (existingIndex >= 0) {
            selectTab(existingIndex)
            return@launch
        }

        _uiState.update { it.copy(isLoading = true) }
        openFileUseCase(path)
            .onSuccess { file ->
                _uiState.update { s ->
                    s.copy(
                        openFiles = s.openFiles + OpenFile(path = file.path, content = file.content),
                        activeFileIndex = s.openFiles.size,
                        isLoading = false
                    )
                }
                documentVersions[file.path] = 1
                pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.FileOpened(file.path))
                lspClient.setActiveDocument(file.path)
                val langId = languageIdFor(file.path)
                val workspaceRoot = projectRoot.value ?: File(file.path).parentFile?.absolutePath
                lspSessionController.onFileOpened(langId, workspaceRoot, file.path)
                lspClient.didOpen(file.path, langId, file.content)
                publishActiveFileToBridge()
                scheduleWorkspaceSync()
            }
            .onFailure {
                _uiState.update { it.copy(isLoading = false) }
                _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_fehler_beim_oeffnen, it.message.orEmpty())))
            }
    }

    /**
     * Schließt alle Tabs außer [keepIndex] (null = alle). Tabs mit ungespeicherten Änderungen bleiben
     * offen, damit nichts stillschweigend verloren geht.
     */
    private fun closeTabs(keepIndex: Int?) {
        val files = _uiState.value.openFiles
        val keepPath = keepIndex?.let { files.getOrNull(it)?.path }
        val victims = files.withIndex()
            .filter { (_, f) -> f.path != keepPath && !f.isDirty }
            .map { it.value.path }
        victims.forEach { path ->
            val idx = _uiState.value.openFiles.indexOfFirst { it.path == path }
            if (idx >= 0) closeTab(idx)
        }
        keepPath?.let { kp ->
            val idx = _uiState.value.openFiles.indexOfFirst { it.path == kp }
            if (idx >= 0) onEvent(EditorUiEvent.SelectTab(idx))
        }
        if (_uiState.value.openFiles.any { it.isDirty } && victims.size < files.size - (if (keepPath != null) 1 else 0)) {
            viewModelScope.launch { _effect.emit(EditorUiEffect.ShowSnackbar(Res.string(R.string.editor_tabs_ungespeichert_offen))) }
        }
    }

    private fun closeTab(index: Int) {
        val currentFiles = _uiState.value.openFiles
        if (index !in currentFiles.indices) return
        val closedPath = currentFiles[index].path
        var newActivePath: String? = null
        _uiState.update { s ->
            if (index !in s.openFiles.indices) return@update s
            val updated = s.openFiles.toMutableList().apply { removeAt(index) }
            val newActive = when {
                updated.isEmpty() -> 0
                s.activeFileIndex >= updated.size -> updated.size - 1
                s.activeFileIndex < 0 -> 0
                else -> s.activeFileIndex
            }
            newActivePath = updated.getOrNull(newActive)?.path
            s.copy(openFiles = updated, activeFileIndex = newActive)
        }
        documentVersions.remove(closedPath)
        pluginEvents.publish(com.codeforge.core.domain.extension.HostEvent.FileClosed(closedPath))
        viewModelScope.launch { lspClient.didClose(closedPath) }
        if (newActivePath != null) {
            lspClient.setActiveDocument(newActivePath)
            val langId = languageIdFor(newActivePath!!)
            val workspaceRoot = projectRoot.value ?: File(newActivePath!!).parentFile?.absolutePath
            viewModelScope.launch { lspSessionController.onFileOpened(langId, workspaceRoot, newActivePath) }
        } else {
            lspClient.setActiveDocument(null)
        }
        publishActiveFileToBridge()
        scheduleWorkspaceSync()
    }

    private fun updateBuffer(text: String) {
        val activePath = _uiState.value.activeFile?.path
        val oldContent = _uiState.value.activeFile?.content.orEmpty()
        val oldLines = oldContent.count { it == '\n' }
        val newLines = text.count { it == '\n' }

        _uiState.update { s ->
            if (s.openFiles.isEmpty()) return@update s
            val updated = s.openFiles.toMutableList()
            val safeIndex = s.activeFileIndex.coerceIn(0, updated.lastIndex)
            val current = updated[safeIndex]
            if (current.content == text) return@update s
            updated[safeIndex] = current.copy(content = text, isDirty = true)
            s.copy(openFiles = updated, activeFileIndex = safeIndex)
        }
        if (activePath != null) {
            val nextVersion = (documentVersions[activePath] ?: 1) + 1
            documentVersions[activePath] = nextVersion
            viewModelScope.launch { lspClient.didChange(activePath, text, nextVersion) }

            // Haltepunkte mitführen bei Zeilenänderungen
            if (oldLines != newLines) {
                val root = projectRoot.value ?: File(activePath).parentFile?.absolutePath
                if (root != null) {
                    val delta = newLines - oldLines
                    val changeLine = findFirstDifferenceLine(oldContent, text)
                    viewModelScope.launch {
                        breakpointRepository?.adjustBreakpointsOnEdit(root, activePath, changeLine, delta)
                    }
                }
            }
        }
        publishActiveFileToBridge()
        scheduleWorkspaceSync()
    }

    private fun findFirstDifferenceLine(oldText: String, newText: String): Int {
        var line = 1
        val minLen = minOf(oldText.length, newText.length)
        for (i in 0 until minLen) {
            if (oldText[i] != newText[i]) return line
            if (oldText[i] == '\n') line++
        }
        return line
    }

    private fun formatCode(range: LspRange? = null) = viewModelScope.launch {
        formatCodeInternal(range = range, silentIfUnchanged = false)
    }

    private suspend fun formatCodeInternal(range: LspRange?, silentIfUnchanged: Boolean) {
        val active = _uiState.value.activeFile ?: return
        val tab = _uiState.value.displaySettings.tabSize
        val fallback = UnifiedFormatOptions(indentSize = tab)
        val projectRootPath = projectRoot.value ?: File(active.path).parentFile?.absolutePath

        val result = if (range != null) {
            codeFormatterRepository.formatRange(active.path, active.content, range, projectRootPath, fallback)
        } else {
            codeFormatterRepository.formatFile(active.path, active.content, projectRootPath, fallback)
        }

        result.onSuccess { formatted ->
            if (!formatted.isUnchanged) {
                updateBuffer(formatted.text)
            }
            _effect.emit(
                EditorUiEffect.ApplyFormattedText(
                    formattedText = formatted.text,
                    sourceName = formatted.sourceName,
                    isUnchanged = formatted.isUnchanged,
                    warning = formatted.warning
                )
            )
            if (!silentIfUnchanged) {
                val message = if (formatted.isUnchanged) {
                    Res.string(R.string.editor_bereits_formatiert)
                } else {
                    Res.string(R.string.editor_format_success_with_source, formatted.sourceName)
                }
                _effect.emit(EditorUiEffect.ShowSnackbar(message))
            }
        }.onFailure { error ->
            _effect.emit(
                EditorUiEffect.ShowSnackbar(
                    error.message ?: Res.string(R.string.editor_lsp_formatierung_fehlgeschlagen, "Error")
                )
            )
        }
    }

    companion object {
        private const val ANNOTATION_DEBOUNCE_MS = 300L
        private val REFACTOR_KINDS = listOf("refactor", "source")
        private const val MAX_ACTION_MESSAGE = 500
        private const val MAX_RUN_LINES = 2_000
        private const val TEST_DISCOVERY_DEBOUNCE_MS = 400L
        private const val INLAY_HINT_DEBOUNCE_MS = 600L
        private const val SEMANTIC_TOKENS_DEBOUNCE_MS = 350L
        private val PARAMETER_HINT_EXTENSIONS = listOf(".kt", ".kts", ".java")
        private const val MAX_RUN_LINE = 2_000
        private const val CANCELLED_EXIT = 130
        private const val QUICK_OPEN_LIMIT = 100
        private const val WATCHED_CREATED = 1
        private const val WATCHED_CHANGED = 2
        private const val WATCHED_DELETED = 3

        fun languageIdFor(path: String): String {
            val extension = path.substringAfterLast('.', "").lowercase()
            return when (extension) {
                "kt", "kts" -> "kotlin"
                "java" -> "java"
                "xml", "xsd", "xsl", "xslt", "svg", "plist" -> "xml"
                "json", "jsonc" -> "json"
                "py" -> "python"
                "c", "h" -> "c"
                "cpp", "cc", "cxx", "hpp", "hh" -> "cpp"
                "rs" -> "rust"
                "html", "htm" -> "html"
                "css" -> "css"
                "yaml", "yml" -> "yaml"
                "toml" -> "toml"
                "sh", "bash", "zsh" -> "shellscript"
                "go" -> "go"
                "ts", "tsx", "mts", "cts" -> "typescript"
                "js", "jsx", "mjs", "cjs" -> "javascript"
                "dart" -> "dart"
                "zig", "zon" -> "zig"
                "lua" -> "lua"
                "d", "di" -> "d"
                "cmake" -> "cmake"
                "gradle" -> "plaintext"
                else -> {
                    if (path.substringAfterLast('/').equals("CMakeLists.txt", ignoreCase = true)) {
                        "cmake"
                    } else if (hasShellShebang(path)) {
                        "shellscript"
                    } else {
                        when (EditorLanguageType.fromPath(path)) {
                            EditorLanguageType.KOTLIN, EditorLanguageType.GRADLE_KTS -> "kotlin"
                            EditorLanguageType.JAVA -> "java"
                            EditorLanguageType.XML -> "xml"
                            EditorLanguageType.JSON -> "json"
                            EditorLanguageType.PLAIN -> "plaintext"
                        }
                    }
                }
            }
        }

        private fun hasShellShebang(path: String): Boolean = runCatching {
            val file = java.io.File(path)
            if (file.isFile && file.length() > 2) {
                file.bufferedReader().use { reader ->
                    val firstLine = reader.readLine()?.trim() ?: ""
                    firstLine.startsWith("#!") && (
                        firstLine.contains("bash") ||
                        firstLine.contains("sh") ||
                        firstLine.contains("zsh")
                    )
                }
            } else false
        }.getOrDefault(false)
    }

    private fun publishActiveFileToBridge() {
        val active = _uiState.value.activeFile
        if (active == null || !active.path.endsWith(".kt")) {
            previewBridge.publish(null)
            _uiState.update { if (it.previewGutter.isEmpty()) it else it.copy(previewGutter = emptyList()) }
            return
        }

        val composables = composeSourceAnalyzer.findComposables(active.content)
        val gutter = composables.filter { it.hasPreviewAnnotation && it.variant == 0 }
            .map {
                com.codeforge.feature.editor.overlay.PreviewGutterTarget(
                    it.startLine,
                    it.functionName,
                    previewBridge.renderStatus.value[active.path]?.get(it.functionName)
                )
            }
        _uiState.update { if (it.previewGutter == gutter) it else it.copy(previewGutter = gutter) }
        previewBridge.publish(
            if (composables.isEmpty()) {
                null
            } else {
                ActiveComposableFile(
                    path = active.path,
                    content = active.content,
                    composableFunctionNames = composables.map { it.functionName }.distinct()
                )
            }
        )
    }

    /** Fragt nach ungespeicherten Änderungen, bevor [onProceed] läuft. */
    fun requestClose(onProceed: () -> Unit) {
        val dirty = _uiState.value.openFiles.filter { it.isDirty }
        if (dirty.isEmpty()) {
            onProceed()
        } else {
            pendingCloseAction = onProceed
            _uiState.update { it.copy(isSaveOnCloseDialogVisible = true, saveOnCloseErrors = emptyMap()) }
        }
    }

    private fun executeSaveAllAndClose() = viewModelScope.launch {
        val dirty = _uiState.value.openFiles.filter { it.isDirty }
        val errors = mutableMapOf<String, String>()
        val succeededPaths = mutableSetOf<String>()

        for (file in dirty) {
            fileSystemRepository.writeFile(file.path, file.content).fold(
                onSuccess = { succeededPaths.add(file.path) },
                onFailure = { errors[file.path] = it.message ?: "Speichern fehlgeschlagen" }
            )
        }

        _uiState.update { s ->
            s.copy(
                openFiles = s.openFiles.map { f ->
                    if (f.path in succeededPaths) f.copy(isDirty = false) else f
                },
                saveOnCloseErrors = errors
            )
        }

        val root = projectRoot.value
        if (root != null && workspaceRepository != null) {
            val remainingDirty = _uiState.value.openFiles
                .filter { it.isDirty }
                .map { toRelativePath(it.path, root) }
            workspaceRepository.updateModifiedFiles(File(root), remainingDirty)
        }

        if (errors.isEmpty()) {
            _uiState.update { it.copy(isSaveOnCloseDialogVisible = false) }
            val action = pendingCloseAction
            pendingCloseAction = null
            action?.invoke()
        }
    }

    private fun executeDiscardAllAndClose() = viewModelScope.launch {
        val dirty = _uiState.value.openFiles.filter { it.isDirty }
        for (file in dirty) {
            fileSystemRepository.readFile(file.path).onSuccess { handle ->
                _uiState.update { s ->
                    s.copy(
                        openFiles = s.openFiles.map { f ->
                            if (f.path == file.path) f.copy(content = handle.content, isDirty = false) else f
                        }
                    )
                }
            }
        }
        val root = projectRoot.value
        if (root != null && workspaceRepository != null) {
            workspaceRepository.updateModifiedFiles(File(root), emptyList())
        }
        _uiState.update { it.copy(isSaveOnCloseDialogVisible = false, saveOnCloseErrors = emptyMap()) }
        val action = pendingCloseAction
        pendingCloseAction = null
        action?.invoke()
    }

    private fun dismissSaveOnCloseDialog() {
        pendingCloseAction = null
        _uiState.update { it.copy(isSaveOnCloseDialogVisible = false, saveOnCloseErrors = emptyMap()) }
    }

    private fun scheduleWorkspaceSync() {
        val root = projectRoot.value ?: return
        val repo = workspaceRepository ?: return
        syncWorkspaceJob?.cancel()
        syncWorkspaceJob = viewModelScope.launch {
            delay(500)
            val state = _uiState.value
            val rootDir = File(root)
            val openCfmFiles = state.openFiles.mapIndexed { idx, f ->
                CfmOpenFile(
                    path = toRelativePath(f.path, root),
                    active = idx == state.activeFileIndex,
                    cursor = null
                )
            }
            val modifiedRelPaths = state.openFiles
                .filter { it.isDirty }
                .map { toRelativePath(it.path, root) }

            repo.updateOpenFiles(rootDir, openCfmFiles)
            repo.updateModifiedFiles(rootDir, modifiedRelPaths)
        }
    }

    private fun toRelativePath(absolutePath: String, projectRootPath: String): String = try {
        val rootCanonical = File(projectRootPath).canonicalPath
        val fileCanonical = File(absolutePath).canonicalPath
        // Dateien aus weiteren Wurzelordnern (Multi-Root) bleiben absolut.
        if (!fileCanonical.startsWith(rootCanonical + File.separator)) {
            fileCanonical
        } else {
            fileCanonical.removePrefix(rootCanonical).trimStart(File.separatorChar).replace(File.separatorChar, '/')
        }
    } catch (_: Exception) {
        absolutePath.substringAfterLast('/')
    }
}
