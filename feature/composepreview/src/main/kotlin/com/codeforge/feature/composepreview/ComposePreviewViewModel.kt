/**
 * Modul: :feature:composepreview
 * @author Thomas Schmid
 */
package com.codeforge.feature.composepreview

import androidx.lifecycle.ViewModel
import com.codeforge.core.common.log.CfmLogger
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.repository.ComposePreviewRenderer
import com.codeforge.core.domain.repository.ComposeSourceAnalyzer
import com.codeforge.core.navigation.ActiveComposableFile
import com.codeforge.core.navigation.ActiveComposablePreviewBridge
import com.codeforge.core.navigation.TestRunOutcome
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.libs.terminal_engine.PreviewGlibc
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.domain.model.PreviewOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.core.navigation.TestRunRequestBridge
import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.repository.LspClientRepository
import com.codeforge.core.navigation.FileSyncBridge
import com.codeforge.feature.composepreview.gradle.GradlePreviewInitScript
import com.codeforge.feature.composepreview.gradle.GradlePreviewModule
import com.codeforge.feature.composepreview.gradle.GradlePreviews
import com.codeforge.feature.composepreview.gradle.GradleRunError
import com.codeforge.feature.composepreview.gradle.daemon.DaemonCompileOutcome
import com.codeforge.feature.composepreview.gradle.daemon.DaemonEvent
import com.codeforge.feature.composepreview.gradle.daemon.DaemonLaunchDescriptor
import com.codeforge.feature.composepreview.gradle.daemon.DaemonState
import com.codeforge.feature.composepreview.gradle.daemon.PreviewDaemonManager
import com.codeforge.feature.composepreview.gradle.daemon.compileSources
import kotlinx.coroutines.flow.filter

