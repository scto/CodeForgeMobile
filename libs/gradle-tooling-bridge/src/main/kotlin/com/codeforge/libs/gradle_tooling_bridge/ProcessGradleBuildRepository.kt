/**
 * Modul: :libs:gradle-tooling-bridge
 * @author Thomas Schmid
 */
package com.codeforge.libs.gradle_tooling_bridge

import com.codeforge.core.domain.runtime.LinuxProcess
import com.codeforge.core.domain.build.LocalGradle
import android.content.Context
import com.codeforge.core.domain.model.BuildProblem
import com.codeforge.core.domain.model.BuildSession
import com.codeforge.core.domain.model.BuildStatus
import com.codeforge.core.domain.model.ProblemSeverity
import com.codeforge.core.domain.parser.GradleOutputParser
import com.codeforge.core.domain.repository.BuildEvent
import com.codeforge.core.domain.repository.GradleBuildRepository
import com.codeforge.core.domain.model.GradleRunSettings
import com.codeforge.core.domain.repository.BuildSettingsRepository
import com.codeforge.core.domain.runtime.IdeActivityRegistry
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.libs.terminal_engine.Aapt2Resolver
import com.codeforge.libs.terminal_engine.GradleAapt2Setup
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Führt Gradle-Builds als Termux-Prozess aus (`./gradlew <task> --console=plain`).
 * Nutzt [TermuxEnvironment.environment()] für PATH, JAVA_HOME und Gradle-Umgebung.
 */
