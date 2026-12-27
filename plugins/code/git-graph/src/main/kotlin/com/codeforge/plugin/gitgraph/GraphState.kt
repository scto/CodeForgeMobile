// Plugin: Git Graph – Zustand, Laden des Graphen, Details und Aktionen.
package com.codeforge.plugin.gitgraph

import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Zustand des Graphen. */
data class GraphUi(
    val root: String? = null,
    val rows: List<GraphRow> = emptyList(),
    val allBranches: Boolean = true,
    val loading: Boolean = false,
    val error: String? = null,
    val selected: Commit? = null,
    val details: String? = null,
    val log: String? = null,
)

/** Aktionen auf einem Commit. */
enum class CommitAction(val label: String, val destructive: Boolean) {
    CHECKOUT("Auschecken (detached HEAD)", false),
    BRANCH("Branch hier erstellen …", false),
    TAG("Tag hier erstellen …", false),
    CHERRY_PICK("Cherry-Pick", false),
    REVERT("Revert-Commit erstellen", false),
    RESET_SOFT("Reset --soft hierher", true),
    RESET_MIXED("Reset --mixed hierher", true),
    RESET_HARD("Reset --hard hierher (Änderungen weg)", true),
}

class GraphState(private val scope: CoroutineScope, private val context: PluginContext, private val ide: IdeApi) {
    private val shell = Shell(context)
    private val _ui = MutableStateFlow(GraphUi())
    val ui: StateFlow<GraphUi> = _ui.asStateFlow()
    private var job: Job? = null

    /** Lädt den Graphen (höchstens [limit] Commits). */
    fun load(root: String? = ide.files.projectRoot(), limit: Int = DEFAULT_LIMIT) {
        job?.cancel()
        if (root == null || !File(root, ".git").exists()) {
            _ui.value = GraphUi(root = root, error = if (root == null) null else "Kein Git-Repository")
            return
        }
        _ui.update { it.copy(root = root, loading = true, error = null) }
        val all = if (_ui.value.allBranches) "--all " else ""
        job = scope.launch {
            val r = shell.run("git log $all--date-order -n $limit --pretty=format:${GitGraph.FORMAT}", root)
            _ui.update {
                if (r.ok) {
                    it.copy(rows = GitGraph.layout(GitGraph.parse(r.out)), loading = false)
                } else {
                    it.copy(loading = false, error = r.err.ifBlank { "git log fehlgeschlagen" })
                }
            }
        }
    }

    fun toggleAll() {
        _ui.update { it.copy(allBranches = !it.allBranches) }
        load(_ui.value.root)
    }

    /** Wählt einen Commit und lädt geänderte Dateien. */
    fun select(commit: Commit) {
        val root = _ui.value.root ?: return
        _ui.update { it.copy(selected = commit, details = null, log = null) }
        scope.launch {
            val r = shell.run("git show --stat --format=%B%n%an%x20%x3c%ae%x3e%n%ad ${commit.hash}", root)
            _ui.update { if (it.selected == commit) it.copy(details = if (r.ok) r.out else r.err) else it }
        }
    }

    /** Führt [action] auf dem gewählten Commit aus; [name] für Branch/Tag. */
    fun run(action: CommitAction, name: String? = null) {
        val root = _ui.value.root ?: return
        val c = _ui.value.selected ?: return
        scope.launch {
            if (action.destructive && !context.feedback().confirm(action.label, "Commit ${c.short} – ${c.subject}", "Ausführen")) {
                return@launch
            }
            val script = command(action, c.hash, name) ?: return@launch
            val r = shell.run(script, root, LONG_TIMEOUT_MS)
            _ui.update { it.copy(log = "$ $script\n" + (r.out + r.err).trim().ifEmpty { if (r.ok) "OK" else "Fehler ${r.exit}" }) }
            load(root)
        }
    }

    private fun command(action: CommitAction, hash: String, name: String?): String? = when (action) {
        CommitAction.CHECKOUT -> "git checkout $hash"
        CommitAction.BRANCH -> name?.takeIf(GitRefs::validName)?.let { "git branch ${Shell.quote(it)} $hash" }
        CommitAction.TAG -> name?.takeIf(GitRefs::validName)?.let { "git tag ${Shell.quote(it)} $hash" }
        CommitAction.CHERRY_PICK -> "git cherry-pick $hash"
        CommitAction.REVERT -> "git revert --no-edit $hash"
        CommitAction.RESET_SOFT -> "git reset --soft $hash"
        CommitAction.RESET_MIXED -> "git reset --mixed $hash"
        CommitAction.RESET_HARD -> "git reset --hard $hash"
    }

    private companion object {
        const val DEFAULT_LIMIT = 500
        const val LONG_TIMEOUT_MS = 120_000L
    }
}

/** Prüfung von Branch- und Tag-Namen (vereinfacht nach `git check-ref-format`). */
object GitRefs {
    private val BAD = Regex("""(^[-/.])|(\.\.)|([\s~^:?*\[\\])|(@\{)|([/.]$)|(\.lock$)""")

    fun validName(name: String): Boolean = name.isNotBlank() && !BAD.containsMatchIn(name)
}
