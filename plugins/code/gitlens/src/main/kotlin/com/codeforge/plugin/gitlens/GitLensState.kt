// Plugin: GitLens – Zustand der Seitenleiste und Zwischenspeicher für Blame und Änderungen
package com.codeforge.plugin.gitlens

import androidx.compose.runtime.Immutable
import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Reiter der Seitenleiste. */
enum class LensTab { LINE, LINE_HISTORY, FILE_HISTORY }

/** Zustand der Seitenleiste „GitLens“. */
@Immutable
data class LensUi(
    val file: String? = null,
    val line: Int = 0,
    val blame: LineBlame? = null,
    val message: String = "",
    val tab: LensTab = LensTab.LINE,
    val lineHistory: List<Commit> = emptyList(),
    val fileHistory: List<Commit> = emptyList(),
    val historyFor: String? = null,
    val expanded: String? = null,
    val compareWorking: Boolean = false,
    val diff: List<DiffLine> = emptyList(),
    val loading: Boolean = false,
    val notice: String? = null,
)

/** Hält Blame der Cursorzeile, Verläufe und den aufgeklappten Diff. */
class GitLensState(private val scope: CoroutineScope, private val context: PluginContext, private val shell: GitShell) {
    private val _ui = MutableStateFlow(LensUi())
    private val blameCache = Lru<String, LineBlame?>(BLAME_CACHE)
    private val messageCache = Lru<String, String>(MESSAGE_CACHE)
    private val userCache = Lru<String, String>(USER_CACHE)

    /** Zustand für die Oberfläche. */
    val ui: StateFlow<LensUi> = _ui.asStateFlow()

    /** Blame von [line] (0-basiert) in [path] für den Editor-Inhalt [text]; aktualisiert die Seitenleiste. */
    suspend fun blame(path: String, line: Int, text: String): LineBlame? {
        val file = File(path)
        val dir = file.parentFile?.takeIf { it.isDirectory } ?: return null
        val key = "$path:$line:${text.hashCode()}"
        val blame = blameCache.getOrPut(key) {
            val r = shell.run(GitLens.blameCommand(file.name, line + 1), dir, text, BLAME_TIMEOUT_MS)
            if (r.ok) GitLens.parseBlame(r.out) else null
        }
        val previous = _ui.value
        if (previous.file != path || previous.line != line || previous.blame != blame) {
            _ui.update {
                val sameFile = it.file == path
                it.copy(
                    file = path,
                    line = line,
                    blame = blame,
                    message = blame?.takeIf { b -> b.hash == it.blame?.hash }?.let { _ -> it.message }.orEmpty(),
                    lineHistory = if (sameFile && it.line == line) it.lineHistory else emptyList(),
                    fileHistory = if (sameFile) it.fileHistory else emptyList(),
                    historyFor = if (sameFile) it.historyFor else null,
                )
            }
            if (blame != null && !blame.uncommitted) scope.launch { loadMessage(blame, dir) }
        }
        return blame
    }

    /** Volle Commit-Nachricht (für Hover und Seitenleiste). */
    suspend fun message(blame: LineBlame, dir: File): String = messageCache.getOrPut(blame.hash) {
        val r = shell.run(GitLens.detailsCommand(blame.hash), dir)
        if (r.ok) r.out.lines().drop(DETAIL_HEADER_LINES).joinToString("\n").trim() else blame.summary
    }

    /** Eigener Git-Name im Repository von [dir] (für „Du“). */
    suspend fun me(dir: File): String = userCache.getOrPut(dir.path) {
        shell.run("git config user.name", dir).takeIf { it.ok }?.out?.trim().orEmpty()
    }

    /** Wechselt den Reiter und lädt den Verlauf bei Bedarf. */
    fun select(tab: LensTab) {
        _ui.update { it.copy(tab = tab, expanded = null, diff = emptyList()) }
        when (tab) {
            LensTab.LINE_HISTORY -> loadLineHistory()
            LensTab.FILE_HISTORY -> loadFileHistory()
            LensTab.LINE -> Unit
        }
    }

    /** Lädt den Verlauf der Cursorzeile neu. */
    fun loadLineHistory() {
        val ui = _ui.value
        val file = ui.file?.let(::File)?.takeIf { it.isFile } ?: return
        _ui.update { it.copy(loading = true, notice = null) }
        scope.launch {
            val r = shell.run(GitLens.lineHistoryCommand(file.name, ui.line + 1, max()), file.parentFile!!)
            val commits = if (r.ok) GitLens.parseLog(r.out) else emptyList()
            _ui.update { it.copy(lineHistory = commits, loading = false, notice = notice(r, commits)) }
        }
    }

