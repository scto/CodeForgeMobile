/**
 * Modul: :feature:filetree
 * @author Thomas Schmid
 */
package com.codeforge.feature.filetree

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.common.FileHeaderContext
import com.codeforge.core.common.FileHeaderRenderer
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.model.LspFileRename
import com.codeforge.core.domain.model.SnippetVariableResolver
import com.codeforge.core.domain.refactoring.RenameRefactorPlan
import com.codeforge.core.domain.refactoring.RenameRefactoringService
import com.codeforge.core.domain.repository.FileSystemRepository
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.indexing_api.ProjectVfs
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ViewModel des Dateibaums. */
@HiltViewModel
class FileTreeViewModel @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
    private val openFileRequestBridge: OpenFileRequestBridge,
    private val settingsRepository: SettingsRepository,
    private val gitRepository: com.codeforge.core.domain.repository.GitRepository? = null,
    private val fileSyncBridge: com.codeforge.core.navigation.FileSyncBridge? = null,
    private val pluginUi: com.codeforge.core.domain.extension.PluginUiRepository? = null,
    private val contributionRepository: com.codeforge.core.domain.extension.ContributionRepository? = null,
    private val toolRunner: com.codeforge.core.domain.extension.PluginToolRunner? = null,
    private val renameRefactoring: RenameRefactoringService? = null,
    private val ideCommands: com.codeforge.core.domain.extension.ide.IdeCommandRegistry? = null,
    // Virtuelles Dateisystem: meldet neue/gelöschte Dateien (auch aus Terminal, Git, Agent) → Baum aktualisiert sich.
    private val vfs: ProjectVfs? = null,
    // workspace.json → folders: zusätzliche Wurzelordner (Multi-Root) unter dem Projekt im Baum.
    private val ideConfig: com.codeforge.core.domain.config.IdeConfigRepository? = null,
) : ViewModel() {

    // Einträge der Plugins mit `registerMenuItem` (API 2); dazu kommen je Ziel die aus contributes.menus (API 5).
    private var legacyMenuEntries: List<com.codeforge.core.domain.extension.PluginMenuEntry> = emptyList()

    private val _uiState = MutableStateFlow(FileTreeUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<FileTreeUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<FileTreeUiEffect>()
    /** Einmalige Effekte. */
    val effect: SharedFlow<FileTreeUiEffect> = _effect.asSharedFlow()

    private var initialized = false
    private var expanded: Set<String> = emptySet()
    private var rebuildJob: Job? = null
    private var foldersJob: Job? = null
    private var toolJob: Job? = null
    private var watchJob: Job? = null

    init {
        contributionRepository?.let { repo ->
            viewModelScope.launch {
                repo.contributions.collect { c ->
                    _uiState.update { it.copy(tools = c.tools.map { r -> FileTreeTool(r.pluginId, r.item) }) }
                }
            }
        }
        // Persistierte Optionen (Sortierung, Ansicht, Versteckte) → State + Neuaufbau.
        viewModelScope.launch {
            settingsRepository.appSettings.collect { settings ->
                val options = FileTreeOptions.fromProto(settings.fileTree)
                if (options != _uiState.value.options) {
                    _uiState.update { it.copy(options = options) }
                    rebuildEntries()
                }
            }
        }
        pluginUi?.let { ui ->
            viewModelScope.launch {
                ui.menuEntries.collect { all ->
                    val entries = all.filter { it.target == com.codeforge.core.domain.extension.PluginMenuTarget.FILE_CONTEXT_MENU }
                    legacyMenuEntries = entries
                    _uiState.update { it.copy(pluginMenuEntries = entries) }
                }
            }
            viewModelScope.launch { ui.messages.collect { _effect.emit(FileTreeUiEffect.ShowSnackbar(it)) } }
        }
        // Nach dem Speichern im Editor den Git-Status auffrischen (entprellt, ein JGit-Status pro Burst).
        viewModelScope.launch {
            @OptIn(kotlinx.coroutines.FlowPreview::class)
            fileSyncBridge?.savedFiles?.debounce(500)?.collect { refreshGitStatus() }
        }
    }

    // contributes.menus.fileTree/context, deren `when` für [path] gilt (pluginId leer = Befehlsverzeichnis).
    private fun contributedEntries(path: String): List<com.codeforge.core.domain.extension.PluginMenuEntry> {
        val c = contributionRepository?.contributions?.value ?: return emptyList()
        val root = _uiState.value.rootPath.takeIf { it.isNotEmpty() }
        val ctx = com.codeforge.core.domain.extension.ide.IdeMenus.fileContext(
            path, projectOpen = root != null, gitRepo = root != null && java.io.File(root, ".git").exists()
        )
        val items = com.codeforge.core.domain.extension.ide.IdeMenus.items(
            com.codeforge.core.domain.extension.ide.MenuPlaces.FILE_TREE_CONTEXT, c.menus, c.commands
        )
        return com.codeforge.core.domain.extension.ide.IdeMenus.visible(items, ctx).map {
            com.codeforge.core.domain.extension.PluginMenuEntry(
                "", it.commandId, it.title, com.codeforge.core.domain.extension.PluginMenuTarget.FILE_CONTEXT_MENU, it.commandId
            )
        }
    }

    /** Setzt den Wurzelordner und lädt den Baum. */
    fun initialize(rootPath: String) {
        if (initialized && _uiState.value.rootPath == rootPath) return
        initialized = true
        _uiState.update { it.copy(rootPath = rootPath) }
        rebuildEntries()
        refreshGitStatus()
        watchProject(rootPath)
        watchFolders()
    }

    // Geänderte Wurzelordner (Befehl „Workspace: Ordner hinzufügen“ oder Bearbeiten der workspace.json) → Baum neu.
    private fun watchFolders() {
        val source = ideConfig ?: return
        foldersJob?.cancel()
        foldersJob = viewModelScope.launch {
            source.config.map { it.folders }.distinctUntilChanged().drop(1).collect { rebuildEntries() }
        }
    }

    private fun extraRoots(root: String): List<File> =
        ideConfig?.let { WorkspaceFolders.resolve(root, it.config.value.folders) }.orEmpty()

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun watchProject(rootPath: String) {
        val source = vfs ?: return
        watchJob?.cancel()
        watchJob = viewModelScope.launch {
            source.index(rootPath)
            source.changes(rootPath).debounce(WATCH_DEBOUNCE_MS).collect { change ->
                // Angelegt/gelöscht → Baum neu; nur geändert → reicht der Git-Status.
                if (change.added.isNotEmpty() || change.removed.isNotEmpty()) rebuildEntries()
                refreshGitStatus()
            }
        }
    }

    /** Lädt den Git-Status neu (Initialisierung, Aktualisieren, Dateisystem-Änderungen); leer bei Deaktivierung. */
    private fun refreshGitStatus() {
        val root = _uiState.value.rootPath
        val repo = gitRepository ?: return
        viewModelScope.launch {
            val enabled = !settingsRepository.appSettings.first().git.fileNameColorsDisabled
            if (!enabled || root.isBlank() || !File(root, ".git").exists()) {
                _uiState.update { it.copy(gitStatus = FileTreeGitStatus.EMPTY) }
                return@launch
            }
            repo.status(root).onSuccess { status ->
                _uiState.update { it.copy(gitStatus = FileTreeGitStatus.from(root, status.entries, status.executablePaths)) }
            }
        }
    }

    /** Berechnet die Zeilenliste auf IO neu (vorherige Berechnung wird abgebrochen). */
    private fun rebuildEntries() {
        val root = _uiState.value.rootPath
        if (root.isBlank()) return
        val options = _uiState.value.options
        val open = expanded
        rebuildJob?.cancel()
        rebuildJob = viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { FileTreeBuilder.build(File(root), options, open, extraRoots(root)) }
            _uiState.update { it.copy(entries = entries, workspaceRoots = extraRoots(root).map { f -> f.path }.toSet()) }
        }
    }

    private fun updateOptions(transform: (FileTreeOptions) -> FileTreeOptions) {
        val next = transform(_uiState.value.options)
        _uiState.update { it.copy(options = next) } // sofort sichtbar, Persistierung folgt
        rebuildEntries()
        viewModelScope.launch { settingsRepository.updateFileTree { next.toProto() } }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: FileTreeUiEvent) {
        when (event) {
            is FileTreeUiEvent.ToolClicked -> toolClicked(event.pluginId, event.toolId)
            is FileTreeUiEvent.ToolInputChanged -> _uiState.update {
                val d = it.toolDialog as? ToolDialogState.Form ?: return@update it
                it.copy(toolDialog = d.copy(input = event.value))
            }
            FileTreeUiEvent.ToolFormConfirmed -> (_uiState.value.toolDialog as? ToolDialogState.Form)
                ?.let { prepareRun(it.item, it.input) }
            FileTreeUiEvent.ToolInstallConfirmed -> (_uiState.value.toolDialog as? ToolDialogState.Install)
                ?.let { installAndRun(it) }
            FileTreeUiEvent.ToolDialogDismissed -> {
                toolJob?.cancel()
                val finished = (_uiState.value.toolDialog as? ToolDialogState.Running)?.phase == ToolPhase.DONE
                _uiState.update { it.copy(toolDialog = null) }
                if (finished) bumpRefreshToken()
            }
            is FileTreeUiEvent.ToggleExpanded -> {
                expanded = if (event.key in expanded) expanded - event.key else expanded + event.key
                rebuildEntries()
            }
            is FileTreeUiEvent.SortModeChanged -> updateOptions { it.copy(sortMode = event.value) }
            is FileTreeUiEvent.SortByChanged -> updateOptions { it.copy(sortBy = event.value) }
            is FileTreeUiEvent.DescendingChanged -> updateOptions { it.copy(descending = event.value) }
            is FileTreeUiEvent.ViewChanged -> updateOptions { it.copy(view = event.value) }
            is FileTreeUiEvent.ShowHiddenChanged -> updateOptions { it.copy(showHidden = event.value) }
            is FileTreeUiEvent.FileOpened -> openFile(event.path)
            is FileTreeUiEvent.ContextMenuRequested -> _uiState.update {
                it.copy(
                    contextTarget = FileTreeContextTarget(event.path, event.isDirectory),
                    contextGit = gitRepository?.let { _ -> it.gitStatus.contextFor(event.path, event.isDirectory) },
                    pluginMenuEntries = contributedEntries(event.path) + legacyMenuEntries
                )
            }

            FileTreeUiEvent.DismissContextMenu -> _uiState.update { it.copy(contextTarget = null) }
            is FileTreeUiEvent.RunPluginEntry -> runPluginEntry(event.pluginId, event.commandId)
            is FileTreeUiEvent.WorkspaceAction -> runWorkspaceAction(event.commandId)
            FileTreeUiEvent.CreateFileClicked -> startAction(FileTreeActionType.CREATE_FILE)
            FileTreeUiEvent.CreateDirectoryClicked -> startAction(FileTreeActionType.CREATE_DIRECTORY)
            FileTreeUiEvent.RenameClicked -> startActionOnContextTarget(FileTreeActionType.RENAME)
            FileTreeUiEvent.PropertiesClicked -> showProperties()
            FileTreeUiEvent.AnalyzeApkClicked -> analyzeApk()
            FileTreeUiEvent.ScanHardcodedStringsClicked -> scanHardcodedStrings()
            FileTreeUiEvent.OpenWithClicked -> openWith()
            FileTreeUiEvent.ConvertLayoutToComposeClicked -> convertLayoutToCompose()
            FileTreeUiEvent.DismissProperties -> _uiState.update { it.copy(propertiesTarget = null) }
            FileTreeUiEvent.DeleteClicked -> requestDelete()
            FileTreeUiEvent.ConfirmDelete -> confirmDelete()
            FileTreeUiEvent.CancelDelete -> _uiState.update { it.copy(deleteConfirmTarget = null) }
            is FileTreeUiEvent.ActionConfirmed -> confirmAction(event.inputName)
            FileTreeUiEvent.ActionCancelled -> _uiState.update { it.copy(pendingAction = null) }
            is FileTreeUiEvent.ConfirmRenamePlan -> confirmRenamePlan(event.adjustReferences)
            FileTreeUiEvent.CancelRenamePlan -> _uiState.update { it.copy(renamePlan = null) }
            FileTreeUiEvent.Refresh -> bumpRefreshToken()
            is FileTreeUiEvent.GitAction -> runGitAction(event.action)
            is FileTreeUiEvent.Clip -> runClipAction(event.action)
        }
    }

    // Ordner zum Workspace hinzufügen/entfernen, Terminal im Ordner: Befehle `cfm.workspace.*` mit dem Pfad.
    private fun runWorkspaceAction(commandId: String) {
        val path = _uiState.value.contextTarget?.path ?: return
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch {
            val result = ideCommands?.execute(commandId, mapOf("path" to path)) ?: return@launch
            val message = result.fold({ it }, { it.message })
            message?.takeIf { it.isNotBlank() }?.let { _effect.emit(FileTreeUiEffect.ShowSnackbar(it)) }
            rebuildEntries()
        }
    }

    private fun runPluginEntry(pluginId: String, commandId: String) {
        val path = _uiState.value.contextTarget?.path
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch {
            val result = if (pluginId.isEmpty()) {
                // API 5: Befehl aus dem Befehlsverzeichnis mit dem Pfad des Eintrags.
                ideCommands?.execute(commandId, path?.let { mapOf("path" to it) }.orEmpty())?.map { }
            } else {
                pluginUi?.runCommand(pluginId, commandId, path)
            }
            result?.onFailure {
                _effect.emit(FileTreeUiEffect.ShowSnackbar(com.codeforge.core.resources.Res.string(com.codeforge.core.resources.R.string.editor_plugin_befehl_fehlgeschlagen, it.message.orEmpty())))
            }
        }
    }

    private fun openFile(path: String) = viewModelScope.launch {
        openFileRequestBridge.requestOpen(path)
        _effect.emit(FileTreeUiEffect.FileOpenedInEditor(path))
    }

    private fun startAction(type: FileTreeActionType) {
        val basePath = _uiState.value.contextTarget
            ?.takeIf { it.isDirectory }
            ?.path
            ?: _uiState.value.rootPath
        _uiState.update { it.copy(pendingAction = FileTreeAction(type, basePath), contextTarget = null) }
    }

    private fun startActionOnContextTarget(type: FileTreeActionType) {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(pendingAction = FileTreeAction(type, target.path), contextTarget = null) }
    }

    private companion object {
        const val MAX_TOOL_LINES = 1000
        const val WATCH_DEBOUNCE_MS = 300L
    }

    private fun showProperties() {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(contextTarget = null) }
        // Ordnergrößen werden rekursiv gezählt – nicht auf dem Hauptthread.
        viewModelScope.launch {
            val props = withContext(Dispatchers.IO) {
                FileTreeFormatters.extractFileProperties(File(target.path), target.isDirectory)
            }
            _uiState.update { it.copy(propertiesTarget = props) }
        }
    }

    // Zwischenablage: vormerken, einfügen (Ordner des Ziels bzw. Projektwurzel), Pfade kopieren.
    private fun runClipAction(action: FileTreeClipAction) {
        val state = _uiState.value
        val target = state.contextTarget
        _uiState.update { it.copy(contextTarget = null) }
        when (action) {
            FileTreeClipAction.CUT, FileTreeClipAction.COPY -> target?.let { t ->
                val clip = FileTreeClipboard(t.path, t.isDirectory, cut = action == FileTreeClipAction.CUT)
                _uiState.update { it.copy(clipboard = clip) }
                val msg = if (clip.cut) R.string.filetree_clip_cut_done else R.string.filetree_clip_copy_done
                emitSnackbar(Res.string(msg, File(t.path).name))
            }
            FileTreeClipAction.PASTE -> target?.let { t -> paste(if (t.isDirectory) t.path else File(t.path).parent ?: state.rootPath) }
            FileTreeClipAction.PASTE_ROOT -> paste(state.rootPath)
            FileTreeClipAction.CLEAR -> _uiState.update { it.copy(clipboard = null) }
            FileTreeClipAction.COPY_PATH -> target?.let { emitCopy(File(it.path).absolutePath) }
            FileTreeClipAction.COPY_RELATIVE_PATH -> target?.let {
                emitCopy(File(it.path).absoluteFile.relativeToOrSelf(File(state.rootPath).absoluteFile).path)
            }
        }
    }

    private fun paste(targetDir: String) {
        val clip = _uiState.value.clipboard ?: return
        viewModelScope.launch {
            val result = if (clip.cut) {
                fileSystemRepository.move(clip.path, targetDir)
            } else {
                fileSystemRepository.copy(clip.path, targetDir)
            }
            result.onSuccess { newPath ->
                // Ausgeschnittenes ist danach verbraucht; Kopiertes lässt sich mehrfach einfügen.
                if (clip.cut) _uiState.update { it.copy(clipboard = null) }
                bumpRefreshToken()
                _effect.emit(FileTreeUiEffect.ShowSnackbar(Res.string(R.string.filetree_clip_pasted, File(newPath).name)))
            }.onFailure {
                _effect.emit(FileTreeUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.data_kopieren_fehlgeschlagen, clip.path)))
            }
        }
    }

    private fun emitSnackbar(message: String) {
        viewModelScope.launch { _effect.emit(FileTreeUiEffect.ShowSnackbar(message)) }
    }

    private fun emitCopy(text: String) {
        viewModelScope.launch {
            _effect.emit(FileTreeUiEffect.CopyText(text))
            _effect.emit(FileTreeUiEffect.ShowSnackbar(Res.string(R.string.filetree_clip_path_copied)))
        }
    }

    private fun analyzeApk() {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch {
            _effect.emit(FileTreeUiEffect.OpenApkAnalyzer(target.path))
        }
    }

    private fun openWith() {
        val target = _uiState.value.contextTarget?.takeUnless { it.isDirectory } ?: return
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch { _effect.emit(FileTreeUiEffect.OpenWith(target.path)) }
    }

    private fun scanHardcodedStrings() {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch {
            _effect.emit(FileTreeUiEffect.ScanHardcodedStrings(target.path))
        }
    }

    private fun convertLayoutToCompose() {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(contextTarget = null) }
        viewModelScope.launch {
            _effect.emit(FileTreeUiEffect.ConvertLayoutToCompose(target.path))
        }
    }

    private fun requestDelete() {
        val target = _uiState.value.contextTarget ?: return
        _uiState.update { it.copy(contextTarget = null, deleteConfirmTarget = target) }
    }

    private fun confirmDelete() {
        val target = _uiState.value.deleteConfirmTarget ?: return
        _uiState.update { it.copy(deleteConfirmTarget = null) }
        viewModelScope.launch {
            fileSystemRepository.delete(target.path)
                .onSuccess { bumpRefreshToken() }
                .onFailure { _effect.emit(FileTreeUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.filetree_loeschen_fehlgeschlagen))) }
        }
    }

    private fun confirmAction(inputName: String) = viewModelScope.launch {
        val action = _uiState.value.pendingAction ?: return@launch
        _uiState.update { it.copy(pendingAction = null) }

        val result = when (action.type) {
            FileTreeActionType.CREATE_FILE -> {
                val filePath = "${action.targetPath}/$inputName"
                val createRes = fileSystemRepository.createFile(filePath)
                if (createRes.isSuccess) {
                    runCatching {
                        val headerConfig = settingsRepository.appSettings.first().fileHeader
                        if (headerConfig.enabled) {
                            val ext = inputName.substringAfterLast('.', "")
                            if (ext.isNotBlank()) {
                                val root = _uiState.value.rootPath
                                val relative = filePath.removePrefix(root).trimStart('/')
                                val module = if (relative.contains('/')) relative.substringBefore('/') else File(root).name
                                val pkg = SnippetVariableResolver.derivePackageName(filePath)
                                val customTemplate = headerConfig.customTemplatesMap[ext]
                                val now = LocalDate.now()
                                val ctx = FileHeaderContext(
                                    filename = inputName,
                                    moduleName = module,
                                    packageName = pkg.takeIf { it.isNotBlank() },
                                    author = headerConfig.author.takeIf { it.isNotBlank() },
                                    date = now.toString(),
                                    year = now.year.toString(),
                                    projectName = File(root).name
                                )
                                val header = FileHeaderRenderer.render(ext, ctx, customTemplate)
                                if (header != null) {
                                    fileSystemRepository.writeFile(filePath, header + "\n")
                                }
                            }
                        }
                    }
                }
                createRes
            }

            FileTreeActionType.CREATE_DIRECTORY ->
                fileSystemRepository.createDirectory("${action.targetPath}/$inputName")

            FileTreeActionType.RENAME -> {
                startRename(action.targetPath, inputName)
                return@launch
            }
        }

        result
            .onSuccess { bumpRefreshToken() }
            .onFailure { _effect.emit(FileTreeUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.filetree_aktion_fehlgeschlagen))) }
    }

    // ---- Umbenennen mit Folgeänderungen (willRenameFiles bzw. package/import) ----

    // Ermittelt Folgeänderungen; gibt es welche, fragt ein Dialog nach, sonst wird direkt umbenannt.
    private suspend fun startRename(oldPath: String, newName: String) {
        val service = renameRefactoring
        val root = _uiState.value.rootPath
        val newPath = File(oldPath).parentFile?.let { File(it, newName).path }
        val canPlan = service != null && root.isNotBlank()
        if (!canPlan || newPath == null || newPath == oldPath) {
            performRename(oldPath, newName, null)
            return
        }
        // Ungespeicherte Puffer zuerst schreiben, sonst plant (und überschreibt) die Ersetzung einen alten Stand.
        fileSyncBridge?.let { bridge ->
            if (File(oldPath).isDirectory) bridge.requestFlushDirectory(oldPath) else bridge.requestFlush(setOf(oldPath))
        }
        _uiState.update { it.copy(isPlanningRename = true) }
        val plan = runCatching { service?.plan(LspFileRename(oldPath, newPath), root) }.getOrNull()
        _uiState.update { it.copy(isPlanningRename = false) }
        if (plan == null) {
            performRename(oldPath, newName, null)
        } else {
            _uiState.update { it.copy(renamePlan = RenamePlanState(plan, newName)) }
        }
    }

    private fun confirmRenamePlan(adjustReferences: Boolean) = viewModelScope.launch {
        val state = _uiState.value.renamePlan ?: return@launch
        _uiState.update { it.copy(renamePlan = null) }
        performRename(state.plan.rename.oldPath, state.newName, state.plan.takeIf { adjustReferences })
    }

    // Folgeänderungen schreiben (vor dem Umbenennen, wie bei `willRenameFiles` vorgesehen), dann umbenennen.
    private fun runGitAction(action: FileTreeGitAction) {
        val repo = gitRepository ?: return
        val ctx = _uiState.value.contextGit ?: return
        val root = _uiState.value.gitStatus.repoRoot
        _uiState.update { it.copy(contextTarget = null, contextGit = null) }
        viewModelScope.launch {
            val path = listOf(ctx.relativePath)
            val result = when (action) {
                FileTreeGitAction.STAGE -> repo.stage(root, path)
                FileTreeGitAction.UNTRACK -> repo.remove(root, path, cached = true)
                FileTreeGitAction.TOGGLE_EXECUTABLE -> repo.setExecutable(root, path, !ctx.executable)
                FileTreeGitAction.IGNORE -> repo.addToGitignore(root, "/" + ctx.relativePath + if (ctx.isDirectory) "/" else "")
            }
            _effect.emit(
                FileTreeUiEffect.ShowSnackbar(
                    result.exceptionOrNull()?.message ?: Res.string(R.string.filetree_git_erledigt)
                )
            )
            refreshGitStatus()
        }
    }

    // Zieht eine Umbenennung versionierter Dateien im Git-Index nach (wie `git mv`).
    private suspend fun recordGitMove(oldPath: String, newPath: String) {
        val status = _uiState.value.gitStatus
        val isDir = File(newPath).isDirectory
        val from = status.contextFor(oldPath, isDir)?.takeIf { it.tracked }
        val to = status.contextFor(newPath, isDir)
        val repo = gitRepository
        if (repo == null || from == null || to == null) return
        repo.move(status.repoRoot, from.relativePath, to.relativePath).onSuccess { moved ->
            if (moved > 0) _effect.emit(FileTreeUiEffect.ShowSnackbar(Res.string(R.string.filetree_git_mv_vermerkt)))
        }
        refreshGitStatus()
    }

    private suspend fun performRename(oldPath: String, newName: String, plan: RenameRefactorPlan?) {
        if (plan != null) {
            val failed = plan.changes.firstNotNullOfOrNull { change ->
                fileSystemRepository.writeFile(change.path, change.newContent).exceptionOrNull()
            }
            if (failed != null) {
                _effect.emit(FileTreeUiEffect.ShowSnackbar(failed.message ?: Res.string(R.string.filetree_aktion_fehlgeschlagen)))
                return
            }
        }
        fileSystemRepository.rename(oldPath, newName)
            .onSuccess {
                bumpRefreshToken()
                File(oldPath).parentFile?.let { recordGitMove(oldPath, File(it, newName).path) }
                if (plan == null) return@onSuccess
                val oldPrefix = oldPath.trimEnd('/') + "/"
                val newBase = plan.rename.newPath.trimEnd('/') + "/"
                val changed = plan.changes.map { c -> if (c.path.startsWith(oldPrefix)) newBase + c.path.removePrefix(oldPrefix) else c.path }
                fileSyncBridge?.notifyExternalChange(changed)
                renameRefactoring?.completed(plan.rename)
                _effect.emit(
                    FileTreeUiEffect.ShowSnackbar(Res.string(R.string.filetree_rename_adjusted, plan.editCount, plan.fileCount))
                )
            }
            .onFailure { _effect.emit(FileTreeUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.filetree_aktion_fehlgeschlagen))) }
        if (plan == null) {
            val newPath = File(oldPath).parentFile?.let { File(it, newName).path } ?: return
            if (File(newPath).exists()) renameRefactoring?.completed(LspFileRename(oldPath, newPath))
        }
    }

    // ---- Plugin-Werkzeuge (PT-Menü) ----

    private fun toolClicked(pluginId: String, toolId: String) {
        val item = _uiState.value.tools.firstOrNull { it.pluginId == pluginId && it.tool.id == toolId } ?: return
        if (toolRunner == null) {
            viewModelScope.launch { _effect.emit(FileTreeUiEffect.ShowSnackbar(Res.string(R.string.filetree_tools_nicht_verfuegbar))) }
            return
        }
        if (item.tool.prompt != null || item.tool.confirm != null) {
            _uiState.update { it.copy(toolDialog = ToolDialogState.Form(item, initialToolInput(item.tool.prompt))) }
        } else {
            prepareRun(item, "")
        }
    }

    /** Prüft Voraussetzungen; fehlen welche, fragt der Dialog vor der Installation nach. */
    private fun prepareRun(item: FileTreeTool, input: String) {
        val runner = toolRunner ?: return
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            val missing = runner.missingRequirements(item.pluginId)
            if (missing.isNotEmpty()) {
                _uiState.update { it.copy(toolDialog = ToolDialogState.Install(item, input, missing)) }
            } else {
                runTool(item, input)
            }
        }
    }

    private fun installAndRun(d: ToolDialogState.Install) {
        val runner = toolRunner ?: return
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            _uiState.update { it.copy(toolDialog = ToolDialogState.Running(d.item, ToolPhase.INSTALLING)) }
            var ok = false
            runner.install(d.missing, ownerId = d.item.pluginId).collect { ev -> ok = handleToolEvent(d.item, ev, finishOnSuccess = false) || ok }
            if (ok) runTool(d.item, d.input)
        }
    }

    private suspend fun runTool(item: FileTreeTool, input: String) {
        val runner = toolRunner ?: return
        _uiState.update { it.copy(toolDialog = ToolDialogState.Running(item, ToolPhase.RUNNING)) }
        runner.run(item.pluginId, item.tool.id, _uiState.value.rootPath, input).collect { handleToolEvent(item, it, finishOnSuccess = true) }
    }

    /** Hängt Zeilen an bzw. beendet den Lauf; liefert `true`, wenn der Schritt mit Exit-Code 0 endete. */
    private fun handleToolEvent(item: FileTreeTool, ev: com.codeforge.core.domain.extension.ToolRunEvent, finishOnSuccess: Boolean): Boolean {
        when (ev) {
            is com.codeforge.core.domain.extension.ToolRunEvent.Line -> _uiState.update { st ->
                val d = st.toolDialog as? ToolDialogState.Running ?: return@update st
                st.copy(toolDialog = d.copy(lines = (d.lines + ev.text).takeLast(MAX_TOOL_LINES)))
            }
            is com.codeforge.core.domain.extension.ToolRunEvent.Finished -> {
                val success = ev.exitCode == 0
                if (finishOnSuccess || !success) _uiState.update { st ->
                    val d = st.toolDialog as? ToolDialogState.Running ?: return@update st
                    st.copy(toolDialog = d.copy(phase = ToolPhase.DONE, exitCode = ev.exitCode, timedOut = ev.timedOut))
                }
                return success
            }
        }
        return false
    }

    /** Neuaufbau nach Dateisystem-Mutation (Create/Rename/Delete) oder manuellem Aktualisieren. */
    private fun bumpRefreshToken() {
        _uiState.update { it.copy(refreshToken = it.refreshToken + 1) }
        rebuildEntries()
        refreshGitStatus()
    }
}

/** Vorbelegung des Werkzeug-Dialogs; bei Dropdowns immer ein gültiger Auswahlwert. */
internal fun initialToolInput(prompt: com.codeforge.core.domain.extension.ToolPrompt?): String {
    if (prompt == null) return ""
    return if (prompt.hasOptions) prompt.compose(prompt.optionOf(prompt.default), prompt.textOf(prompt.default)) else prompt.default
}
