// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import com.codeforge.core.common.log.CfmLogger
import com.codeforge.feature.composepreview.gradle.GradlePreviewModule
import com.codeforge.libs.terminal_engine.PreviewGlibc
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Zustand des Vorschau-Daemons eines Moduls. */
sealed interface DaemonState {
    /** Kein Daemon (noch nicht gestartet oder beendet). */
    data object Stopped : DaemonState
    /** Startbeschreibung fehlt oder ist veraltet: erst `composePreviewDaemonStart` über Gradle. */
    data object NeedsBootstrap : DaemonState
    /** JVM fährt hoch ([readySlots] von [totalSlots] Sandboxen bereit). */
    data class Starting(val phase: String, val readySlots: Int, val totalSlots: Int) : DaemonState
    /** Renderer warm. */
    data class Ready(val backend: String?) : DaemonState
    /** Start oder Lauf gescheitert. */
    data class Failed(val message: String) : DaemonState
}

/**
 * Hält je Gradle-Modul höchstens einen Vorschau-Daemon warm. Ein Daemon ohne Nutzung wird nach [IDLE_MS] beendet
 * (eine Robolectric-JVM belegt auf dem Telefon viel Speicher); ändert sich der Klassenpfad, beendet er sich selbst
 * und muss nach einem neuen `composePreviewDaemonStart` frisch gestartet werden.
 */