    /** Lädt den Verlauf der aktiven Datei neu. */
    fun loadFileHistory() {
        val file = _ui.value.file?.let(::File)?.takeIf { it.isFile } ?: return
        _ui.update { it.copy(loading = true, notice = null) }
        scope.launch {
            val r = shell.run(GitLens.fileHistoryCommand(file.name, max()), file.parentFile!!)
            val commits = if (r.ok) GitLens.parseLog(r.out) else emptyList()
            _ui.update { it.copy(fileHistory = commits, historyFor = file.path, loading = false, notice = notice(r, commits)) }
        }
    }

    /** Klappt den Diff von [hash] auf oder zu; [working] vergleicht mit dem aktuellen Stand. */
    fun toggle(hash: String, path: String, working: Boolean) {
        val ui = _ui.value
        if (ui.expanded == hash && ui.compareWorking == working) {
            _ui.update { it.copy(expanded = null, diff = emptyList()) }
            return
        }
        val file = ui.file?.let(::File) ?: return
        _ui.update { it.copy(expanded = hash, compareWorking = working, diff = emptyList(), loading = true) }
        scope.launch {
            val dir = repoRoot(file) ?: file.parentFile!!
            val script = if (working) GitLens.compareWorkingCommand(hash, file.path) else GitLens.showCommand(hash, path)
            val r = shell.run(script, dir)
            _ui.update { it.copy(diff = GitLens.parseDiff(r.out).take(MAX_DIFF_LINES), loading = false) }
        }
    }

    /** Neuer Commit: Zwischenspeicher leeren, Verläufe neu laden. */
    fun invalidate() {
        blameCache.clear()
        _ui.update { it.copy(lineHistory = emptyList(), fileHistory = emptyList(), historyFor = null) }
        select(_ui.value.tab)
    }

    /** Aktive Datei gewechselt. */
    fun fileActivated(path: String?) {
        if (path == _ui.value.file) return
        _ui.update { LensUi(file = path, tab = it.tab) }
    }

    /** Alles vergessen (Plugin entladen). */
    fun clear() {
        blameCache.clear()
        messageCache.clear()
        userCache.clear()
    }

    private suspend fun loadMessage(blame: LineBlame, dir: File) {
        val message = message(blame, dir)
        _ui.update { if (it.blame?.hash == blame.hash) it.copy(message = message) else it }
    }

    private suspend fun repoRoot(file: File): File? {
        val r = shell.run("git rev-parse --show-toplevel", file.parentFile!!)
        return r.out.trim().takeIf { r.ok && it.isNotEmpty() }?.let(::File)
    }

    private fun max(): Int =
        context.settings().getString("maxCommits").toIntOrNull()?.coerceIn(MIN_COMMITS, MAX_COMMITS) ?: DEFAULT_COMMITS

    private companion object {
        const val BLAME_CACHE = 256
        const val MESSAGE_CACHE = 128
        const val USER_CACHE = 16
        const val BLAME_TIMEOUT_MS = 2_000L
        const val DETAIL_HEADER_LINES = 3
        const val DEFAULT_COMMITS = 100
        const val MIN_COMMITS = 10
        const val MAX_COMMITS = 1_000
        const val MAX_DIFF_LINES = 2_000
    }
}

// Hinweistext zum Verlauf.
private fun notice(r: ShellResult, commits: List<Commit>): String? = when {
    !r.ok -> "Kein Git-Repository, Datei nicht versioniert oder git fehlt"
    commits.isEmpty() -> "Noch nicht committet"
    else -> null
}

/** Kleiner LRU-Zwischenspeicher (thread-sicher); [compute] läuft außerhalb der Sperre. */
class Lru<K, V>(private val size: Int) {
    private val map = object : LinkedHashMap<K, V>(size, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?) = this.size > this@Lru.size
    }

    /** Wert zu [key] oder neu berechnet. */
    suspend fun getOrPut(key: K, compute: suspend () -> V): V {
        synchronized(map) { if (map.containsKey(key)) {
            @Suppress("UNCHECKED_CAST")
            return map[key] as V
        } }
        val value = compute()
        synchronized(map) { map[key] = value }
        return value
    }

    /** Leert den Speicher. */
    fun clear() = synchronized(map) { map.clear() }

    private companion object {
        const val LOAD_FACTOR = 0.75f
    }
}
