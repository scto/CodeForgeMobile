// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.compose.runtime.Immutable
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Laufendes oder beendetes Löschen eines Projekts; [deleted] = bereits gelöschte Einträge. */
@Immutable
data class ProjectDeletion(val id: Long, val name: String, val deleted: Int = 0, val done: Boolean = false, val failed: Boolean = false)

/**
 * Löscht Projekte im Hintergrund, unabhängig vom Bildschirm: Der Ordner wird zuerst in `.cfm/trash` verschoben
 * (sofort, gleiches Dateisystem) und verschwindet damit aus der Liste; danach löschen mehrere Threads parallel –
 * auf dem gemeinsamen Speicher (FUSE) kostet jeder Eintrag einen eigenen Aufruf, parallel geht das deutlich schneller.
 */
object ProjectTrash {
    private const val TRASH_DIR = ".cfm/trash"
    private const val PARALLELISM = 4
    private const val PROGRESS_INTERVAL_MS = 150L
    private const val KEEP_DONE_MS = 4_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val workers = Dispatchers.IO.limitedParallelism(PARALLELISM)
    private val _deletions = MutableStateFlow<List<ProjectDeletion>>(emptyList())
    private val ids = AtomicInteger()

    /** Laufende und gerade beendete Löschvorgänge. */
    val deletions: StateFlow<List<ProjectDeletion>> = _deletions.asStateFlow()

    /**
     * Startet das Löschen von [project] (nur innerhalb von [root]). Liefert `false`, wenn der Ordner nicht im
     * Projektstamm liegt. Blockiert nur für das Verschieben – Aufruf trotzdem nicht auf dem Main-Thread.
     */
    fun delete(root: File, project: File): Boolean {
        if (!ProjectDiscovery.isInsideRoot(root, project)) return false
        val target = moveToTrash(root, project) ?: project
        val job = ProjectDeletion(ids.incrementAndGet().toLong(), project.name)
        _deletions.update { it + job }
        scope.launch { run(job, target) }
        return true
    }

    /** Reste früherer Läufe (App beendet während des Löschens) still im Hintergrund entfernen. */
    fun purgeLeftovers(root: File) {
        val trash = File(root, TRASH_DIR)
        val leftovers = trash.listFiles().orEmpty()
        if (leftovers.isEmpty() || _deletions.value.any { !it.done }) return
        scope.launch { leftovers.forEach { deleteTree(it, AtomicInteger()) } }
    }

    // Umbenennen in den Papierkorb; null, wenn das Dateisystem es nicht erlaubt.
    private fun moveToTrash(root: File, project: File): File? {
        val trash = File(root, TRASH_DIR).apply { mkdirs() }
        val target = File(trash, "${project.name}-${System.currentTimeMillis()}")
        return target.takeIf { project.renameTo(it) }
    }

    private suspend fun run(job: ProjectDeletion, dir: File) {
        val counter = AtomicInteger()
        val ticker = scope.launch {
            while (isActive) {
                publish(job.id) { it.copy(deleted = counter.get()) }
                delay(PROGRESS_INTERVAL_MS)
            }
        }
        withContext(workers) {
            val children = dir.listFiles().orEmpty()
            children.map { child -> launch { deleteTree(child, counter) } }
        }
        runCatching { Files.deleteIfExists(dir.toPath()) }
        ticker.cancel()
        val failed = dir.exists()
        publish(job.id) { it.copy(deleted = counter.get(), done = true, failed = failed) }
        delay(KEEP_DONE_MS)
        _deletions.update { list -> list.filterNot { it.id == job.id } }
    }

    private fun publish(id: Long, change: (ProjectDeletion) -> ProjectDeletion) =
        _deletions.update { list -> list.map { if (it.id == id) change(it) else it } }

    // Verweise selbst löschen (nie ihr Ziel), Ordner von unten nach oben; Fehler einzelner Einträge überspringen.
    private fun deleteTree(file: File, counter: AtomicInteger) {
        val path = file.toPath()
        val isLink = runCatching { Files.isSymbolicLink(path) }.getOrDefault(false)
        if (!isLink && file.isDirectory) file.listFiles()?.forEach { deleteTree(it, counter) }
        if (runCatching { Files.deleteIfExists(path) }.getOrDefault(false)) counter.incrementAndGet()
    }
}