@Singleton
class PreviewDaemonManager @Inject constructor(private val logger: CfmLogger) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val daemons = mutableMapOf<String, Running>()

    private val _states = MutableStateFlow<Map<String, DaemonState>>(emptyMap())
    /** Zustand je Modul (Schlüssel: [key]). */
    val states: StateFlow<Map<String, DaemonState>> = _states.asStateFlow()

    private val _events = MutableSharedFlow<Pair<String, DaemonEvent>>(extraBufferCapacity = 256)
    /** Meldungen aller Daemons mit Modulschlüssel. */
    val events: SharedFlow<Pair<String, DaemonEvent>> = _events.asSharedFlow()

    private class Running(val daemon: PreviewDaemon, val stamp: Long, val watcher: Job) {
        @Volatile var lastUse: Long = System.currentTimeMillis()
    }

    init {
        scope.launch {
            while (isActive) {
                delay(IDLE_CHECK_MS)
                val idle = mutex.withLock {
                    daemons.filterValues { System.currentTimeMillis() - it.lastUse > IDLE_MS }.keys.toList()
                }
                idle.forEach { stop(it) }
            }
        }
    }

    /** Zustand des Moduls. */
    fun state(module: GradlePreviewModule): DaemonState = _states.value[key(module)] ?: DaemonState.Stopped

    /** Laufender, bereiter Daemon des Moduls oder `null`. */
    suspend fun ready(module: GradlePreviewModule): PreviewDaemon? = mutex.withLock {
        val k = key(module)
        daemons[k]?.takeIf { it.daemon.isAlive && _states.value[k] is DaemonState.Ready }?.also {
            it.lastUse = System.currentTimeMillis()
        }?.daemon
    }

    /**
     * Startet den Daemon des Moduls, falls nötig. Liefert den neuen Zustand; [DaemonState.NeedsBootstrap], wenn
     * die Startbeschreibung fehlt oder ein Build-Skript neuer ist.
     */
    suspend fun ensure(module: GradlePreviewModule): DaemonState = mutex.withLock {
        val k = key(module)
        val file = DaemonLaunchDescriptor.file(module)
        val descriptor = withContext(Dispatchers.IO) { DaemonLaunchDescriptor.read(module) }
        if (descriptor == null || withContext(Dispatchers.IO) { DaemonLaunchDescriptor.isStale(file, descriptor, module) }) {
            daemons.remove(k)?.let { closeLater(it) }
            return@withLock setState(k, DaemonState.NeedsBootstrap)
        }
        val running = daemons[k]
        if (running != null && running.daemon.isAlive && running.stamp == file.lastModified()) {
            running.lastUse = System.currentTimeMillis()
            return@withLock _states.value[k] ?: DaemonState.Stopped
        }
        running?.let { daemons.remove(k); closeLater(it) }
        if (!descriptor.enabled) {
            return@withLock setState(k, DaemonState.Failed("composePreview { daemon { enabled = false } }"))
        }
        startDaemon(k, module, descriptor, file.lastModified())
    }

    // Startet die JVM und übernimmt den Zustand aus dem Handshake.
    private suspend fun startDaemon(
        k: String,
        module: GradlePreviewModule,
        descriptor: DaemonLaunchDescriptor,
        stamp: Long
    ): DaemonState {
        val java = resolveJava(descriptor) ?: return setState(k, DaemonState.Failed("java not found (JAVA_HOME)"))
        setState(k, DaemonState.Starting("starting", 0, 0))
        val tmpDir = File(System.getProperty("java.io.tmpdir") ?: module.dir.absolutePath)
        val env = TermuxEnvironment.environment()
        return runCatching {
            val extra = if (java == PreviewGlibc.java().absolutePath) glibcProperties(env, tmpDir) else emptyMap()
            PreviewDaemon.start(
                descriptor = descriptor,
                java = java,
                env = env,
                workspaceRoot = module.root.absolutePath,
                tmpDir = tmpDir,
                extraProperties = extra
            )
        }.fold(
            onSuccess = { (daemon, handshake) ->
                val watcher = scope.launch { daemon.events.collect { onEvent(k, it) } }
                daemons[k] = Running(daemon, stamp, watcher)
                logger.i(LOG_TAG, "Daemon ${descriptor.modulePath}: backend=${handshake.backend} booting=${handshake.booting}")
                // Booting: `bootProgress` meldet `ready`; sonst ist der Renderer schon bereit.
                if (handshake.booting) {
                    _states.value[k] ?: DaemonState.Starting("starting", 0, 0)
                } else {
                    setState(k, DaemonState.Ready(handshake.backend))
                }
            },
            onFailure = { e ->
                logger.e(LOG_TAG, "Daemon-Start fehlgeschlagen: ${e.message}", e)
                setState(k, DaemonState.Failed(e.message ?: e.javaClass.simpleName))
            }
        )
    }

    private fun onEvent(k: String, event: DaemonEvent) {
        when (event) {
            is DaemonEvent.Boot -> when (event.phase) {
                "ready" -> setState(k, DaemonState.Ready(null))
                "failed" -> setState(k, DaemonState.Failed(event.message ?: "boot failed"))
                else -> if (_states.value[k] !is DaemonState.Ready) {
                    setState(k, DaemonState.Starting(event.phase, event.readySlots, event.totalSlots))
                }
            }
            is DaemonEvent.ClasspathDirty -> setState(k, DaemonState.NeedsBootstrap)
            is DaemonEvent.Exited -> scope.launch {
                mutex.withLock { daemons.remove(k) }
                _states.update { m ->
                    val now = m[k]
                    // Nach `classpathDirty` bleibt „Neu vorbereiten“ stehen; ein Absturz beim Start wird gemeldet.
                    val next = when {
                        now is DaemonState.NeedsBootstrap -> now
                        now is DaemonState.Starting && event.code != 0 ->
                            DaemonState.Failed(event.log.takeLast(FAIL_LOG_CHARS).ifBlank { "exit ${event.code}" })
                        else -> DaemonState.Stopped
                    }
                    m + (k to next)
                }
            }
            else -> Unit
        }
        _events.tryEmit(k to event)
    }

    /** Beendet den Daemon des Moduls. */
    suspend fun stop(module: GradlePreviewModule) = stop(key(module))

    private suspend fun stop(k: String) {
        val running = mutex.withLock { daemons.remove(k) } ?: return
        running.watcher.cancel()
        running.daemon.shutdown()
        setState(k, DaemonState.Stopped)
    }

    /** Beendet alle Daemons (z. B. bei Speicherknappheit). */
    fun stopAll() {
        scope.launch { mutex.withLock { daemons.keys.toList() }.forEach { stop(it) } }
    }

    private fun closeLater(running: Running) {
        running.watcher.cancel()
        scope.launch { running.daemon.shutdown() }
    }

    private fun setState(k: String, state: DaemonState): DaemonState {
        _states.update { it + (k to state) }
        return state
    }

    // Linux-JRE: Home/Temp der App und Hosts-Datei (glibc von Termux kennt nur Termux-Pfade, kein resolv.conf).
    private suspend fun glibcProperties(env: Map<String, String>, tmpDir: File): Map<String, String> =
        withContext(Dispatchers.IO) {
            val dir = File(tmpDir, "cf-preview-glibc").apply { mkdirs() }
            val hosts = PreviewGlibc.hostsFileContent()?.let { content -> File(dir, "hosts").apply { writeText(content) } }
            PreviewGlibc.systemProperties(env["HOME"] ?: System.getProperty("user.home").orEmpty(), dir, hosts)
        }

    private fun resolveJava(descriptor: DaemonLaunchDescriptor): String? {
        val candidates = listOfNotNull(
            // Linux-Laufzeit (Prototyp): Nur dort lädt Robolectrics native Bibliothek (glibc).
            PreviewGlibc.java().takeIf { PreviewGlibc.isInstalled() && System.getenv("CODEFORGE_PREVIEW_GLIBC") != "0" },
            descriptor.javaLauncher?.let(::File),
            TermuxEnvironment.environment()["JAVA_HOME"]?.let { File(it, "bin/java") }
        )
        return candidates.firstOrNull { it.canExecute() }?.absolutePath
    }

    companion object {
        private const val LOG_TAG = "PreviewDaemon"
        private const val IDLE_MS = 10 * 60_000L
        private const val IDLE_CHECK_MS = 60_000L
        private const val FAIL_LOG_CHARS = 1_500

        /** Schlüssel eines Moduls (Modulverzeichnis). */
        fun key(module: GradlePreviewModule): String = module.dir.absolutePath
    }
}