@Singleton
class ProcessGradleBuildRepository(
    private val context: Context,
    private val outputParser: GradleOutputParser,
    /** Globale Gradle-Einstellungen („Build & Run“), bei jedem Lauf frisch gelesen. */
    private val runSettings: () -> GradleRunSettings
) : GradleBuildRepository {

    @Inject constructor(
        @ApplicationContext context: Context,
        outputParser: GradleOutputParser,
        buildSettings: BuildSettingsRepository
    ) : this(context, outputParser, { buildSettings.settings.value })

    /** Ohne Einstellungen (Tests). */
    constructor(context: Context, outputParser: GradleOutputParser) : this(context, outputParser, { GradleRunSettings() })

    private val _currentSession = MutableStateFlow<BuildSession?>(null)
    override val currentSession: StateFlow<BuildSession?> = _currentSession.asStateFlow()

    private val isBuilding = AtomicBoolean(false)
    private val isCancelled = AtomicBoolean(false)
    private var activeProcess: Process? = null
    private var projectRootPath: String? = null
    private val extraEnvironment = java.util.concurrent.ConcurrentHashMap<String, String>()

    private companion object {
        /** Wartezeit auf `gradlew --stop`. */
        const val STOP_TIMEOUT_SECONDS = 90L
    }

    /** Ausgabe des laufenden Builds (letzte 20.000 Zeilen). */
    val outputBuffer = CircularLineBuffer(maxLines = 20_000)

    // Für JVM-Unit-Tests überschreibbar
    /** Startet den Build-Prozess; in Tests ersetzbar. */
    internal var processLauncher: (command: List<String>, env: Map<String, String>, workingDir: File) -> Process = { cmd, env, dir ->
        // Aktive Linux-Umgebung: in Ubuntu (PRoot) eingewickelt.
        LinuxProcess.builder(cmd, env, dir).redirectErrorStream(true).start()
    }

    override fun setExtraEnvironment(env: Map<String, String>) {
        extraEnvironment.clear()
        extraEnvironment.putAll(env)
    }

    override fun getExtraEnvironment(): Map<String, String> = extraEnvironment.toMap()


    override suspend fun connect(projectRootPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        val dir = File(projectRootPath)
        if (!dir.exists() || !dir.isDirectory) {
            return@withContext Result.failure(IllegalArgumentException("Project directory does not exist: $projectRootPath"))
        }
        this@ProcessGradleBuildRepository.projectRootPath = projectRootPath
        Result.success(Unit)
    }

    override fun runTask(taskName: String): Flow<BuildEvent> = flow {
        if (!isBuilding.compareAndSet(false, true)) {
            emit(BuildEvent.BuildFailed(Res.string(R.string.build_bereits_aktiv)))
            return@flow
        }

        val root = projectRootPath
        if (root == null) {
            isBuilding.set(false)
            emit(BuildEvent.BuildFailed(Res.string(R.string.app_kein_verzeichnis_ausgewaehlt)))
            return@flow
        }

        val rootDir = File(root)
        val settings = runSettings()
        // Eigene Gradle-Installation (falls gesetzt und vorhanden) statt des Wrappers.
        val customGradle = settings.customGradleHome.trim().takeIf { it.isNotEmpty() }
            ?.let { File(it, "bin/gradle") }?.takeIf { it.isFile }
        val projectWrapper = File(rootDir, "gradlew")
        // Projekt ohne gradlew: installiertes Gradle (Termux-Paket oder schon geladene Wrapper-Distribution)
        // statt Abbruch – ohne Download von services.gradle.org.
        val flutter = customGradle == null && FlutterCommand.isFlutterProject(rootDir)
        val localGradle = if (customGradle == null && !flutter && !projectWrapper.exists()) {
            LocalGradle.installedHome(File(TermuxEnvironment.prefix), File(TermuxEnvironment.gradleUserHome))
                ?.let(LocalGradle::launcherOf)
        } else {
            null
        }
        val gradlewFile = customGradle ?: localGradle ?: projectWrapper
        if (!flutter && !gradlewFile.exists()) {
            isBuilding.set(false)
            emit(BuildEvent.BuildFailed(Res.string(R.string.build_gradlew_nicht_gefunden, root)))
            return@flow
        }

        // Auf externem Speicher (/storage/emulated/0) gibt es kein Exec-Bit (noexec/FUSE):
        // gradlew wird daher immer über die Shell gestartet, nicht direkt (sonst error=13).
        val usesProjectWrapper = !flutter && gradlewFile == projectWrapper
        if (usesProjectWrapper && !gradlewFile.canExecute()) {
            gradlewFile.setExecutable(true, false)
        }

        isCancelled.set(false)
        val startTime = System.currentTimeMillis()
        var errorCount = 0
        var warningCount = 0

        _currentSession.value = BuildSession(
            taskName = taskName,
            startTimeMillis = startTime,
            status = BuildStatus.RUNNING
        )

        // Benachrichtigung (Wakelock/Beenden/Terminals) und Vordergrunddienst kommen aus der App über die Registry.
        val activityId = IdeActivityRegistry.begin("Build $taskName")
        val progressId = IdeProgressRegistry.begin(IdeProgressKind.GRADLE, taskName)
        BuildForegroundService.onCancelRequested = {
            isCancelled.set(true)
            activeProcess?.destroyForcibly()
        }

        val parserSession = outputParser.createSession()
        outputBuffer.clear()

        val taskArgs = GradleCommandLine.split(taskName)
        // aapt2 passend zum Projekt (ARM-Binary aus build-tools statt x86 von Google Maven); eine eigene Angabe
        // des Nutzers (-P, gradle.properties) hat Vorrang. Flutter startet Gradle selbst: dort gilt die gepflegte
        // Zeile in ~/.gradle/gradle.properties.
        val aapt2 = runCatching { GradleAapt2Setup.prepareBuild(rootDir) }.getOrNull()
            ?.takeIf { !flutter && taskArgs.none { it.startsWith("-P${Aapt2Resolver.PROPERTY}=") } }
        val command = if (flutter) {
            listOf(TermuxEnvironment.bashPath, "-c", FlutterCommand.script(rootDir, FlutterCommand.argsFor(taskName)))
        } else {
            buildList {
                add(TermuxEnvironment.bashPath)
                add(gradlewFile.absolutePath)
                addAll(taskArgs)
                addAll(settings.toArgs(present = taskArgs))
                aapt2?.let {
                    add("-P${Aapt2Resolver.PROPERTY}=${it.aapt2.absolutePath}")
                    // AGP meldet die Option als „experimental“ – für Builds aus der App ist sie Absicht.
                    add("-P$SUPPRESS_AGP_WARNINGS=$UNSUPPORTED_OPTION")
                }
                add("--console=plain")
            }
        }
        localGradle?.let { emit(BuildEvent.Output(Res.string(R.string.build_lokales_gradle, it.parentFile?.parent ?: it.path))) }
        aapt2?.let { emit(BuildEvent.Output("CodeForge aapt2: ${it.aapt2.absolutePath} (build-tools ${it.version}, ${it.reason})")) }

        val env = TermuxEnvironment.environment().toMutableMap().apply {
            putAll(extraEnvironment)
        }

        try {
            val process = processLauncher(command, env, rootDir)
            activeProcess = process

            val reader = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8))
            var line: String? = reader.readLine()

            while (line != null) {
                outputBuffer.add(line)
                // Fortschrittsleiste: laufender Task („> Task :app:compileDebugKotlin“), sonst die letzte Ausgabezeile –
                // so ist auch in der Konfigurationsphase (Sync) zu sehen, was Gradle gerade tut.
                progressDetail(line)?.let { IdeProgressRegistry.update(progressId, it) }
                emit(BuildEvent.Output(line))

                val problems = parserSession.feedLine(line)
                for (problem in problems) {
                    if (problem.severity == ProblemSeverity.ERROR) errorCount++
                    if (problem.severity == ProblemSeverity.WARNING) warningCount++
                    emit(BuildEvent.Problem(problem))
                }

                _currentSession.value = _currentSession.value?.copy(
                    durationMillis = System.currentTimeMillis() - startTime,
                    totalErrors = errorCount,
                    totalWarnings = warningCount
                )

                line = reader.readLine()
            }

            val remainingProblems = parserSession.finish()
            for (problem in remainingProblems) {
                if (problem.severity == ProblemSeverity.ERROR) errorCount++
                if (problem.severity == ProblemSeverity.WARNING) warningCount++
                emit(BuildEvent.Problem(problem))
            }

            val exitCode = process.waitFor()
            val totalDuration = System.currentTimeMillis() - startTime

            if (isCancelled.get()) {
                _currentSession.value = _currentSession.value?.copy(
                    durationMillis = totalDuration,
                    status = BuildStatus.CANCELLED,
                    totalErrors = errorCount,
                    totalWarnings = warningCount
                )
                emit(BuildEvent.BuildFailed(Res.string(R.string.build_abgebrochen)))
            } else if (exitCode == 0) {
                _currentSession.value = _currentSession.value?.copy(
                    durationMillis = totalDuration,
                    status = BuildStatus.SUCCEEDED,
                    totalErrors = errorCount,
                    totalWarnings = warningCount
                )
                emit(BuildEvent.BuildFinished(success = true))
            } else {
                _currentSession.value = _currentSession.value?.copy(
                    durationMillis = totalDuration,
                    status = BuildStatus.FAILED,
                    totalErrors = errorCount,
                    totalWarnings = warningCount
                )
                emit(BuildEvent.BuildFinished(success = false))
            }
        } catch (e: CancellationException) {
            isCancelled.set(true)
            activeProcess?.destroyForcibly()
            val totalDuration = System.currentTimeMillis() - startTime
            _currentSession.value = _currentSession.value?.copy(
                durationMillis = totalDuration,
                status = BuildStatus.CANCELLED,
                totalErrors = errorCount,
                totalWarnings = warningCount
            )
            emit(BuildEvent.BuildFailed(Res.string(R.string.build_abgebrochen)))
            throw e
        } catch (e: Throwable) {
            val totalDuration = System.currentTimeMillis() - startTime
            _currentSession.value = _currentSession.value?.copy(
                durationMillis = totalDuration,
                status = BuildStatus.FAILED,
                totalErrors = errorCount,
                totalWarnings = warningCount
            )
            emit(BuildEvent.BuildFailed(e.message ?: "Build failed with exception"))
        } finally {
            IdeActivityRegistry.end(activityId)
            IdeProgressRegistry.end(progressId, failed = _currentSession.value?.status.let { it == null || it != BuildStatus.SUCCEEDED })
            BuildForegroundService.onCancelRequested = null
            activeProcess = null
            isBuilding.set(false)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Beendet die Gradle-Daemons des verbundenen Projekts (`gradlew --stop`), sofern kein Build läuft.
     * Liefert `true`, wenn der Aufruf erfolgreich war. Der nächste Build startet den Daemon neu.
     */
    suspend fun stopDaemons(): Boolean = withContext(Dispatchers.IO) {
        val root = projectRootPath?.let(::File) ?: return@withContext false
        if (!isBuilding.compareAndSet(false, true)) return@withContext false
        try {
            val custom = runSettings().customGradleHome.trim().takeIf { it.isNotEmpty() }?.let { File(it, "bin/gradle") }?.takeIf { it.isFile }
            val gradle = custom ?: File(root, "gradlew").takeIf { it.isFile } ?: return@withContext false
            val process = processLauncher(
                listOf(TermuxEnvironment.bashPath, gradle.absolutePath, "--stop"),
                TermuxEnvironment.environment().toMutableMap().apply { putAll(extraEnvironment) },
                root
            )
            // Ausgabe verwerfen, damit der Prozess nicht an einer vollen Pipe hängt.
            process.inputStream.use { it.readBytes() }
            if (!process.waitFor(STOP_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly()
                false
            } else process.exitValue() == 0
        } catch (_: Exception) {
            false
        } finally {
            isBuilding.set(false)
        }
    }

    override fun gradleUserHome(): String =
        extraEnvironment["GRADLE_USER_HOME"] ?: TermuxEnvironment.environment()["GRADLE_USER_HOME"] ?: TermuxEnvironment.gradleUserHome

    override suspend fun repairCaches(dirs: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (isBuilding.get()) return@withContext false
        val caches = File(gradleUserHome(), "caches").canonicalFile
        // Nur echte Unterordner des Caches löschen (Pfade stammen aus der Build-Ausgabe).
        val targets = dirs.map { File(it).canonicalFile }.filter { it.toPath().startsWith(caches.toPath()) && it != caches }
        if (targets.isEmpty()) return@withContext false
        stopDaemons()
        targets.all { !it.exists() || it.deleteRecursively() }
    }

    override suspend fun cancelBuild() {
        if (isBuilding.get()) {
            isCancelled.set(true)
            activeProcess?.destroyForcibly()
        }
    }

    override suspend fun disconnect() {
        cancelBuild()
        projectRootPath = null
    }
}

private const val MAX_PROGRESS_DETAIL = 160

/** Text für die Fortschrittsleiste zu einer Ausgabezeile von Gradle; `null` = Anzeige unverändert lassen. */
internal fun progressDetail(line: String): String? {
    val text = line.trim()
    return when {
        text.isEmpty() -> null
        text.startsWith("> Task ") -> text.removePrefix("> Task ").substringBefore(' ')
        text.startsWith("> Configure project ") -> text.removePrefix("> ")
        // Die Task-Liste selbst (Trennlinien, „name - Beschreibung“) würde nur flackern.
        text.all { it == '-' } || " - " in text -> null
        else -> text.take(MAX_PROGRESS_DETAIL)
    }
}

private const val SUPPRESS_AGP_WARNINGS = "android.sync.suppressAgpWarnings"
private const val UNSUPPORTED_OPTION = "UNSUPPORTED_PROJECT_OPTION_USE"
