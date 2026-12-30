// Modul: :feature:git
package com.codeforge.feature.git

import com.codeforge.core.domain.model.GitMergeStatus
import com.codeforge.core.domain.model.GitRebaseAction
import com.codeforge.core.domain.model.GitRebaseStep
import com.codeforge.core.domain.model.UnifiedDiffParser
import com.codeforge.core.domain.repository.GitRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Verlauf-Werkzeuge der Git-Seitenleiste: Reflog, Suche, Vergleich, interaktiver Rebase und Patches. */
internal class GitHistoryTools(private val git: GitRepository, private val host: GitToolsHost) {

    /** Verarbeitet [action], wenn sie zu Reflog, Suche oder Vergleich gehört. @return ob verarbeitet. */
    fun handleBrowse(action: GitToolAction): Boolean {
        when (action) {
            GitToolAction.OpenReflog -> openReflog()
            GitToolAction.OpenSearch -> host.updateTool { GitToolState.Search() }
            is GitToolAction.RunSearch -> runSearch(action)
            GitToolAction.OpenCompare -> openCompare()
            is GitToolAction.CompareRefs -> compare(action.base, action.target)
            is GitToolAction.CompareFile -> compareFile(action.path)
            else -> return false
        }
        return true
    }

    /** Verarbeitet [action], wenn sie zum interaktiven Rebase oder zu Patches gehört. @return ob verarbeitet. */
    fun handleRewrite(action: GitToolAction): Boolean {
        when (action) {
            is GitToolAction.OpenInteractiveRebase -> openRebase(action.base, action.label)
            is GitToolAction.RebaseSetAction -> updateRows { rows -> rows.replaceAt(action.index) { it.copy(action = action.action) } }
            is GitToolAction.RebaseSetMessage -> updateRows { rows -> rows.replaceAt(action.index) { it.copy(message = action.message) } }
            is GitToolAction.RebaseMove -> updateRows { rows -> rows.moved(action.index, action.delta) }
            GitToolAction.RebaseStart -> startRebase()
            is GitToolAction.OpenPatch -> openPatch(action.hash)
            GitToolAction.SavePatch -> savePatch()
            GitToolAction.OpenApplyPatch -> host.updateTool { GitToolState.ApplyPatch() }
            is GitToolAction.ApplyPatchText -> host.updateTool { (it as? GitToolState.ApplyPatch)?.copy(text = action.text) ?: it }
            GitToolAction.ApplyPatchConfirm -> applyPatch()
            else -> return false
        }
        return true
    }

    // ---------------------------------------------------------------- Reflog, Suche, Vergleich

    private fun openReflog() {
        host.updateTool { GitToolState.Reflog() }
        host.scope.launch {
            val r = git.reflog(host.repoPath())
            host.updateTool { t ->
                (t as? GitToolState.Reflog)?.copy(entries = r.getOrNull().orEmpty(), isLoading = false, error = r.exceptionOrNull()?.message) ?: t
            }
        }
    }

    private fun runSearch(action: GitToolAction.RunSearch) {
        host.updateTool { GitToolState.Search(action.query, isLoading = true) }
        host.scope.launch {
            val r = git.searchLog(host.repoPath(), action.query)
            host.updateTool { t ->
                (t as? GitToolState.Search)
                    ?.takeIf { it.query == action.query }
                    ?.copy(results = r.getOrNull().orEmpty(), isLoading = false, error = r.exceptionOrNull()?.message)
                    ?: t
            }
        }
    }

    private fun openCompare() {
        host.updateTool { GitToolState.Compare() }
        host.scope.launch {
            val path = host.repoPath()
            val branches = git.branches(path).getOrNull().orEmpty()
            val refs = branches.map { it.name } + git.tags(path).getOrNull().orEmpty().map { it.name }
            val current = branches.firstOrNull { it.isCurrent }?.name ?: refs.firstOrNull().orEmpty()
            val other = branches.firstOrNull { !it.isCurrent && !it.isRemote }?.name
                ?: branches.firstOrNull { it.isRemote }?.name ?: current
            host.updateTool { t -> (t as? GitToolState.Compare)?.copy(refs = refs, isLoading = false) ?: t }
            if (refs.isNotEmpty()) compare(current, other)
        }
    }

    private fun compare(base: String, target: String) {
        host.updateTool { t -> (t as? GitToolState.Compare)?.copy(base = base, target = target, result = null, fileDiff = null, error = null) ?: t }
        host.scope.launch {
            val r = git.compare(host.repoPath(), base, target)
            host.updateTool { t ->
                (t as? GitToolState.Compare)
                    ?.takeIf { it.base == base && it.target == target }
                    ?.copy(result = r.getOrNull(), error = r.exceptionOrNull()?.message)
                    ?: t
            }
        }
    }

