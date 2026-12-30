// Modul: :feature:git
package com.codeforge.feature.git

import com.codeforge.core.domain.model.GitBisectState
import com.codeforge.core.domain.repository.GitRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.launch

/** Submodule, Fehlersuche (bisect) und LFS in der Git-Seitenleiste. */
internal class GitRepoToolsController(private val git: GitRepository, private val host: GitToolsHost) {

    /** Verarbeitet [action], wenn sie zu Submodulen, Bisect oder LFS gehört. @return ob verarbeitet. */
    fun handle(action: GitToolAction): Boolean {
        when (action) {
            GitToolAction.OpenSubmodules -> loadSubmodules()
            is GitToolAction.SubmodulesUpdate -> host.runOp(Res.string(R.string.git_submodule_aktualisieren), touchesFiles = true) {
                git.updateSubmodules(host.repoPath(), action.paths).onSuccess { done ->
                    host.snack(Res.string(R.string.git_submodule_aktualisiert, done.size))
                    loadSubmodules()
                }
            }
            GitToolAction.SubmodulesSync -> host.runOp(Res.string(R.string.git_submodule_sync)) {
                git.syncSubmodules(host.repoPath()).onSuccess { loadSubmodules() }
            }
            GitToolAction.OpenBisect -> loadBisect()
            is GitToolAction.BisectPickGood -> updateBisect { it.copy(good = action.hash) }
            GitToolAction.BisectStart -> startBisect()
            is GitToolAction.BisectMarkAs -> host.runOp(Res.string(R.string.git_bisect), touchesFiles = true) {
                git.bisectMark(host.repoPath(), action.mark).onSuccess(::showBisect)
            }
            GitToolAction.BisectReset -> host.runOp(Res.string(R.string.git_bisect_beenden), touchesFiles = true) {
                git.bisectReset(host.repoPath()).onSuccess { loadBisect() }
            }
            GitToolAction.FetchLfs -> host.runOp(Res.string(R.string.git_lfs_laden), touchesFiles = true) {
                git.fetchLfs(host.repoPath()).onSuccess { host.snack(Res.string(R.string.git_lfs_geladen, it.size)) }
            }
            else -> return false
        }
        return true
    }

    private fun loadSubmodules() {
        if (host.tool() !is GitSubmodulesTool) host.updateTool { GitSubmodulesTool() }
        host.scope.launch {
            val r = git.submodules(host.repoPath())
            host.updateTool { t ->
                (t as? GitSubmodulesTool)?.copy(items = r.getOrNull().orEmpty(), isLoading = false, error = r.exceptionOrNull()?.message) ?: t
            }
        }
    }

    private fun updateBisect(transform: (GitBisectTool) -> GitBisectTool) =
        host.updateTool { (it as? GitBisectTool)?.let(transform) ?: it }

    private fun showBisect(state: GitBisectState) = updateBisect { it.copy(state = state, isLoading = false, error = null) }

    private fun loadBisect() {
        if (host.tool() !is GitBisectTool) host.updateTool { GitBisectTool() }
        host.scope.launch {
            val path = host.repoPath()
            val state = git.bisectState(path)
            val recent = if (state.getOrNull()?.running == true) emptyList() else git.log(path, RECENT_LIMIT).getOrNull().orEmpty()
            updateBisect {
                it.copy(
                    state = state.getOrNull() ?: GitBisectState(),
                    recent = recent,
                    good = it.good ?: recent.lastOrNull()?.hash,
                    isLoading = false,
                    error = state.exceptionOrNull()?.message,
                )
            }
        }
    }

    private fun startBisect() {
        val good = (host.tool() as? GitBisectTool)?.good ?: return
        host.runOp(Res.string(R.string.git_bisect), touchesFiles = true) {
            git.bisectStart(host.repoPath(), HEAD, good).onSuccess(::showBisect)
        }
    }

    private companion object {
        const val RECENT_LIMIT = 100
        const val HEAD = "HEAD"
    }
}
