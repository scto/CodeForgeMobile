/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.extension.HostEvent
import com.codeforge.core.domain.extension.NoOpPluginEventSink
import com.codeforge.core.domain.extension.PluginEventSink
import com.codeforge.core.domain.model.ApkInstallStatus
import com.codeforge.core.domain.model.BuildProblem
import com.codeforge.core.domain.model.BuildStatus
import com.codeforge.core.domain.model.LogEntry
import com.codeforge.core.domain.model.LogcatFilter
import com.codeforge.core.domain.model.LogcatSource
import com.codeforge.core.domain.model.StackFrame
import com.codeforge.core.domain.parser.ProjectStackFrameResolver
import com.codeforge.core.domain.repository.ApkInstallerRepository
import com.codeforge.core.domain.repository.BuildEvent
import com.codeforge.core.domain.repository.GradleBuildRepository
import com.codeforge.core.domain.repository.LogcatRepository
import com.codeforge.core.domain.repository.TestRunnerRepository
import com.codeforge.core.domain.runtime.IdeOutputLog
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputLinks
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.core.navigation.TestRunOutcome
import com.codeforge.core.navigation.TestRunRequestBridge
import com.codeforge.core.domain.build.GradleCacheRepair
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.indexing_api.ProjectIndexer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Task für den Gradle-Sync: konfiguriert alle Module (prüft damit settings/build-Dateien und build-logic) und liefert
// die Tasks mit Gruppe. Die vollständige Liste (`tasks --all`) ist deutlich langsamer und bleibt ein eigener Eintrag.
private const val SYNC_TASK = GradleTaskListParser.LIST_GROUPED_TASK
private const val OUTCOME_RESULTS_DELAY_MS = 1_500L
private const val OUTCOME_MAX_LINES = 20
private const val TASK_STATUS_PREFIX = "> Task "
private val OUTCOME_ERROR_MARKERS = listOf("Error", "Exception", "FAILED", "error:")

private fun isTaskListing(taskName: String): Boolean =
    taskName.trim().let { it == SYNC_TASK || it == GradleTaskListParser.LIST_ALL_TASK }