    private fun compareFile(path: String?) {
        val c = host.tool() as? GitToolState.Compare ?: return
        if (path == null) {
            host.updateTool { c.copy(fileDiff = null) }
            return
        }
        host.updateTool { c.copy(fileDiff = DiffViewState(path, staged = false, commit = c.target)) }
        host.scope.launch {
            val r = git.compareDiff(host.repoPath(), c.base, c.target, path)
            val files = r.getOrNull()?.let { withContext(Dispatchers.Default) { UnifiedDiffParser.parse(it) } }.orEmpty()
            host.updateTool { t ->
                (t as? GitToolState.Compare)?.let { cur ->
                    cur.fileDiff?.takeIf { it.path == path }?.let { d ->
                        cur.copy(fileDiff = d.copy(isLoading = false, files = files, error = r.exceptionOrNull()?.message))
                    }
                } ?: t
            }
        }
    }

    // ---------------------------------------------------------------- Interaktiver Rebase

    private fun updateRows(transform: (List<RebaseRow>) -> List<RebaseRow>) =
        host.updateTool { (it as? GitToolState.InteractiveRebase)?.let { r -> r.copy(rows = transform(r.rows)) } ?: it }

    private fun openRebase(base: String, label: String) {
        host.updateTool { GitToolState.InteractiveRebase(base = base, baseLabel = label) }
        host.scope.launch {
            val r = git.rebasePlan(host.repoPath(), base)
            host.updateTool { t ->
                (t as? GitToolState.InteractiveRebase)?.copy(
                    rows = r.getOrNull().orEmpty().map { RebaseRow(it) },
                    isLoading = false,
                    error = r.exceptionOrNull()?.message,
                ) ?: t
            }
        }
    }

    private fun startRebase() {
        val r = host.tool() as? GitToolState.InteractiveRebase ?: return
        val steps = r.rows.map { GitRebaseStep(it.commit.hash, it.action, it.message) }
        host.runOp(Res.string(R.string.git_rebase_starten), touchesFiles = true) {
            git.interactiveRebase(host.repoPath(), r.base, steps).onSuccess { result ->
                host.updateTool { null }
                host.snack(
                    if (result.status == GitMergeStatus.CONFLICTING) {
                        Res.string(R.string.git_rebase_angehalten_konflikt_loesen_vorm, result.conflicts.size)
                    } else {
                        Res.string(R.string.git_abgeschlossen, "Rebase")
                    }
                )
            }
        }
    }

    // ---------------------------------------------------------------- Patches

    private fun openPatch(hash: String) {
        host.updateTool { GitToolState.PatchView(hash = hash) }
        host.scope.launch {
            val r = git.formatPatch(host.repoPath(), listOf(hash))
            host.updateTool { t ->
                (t as? GitToolState.PatchView)?.copy(text = r.getOrNull().orEmpty(), isLoading = false, error = r.exceptionOrNull()?.message) ?: t
            }
        }
    }

    private fun savePatch() {
        val p = host.tool() as? GitToolState.PatchView ?: return
        host.runOp(Res.string(R.string.git_patch_speichern), touchesFiles = true) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(host.repoPath(), "patches").apply { mkdirs() }
                    val subject = p.text.lineSequence()
                        .firstOrNull { it.startsWith("Subject:") }
                        ?.substringAfter("] ")
                        ?.lowercase()
                        ?.replace(Regex("[^a-z0-9]+"), "-")
                        ?.trim('-')
                        ?.take(SLUG_LENGTH)
                        ?.ifEmpty { null }
                        ?: p.hash.take(SHORT_HASH)
                    val file = File(dir, "${p.hash.take(SHORT_HASH)}-$subject.patch")
                    file.writeText(p.text)
                    file.relativeTo(File(host.repoPath())).path
                }
            }.onSuccess { host.snack(Res.string(R.string.git_patch_gespeichert, it)) }
        }
    }

    private fun applyPatch() {
        val a = host.tool() as? GitToolState.ApplyPatch ?: return
        host.runOp(Res.string(R.string.git_patch_anwenden), touchesFiles = true) {
            val text = withContext(Dispatchers.IO) {
                val trimmed = a.text.trim()
                val asFile = File(host.repoPath(), trimmed).takeIf { !trimmed.contains('\n') && it.isFile }
                asFile?.readText() ?: a.text
            }
            git.applyPatch(host.repoPath(), text).onSuccess { result ->
                host.updateTool { null }
                host.snack(Res.string(R.string.git_patch_angewendet, result.updated.size + result.added.size + result.deleted.size))
            }
        }
    }

    private companion object {
        const val SLUG_LENGTH = 50
        const val SHORT_HASH = 7
    }
}

private fun <T> List<T>.replaceAt(index: Int, transform: (T) -> T): List<T> =
    mapIndexed { i, v -> if (i == index) transform(v) else v }

private fun <T> List<T>.moved(index: Int, delta: Int): List<T> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    return toMutableList().apply { add(target, removeAt(index)) }
}

/** Kurzbezeichnung der Rebase-Aktion (wie in `git rebase -i`). */
internal val GitRebaseAction.labelRes: Int
    get() = when (this) {
        GitRebaseAction.PICK -> R.string.git_rebase_action_pick
        GitRebaseAction.REWORD -> R.string.git_rebase_action_reword
        GitRebaseAction.EDIT -> R.string.git_rebase_action_edit
        GitRebaseAction.SQUASH -> R.string.git_rebase_action_squash
        GitRebaseAction.FIXUP -> R.string.git_rebase_action_fixup
        GitRebaseAction.DROP -> R.string.git_rebase_action_drop
    }
