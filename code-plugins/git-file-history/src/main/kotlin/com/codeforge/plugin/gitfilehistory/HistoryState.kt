package com.codeforge.plugin.gitfilehistory

import androidx.compose.runtime.Immutable
import com.codeforge.libs.plugin_api.PluginContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.File

/** Zustand der Seitenleiste „Dateiverlauf“. */
@Immutable
data class HistoryUi(
    val file: String? = null,
    val commits: List<Commit> = emptyList(),
    val expanded: String? = null,
    val compareWorking: Boolean = false,
    val diff: List<DiffLine> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
)

/** Führt die Git-Befehle aus und hält den Verlauf der aktiven Datei. */
class HistoryState(private val scope: CoroutineScope, private val context: PluginContext) {
    private val _ui = MutableStateFlow(HistoryUi())
    val ui: StateFlow<HistoryUi> = _ui.asStateFlow()

    fun load(path: String?) {
        val file = path?.let(::File)?.takeIf { it.isFile } ?: run {
            _ui.value = HistoryUi(message = "Keine Datei geöffnet")
            return
        }
        _ui.value = HistoryUi(file = file.path, loading = true)
        scope.launch {
            val max = context.settings().getString("max").toIntOrNull()?.coerceIn(MIN_COMMITS, MAX_COMMITS) ?: DEFAULT_COMMITS
            val (code, out) = run(History.logCommand(file.name, max), file.parentFile!!)
            val commits = if (code == 0) History.parseLog(out) else emptyList()
            _ui.update {
                it.copy(
                    commits = commits,
                    loading = false,
                    message = when {
                        code != 0 -> "Kein Git-Repository oder git fehlt"
                        commits.isEmpty() -> "Noch nicht committet"
                        else -> null
                    },
                )
            }
        }
    }

    fun toggle(commit: Commit, working: Boolean) {
        val ui = _ui.value
        if (ui.expanded == commit.hash && ui.compareWorking == working) {
            _ui.update { it.copy(expanded = null, diff = emptyList()) }
            return
        }
        val file = ui.file?.let(::File) ?: return
        _ui.update { it.copy(expanded = commit.hash, compareWorking = working, diff = emptyList(), loading = true) }
        scope.launch {
            val cmd = if (working) History.diffWorkingCommand(commit, file.name) else History.showCommand(commit)
            val (_, out) = run(cmd, repoRoot(file) ?: file.parentFile!!)
            _ui.update { it.copy(diff = History.parseDiff(out).take(MAX_DIFF_LINES), loading = false) }
        }
    }

    fun restore(commit: Commit) {
        val file = _ui.value.file?.let(::File) ?: return
        scope.launch {
            val ok = context.feedback().confirm(
                "Version wiederherstellen?",
                "${file.name} wird auf den Stand von ${commit.short} („${commit.subject}“) gesetzt. Ungespeicherte Änderungen im Editor bleiben dort, bis die Datei neu geladen wird.",
                "Wiederherstellen",
            )
            if (!ok) return@launch
            val (code, out) = run(History.restoreCommand(commit, file.path), repoRoot(file) ?: file.parentFile!!)
            _ui.update { it.copy(message = if (code == 0) "${file.name} auf ${commit.short} gesetzt" else "Fehlgeschlagen: ${out.take(MAX_MESSAGE)}") }
        }
    }

    private suspend fun repoRoot(file: File): File? {
        val (code, out) = run("git rev-parse --show-toplevel", file.parentFile!!)
        return out.trim().takeIf { code == 0 && it.isNotEmpty() }?.let(::File)
    }

    private suspend fun run(script: String, dir: File): Pair<Int, String> = runInterruptible(Dispatchers.IO) {
        runCatching {
            val spec = context.hostServices.buildShellCommand("$script 2>&1", dir.absolutePath)
            val p = ProcessBuilder(spec.command).directory(File(spec.workingDirectory))
                .also { it.environment().putAll(spec.processEnv) }
                .start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor() to out
        }.getOrElse { -1 to (it.message ?: "") }
    }

    private companion object {
        const val DEFAULT_COMMITS = 100
        const val MIN_COMMITS = 10
        const val MAX_COMMITS = 1_000
        const val MAX_DIFF_LINES = 2_000
        const val MAX_MESSAGE = 200
    }
}
