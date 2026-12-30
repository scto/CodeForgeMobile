// Modul: :feature:git
package com.codeforge.feature.git

import com.codeforge.core.domain.repository.GitRepository
import com.codeforge.core.domain.repository.GitSshKeyRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Was der [GitToolsController] vom ViewModel braucht. */
internal interface GitToolsHost {
    /** Coroutine-Bereich des ViewModels. */
    val scope: CoroutineScope

    /** Aktuelles Repository. */
    fun repoPath(): String

    /** Aktueller Werkzeug-Zustand. */
    fun tool(): GitToolState?

    /** Setzt den Werkzeug-Zustand ([transform] erhält den aktuellen). */
    fun updateTool(transform: (GitToolState?) -> GitToolState?)

    /** Führt eine Git-Operation mit Busy-Anzeige, Fehlermeldung und Neuladen aus (siehe GitViewModel.op). */
    fun runOp(label: String, success: String? = null, touchesFiles: Boolean = false, block: suspend () -> Result<*>)

    /** Zeigt eine Meldung. */
    suspend fun snack(message: String)
}

/** Logik der Git-Werkzeuge; hält das [GitViewModel] schlank. */
internal class GitToolsController(
    private val git: GitRepository,
    private val host: GitToolsHost,
    private val sshKeys: GitSshKeyRepository? = null,
    private val identityEmail: suspend () -> String = { "" },
) {

    private val history = GitHistoryTools(git, host)
    private val repoTools = GitRepoToolsController(git, host)

    /** Verarbeitet eine Werkzeug-Aktion. */
    fun handle(action: GitToolAction) {
        if (history.handleBrowse(action) || history.handleRewrite(action) || repoTools.handle(action)) return
        when (action) {
            GitToolAction.Close -> host.updateTool { null }
            GitToolAction.OpenClean -> loadClean(GitToolState.Clean())
            is GitToolAction.CleanOptions -> (host.tool() as? GitToolState.Clean)?.let {
                loadClean(it.copy(directories = action.directories, ignored = action.ignored, isLoading = true))
            }
            is GitToolAction.CleanToggle -> updateClean { c ->
                c.copy(selected = if (action.path in c.selected) c.selected - action.path else c.selected + action.path)
            }
            is GitToolAction.CleanSelectAll -> updateClean { c -> c.copy(selected = if (action.all) c.entries.toSet() else emptySet()) }
            GitToolAction.CleanConfirm -> confirmClean()
            GitToolAction.OpenSshKey -> loadSshKey()
            is GitToolAction.SshGenerate -> generateSshKey(action.comment, action.overwrite)
            else -> Unit
        }
    }

    private fun loadSshKey() {
        val keys = sshKeys ?: return
        host.updateTool { GitToolState.SshKey() }
        host.scope.launch {
            val key = keys.publicKey()
            val comment = identityEmail()
            host.updateTool { t ->
                (t as? GitToolState.SshKey)?.copy(
                    directory = keys.sshDirectory(),
                    publicKey = key.getOrNull()?.text,
                    defaultComment = comment,
                    isLoading = false,
                    error = key.exceptionOrNull()?.message,
                ) ?: t
            }
        }
    }

    private fun generateSshKey(comment: String, overwrite: Boolean) {
        val keys = sshKeys ?: return
        host.runOp(Res.string(R.string.git_ssh_erzeugen), success = Res.string(R.string.git_ssh_erzeugt)) {
            keys.generateKey(comment, overwrite).onSuccess { key ->
                host.updateTool { t -> (t as? GitToolState.SshKey)?.copy(publicKey = key.text) ?: t }
            }
        }
    }

    private fun updateClean(transform: (GitToolState.Clean) -> GitToolState.Clean) =
        host.updateTool { (it as? GitToolState.Clean)?.let(transform) ?: it }

    private fun loadClean(initial: GitToolState.Clean) {
        host.updateTool { initial }
        host.scope.launch {
            val result = git.cleanPreview(host.repoPath(), initial.directories, initial.ignored)
            updateClean { c ->
                if (c.directories != initial.directories || c.ignored != initial.ignored) {
                    c
                } else {
                    c.copy(
                    entries = result.getOrNull().orEmpty(),
                    selected = c.selected.intersect(result.getOrNull().orEmpty().toSet()),
                    isLoading = false,
                    error = result.exceptionOrNull()?.message,
                    )
                }
            }
        }
    }

    private fun confirmClean() {
        val c = host.tool() as? GitToolState.Clean ?: return
        if (c.selected.isEmpty()) return
        host.runOp(Res.string(R.string.git_aufraeumen_titel), touchesFiles = true) {
            git.clean(host.repoPath(), c.selected.toList(), c.directories, c.ignored).onSuccess { deleted ->
                host.snack(Res.string(R.string.git_aufraeumen_fertig, deleted.size))
                loadClean(c.copy(selected = emptySet(), isLoading = true))
            }
        }
    }
}
