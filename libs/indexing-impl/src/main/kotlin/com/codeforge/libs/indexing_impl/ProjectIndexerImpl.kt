/**
 * Modul: :libs:indexing-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_impl

import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.navigation.FileSyncBridge
import com.codeforge.libs.indexing_api.IndexChange
import com.codeforge.libs.indexing_api.ProjectIndex
import com.codeforge.libs.indexing_api.ProjectIndexer
import java.io.Closeable
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Standard-Indexer: baut den Index einmal vollständig, cacht ihn je Projektwurzel und hält ihn danach
 * inkrementell aktuell. Änderungen kommen aus zwei Quellen:
 *  - Dateisystem-Beobachter ([ProjectWatcherFactory], inotify) – auch Terminal und andere Apps,
 *  - [FileSyncBridge] – Editor-Speichern, Git (Ordner), Agent, Plugins, Abhängigkeits-Updates.
 * Meldungen werden kurz gesammelt ([batchDelayMillis]) und dann nur für die betroffenen Pfade übernommen.
 */
@Singleton
class ProjectIndexerImpl internal constructor(
    private val ioDispatcher: CoroutineDispatcher,
    private val watcherFactory: ProjectWatcherFactory?,
    fileSync: FileSyncBridge?,
    private val scope: CoroutineScope,
    private val batchDelayMillis: Long = BATCH_DELAY_MS,
) : ProjectIndexer {

    /** Für die App: mit Dateisystem-Beobachter und App-Meldungen. */
    @Inject constructor(fileSync: FileSyncBridge) :
        this(Dispatchers.IO, InotifyProjectWatcher.FACTORY, fileSync, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    /** Ohne Beobachtung (Tests, Werkzeuge): Cache gilt bis [invalidate] oder `forceRefresh`. */
    constructor() : this(Dispatchers.IO, null, null, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    private class Watch(val handle: Closeable?, val pending: Channel<String>, val job: Job)

    private val states = ConcurrentHashMap<String, MutableStateFlow<ProjectIndex?>>()
    private val changeFlow = MutableSharedFlow<IndexChange>(extraBufferCapacity = CHANGE_BUFFER)
    private val mutex = Mutex()

    // Zugriffsreihenfolge = LRU: das zuletzt benutzte Projekt steht hinten.
    private val watched = LinkedHashMap<String, Watch>(MAX_WATCHED_PROJECTS, LOAD_FACTOR, true)
    private val watchingEnabled = watcherFactory != null || fileSync != null

    init {
        if (fileSync != null) {
            scope.launch {
                merge(
                    fileSync.externalChanges,
                    fileSync.savedFiles.map { setOf(it) },
                    fileSync.directoryChanges.map { setOf(it) },
                ).collect { paths -> paths.forEach(::route) }
            }
        }
    }

    override fun observe(rootPath: String): Flow<ProjectIndex?> = stateFor(rootPath).asStateFlow()

    override fun cached(rootPath: String): ProjectIndex? = stateFor(rootPath).value

    override fun cachedIndexes(): List<ProjectIndex> = states.values.mapNotNull { it.value }

    override fun changes(rootPath: String): Flow<IndexChange> {
        val key = key(rootPath)
        return changeFlow.filter { it.rootPath == key }
    }

    override suspend fun index(rootPath: String, forceRefresh: Boolean): Result<ProjectIndex> {
        val key = key(rootPath)
        val state = stateFor(key)
        fresh(key, state, forceRefresh)?.let { return Result.success(it) }
        return mutex.withLock {
            fresh(key, state, forceRefresh)?.let { return@withLock Result.success(it) }
            // Beobachter vor dem Scan starten: was sich währenddessen ändert, wird danach nachgezogen.
            startWatching(key)
            // Sichtbar für die Fortschrittsleiste der App: Projektname, aktuelle Datei, Prozent.
            val progressId = IdeProgressRegistry.begin(IdeProgressKind.INDEXING, File(key).name)
            try {
                runCatching {
                    withContext(ioDispatcher) {
                        ProjectIndexBuilder.build(key) { file, percent -> IdeProgressRegistry.update(progressId, file, percent) }
                    }
                }.onSuccess { state.value = it }
            } finally {
                IdeProgressRegistry.end(progressId)
            }
        }
    }

    override suspend fun update(rootPath: String, changedPaths: Collection<String>): ProjectIndex? {
        val key = key(rootPath)
        return mutex.withLock {
            val current = stateFor(key).value ?: return@withLock null
            val result = withContext(ioDispatcher) { IncrementalIndexUpdate.apply(current, changedPaths) }
            if (!result.change.isEmpty) {
                stateFor(key).value = result.index
                changeFlow.emit(result.change)
            }
            result.index
        }
    }

    override fun invalidate(rootPath: String) {
        val key = key(rootPath)
        stateFor(key).value = null
        stopWatching(key)
    }

    // Cache nur verwenden, wenn er aktuell gehalten wird (beobachtet) oder ohne Beobachtung gearbeitet wird.
    private fun fresh(key: String, state: MutableStateFlow<ProjectIndex?>, forceRefresh: Boolean): ProjectIndex? {
        if (forceRefresh) return null
        val cached = state.value ?: return null
        val trusted = !watchingEnabled || synchronized(watched) { watched[key] != null }
        return cached.takeIf { trusted }
    }

    private fun route(path: String) {
        val normalized = File(path).absoluteFile.normalize().path
        val targets = synchronized(watched) {
            watched.entries.mapNotNull { (root, watch) ->
                when {
                    normalized == root || normalized.startsWith(root + File.separator) -> watch to normalized
                    // Ein Elternordner des Projekts hat sich geändert (z. B. Git im übergeordneten Repo).
                    root.startsWith(normalized + File.separator) -> watch to root
                    else -> null
                }
            }
        }
        targets.forEach { (watch, path) -> watch.pending.trySend(path) }
    }

    private fun startWatching(key: String) {
        if (!watchingEnabled) return
        val evicted = synchronized(watched) {
            if (watched[key] != null) return
            val pending = Channel<String>(Channel.UNLIMITED)
            val handle = watcherFactory?.let { factory ->
                runCatching { factory.watch(File(key)) { changed -> pending.trySend(changed) } }.getOrNull()
            }
            watched[key] = Watch(handle, pending, scope.launch { drain(key, pending) })
            if (watched.size > MAX_WATCHED_PROJECTS) {
                val oldest = watched.keys.first()
                watched.remove(oldest)?.let { oldest to it }
            } else {
                null
            }
        }
        evicted?.let { (root, watch) -> close(watch); states[root]?.value = null }
    }

    private suspend fun drain(key: String, pending: Channel<String>) {
        for (first in pending) {
            val batch = linkedSetOf(first)
            delay(batchDelayMillis)
            while (true) batch += pending.tryReceive().getOrNull() ?: break
            runCatching { update(key, batch) }
        }
    }

    private fun stopWatching(key: String) {
        synchronized(watched) { watched.remove(key) }?.let(::close)
    }

    private fun close(watch: Watch) {
        runCatching { watch.handle?.close() }
        watch.pending.close()
        watch.job.cancel()
    }

    private fun stateFor(rootPath: String): MutableStateFlow<ProjectIndex?> =
        states.getOrPut(key(rootPath)) { MutableStateFlow(null) }

    private fun key(rootPath: String): String = File(rootPath).absoluteFile.normalize().path

    private companion object {
        const val BATCH_DELAY_MS = 300L
        const val MAX_WATCHED_PROJECTS = 2
        const val CHANGE_BUFFER = 64
        const val LOAD_FACTOR = 0.75f
    }
}