/** ViewModel des Build-Panels: Gradle-Builds, Probleme, Logcat, Tests, APK-Installation. */
@HiltViewModel
class BuildViewModel internal constructor(
    private val gradleBuildRepository: GradleBuildRepository,
    private val openFileRequestBridge: OpenFileRequestBridge,
    private val apkInstallerRepository: ApkInstallerRepository,
    private val logcatRepository: LogcatRepository,
    private val ownPackageName: String = "",
    private val testRunnerRepository: TestRunnerRepository? = null,
    private val testRunRequestBridge: TestRunRequestBridge? = null,
    externalScope: CoroutineScope? = null,
    private val pluginEvents: PluginEventSink = NoOpPluginEventSink,
    private val indexer: ProjectIndexer? = null,
) : ViewModel() {

    @Inject
    constructor(
        gradleBuildRepository: GradleBuildRepository,
        openFileRequestBridge: OpenFileRequestBridge,
        apkInstallerRepository: ApkInstallerRepository,
        logcatRepository: LogcatRepository,
        testRunnerRepository: TestRunnerRepository,
        testRunRequestBridge: TestRunRequestBridge,
        @ApplicationContext context: Context,
        pluginEvents: PluginEventSink,
        indexer: ProjectIndexer,
    ) : this(
        gradleBuildRepository,
        openFileRequestBridge,
        apkInstallerRepository,
        logcatRepository,
        context.packageName,
        testRunnerRepository,
        testRunRequestBridge,
        null,
        pluginEvents,
        indexer,
    )

    private val scope: CoroutineScope = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(BuildUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<BuildUiState> = _uiState.asStateFlow()

    private val _effects = Channel<BuildUiEffect>(Channel.BUFFERED)
    /** Einmalige Effekte. */
    val effects = _effects.receiveAsFlow()

    private var activeBuildJob: Job? = null
    private var moduleWatchJob: Job? = null
    private var activeInstallJob: Job? = null
    private var activeLogcatJob: Job? = null
    private var logcatFlushJob: Job? = null
    private val pendingLines = ArrayList<String>()
    private val pendingTimes = ArrayList<Long>()
    private val lineBufferLock = Any()
    private val pendingLogEntries = ArrayList<LogEntry>()
    private val logcatBufferLock = Any()
    private var currentProjectRoot: File? = null
    private val autoLoadedRoots = mutableSetOf<String>()

    init {
        scope.launch {
            gradleBuildRepository.currentSession.collect { session ->
                _uiState.update { current ->
                    current.copy(
                        currentSession = session,
                        isBuilding = session?.status == BuildStatus.RUNNING,
                        lastFinishedStatus = if (session?.status != BuildStatus.RUNNING) session?.status else current.lastFinishedStatus
                    )
                }
            }
        }

        testRunnerRepository?.let { repo ->
            scope.launch {
                repo.lastRunResult.collect { result ->
                    _uiState.update { it.copy(testRunResult = result) }
                }
            }
            scope.launch {
                repo.isRunning.collect { running ->
                    _uiState.update { it.copy(isTesting = running) }
                }
            }
        }

        testRunRequestBridge?.let { bridge ->
            scope.launch {
                bridge.runRequests.collect { req ->
                    _uiState.update { it.copy(activeTab = BuildTab.TESTS) }
                    _effects.send(BuildUiEffect.ShowPanel)
                    runTests(req.moduleGradlePath, req.testFilter, req.gradleCommand, report = true)
                }
            }
        }

        val sources = logcatRepository.detectAvailableSources()
        val preferredSource = sources.firstOrNull { it.isAvailable && it.source != LogcatSource.OWN_PROCESS }?.source
            ?: LogcatSource.OWN_PROCESS
        val initialPackages = if (ownPackageName.isNotBlank()) listOf(ownPackageName) else emptyList()
        _uiState.update {
            it.copy(
                availableLogcatSources = sources,
                logcatSource = preferredSource,
                recentPackages = initialPackages
            )
        }
        startLogcatStream(preferredSource)
    }

    /** Verbindet das ViewModel mit dem Projekt. */
    fun connectProject(rootPath: String) {
        val root = File(rootPath)
        currentProjectRoot = root
        // Dateizugriffe beim Öffnen nie auf dem Main-Thread: Auf dem gemeinsamen Speicher (FUSE) kann jeder Aufruf
        // spürbar dauern und das Öffnen des Projekts einfrieren.
        scope.launch {
            val (variant, isFlutter) = withContext(Dispatchers.IO) { BuildVariants.load(root) to FlutterTasks.isFlutterProject(root) }
            variant?.let { v -> _uiState.update { it.copy(buildVariant = v) } }
            if (isFlutter) {
                _uiState.update { it.copy(availableTasks = FlutterTasks.ALL.map { t -> t.name }, availableTaskInfos = FlutterTasks.ALL) }
            }
            withContext(Dispatchers.IO) {
                gradleBuildRepository.connect(rootPath)
                testRunnerRepository?.loadLastResults(root)
                detectModules(root)
            }
            autoLoadTasks(root)
        }
    }

    /**
     * Beim Öffnen eines Gradle-Projekts einmal `tasks --all` laufen lassen (wie ein IDE-Sync), damit die Task-Liste
     * sofort verfügbar ist. Nur einmal je Projekt und Sitzung; läuft bereits ein Build, wird nichts gestartet.
     */
    private fun autoLoadTasks(root: File) {
        val isGradleProject = listOf("settings.gradle.kts", "settings.gradle", "build.gradle.kts", "build.gradle")
            .any { File(root, it).isFile }
        if (!isGradleProject || !autoLoadedRoots.add(root.absolutePath)) return
        if (_uiState.value.isBuilding || _uiState.value.availableTaskInfos.isNotEmpty()) return
        startBuild(SYNC_TASK, autoRunOnSuccess = false, isSync = true)
    }

    // Module aus settings.gradle über den Projektindex (exakt, auch verschachtelte/umgeleitete Ordner, ohne
    // Gradle-Lauf); der Index meldet neue/entfernte Module selbst. Ohne Index: einfache Ordnersuche.
    private suspend fun detectModules(root: File) {
        if (detectModulesFromIndex(root)) return
        detectModulesFromFolders(root)
    }

    private suspend fun detectModulesFromIndex(root: File): Boolean {
        val source = indexer ?: return false
        val index = source.index(root.path).getOrNull() ?: return false
        _uiState.update { it.copy(availableModules = index.modules.map { m -> m.gradlePath }) }
        moduleWatchJob?.cancel()
        moduleWatchJob = scope.launch {
            source.changes(root.path).filter { it.structureChanged }.collect {
                source.cached(root.path)?.let { fresh -> _uiState.update { s -> s.copy(availableModules = fresh.modules.map { m -> m.gradlePath }) } }
            }
        }
        return true
    }

    private fun detectModulesFromFolders(root: File) {
        fun isModule(dir: File) = File(dir, "build.gradle.kts").isFile || File(dir, "build.gradle").isFile
        fun subDirs(dir: File) = dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") && f.name != "build" }.orEmpty().toList()
        val modules = listOf(":") + subDirs(root).flatMap { dir ->
            listOfNotNull(":${dir.name}".takeIf { isModule(dir) }) + subDirs(dir).filter(::isModule).map { ":${dir.name}:${it.name}" }
        }
        _uiState.update { it.copy(availableModules = modules.sorted()) }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun handleIntent(intent: BuildUiIntent) {
        when (intent) {
            BuildUiIntent.RepairGradleCache -> repairGradleCache()
            BuildUiIntent.DismissCacheRepair -> _uiState.update { it.copy(cacheRepair = null, cacheRepairTask = null) }
            is BuildUiIntent.SelectTab -> {
                _uiState.update { it.copy(activeTab = intent.tab) }
            }
            is BuildUiIntent.StartBuild -> {
                // `tasks --all` aus der Auswahl zeigt die Ausgabe und aktualisiert zugleich die Task-Liste.
                startBuild(intent.taskName, autoRunOnSuccess = false, isSync = isTaskListing(intent.taskName))
            }
            is BuildUiIntent.StartBuildAndRun -> {
                startBuild(intent.taskName, autoRunOnSuccess = true)
            }
            is BuildUiIntent.SyncGradle -> {
                startBuild(SYNC_TASK, autoRunOnSuccess = false, isSync = true)
            }
            is BuildUiIntent.CancelBuild -> {
                cancelBuild()
            }
            is BuildUiIntent.ClearOutput, is BuildUiIntent.ClearTab, is BuildUiIntent.OpenOutputLine -> handleOutputIntent(intent)
            is BuildUiIntent.CopyTab -> sendTabText(intent.tab) { text, _ -> BuildUiEffect.CopyToClipboard(text) }
            is BuildUiIntent.ShareTab -> sendTabText(intent.tab) { text, _ ->
                BuildUiEffect.ShareText(text, Res.string(R.string.build_tab_teilen_titel))
            }
            is BuildUiIntent.SaveTab -> sendTabText(intent.tab) { text, tab ->
                val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())
                BuildUiEffect.SaveText(text, suggestedFileName(tab, stamp))
            }
            is BuildUiIntent.CopyOutput -> {
                val fullText = _uiState.value.outputLines.joinToString("\n")
                scope.launch {
                    _effects.send(BuildUiEffect.CopyToClipboard(fullText))
                    _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_log_kopiert)))
                }
            }
            is BuildUiIntent.ToggleAutoScroll -> {
                _uiState.update { it.copy(autoScroll = !it.autoScroll) }
            }
            is BuildUiIntent.UpdateSearchQuery -> {
                _uiState.update { it.copy(searchQuery = intent.query) }
            }
            is BuildUiIntent.SelectProblemFilter -> {
                _uiState.update { it.copy(problemFilter = intent.filter) }
            }
            is BuildUiIntent.ClickProblem -> {
                onProblemClicked(intent.problem)
            }
            is BuildUiIntent.SetBuildVariant -> {
                _uiState.update { it.copy(buildVariant = intent.variant) }
                currentProjectRoot?.let { root -> scope.launch(Dispatchers.IO) { BuildVariants.save(root, intent.variant) } }
            }
            is BuildUiIntent.RunVariant -> {
                startBuild(_uiState.value.variantTask, autoRunOnSuccess = true)
            }
            is BuildUiIntent.RunTasks -> {
                val tasks = intent.tasks.map { it.trim() }.filter { it.isNotEmpty() }
                if (tasks.isNotEmpty()) {
                    _uiState.update { it.copy(isTaskSelectorVisible = false) }
                    val joined = tasks.joinToString(" ")
                    startBuild(joined, autoRunOnSuccess = false, isSync = tasks.size == 1 && isTaskListing(joined))
                }
            }
            is BuildUiIntent.ShowTaskSelector -> {
                _uiState.update { it.copy(isTaskSelectorVisible = intent.show) }
            }
            is BuildUiIntent.SetSelectedTask -> {
                _uiState.update { it.copy(selectedTask = intent.task, isTaskSelectorVisible = false) }
            }
            is BuildUiIntent.SetCustomTaskInput -> {
                _uiState.update { it.copy(customTaskInput = intent.input) }
            }
            is BuildUiIntent.InstallApk -> {
                initiateInstall()
            }
            is BuildUiIntent.LaunchInstalledApp -> {
                launchInstalledApp()
            }
            is BuildUiIntent.UninstallApp -> {
                uninstallCurrentApp()
            }
            is BuildUiIntent.UninstallAndReinstall -> {
                uninstallCurrentApp()
                _uiState.update { it.copy(isIncompatibleSignatureDialogVisible = false) }
            }
            is BuildUiIntent.SetAutoLaunchOnInstall -> {
                _uiState.update { it.copy(autoLaunchOnInstall = intent.enabled) }
            }
            is BuildUiIntent.ConfirmSelfReplace -> {
                confirmSelfReplace(intent.confirmed)
            }
            is BuildUiIntent.DismissIncompatibleSignatureDialog -> {
                _uiState.update { it.copy(isIncompatibleSignatureDialogVisible = false) }
            }
            is BuildUiIntent.RequestInstallPermission -> {
                val s = _uiState.value.installStatus
                if (s is ApkInstallStatus.NeedsPermission) {
                    scope.launch {
                        _effects.send(BuildUiEffect.LaunchIntent(s.settingsIntent))
                    }
                }
            }
            is BuildUiIntent.AnalyzeApk -> {
                scope.launch {
                    _effects.send(BuildUiEffect.OpenApkAnalyzer(intent.apkPath))
                }
            }
            is BuildUiIntent.UpdateLogcatFilter -> {
                _uiState.update { it.copy(logcatFilter = intent.filter) }
                if (intent.filter.packageName.isNotBlank() && intent.filter.targetPid == null) {
                    scope.launch {
                        val pid = logcatRepository.resolvePidForPackage(intent.filter.packageName)
                        if (pid != null) {
                            _uiState.update { it.copy(logcatFilter = it.logcatFilter.copy(targetPid = pid)) }
                        }
                    }
                }
            }
            is BuildUiIntent.ToggleLogcatPause -> {
                _uiState.update { it.copy(isLogcatPaused = !it.isLogcatPaused) }
            }
            is BuildUiIntent.ClearLogcat -> {
                logcatRepository.clearLogs()
                synchronized(logcatBufferLock) {
                    pendingLogEntries.clear()
                }
                _uiState.update { it.copy(logcatEntries = emptyList()) }
            }
            is BuildUiIntent.SelectLogcatSource -> {
                _uiState.update { it.copy(logcatSource = intent.source) }
                startLogcatStream(intent.source)
            }
            is BuildUiIntent.ShowLogcatSourceDialog -> {
                _uiState.update { it.copy(isLogcatSourceDialogVisible = intent.show) }
            }
            is BuildUiIntent.CopyLogcatEntry -> {
                val text = intent.entry.fullFormattedText
                scope.launch {
                    _effects.send(BuildUiEffect.CopyToClipboard(text))
                    _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.logcat_kopiert)))
                }
            }
            is BuildUiIntent.CopyAllLogcat -> {
                val fullText = _uiState.value.filteredLogcatEntries.joinToString("\n") { it.fullFormattedText }
                scope.launch {
                    _effects.send(BuildUiEffect.CopyToClipboard(fullText))
                    _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.logcat_kopiert)))
                }
            }
            is BuildUiIntent.ShareLogcat -> {
                val fullText = _uiState.value.filteredLogcatEntries.joinToString("\n") { it.fullFormattedText }
                scope.launch {
                    _effects.send(BuildUiEffect.ShareText(fullText, Res.string(R.string.logcat_teilen_titel)))
                }
            }
            is BuildUiIntent.ClickStackFrame -> {
                onStackFrameClicked(intent.frame)
            }

            // Test Runner Intents
            is BuildUiIntent.RunTests -> {
                runTests(intent.moduleGradlePath, intent.testFilter)
            }
            is BuildUiIntent.RerunFailedTests -> {
                rerunFailedTests()
            }
            is BuildUiIntent.SelectTestCase -> {
                _uiState.update { it.copy(selectedTestCase = intent.testCase) }
            }
            is BuildUiIntent.SetTestFilterMode -> {
                _uiState.update { it.copy(testFilterMode = intent.mode) }
            }
            is BuildUiIntent.SetTestSearchQuery -> {
                _uiState.update { it.copy(testSearchQuery = intent.query) }
            }
            is BuildUiIntent.SelectTestModule -> {
                _uiState.update { it.copy(selectedModuleGradlePath = intent.moduleGradlePath) }
            }
            is BuildUiIntent.DismissPreTestBuildError -> {
                _uiState.update { it.copy(didBuildFailBeforeTests = false) }
            }
            is BuildUiIntent.ClickTestStackFrame -> {
                onTestStackFrameClicked(intent.frame)
            }
        }
    }

    /**
     * [isSync]: Gradle-Sync. Läuft als `tasks --all` (Konfigurationsphase aller Module, Plugin- und
     * Abhängigkeitsauflösung) und übernimmt die gefundenen Tasks in die Auswahlliste; die gewählte Build-Aufgabe bleibt unverändert, das Ergebnis meldet „Sync“.
     */
    fun startBuild(taskName: String, autoRunOnSuccess: Boolean = false, isSync: Boolean = false) {
        if (_uiState.value.isBuilding) {
            scope.launch {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_bereits_aktiv)))
            }
            return
        }

        activeBuildJob?.cancel()
        synchronized(lineBufferLock) {
            clearPendingLocked()
        }

        _uiState.update {
            it.copy(
                isBuilding = true,
                selectedTask = if (isSync) it.selectedTask else taskName,
                problems = emptyList(),
                outputLines = emptyList(), outputTimes = emptyList(),
                installStatus = if (autoRunOnSuccess) ApkInstallStatus.Building else ApkInstallStatus.Idle,
                cacheRepair = null,
                cacheRepairTask = null
            )
        }

        val syncOutput = if (isSync) mutableListOf<String>() else null
        val flushJob = scope.launch {
            while (isActive) {
                delay(100L)
                flushPendingLines()
            }
        }

        activeBuildJob = scope.launch {
            pluginEvents.publish(HostEvent.BuildStarted(taskName))
            try {
                gradleBuildRepository.runTask(taskName).collect { event ->
                    when (event) {
                        is BuildEvent.Output -> {
                            synchronized(lineBufferLock) {
                                addPendingLocked(event.line)
                            }
                            syncOutput?.add(event.line)
                        }
                        is BuildEvent.Problem -> {
                            _uiState.update { current ->
                                current.copy(problems = current.problems + event.problem)
                            }
                        }
                        is BuildEvent.BuildFinished -> {
                            pluginEvents.publish(HostEvent.BuildFinished(taskName, event.success))
                            flushPendingLines()
                            _uiState.update { it.copy(isBuilding = false) }
                            if (event.success) {
                                if (isSync) {
                                    val infos = GradleTaskListParser.withListAllTask(GradleTaskListParser.parseDetailed(syncOutput.orEmpty()))
                                    val flutterRoot = currentProjectRoot?.takeIf { FlutterTasks.isFlutterProject(it) }
                                    if (infos.isNotEmpty() && flutterRoot == null) {
                                        _uiState.update { it.copy(availableTasks = infos.map { t -> t.name }, availableTaskInfos = infos) }
                                    }
                                    _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_sync_erfolgreich)))
                                } else {
                                    _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_erfolgreich)))
                                    onBuildSucceeded(taskName, autoRun = autoRunOnSuccess)
                                }
                            } else {
                                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(if (isSync) R.string.build_sync_fehlgeschlagen else R.string.build_fehlgeschlagen)))
                                _uiState.update { it.copy(installStatus = ApkInstallStatus.Idle) }
                                offerCacheRepair(taskName)
                            }
                        }
                        is BuildEvent.BuildFailed -> {
                            flushPendingLines()
                            _uiState.update {
                                it.copy(
                                    isBuilding = false,
                                    installStatus = ApkInstallStatus.Idle
                                )
                            }
                            _effects.send(BuildUiEffect.ShowSnackbar(event.message))
                            pluginEvents.publish(HostEvent.BuildFinished(taskName, success = false))
                            offerCacheRepair(taskName)
                        }
                        else -> {
                            // Andere Events
                        }
                    }
                }
            } finally {
                flushPendingLines()
                flushJob.cancel()
                _uiState.update { it.copy(isBuilding = false) }
            }
        }
    }

    // Beschädigter Gradle-Cache in der Ausgabe → Reparatur anbieten (Hinweis über der Ausgabe).
    private fun offerCacheRepair(taskName: String) {
        val home = gradleBuildRepository.gradleUserHome() ?: return
        val diagnosis = GradleCacheRepair.diagnose(_uiState.value.outputLines, home) ?: return
        _uiState.update { it.copy(cacheRepair = diagnosis, cacheRepairTask = taskName, activeTab = BuildTab.OUTPUT) }
    }

    private fun repairGradleCache() {
        val state = _uiState.value
        val diagnosis = state.cacheRepair ?: return
        if (state.isBuilding || state.isRepairingCache) return
        val task = state.cacheRepairTask
        _uiState.update { it.copy(isRepairingCache = true) }
        scope.launch {
            appendLine(Res.string(R.string.build_cache_repair_running, diagnosis.dirs.joinToString()))
            val ok = runCatching { gradleBuildRepository.repairCaches(diagnosis.dirs) }.getOrDefault(false)
            _uiState.update { it.copy(isRepairingCache = false, cacheRepair = if (ok) null else it.cacheRepair) }
            if (!ok) {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_cache_repair_failed)))
                return@launch
            }
            appendLine(Res.string(R.string.build_cache_repair_done))
            _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_cache_repair_done)))
            if (task != null) startBuild(task, autoRunOnSuccess = false, isSync = isTaskListing(task))
        }
    }

    // Nur mit gehaltenem lineBufferLock aufrufen: Zeile und Ankunftszeit (für die Zeitanzeige) puffern.
    private fun addPendingLocked(line: String) {
        pendingLines.add(line)
        pendingTimes.add(System.currentTimeMillis())
    }

    private fun clearPendingLocked() {
        pendingLines.clear()
        pendingTimes.clear()
    }

    private fun appendLine(line: String) {
        synchronized(lineBufferLock) { addPendingLocked(line) }
        flushPendingLines()
    }

    private fun onBuildSucceeded(taskName: String, autoRun: Boolean) {
        // Bei erfolgreichem Build nach APK suchen
        val projectRoot = currentProjectRoot ?: return
        val preferredVariant = BuildVariants.variantOf(taskName) ?: when {
            taskName.contains("Release", ignoreCase = true) -> "release"
            else -> "debug"
        }

        val metaResult = apkInstallerRepository.findApk(projectRoot, preferredVariant)
        val metadata = metaResult.getOrNull()

        if (metadata == null) {
            val errorMsg = metaResult.exceptionOrNull()?.localizedMessage
                ?: Res.string(R.string.install_keine_apk_gefunden)
            _uiState.update { it.copy(installStatus = ApkInstallStatus.Failed(errorMsg)) }
            return
        }

        if (!metadata.isSigned) {
            _uiState.update {
                it.copy(
                    installStatus = ApkInstallStatus.Failed(
                        reason = Res.string(R.string.install_nicht_signiert_fehler),
                        isUnsigned = true
                    )
                )
            }
            return
        }

        val pkgResult = apkInstallerRepository.getApkPackageInfo(metadata.file)
        val apkInfo = pkgResult.getOrNull()

        if (apkInfo == null) {
            val errorMsg = pkgResult.exceptionOrNull()?.localizedMessage
                ?: Res.string(R.string.install_keine_apk_gefunden)
            _uiState.update { it.copy(installStatus = ApkInstallStatus.Failed(errorMsg)) }
            return
        }

        _uiState.update { it.copy(installStatus = ApkInstallStatus.ReadyToInstall(apkInfo)) }

        if (autoRun) {
            initiateInstall()
        }
    }

    private fun initiateInstall() {
        val currentStatus = _uiState.value.installStatus
        val apkInfo = (currentStatus as? ApkInstallStatus.ReadyToInstall)?.apkInfo ?: return

        // Prüfe auf Selbstersetzung
        if (ownPackageName.isNotBlank() && apkInfo.packageName == ownPackageName) {
            _uiState.update { it.copy(isSelfReplaceDialogVisible = true) }
            return
        }

        executeInstall(apkInfo.file)
    }

    private fun confirmSelfReplace(confirmed: Boolean) {
        _uiState.update { it.copy(isSelfReplaceDialogVisible = false) }
        if (confirmed) {
            val apkInfo = (_uiState.value.installStatus as? ApkInstallStatus.ReadyToInstall)?.apkInfo
            if (apkInfo != null) {
                executeInstall(apkInfo.file)
            }
        }
    }

    private fun executeInstall(apkFile: File) {
        activeInstallJob?.cancel()
        activeInstallJob = scope.launch {
            apkInstallerRepository.installApk(apkFile).collect { status ->
                _uiState.update { it.copy(installStatus = status) }
                when (status) {
                    is ApkInstallStatus.NeedsUserAction -> {
                        _effects.send(BuildUiEffect.LaunchIntent(status.confirmationIntent))
                    }
                    is ApkInstallStatus.NeedsPermission -> {
                        _effects.send(BuildUiEffect.LaunchIntent(status.settingsIntent))
                    }
                    is ApkInstallStatus.Installed -> {
                        val label = status.appLabel ?: status.packageName
                        updateRecentPackage(status.packageName)
                        _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.install_status_erfolgreich, label)))
                        if (_uiState.value.autoLaunchOnInstall) {
                            apkInstallerRepository.launchApp(status.packageName)
                        }
                    }
                    is ApkInstallStatus.Failed -> {
                        _effects.send(BuildUiEffect.ShowSnackbar(status.reason))
                        if (status.isSignatureIncompatible) {
                            _uiState.update { it.copy(isIncompatibleSignatureDialogVisible = true) }
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun launchInstalledApp() {
        val packageName = when (val s = _uiState.value.installStatus) {
            is ApkInstallStatus.Installed -> s.packageName
            is ApkInstallStatus.ReadyToInstall -> s.apkInfo.packageName
            else -> null
        } ?: return

        updateRecentPackage(packageName)
        val result = apkInstallerRepository.launchApp(packageName)
        if (result.isFailure) {
            scope.launch {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Failed to launch $packageName"
                _effects.send(BuildUiEffect.ShowSnackbar(msg))
            }
        }
    }

    private fun uninstallCurrentApp() {
        val packageName = when (val s = _uiState.value.installStatus) {
            is ApkInstallStatus.Failed -> s.packageName
            is ApkInstallStatus.ReadyToInstall -> s.apkInfo.packageName
            is ApkInstallStatus.Installed -> s.packageName
            else -> null
        } ?: return

        apkInstallerRepository.uninstallApp(packageName)
    }

    /** Baut den Text des Reiters und sendet den Effekt; bei leerem Inhalt nur ein Hinweis. */
    private fun sendTabText(tab: BuildTab, effect: (String, BuildTab) -> BuildUiEffect) {
        val text = _uiState.value.textFor(tab)
        scope.launch {
            if (text.isBlank()) {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_tab_nichts)))
            } else {
                _effects.send(effect(text, tab))
            }
        }
    }

    /** Bricht den laufenden Build ab. */
    fun cancelBuild() {
        scope.launch {
            gradleBuildRepository.cancelBuild()
            activeBuildJob?.cancel()
            _uiState.update { it.copy(isBuilding = false, isTesting = false) }
            _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_abgebrochen)))
        }
    }

    /** Führt Tests aus. */
    fun runTests(
        moduleGradlePath: String? = null,
        testFilter: String? = null,
        gradleCommand: String? = null,
        report: Boolean = false
    ) {
        val reportTo = testRunRequestBridge?.takeIf { report }
        val root = currentProjectRoot
        val runner = testRunnerRepository
        if (root == null || runner == null) {
            reportTo?.reportOutcome(TestRunOutcome(gradleCommand, TestRunOutcome.Status.REJECTED))
            return
        }
        if (_uiState.value.isBuilding || _uiState.value.isTesting) {
            reportTo?.reportOutcome(TestRunOutcome(gradleCommand, TestRunOutcome.Status.REJECTED))
            scope.launch {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_bereits_aktiv)))
            }
            return
        }

        activeBuildJob?.cancel()
        synchronized(lineBufferLock) {
            clearPendingLocked()
        }

        _uiState.update {
            it.copy(
                isTesting = true,
                problems = emptyList(),
                didBuildFailBeforeTests = false,
                outputLines = emptyList(), outputTimes = emptyList()
            )
        }

        val flushJob = scope.launch {
            while (isActive) {
                delay(100L)
                flushPendingLines()
            }
        }

        activeBuildJob = scope.launch {
            try {
                testEvents(runner, root, moduleGradlePath, testFilter, gradleCommand).collect { event ->
                    when (event) {
                        is BuildEvent.Output -> {
                            synchronized(lineBufferLock) {
                                addPendingLocked(event.line)
                            }
                        }
                        is BuildEvent.Problem -> {
                            _uiState.update { current ->
                                current.copy(problems = current.problems + event.problem)
                            }
                        }
                        is BuildEvent.BuildFinished -> {
                            flushPendingLines()
                            _uiState.update { it.copy(isTesting = false) }
                            reportTo?.let { reportOutcome(it, gradleCommand, event.success) }
                            if (!event.success) {
                                val hasTestResults = (_uiState.value.testRunResult?.totalCount ?: 0) > 0
                                if (!hasTestResults) {
                                    _uiState.update { it.copy(didBuildFailBeforeTests = true) }
                                }
                            }
                        }
                        is BuildEvent.BuildFailed -> {
                            flushPendingLines()
                            reportTo?.reportOutcome(
                                TestRunOutcome(gradleCommand, TestRunOutcome.Status.FAILED, listOf(event.message))
                            )
                            _uiState.update {
                                it.copy(
                                    isTesting = false,
                                    didBuildFailBeforeTests = true
                                )
                            }
                            _effects.send(BuildUiEffect.ShowSnackbar(event.message))
                        }
                        else -> {}
                    }
                }
            } finally {
                flushPendingLines()
                flushJob.cancel()
                _uiState.update { it.copy(isTesting = false) }
            }
        }
    }

    // Ausgang an den Anfragenden: Testergebnisse kommen etwas nach dem Build-Ende an, daher kurz warten.
    private fun reportOutcome(bridge: TestRunRequestBridge, gradleCommand: String?, success: Boolean) {
        scope.launch {
            if (!success) delay(OUTCOME_RESULTS_DELAY_MS)
            val failures = _uiState.value.testRunResult?.allFailedCases.orEmpty().mapNotNull { c ->
                c.failureDetail?.let { d -> listOfNotNull(d.message, d.stackTrace.lineSequence().firstOrNull()).joinToString("\n") }
            }
            val errorLines = _uiState.value.outputLines
                // Status-Zeilen („> Task :x:checkKotlinGradlePluginConfigurationErrors SKIPPED“) sind keine Fehler.
                .filter { line -> !line.trimStart().startsWith(TASK_STATUS_PREFIX) && OUTCOME_ERROR_MARKERS.any { it in line } }
                .takeLast(OUTCOME_MAX_LINES)
            val status = if (success) TestRunOutcome.Status.SUCCEEDED else TestRunOutcome.Status.FAILED
            bridge.reportOutcome(TestRunOutcome(gradleCommand, status, if (success) emptyList() else failures + errorLines))
        }
    }

    // Fertiger Gradle-Aufruf (Screenshot-Tests aus dem Editor) oder normaler Testlauf.
    private fun testEvents(
        runner: TestRunnerRepository,
        root: File,
        moduleGradlePath: String?,
        testFilter: String?,
        gradleCommand: String?
    ) = if (gradleCommand.isNullOrBlank()) {
        runner.runTests(root, moduleGradlePath, "Debug", testFilter)
    } else {
        runner.runCommand(root, gradleCommand)
    }

    /** Wiederholt fehlgeschlagene Tests. */
    fun rerunFailedTests() {
        val root = currentProjectRoot ?: return
        val runner = testRunnerRepository ?: return
        if (_uiState.value.isBuilding || _uiState.value.isTesting) {
            scope.launch {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.build_bereits_aktiv)))
            }
            return
        }

        activeBuildJob?.cancel()
        synchronized(lineBufferLock) {
            clearPendingLocked()
        }

        _uiState.update {
            it.copy(
                isTesting = true,
                problems = emptyList(),
                didBuildFailBeforeTests = false,
                outputLines = emptyList(), outputTimes = emptyList()
            )
        }

        val flushJob = scope.launch {
            while (isActive) {
                delay(100L)
                flushPendingLines()
            }
        }

        activeBuildJob = scope.launch {
            try {
                runner.rerunFailedTests(root, "Debug").collect { event ->
                    when (event) {
                        is BuildEvent.Output -> {
                            synchronized(lineBufferLock) {
                                addPendingLocked(event.line)
                            }
                        }
                        is BuildEvent.Problem -> {
                            _uiState.update { current ->
                                current.copy(problems = current.problems + event.problem)
                            }
                        }
                        is BuildEvent.BuildFinished -> {
                            flushPendingLines()
                            _uiState.update { it.copy(isTesting = false) }
                        }
                        is BuildEvent.BuildFailed -> {
                            flushPendingLines()
                            _uiState.update { it.copy(isTesting = false) }
                            _effects.send(BuildUiEffect.ShowSnackbar(event.message))
                        }
                        else -> {}
                    }
                }
            } finally {
                flushPendingLines()
                flushJob.cancel()
                _uiState.update { it.copy(isTesting = false) }
            }
        }
    }

    private fun onTestStackFrameClicked(frame: StackFrame) {
        val root = currentProjectRoot
        val targetFile = if (root != null) {
            ProjectStackFrameResolver.resolve(root, frame) ?: resolveStackFrameFile(root, frame)
        } else null

        if (targetFile != null) {
            scope.launch {
                openFileRequestBridge.requestOpenAt(targetFile.absolutePath, frame.lineNumber, 1)
                _effects.send(BuildUiEffect.OpenEditorAt(targetFile.absolutePath, frame.lineNumber, 1))
            }
        } else {
            scope.launch {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.test_runner_datei_nicht_gefunden, frame.fileName)))
            }
        }
    }

    private fun flushPendingLines() {
        val (linesToAppend, timesToAppend) = synchronized(lineBufferLock) {
            if (pendingLines.isEmpty()) return
            val copy = ArrayList(pendingLines) to ArrayList(pendingTimes)
            clearPendingLocked()
            copy
        }

        _uiState.update { current ->
            val combined = current.outputLines + linesToAppend
            // Zeiten passend zu den Zeilen (ältere Zustände ohne Zeiten bekommen 0 = unbekannt).
            val times = current.outputTimes.takeIf { it.size == current.outputLines.size }
                ?: List(current.outputLines.size) { 0L }
            val combinedTimes = times + timesToAppend
            // Länge global aus den Einstellungen (Ausgabefenster → Verlauf), wie im Ausgabefenster.
            val limit = IdeOutputLog.capacity
            if (combined.size > limit) {
                current.copy(
                    outputLines = combined.subList(combined.size - limit, combined.size),
                    outputTimes = combinedTimes.subList(combinedTimes.size - limit, combinedTimes.size),
                )
            } else {
                current.copy(outputLines = combined, outputTimes = combinedTimes)
            }
        }
    }

    // Ausgabe-Reiter: leeren (jeder Reiter) und Sprung aus einer Ausgabezeile.
    private fun handleOutputIntent(intent: BuildUiIntent) {
        when (intent) {
            is BuildUiIntent.ClearTab -> when (intent.tab) {
                BuildTab.OUTPUT -> handleOutputIntent(BuildUiIntent.ClearOutput)
                BuildTab.PROBLEMS -> _uiState.update { it.copy(problems = emptyList()) }
                BuildTab.LOGCAT -> handleIntent(BuildUiIntent.ClearLogcat)
                BuildTab.TESTS -> _uiState.update { it.copy(testRunResult = null, selectedTestCase = null) }
            }
            is BuildUiIntent.OpenOutputLine -> openOutputLine(intent.line)
            else -> {
                synchronized(lineBufferLock) {
                    clearPendingLocked()
                }
                _uiState.update { it.copy(outputLines = emptyList(), outputTimes = emptyList()) }
            }
        }
    }

    // Compiler-Fehler mit Pfad direkt, Stacktrace-Zeilen („Datei.kt:42“) über den Projektindex bzw. das Projekt.
    private fun openOutputLine(line: String) {
        val link = OutputLinks.parse(line) ?: return
        scope.launch {
            val target = when (link) {
                is OutputLink.FilePosition -> Triple(link.path, link.line, link.column).takeIf { File(link.path).isFile }
                is OutputLink.FileName -> {
                    val root = currentProjectRoot
                    val fromIndex = root?.let { indexer?.index(it.path)?.getOrNull()?.findByName(link.name)?.firstOrNull()?.path }
                    fromIndex?.let { Triple(it, link.line, 1) }
                }
            }
            if (target == null) {
                val name = (link as? OutputLink.FileName)?.name ?: (link as OutputLink.FilePosition).path
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.test_runner_datei_nicht_gefunden, name)))
                return@launch
            }
            openFileRequestBridge.requestOpenAt(target.first, target.second, target.third)
            _effects.send(BuildUiEffect.OpenEditorAt(target.first, target.second, target.third))
        }
    }

    private fun onProblemClicked(problem: BuildProblem) {
        val path = problem.path
        val line = problem.line
        if (path != null && line != null) {
            scope.launch {
                val col = problem.column ?: 1
                openFileRequestBridge.requestOpenAt(path, line, col)
                _effects.send(BuildUiEffect.OpenEditorAt(path, line, col))
            }
        }
    }

    private fun startLogcatStream(source: LogcatSource = _uiState.value.logcatSource) {
        activeLogcatJob?.cancel()
        logcatFlushJob?.cancel()

        logcatFlushJob = scope.launch {
            while (isActive) {
                delay(100)
                flushPendingLogEntries()
            }
        }

        activeLogcatJob = scope.launch {
            logcatRepository.startStream(source, _uiState.value.logcatFilter).collect { entry ->
                if (!_uiState.value.isLogcatPaused) {
                    synchronized(logcatBufferLock) {
                        pendingLogEntries.add(entry)
                    }
                }
            }
        }
    }

    private fun flushPendingLogEntries() {
        val toAppend = synchronized(logcatBufferLock) {
            if (pendingLogEntries.isEmpty()) return
            val copy = ArrayList(pendingLogEntries)
            pendingLogEntries.clear()
            copy
        }

        _uiState.update { current ->
            val combined = current.logcatEntries + toAppend
            val capped = if (combined.size > 10_000) {
                combined.subList(combined.size - 10_000, combined.size)
            } else {
                combined
            }
            current.copy(logcatEntries = capped)
        }
    }

    private fun updateRecentPackage(packageName: String) {
        if (packageName.isBlank()) return
        _uiState.update { current ->
            val pkgs = (listOf(packageName) + current.recentPackages).distinct()
            val newFilter = if (current.logcatFilter.packageName.isBlank() || current.logcatFilter.packageName == ownPackageName) {
                current.logcatFilter.copy(packageName = packageName)
            } else {
                current.logcatFilter
            }
            current.copy(recentPackages = pkgs, logcatFilter = newFilter)
        }
    }

    private fun onStackFrameClicked(frame: StackFrame) {
        val root = currentProjectRoot
        val targetFile = if (root != null) {
            resolveStackFrameFile(root, frame)
        } else null

        if (targetFile != null) {
            scope.launch {
                openFileRequestBridge.requestOpenAt(targetFile.absolutePath, frame.lineNumber, 1)
                _effects.send(BuildUiEffect.OpenEditorAt(targetFile.absolutePath, frame.lineNumber, 1))
            }
        } else {
            scope.launch {
                _effects.send(BuildUiEffect.ShowSnackbar(Res.string(R.string.logcat_datei_nicht_gefunden, frame.fileName)))
            }
        }
    }

    /** Ermittelt die Quelldatei zu einem Stack-Frame. */
    internal fun resolveStackFrameFile(root: File, frame: StackFrame): File? {
        if (!root.exists() || !root.isDirectory) return null

        val pkgPath = frame.className.substringBefore('$').substringBeforeLast('.', "").replace('.', '/')
        if (pkgPath.isNotEmpty()) {
            val candidates = listOf(
                File(root, "app/src/main/java/$pkgPath/${frame.fileName}"),
                File(root, "app/src/main/kotlin/$pkgPath/${frame.fileName}"),
                File(root, "src/main/java/$pkgPath/${frame.fileName}"),
                File(root, "src/main/kotlin/$pkgPath/${frame.fileName}")
            )
            for (c in candidates) {
                if (c.isFile) return c
            }
        }

        return root.walkTopDown()
            .filter { it.isFile && it.name == frame.fileName }
            .firstOrNull()
    }
}