/** ViewModel der Compose-Vorschau. */
@HiltViewModel
class ComposePreviewViewModel @Inject constructor(
    private val previewBridge: ActiveComposablePreviewBridge,
    private val composeSourceAnalyzer: ComposeSourceAnalyzer,
    private val composePreviewRenderer: ComposePreviewRenderer,
    private val logger: CfmLogger,
    private val settingsRepository: com.codeforge.core.datastore.SettingsRepository,
    private val gradleInitScript: GradlePreviewInitScript,
    private val testRunBridge: TestRunRequestBridge,
    private val openFileBridge: OpenFileRequestBridge,
    private val daemonManager: PreviewDaemonManager,
    private val lspClient: LspClientRepository,
    private val fileSyncBridge: FileSyncBridge,
    private val sdkRepository: SdkRepository
) : ViewModel() {

    // Modul der genauen Vorschau (für den warmen Renderer).
    private var gradleModule: GradlePreviewModule? = null

    // Gradle kompiliert für den Daemon: Zeitstempel der Klassen vor dem Lauf (danach neu laden und rendern).
    private var pendingGradleCompile: Long? = null
    // Gradle-Befehl des laufenden Kompilierens im Build-Panel (Rückfall, wenn der warme Renderer nicht selbst kompiliert).
    private var pendingCompileCommand: String? = null
    // Zeitmessung der genauen Vorschau (Tag CFPreviewPerf): Anforderung, Kompilieren, Start je Vorschau.
    private var perfRequestAt = 0L
    private var perfCompileAt = 0L
    private val perfRenderStart = mutableMapOf<String, Long>()
    private var perfDaemonAt = 0L
    // Befehle der angeforderten Gradle-Läufe, deren Ausgang noch aussteht.
    private var pendingRender: String? = null
    private var pendingBootstrap: String? = null

    // Beobachtet im Gradle-Modus das Manifest des Moduls.
    private var gradlePollJob: Job? = null

    private val _uiState = MutableStateFlow(ComposePreviewUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<ComposePreviewUiState> = _uiState.asStateFlow()

    /** Wird für Re-Render (FunctionSelected/Rerender) benötigt, ohne den Quelltext im UiState zu duplizieren. */
    private var lastActiveFile: ActiveComposableFile? = null

    /** Laufender Render; wird bei neuer Eingabe abgebrochen, damit veraltete Läufe nicht weiterkompilieren. */
    private var renderJob: Job? = null

    @OptIn(FlowPreview::class)
    private val activeFileFlow = previewBridge.activeFile
        // Datei-/Wechsel sofort, Tipp-Änderungen in derselben Datei gebündelt.
        .debounce { next -> if (next?.path == lastActiveFile?.path) TYPING_DEBOUNCE_MS else 0L }

    private var runtimeChecked = false

    init {
        activeFileFlow
            .onEach(::handleActiveFileChanged)
            .launchIn(viewModelScope)
        // Wechsel Kompiliert/Interpretiert in den Einstellungen: sofort neu rendern.
        settingsRepository.appSettings
            .map { it.composePreview.interpreted }
            .distinctUntilChanged()
            .drop(1)
            .onEach { _uiState.value.selectedFunctionName?.let(::renderSelected) }
            .launchIn(viewModelScope)
        daemonManager.states
            .onEach { states ->
                val module = gradleModule ?: return@onEach
                val state = states[PreviewDaemonManager.key(module)] ?: DaemonState.Stopped
                if (state != _uiState.value.gradle.daemon) {
                    perfDaemon(_uiState.value.gradle.daemon, state)
                    _uiState.update { it.copy(gradle = it.gradle.copy(daemon = state)) }
                }
            }
            .launchIn(viewModelScope)
        testRunBridge.outcomes
            .onEach(::onRunOutcome)
            .launchIn(viewModelScope)
        refreshGlibc()
        ensureRuntime()
        daemonManager.events
            .filter { (key, _) -> gradleModule?.let(PreviewDaemonManager::key) == key }
            .onEach { (_, event) -> onDaemonEvent(event) }
            .launchIn(viewModelScope)
        // Ergebnis der genauen Vorschau an die @Preview-Randsymbole im Editor melden.
        _uiState
            .map { state ->
                state.filePath to state.gradle.previews.mapNotNull { p ->
                    when {
                        p.id in state.gradle.renderErrors -> p.functionName to com.codeforge.core.navigation.PreviewRenderStatus.FAILED
                        p.image != null -> p.functionName to com.codeforge.core.navigation.PreviewRenderStatus.RENDERED
                        else -> null
                    }
                }
                    // Mehrere Varianten einer Funktion: ein Fehler überwiegt.
                    .groupBy({ it.first }, { it.second })
                    .mapValues { (_, list) ->
                        if (com.codeforge.core.navigation.PreviewRenderStatus.FAILED in list) {
                            com.codeforge.core.navigation.PreviewRenderStatus.FAILED
                        } else {
                            com.codeforge.core.navigation.PreviewRenderStatus.RENDERED
                        }
                    }
            }
            .distinctUntilChanged()
            .onEach { (path, status) -> if (path.isNotEmpty()) previewBridge.publishRenderStatus(path, status) }
            .launchIn(viewModelScope)
        // Gespeichert: mit warmem Renderer sofort neu kompilieren und rendern (wie „Rendern beim Speichern“).
        fileSyncBridge.savedFiles
            .filter { path -> _uiState.value.mode == PreviewMode.GRADLE && path == lastActiveFile?.path }
            .onEach { daemonRender(full = false, flush = false) }
            .launchIn(viewModelScope)
        // Randsymbol neben @Preview im Editor: diese Funktion wählen.
        previewBridge.showRequests
            .onEach { name ->
                _uiState.value.availableComposables.firstOrNull { it.functionName == name }?.let { c ->
                    onEvent(ComposePreviewUiEvent.FunctionSelected(c.key))
                }
            }
            .launchIn(viewModelScope)
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: ComposePreviewUiEvent) {
        when (event) {
            is ComposePreviewUiEvent.FunctionSelected -> {
                _uiState.update { it.copy(selectedFunctionName = event.functionName) }
                if (_uiState.value.mode == PreviewMode.LIVE) renderSelected(event.functionName)
            }

            is ComposePreviewUiEvent.ModeChanged -> changeMode(event.mode)
            is ComposePreviewUiEvent.GradleRender -> gradleRender(event.full)
            is ComposePreviewUiEvent.OpenImage -> viewModelScope.launch { openFileBridge.requestOpen(event.path) }
            ComposePreviewUiEvent.PrepareDaemon -> prepareDaemon()
            ComposePreviewUiEvent.InstallGlibcRuntime -> installGlibc()
            ComposePreviewUiEvent.RemoveGlibcRuntime -> removeGlibc()
            ComposePreviewUiEvent.StopDaemon -> gradleModule?.let { module ->
                pendingBootstrap = null
                viewModelScope.launch {
                    daemonManager.stop(module)
                    _uiState.update { it.copy(gradle = it.gradle.copy(daemon = daemonManager.state(module))) }
                }
            }
            is ComposePreviewUiEvent.OpenProblem -> viewModelScope.launch {
                openFileBridge.requestOpenAt(event.problem.file, event.problem.line.coerceAtLeast(1), 1)
            }

            ComposePreviewUiEvent.Rerender -> when (_uiState.value.mode) {
                PreviewMode.LIVE -> _uiState.value.selectedFunctionName?.let { renderSelected(it, forceRefresh = true) }
                PreviewMode.GRADLE -> gradleRender(full = false)
            }

            is ComposePreviewUiEvent.ThemeModeChanged -> {
                if (event.mode == _uiState.value.themeMode) return
                _uiState.update { it.copy(themeMode = event.mode) }
                // Nur neu rendern: der kompilierte Stand kommt aus dem Cache, Hell/Dunkel ändert die Farben des Composables.
                _uiState.value.selectedFunctionName?.let(::renderSelected)
            }

            ComposePreviewUiEvent.ZoomIn -> _uiState.update { it.copy(zoom = PreviewZoom.zoomIn(it.zoom)) }
            ComposePreviewUiEvent.ZoomOut -> _uiState.update { it.copy(zoom = PreviewZoom.zoomOut(it.zoom)) }
            ComposePreviewUiEvent.ZoomReset -> _uiState.update { it.copy(zoom = PreviewZoom.DEFAULT) }
        }
    }

    private fun handleActiveFileChanged(file: ActiveComposableFile?) {
        lastActiveFile = file

        if (file == null || file.composableFunctionNames.isEmpty()) {
            _uiState.update { ComposePreviewUiState(mode = it.mode) }
            return
        }

        // Compiler schon während der Vorbereitung (SDK-Suche, Quellauflösung) hochfahren.
        viewModelScope.launch { composePreviewRenderer.prewarm() }

        val candidates = composeSourceAnalyzer.findComposables(file.content)
        val sameFile = file.path == _uiState.value.filePath
        // Beim Tippen bleibt die gewählte Vorschau (samt Variante) gewählt, solange es sie noch gibt.
        val previous = _uiState.value.selectedFunctionName?.takeIf { key -> sameFile && candidates.any { it.key == key } }
        val selected = previous
            ?: candidates.firstOrNull { it.hasPreviewAnnotation && !it.hasParameters }?.key
            ?: candidates.firstOrNull { !it.hasParameters }?.key

        _uiState.update {
            it.copy(
                filePath = file.path,
                availableComposables = candidates,
                selectedFunctionName = selected,
                // Beim Tippen in derselben Datei bleibt das bisherige Bild bis zum neuen stehen.
                renderState = if (sameFile) it.renderState else PreviewRenderState.Idle
            )
        }

        if (_uiState.value.mode == PreviewMode.GRADLE) {
            if (!sameFile) watchGradle()
        } else {
            selected?.let(::renderSelected)
        }
    }

    private fun changeMode(mode: PreviewMode) {
        if (mode == _uiState.value.mode) return
        _uiState.update { it.copy(mode = mode) }
        if (mode == PreviewMode.GRADLE) {
            renderJob?.cancel()
            watchGradle()
        } else {
            gradlePollJob?.cancel()
            _uiState.value.selectedFunctionName?.let(::renderSelected)
        }
    }

    // Liest das Manifest des Moduls neu, sobald es sich ändert (ein Lauf im Build-Panel schreibt es).
    private fun watchGradle() {
        gradlePollJob?.cancel()
        val file = lastActiveFile ?: return
        gradlePollJob = viewModelScope.launch {
            val module = withContext(Dispatchers.IO) { GradlePreviews.locate(file.path) }
            if (module == null) {
                _uiState.update { it.copy(gradle = GradlePreviewState()) }
                return@launch
            }
            val packageName = GradlePreviews.packageOf(file.content)
            val multiplatform = withContext(Dispatchers.IO) { GradlePreviews.isMultiplatform(module) }
            if (multiplatform) {
                gradleModule = null
                _uiState.update { it.copy(gradle = GradlePreviewState(module = module.gradlePath, multiplatform = true)) }
                return@launch
            }
            gradleModule = module
            pendingGradleCompile = null
            pendingCompileCommand = null
            // Neue Datei: Bilder, Fehler und laufende Renderings der alten nicht übernehmen.
            _uiState.update { it.copy(gradle = GradlePreviewState(module = module.gradlePath, daemon = daemonManager.state(module))) }
            var seen = -1L
            var descriptorSeen = -1L
            while (isActive) {
                seen = refreshManifest(module, file.path, packageName, seen)
                descriptorSeen = startDaemonIfDescribed(module, descriptorSeen)
                checkPendingGradleCompile(module)
                delay(GRADLE_POLL_MS)
            }
        }
    }

    // Liest das Manifest neu, wenn es sich geändert hat; liefert den gesehenen Zeitstempel.
    private suspend fun refreshManifest(module: GradlePreviewModule, path: String, packageName: String, seen: Long): Long {
        val stamp = withContext(Dispatchers.IO) { GradlePreviews.manifestFile(module).lastModified() }
        if (stamp == seen) return seen
        val previews = withContext(Dispatchers.IO) { GradlePreviews.previewsFor(module, path, packageName) }
        _uiState.update {
            it.copy(
                gradle = it.gradle.copy(
                    module = module.gradlePath,
                    previews = mergeDaemonImages(previews, it.gradle.previews),
                    hasManifest = stamp > 0L,
                    updatedAt = maxOf(stamp, it.gradle.updatedAt),
                    waiting = it.gradle.waiting && it.gradle.updatedAt == stamp
                )
            )
        }
        return stamp
    }

    // Startbeschreibung neu (Vorbereitung im Build-Panel fertig) oder Daemon noch nicht gestartet: starten.
    private suspend fun startDaemonIfDescribed(module: GradlePreviewModule, seen: Long): Long {
        val stamp = withContext(Dispatchers.IO) { DaemonLaunchDescriptor.file(module).lastModified() }
        val state = daemonManager.state(module)
        val idle = state !is DaemonState.Ready && state !is DaemonState.Starting
        if (stamp != seen && stamp > 0L && idle) viewModelScope.launch { daemonManager.ensure(module) }
        return stamp
    }

    private fun gradleRender(full: Boolean) {
        val file = lastActiveFile ?: return
        viewModelScope.launch {
            val module = withContext(Dispatchers.IO) {
                GradlePreviews.locate(file.path)?.also { gradleInitScript.install(it.root) }
            } ?: return@launch
            // Compose Multiplatform: compose-ai-tools nutzt Skiko (Desktop), das hier nicht lädt – kein Lauf.
            if (withContext(Dispatchers.IO) { GradlePreviews.isMultiplatform(module) }) {
                _uiState.update { it.copy(gradle = GradlePreviewState(module = module.gradlePath, multiplatform = true)) }
                return@launch
            }
            if (daemonManager.ready(module) != null) {
                daemonRender(full, flush = true)
                return@launch
            }
            val command = GradlePreviews.renderCommand(module, full)
            pendingRender = command
            _uiState.update { it.copy(gradle = it.gradle.copy(waiting = true, runError = null)) }
            testRunBridge.requestRunTest(gradleCommand = command)
        }
    }

    // Warmen Renderer vorbereiten: Gradle schreibt die Startbeschreibung, die Abfrage in watchGradle startet ihn dann.
    private fun prepareDaemon() {
        val file = lastActiveFile ?: return
        viewModelScope.launch {
            val module = withContext(Dispatchers.IO) {
                GradlePreviews.locate(file.path)?.also { gradleInitScript.install(it.root) }
            } ?: return@launch
            daemonManager.stop(module)
            val command = GradlePreviews.daemonBootstrapCommand(module)
            pendingBootstrap = command
            _uiState.update { it.copy(gradle = it.gradle.copy(daemon = DaemonState.Starting("gradle", 0, 0), runError = null)) }
            testRunBridge.requestRunTest(gradleCommand = command)
        }
    }

    // Fehlendes JDK (OpenJDK 17) und auf arm64 die Linux-Laufzeit automatisch installieren, einmal je Sitzung.
    private fun ensureRuntime() {
        if (runtimeChecked) return
        runtimeChecked = true
        viewModelScope.launch {
            val env = com.codeforge.libs.terminal_engine.TermuxEnvironment
            val missing = PreviewRuntime.missing(
                jdkPresent = PreviewRuntime.jdkPresent(env.prefix, env.environment()["JAVA_HOME"]),
                glibcSupported = PreviewGlibc.isSupported(),
                glibcInstalled = PreviewGlibc.isInstalled(),
            )
            for (id in missing) {
                if (!installRuntime(id)) break
            }
        }
    }

    // Eine Laufzeit installieren; `false` bei Fehler (Hinweis bleibt stehen).
    private suspend fun installRuntime(id: String): Boolean {
        var ok = false
        _uiState.update { it.copy(runtime = PreviewRuntimeState(installing = id, progress = 0)) }
        sdkRepository.installSdkTool(id).collect { event ->
            when (event) {
                is SdkInstallEvent.Progress ->
                    _uiState.update { it.copy(runtime = it.runtime.copy(progress = event.percent, message = event.message)) }
                is SdkInstallEvent.Success -> {
                    ok = true
                    _uiState.update { it.copy(runtime = PreviewRuntimeState()) }
                    refreshGlibc()
                }
                is SdkInstallEvent.Error -> _uiState.update {
                    it.copy(runtime = PreviewRuntimeState(installing = id, error = event.exception.message ?: "Fehler"))
                }
            }
        }
        return ok
    }

    private fun refreshGlibc() {
        _uiState.update {
            it.copy(gradle = it.gradle.copy(glibc = it.gradle.glibc.copy(supported = PreviewGlibc.isSupported(), installed = PreviewGlibc.isInstalled())))
        }
    }

    private fun updateGlibc(transform: (GlibcRuntimeState) -> GlibcRuntimeState) =
        _uiState.update { it.copy(gradle = it.gradle.copy(glibc = transform(it.gradle.glibc))) }

    // Linux-Laufzeit (Prototyp) über codeforge-env installieren; danach läuft der Renderer mit glibc-Java.
    private fun installGlibc() {
        if (_uiState.value.gradle.glibc.progress != null) return
        updateGlibc { it.copy(progress = 0, message = null, error = null) }
        viewModelScope.launch {
            sdkRepository.installSdkTool(PreviewGlibc.INSTALL_ID).collect { event ->
                when (event) {
                    is SdkInstallEvent.Progress -> updateGlibc { it.copy(progress = event.percent, message = event.message) }
                    is SdkInstallEvent.Success -> {
                        updateGlibc { it.copy(progress = null, message = null) }
                        refreshGlibc()
                        _uiState.update { it.copy(gradle = it.gradle.copy(runError = null)) }
                        gradleModule?.let { daemonManager.stop(it) }
                    }
                    is SdkInstallEvent.Error -> updateGlibc { it.copy(progress = null, error = event.exception.message ?: "Fehler") }
                }
            }
        }
    }

    private fun removeGlibc() {
        viewModelScope.launch {
            gradleModule?.let { daemonManager.stop(it) }
            sdkRepository.uninstallSdkTool(PreviewGlibc.INSTALL_ID)
            refreshGlibc()
        }
    }

    // Ausgang eines angeforderten Gradle-Laufs: Fehler anzeigen statt endlos „Startet …“ bzw. „läuft“.
    private fun onRunOutcome(outcome: TestRunOutcome) {
        val error = when (outcome.status) {
            TestRunOutcome.Status.REJECTED -> GradleRunError.Busy
            TestRunOutcome.Status.FAILED -> GradleRunError.classify(outcome.messages) ?: GradleRunError.Message("Gradle")
            TestRunOutcome.Status.SUCCEEDED -> null
        }
        when (outcome.gradleCommand) {
            null -> Unit
            pendingRender -> {
                pendingRender = null
                _uiState.update { it.copy(gradle = it.gradle.copy(waiting = it.gradle.waiting && error == null, runError = error)) }
            }
            pendingCompileCommand -> onCompileOutcome(error)
            pendingBootstrap -> {
                pendingBootstrap = null
                val module = gradleModule ?: return
                if (error != null) {
                    _uiState.update { it.copy(gradle = it.gradle.copy(daemon = daemonManager.state(module), runError = error)) }
                } else {
                    // Erfolg: Daemon direkt aus der Startbeschreibung starten. Nicht auf eine neue Datei warten – war der
                    // Task UP-TO-DATE, bleibt sie unverändert und die Abfrage in watchGradle merkt nichts.
                    viewModelScope.launch {
                        val state = daemonManager.ensure(module)
                        _uiState.update {
                            it.copy(
                                gradle = it.gradle.copy(
                                    daemon = state,
                                    runError = if (state is DaemonState.NeedsBootstrap) GradleRunError.NoDescriptor else null
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Rendern über den warmen Renderer: Fehler des Sprachservers sperren den Lauf (kein Kompilieren eines kaputten
    // Stands), dann kompiliert der Daemon im Prozess (Build Tools API) oder – wo das nicht geht (KSP/KAPT) – Gradle.
    private fun daemonRender(full: Boolean, flush: Boolean) {
        val file = lastActiveFile ?: return
        val module = gradleModule ?: return
        viewModelScope.launch {
            perfRequestAt = System.currentTimeMillis()
            perf("angefordert: ${java.io.File(file.path).name} modul=${module.gradlePath} alles=$full")
            val daemon = daemonManager.ready(module) ?: return@launch
            if (flush) fileSyncBridge.requestFlush(setOf(file.path))
            val lspErrors = lspClient.diagnosticsFor(file.path)
                .filter { it.severity == DiagnosticSeverity.ERROR }
                .map { PreviewProblem(file.path, it.range.start.line + 1, it.message) }
            if (lspErrors.isNotEmpty()) {
                perf("abgebrochen: ${lspErrors.size} Fehler vom Sprachserver")
                _uiState.update { it.copy(gradle = it.gradle.copy(compileErrors = lspErrors, compiling = false)) }
                return@launch
            }
            perfCompileAt = System.currentTimeMillis()
            _uiState.update { it.copy(gradle = it.gradle.copy(compileErrors = emptyList(), compiling = true)) }
            val descriptor = daemon.descriptor
            val outcome = if (descriptor.inProcessCompile) {
                val sources = withContext(Dispatchers.IO) { descriptor.compileSources(listOf(file.path)) }
                daemon.compileSources(sources, listOf(file.path))
            } else {
                DaemonCompileOutcome.Fallback
            }
            perf("kompilieren im Renderer: ${outcome.javaClass.simpleName} ${perfSince(perfCompileAt)}")
            when (outcome) {
                is DaemonCompileOutcome.Ok -> {
                    _uiState.update { it.copy(gradle = it.gradle.copy(compiling = false)) }
                    requestDaemonRender(full)
                }
                is DaemonCompileOutcome.Errors -> _uiState.update {
                    it.copy(
                        gradle = it.gradle.copy(
                            compiling = false,
                            compileErrors = outcome.errors.map { e -> PreviewProblem(e.file, e.line, e.message) }
                        )
                    )
                }
                DaemonCompileOutcome.Fallback -> {
                    // Gradle kompiliert im Build-Panel; checkPendingGradleCompile lädt danach neu und rendert.
                    pendingGradleCompile = withContext(Dispatchers.IO) { classesStamp(descriptor) }
                    val command = GradlePreviews.compileCommand(module)
                    pendingCompileCommand = command
                    perf("kompilieren mit Gradle im Build-Panel: $command")
                    _uiState.update { it.copy(gradle = it.gradle.copy(runError = null)) }
                    testRunBridge.requestRunTest(gradleCommand = command)
                }
            }
        }
    }

    private suspend fun requestDaemonRender(full: Boolean) {
        val module = gradleModule ?: return
        val daemon = daemonManager.ready(module) ?: return
        val ids = _uiState.value.gradle.previews.map { it.id }
        val selected = _uiState.value.selectedFunctionName?.substringBefore('#')
        val focused = _uiState.value.gradle.previews.filter { it.functionName == selected }.map { it.id }
        runCatching {
            daemon.setFocus(ids, focused.ifEmpty { ids })
            val queued = daemon.renderNow(ids, full, reason = "codeforge")
            perf("Render-Auftrag: ${queued.queued.size} eingereiht, ${queued.rejected.size} abgelehnt, seit Anforderung ${perfSince(perfRequestAt)}")
            _uiState.update {
                it.copy(
                    gradle = it.gradle.copy(
                        renderingIds = it.gradle.renderingIds + queued.queued,
                        renderErrors = it.gradle.renderErrors - queued.queued.toSet() + queued.rejected
                    )
                )
            }
        }.onFailure { e -> logger.w(LOG_TAG, "renderNow: ${e.message}", e) }
    }

    // Ergebnis des Kompilierens im Build-Panel. Vorher wartete die Vorschau nur auf neuere Klassendateien: Bei abgelehntem
    // Lauf (Build-Panel belegt), Fehler oder „UP-TO-DATE“ (Klassen unverändert) blieb „Kompiliert …“ stehen und es wurde
    // nie gerendert.
    private fun onCompileOutcome(error: GradleRunError?) {
        perf("Gradle-Kompilieren fertig: ${error?.javaClass?.simpleName ?: "ok"} ${perfSince(perfCompileAt)}")
        pendingCompileCommand = null
        pendingGradleCompile = null
        if (error != null) {
            _uiState.update { it.copy(gradle = it.gradle.copy(compiling = false, runError = error)) }
            return
        }
        _uiState.update { it.copy(gradle = it.gradle.copy(compiling = false, runError = null)) }
        viewModelScope.launch {
            val module = gradleModule ?: return@launch
            lastActiveFile?.path?.let { path -> daemonManager.ready(module)?.fileChanged(path) }
            requestDaemonRender(full = false)
        }
    }

    private suspend fun checkPendingGradleCompile(module: GradlePreviewModule) {
        val before = pendingGradleCompile ?: return
        val daemon = daemonManager.ready(module) ?: run { pendingGradleCompile = null; return }
        val now = withContext(Dispatchers.IO) { classesStamp(daemon.descriptor) }
        if (now <= before) return
        pendingGradleCompile = null
        lastActiveFile?.path?.let { daemon.fileChanged(it) }
        _uiState.update { it.copy(gradle = it.gradle.copy(compiling = false)) }
        requestDaemonRender(full = false)
    }

    // Jüngste Änderung der kompilierten Klassen des Moduls (Klassenverzeichnisse aus der Startbeschreibung).
    private fun classesStamp(descriptor: DaemonLaunchDescriptor): Long {
        val dirs = descriptor.systemProperties["composeai.daemon.userClassDirs"]
            ?.split(java.io.File.pathSeparatorChar)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return dirs.asSequence()
            .map { java.io.File(it) }
            .filter { dir -> dir.isDirectory }
            .flatMap { dir -> dir.walkTopDown().filter { f -> f.isFile } }
            .maxOfOrNull { it.lastModified() }
            ?: 0L
    }

    private fun onDaemonEvent(event: DaemonEvent) {
        when (event) {
            is DaemonEvent.RenderStarted -> {
                perfRenderStart[event.id] = System.currentTimeMillis()
                _uiState.update { it.copy(gradle = it.gradle.copy(renderingIds = it.gradle.renderingIds + event.id)) }
            }
            is DaemonEvent.RenderFinished -> {
                perfFinished(event.id, "fertig: Renderer ${event.tookMs}ms")
                onRenderFinished(event)
            }
            is DaemonEvent.RenderFailed -> {
                perfFinished(event.id, "fehlgeschlagen: ${event.kind}")
                onRenderFailed(event)
            }
            is DaemonEvent.Exited -> _uiState.update {
                it.copy(gradle = it.gradle.copy(renderingIds = emptySet(), compiling = false))
            }
            else -> Unit
        }
    }

    // Dauer einer Vorschau: reine Renderzeit (Renderer), ab Start, ab Anforderung des Nutzers.
    private fun perfFinished(id: String, what: String) {
        val started = perfRenderStart.remove(id)
        perf("$id $what, ab Start ${started?.let(::perfSince) ?: "?"}, ab Anforderung ${perfSince(perfRequestAt)}")
    }

    private fun perf(message: String) = logger.i(PERF_TAG, message)

    // Start des warmen Renderers: von „startet“ bis „bereit“ bzw. „fehlgeschlagen“.
    private fun perfDaemon(old: DaemonState, new: DaemonState) {
        when {
            new is DaemonState.Starting && old !is DaemonState.Starting -> {
                perfDaemonAt = System.currentTimeMillis()
                perf("Renderer startet")
            }
            new is DaemonState.Ready && old is DaemonState.Starting -> perf("Renderer bereit nach ${perfSince(perfDaemonAt)}")
            new is DaemonState.Failed -> perf("Renderer-Start fehlgeschlagen nach ${perfSince(perfDaemonAt)}: ${new.message}")
            else -> Unit
        }
    }

    private fun perfSince(start: Long): String = if (start <= 0) "?" else "${System.currentTimeMillis() - start}ms"

    private fun onRenderFinished(event: DaemonEvent.RenderFinished) = _uiState.update { state ->
        val g = state.gradle
        state.copy(
            gradle = g.copy(
                previews = g.previews.map { p -> if (p.id == event.id) p.copy(image = event.pngPath) else p },
                renderingIds = g.renderingIds - event.id,
                renderErrors = g.renderErrors - event.id,
                hasManifest = true,
                updatedAt = System.currentTimeMillis(),
                lastRenderMs = event.tookMs
            )
        )
    }

    private fun onRenderFailed(event: DaemonEvent.RenderFailed) = _uiState.update { state ->
        val text = listOfNotNull(event.message.ifBlank { event.kind }, event.suggestion).joinToString("\n")
        state.copy(
            gradle = state.gradle.copy(
                renderingIds = state.gradle.renderingIds - event.id,
                renderErrors = state.gradle.renderErrors + (event.id to text)
            )
        )
    }

    // Bilder, die der Daemon schon geliefert hat, beim Neuladen des Manifests behalten.
    private fun mergeDaemonImages(
        fresh: List<com.codeforge.feature.composepreview.gradle.GradlePreviewImage>,
        old: List<com.codeforge.feature.composepreview.gradle.GradlePreviewImage>
    ) = fresh.map { p -> if (p.image == null) old.firstOrNull { it.id == p.id }?.image?.let { p.copy(image = it) } ?: p else p }

    private fun markRendering(keepImage: Boolean) = _uiState.update {
        if (keepImage) it.copy(isRefreshing = true) else it.copy(renderState = PreviewRenderState.PreparingRuntime(0), isRefreshing = false)
    }

    private fun renderSelected(key: String, forceRefresh: Boolean = false) {
        val file = lastActiveFile ?: return
        val candidate = _uiState.value.availableComposables.firstOrNull { it.key == key }
        // Bild vorhanden: stehen lassen und nur „wird aktualisiert“ anzeigen, statt die Fläche zu leeren.
        val keepImage = _uiState.value.renderState is PreviewRenderState.Rendered
        markRendering(keepImage)
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            composePreviewRenderer.render(
                filePath = file.path,
                sourceCode = file.content,
                functionName = candidate?.functionName ?: key.substringBefore('#'),
                options = candidate?.options ?: PreviewOptions(),
                themeMode = _uiState.value.themeMode,
                forceRefresh = forceRefresh,
                onPreparingRuntime = { pct ->
                    if (keepImage) return@render
                    _uiState.update { state ->
                        val nextState = if (pct >= 100) {
                            PreviewRenderState.Rendering
                        } else {
                            PreviewRenderState.PreparingRuntime(pct)
                        }
                        state.copy(renderState = nextState)
                    }
                }
            )
                .onSuccess { result ->
                    ensureActive() // abgebrochener (veralteter) Lauf darf den Zustand nicht überschreiben
                    _uiState.update {
                        it.copy(
                            renderState = PreviewRenderState.Rendered(
                                functionName = result.functionName,
                                imageBytes = result.imageBytes,
                                compiledFiles = result.compiledFiles,
                                isFallbackTheme = result.isFallbackTheme,
                                fallbackReason = result.fallbackReason,
                                engine = result.engine,
                                durationMs = result.durationMs,
                                engineNote = result.engineNote,
                                usesBuildOutputs = result.usesBuildOutputs
                            ),
                            isRefreshing = false
                        )
                    }
                }
                .onFailure { throwable ->
                    ensureActive() // runCatching im Renderer verschluckt die Cancellation
                    // Ins App-Log (Einstellungen → Debug), mit Stacktrace und Ursache – der Bildschirm zeigt nur die Meldung.
                    logger.e(LOG_TAG, "Vorschau fehlgeschlagen: ${'$'}{throwable.javaClass.name}: ${'$'}{throwable.message}", throwable)
                    _uiState.update {
                        it.copy(
                            renderState = PreviewRenderState.Failed(
                                throwable.message ?: Res.string(R.string.composepreview_rendering_fehlgeschlagen)
                            ),
                            isRefreshing = false
                        )
                    }
                }
        }
    }

    private companion object {
        /** Wartezeit nach der letzten Tippänderung, bevor neu gerendert wird. */
        const val TYPING_DEBOUNCE_MS = 250L
        const val GRADLE_POLL_MS = 2_000L
        const val LOG_TAG = "ComposePreview"

        /** Tag der Zeitmessung der Vorschau im App-Log. */
        const val PERF_TAG = "CFPreviewPerf"
    }
}
