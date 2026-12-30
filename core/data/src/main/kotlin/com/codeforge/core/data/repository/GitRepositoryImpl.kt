// Modul: :core:data
package com.codeforge.core.data.repository

import com.codeforge.core.domain.runtime.IdeActivityRegistry.trackedAs
import com.codeforge.core.domain.model.GitBlameLine
import com.codeforge.core.domain.model.GitBranch
import com.codeforge.core.domain.model.GitChangeKind
import com.codeforge.core.domain.model.GitChangedFile
import com.codeforge.core.domain.model.GitCloneOptions
import com.codeforge.core.domain.model.GitCloneProgress
import com.codeforge.core.domain.model.GitRemoteBranches
import com.codeforge.core.domain.model.GitCommitDetail
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitConflictSide
import com.codeforge.core.domain.model.GitFileStatus
import com.codeforge.core.domain.model.GitHunkAction
import com.codeforge.core.domain.model.GitInitResult
import com.codeforge.core.domain.model.GitMergeResult
import com.codeforge.core.domain.model.GitMergeStatus
import com.codeforge.core.domain.model.GitRebaseOperation
import com.codeforge.core.domain.model.GitRemote
import com.codeforge.core.domain.model.GitResetMode
import com.codeforge.core.domain.model.GitRepoState
import com.codeforge.core.domain.model.GitRepoStatus
import com.codeforge.core.domain.model.GitStash
import com.codeforge.core.domain.model.GitStatusEntry
import com.codeforge.core.domain.model.GitTag
import com.codeforge.core.domain.model.HunkPatcher
import com.codeforge.core.domain.model.UnifiedDiffParser
import com.codeforge.core.domain.repository.GitRepository
import com.codeforge.core.domain.repository.GitSafeDirectoryRepository
import com.codeforge.core.domain.repository.GitSettingsRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.CreateBranchCommand
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.ListBranchCommand
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.api.CheckoutCommand
import org.eclipse.jgit.api.CherryPickResult
import org.eclipse.jgit.api.RebaseCommand
import org.eclipse.jgit.api.RebaseResult
import org.eclipse.jgit.api.ResetCommand
import org.eclipse.jgit.api.errors.CheckoutConflictException
import org.eclipse.jgit.api.errors.EmptyCommitException
import org.eclipse.jgit.api.errors.GitAPIException
import org.eclipse.jgit.api.errors.NotMergedException
import org.eclipse.jgit.errors.TransportException
import org.eclipse.jgit.diff.DiffEntry
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.dircache.DirCacheEditor
import org.eclipse.jgit.dircache.DirCacheEntry
import org.eclipse.jgit.lib.BranchTrackingStatus
import org.eclipse.jgit.lib.FileMode
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Ref
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.RepositoryState
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevSort
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.transport.CredentialsProvider
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.RemoteRefUpdate
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.eclipse.jgit.treewalk.filter.PathFilter
import com.codeforge.core.data.repository.GitSsh.configure
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Git-Operationen auf Basis von JGit (Status, Commit, Branches, Merge, Remote, Clone). */
@Singleton
class GitRepositoryImpl @Inject constructor(
    private val settings: GitSettingsRepository,
    private val safeDirectory: GitSafeDirectoryRepository,
    private val sshKeys: com.codeforge.core.domain.repository.GitSshKeyRepository? = null,
) : GitRepository {

    // ---------------------------------------------------------------- Infrastruktur

    private suspend fun <T> git(repoPath: String, block: suspend (Git) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(repoPath)
                val fs = GitFileSystems.forDirectory(dir)
                Result.success(Git.open(dir, fs).use { git ->
                    GitFileModes.ensureConfig(git.repository, fs)
                    GitLfs.ensureConfig(git.repository)
                    block(git)
                })
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Result.failure(friendly(t))
            }
        }

    /** Übersetzt typische JGit-Fehler in verständliche deutsche Meldungen. */
    private fun friendly(t: Throwable): Throwable {
        val msg = t.message.orEmpty()
        val text = when {
            t is TransportException && (msg.contains("not authorized", true) || msg.contains("Authentication", true) ||
                msg.contains("401") || msg.contains("403")) ->
                Res.string(R.string.data_authentifizierung_fehlgeschlagen_benut)
            t is TransportException && msg.contains("Auth fail", true) -> Res.string(R.string.data_authentifizierung_fehlgeschlagen_ssh_w)
            t is TransportException || t is org.eclipse.jgit.api.errors.InvalidRemoteException ->
                Res.string(R.string.data_remote_nicht_erreichbar, msg.lineSequence().firstOrNull().orEmpty())
            t is CheckoutConflictException ->
                Res.string(R.string.data_lokale_aenderungen_wuerden_ueberschrie, t.conflictingPaths.joinToString().ifEmpty { msg })
            t is NotMergedException -> Res.string(R.string.data_branch_ist_noch_nicht_gemergt)
            t is EmptyCommitException -> Res.string(R.string.data_nichts_zu_committen_keine_vorgemerkten)
            t is org.eclipse.jgit.api.errors.NoHeadException -> Res.string(R.string.data_noch_kein_commit_vorhanden)
            t is org.eclipse.jgit.api.errors.StashApplyFailureException ->
                Res.string(R.string.data_stash_laesst_sich_nicht_anwenden)
            t is org.eclipse.jgit.api.errors.UnmergedPathsException -> Res.string(R.string.data_es_gibt_noch_ungeloeste_konflikte)
            t is org.eclipse.jgit.api.errors.WrongRepositoryStateException -> Res.string(R.string.data_aktion_im_aktuellen_zustand_nicht, msg.lineSequence().firstOrNull().orEmpty())
            t is org.eclipse.jgit.api.errors.RefAlreadyExistsException -> Res.string(R.string.data_name_existiert_bereits)
            t is org.eclipse.jgit.api.errors.InvalidTagNameException -> Res.string(R.string.data_ungueltiger_tag_name)
            t is org.eclipse.jgit.api.errors.RefNotFoundException -> Res.string(R.string.data_nicht_gefunden, msg)
            t is org.eclipse.jgit.errors.RepositoryNotFoundException -> Res.string(R.string.data_kein_git_repository, msg)
            else -> null
        }
        return if (text != null) IllegalStateException(text, t) else t
    }

    private suspend fun provider(url: String?): CredentialsProvider? {
        val cred = url?.let { settings.credentialFor(it) } ?: return null
        return UsernamePasswordCredentialsProvider(cred.username, cred.token)
    }

    // `~/.ssh` für SSH-Remotes, sonst `null` (HTTPS braucht keine Sitzungsfabrik).
    private fun sshDirFor(url: String?): File? =
        if (GitSsh.isSshUrl(url)) sshKeys?.sshDirectory()?.let(::File) else null

    private fun remoteName(repo: Repository, branch: String?): String =
        (branch?.let { repo.config.getString("branch", it, "remote") } ?: "origin").ifBlank { "origin" }

    private fun remoteUrl(repo: Repository, remote: String): String? = repo.config.getString("remote", remote, "url")

    /** Schreibt die Identität in die Repo-Konfiguration, damit auch Merge-Commits den richtigen Autor haben. */
    private suspend fun applyIdentity(git: Git): PersonIdent? {
        val id = settings.currentIdentity()
        if (!id.isComplete) return null
        val cfg = git.repository.config
        cfg.setString("user", null, "name", id.name)
        cfg.setString("user", null, "email", id.email)
        cfg.save()
        return PersonIdent(id.name, id.email)
    }

    private fun hasCommits(repo: Repository): Boolean = repo.resolve(Constants.HEAD) != null

    private fun fsOf(repo: Repository) = GitFileSystems.forDirectory(repo.workTree)

    private fun File.relative(repo: Repository): String = relativeTo(repo.workTree).path.replace(File.separatorChar, '/')

    // ---------------------------------------------------------------- Clone / Init

    override fun clone(url: String, targetDir: String, options: GitCloneOptions): Flow<GitCloneProgress> = callbackFlow {
        val monitor = JGitCloneProgressMonitor { title, percent ->
            trySend(GitCloneProgress.InProgress(title, percent))
        }

        val job = launch(Dispatchers.IO) {
            runCatching {
                val creds = provider(url)
                Git.cloneRepository()
                    .setURI(url)
                    .setDirectory(File(targetDir))
                    .setFs(GitFileSystems.forDirectory(File(targetDir)))
                    .setProgressMonitor(monitor)
                    .setCloneSubmodules(options.submodules)
                    .apply { options.depth?.takeIf { it > 0 }?.let { setDepth(it) } }
                    .apply { options.branch?.trim()?.takeIf { it.isNotEmpty() }?.let { setBranch("refs/heads/$it") } }
                    .configure(creds, sshDirFor(url))
                    .call()
                    .use { git -> runCatching { GitLfs.fetchPointers(git) } }
            }.onSuccess {
                safeDirectory.ensure(targetDir)
                trySend(GitCloneProgress.Completed)
                close()
            }.onFailure { throwable ->
                trySend(GitCloneProgress.Failed(friendly(throwable).message ?: Res.string(R.string.common_klonen_fehlgeschlagen)))
                close()
            }
        }

        awaitClose {
            monitor.cancel()
            job.cancel()
        }
    }.trackedAs("Git clone")

    override suspend fun remoteBranches(url: String): Result<GitRemoteBranches> = withContext(Dispatchers.IO) {
        try {
            val creds = provider(url)
            val refs = Git.lsRemoteRepository().setRemote(url)
                .configure(creds, sshDirFor(url))
                .callAsMap()
            Result.success(remoteBranchesOf(refs))
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(friendly(t))
        }
    }

    override suspend fun isRepository(path: String): Boolean = withContext(Dispatchers.IO) { File(path, ".git").exists() }

    override suspend fun init(repoPath: String, initialCommitMessage: String?): Result<GitInitResult> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(repoPath).apply { mkdirs() }
                safeDirectory.ensure(repoPath)
                Git.init().setDirectory(dir).setFs(GitFileSystems.forDirectory(dir)).setInitialBranch("main").call().use { git ->
                    if (initialCommitMessage == null) return@use Result.success(GitInitResult(false))
                    val ident = applyIdentity(git)
                        ?: return@use Result.success(
                            GitInitResult(false, Res.string(R.string.data_initial_commit_uebersprungen_name_und))
                        )
                    val newPaths = git.status().call().untracked.toList()
                    git.add().addFilepattern(".").call()
                    GitFileModes.markNewScripts(git.repository, GitFileSystems.forDirectory(dir), newPaths)
                    git.commit().setMessage(initialCommitMessage).setAuthor(ident).setCommitter(ident).setSign(false).setAllowEmpty(true).call()
                    Result.success(GitInitResult(true))
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                Result.failure(friendly(t))
            }
        }

    // ---------------------------------------------------------------- Status / Staging

    override suspend fun status(repoPath: String): Result<GitRepoStatus> = git(repoPath) { git ->
        val repo = git.repository
        val status = git.status().call()
        val entries = buildList {
            status.added.forEach { add(GitStatusEntry(it, GitFileStatus.ADDED, staged = true)) }
            status.changed.forEach { add(GitStatusEntry(it, GitFileStatus.MODIFIED, staged = true)) }
            status.removed.forEach { add(GitStatusEntry(it, GitFileStatus.DELETED, staged = true)) }
            status.modified.forEach { add(GitStatusEntry(it, GitFileStatus.MODIFIED)) }
            status.missing.forEach { add(GitStatusEntry(it, GitFileStatus.DELETED)) }
            status.untracked.forEach { add(GitStatusEntry(it, GitFileStatus.UNTRACKED)) }
            status.conflicting.forEach { add(GitStatusEntry(it, GitFileStatus.CONFLICTING)) }
        }.sortedWith(compareBy({ it.path }, { !it.staged }))

        val fullBranch = repo.fullBranch
        val detached = fullBranch == null || !fullBranch.startsWith(Constants.R_HEADS)
        val branch = if (detached) null else repo.branch
        val tracking = branch?.let { runCatching { BranchTrackingStatus.of(repo, it) }.getOrNull() }
        val repoState = when (repo.repositoryState) {
            RepositoryState.SAFE -> GitRepoState.NORMAL
            RepositoryState.MERGING, RepositoryState.MERGING_RESOLVED -> GitRepoState.MERGING
            RepositoryState.REBASING, RepositoryState.REBASING_REBASING, RepositoryState.REBASING_INTERACTIVE,
            RepositoryState.REBASING_MERGE -> GitRepoState.REBASING
            RepositoryState.CHERRY_PICKING, RepositoryState.CHERRY_PICKING_RESOLVED -> GitRepoState.CHERRY_PICKING
            RepositoryState.REVERTING, RepositoryState.REVERTING_RESOLVED -> GitRepoState.REVERTING
            else -> GitRepoState.OTHER
        }
        val rebaseStep = if (repoState == GitRepoState.REBASING) readRebaseStep(repo.directory) else null
        GitRepoStatus(
            branch = branch,
            detachedHead = detached && hasCommits(repo),
            upstream = tracking?.remoteTrackingBranch?.removePrefix("refs/remotes/"),
            ahead = tracking?.aheadCount ?: 0,
            behind = tracking?.behindCount ?: 0,
            state = repoState,
            entries = entries,
            hasCommits = hasCommits(repo),
            pendingMessage = if (repo.repositoryState == RepositoryState.SAFE) null else repo.readMergeCommitMsg()?.trim()?.ifEmpty { null },
            rebaseCurrentStep = rebaseStep?.first,
            rebaseTotalSteps = rebaseStep?.second,
            executablePaths = GitFileModes.executablePaths(repo),
            fileModeSupported = fsOf(repo).supportsExecute(),
        )
    }

    private fun readRebaseStep(gitDir: File): Pair<Int, Int>? {
        val mergeDir = File(gitDir, "rebase-merge")
        if (mergeDir.isDirectory) {
            val cur = File(mergeDir, "msgnum").takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull()
            val total = File(mergeDir, "end").takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull()
            if (cur != null && total != null) return cur to total
        }
        val applyDir = File(gitDir, "rebase-apply")
        if (applyDir.isDirectory) {
            val cur = File(applyDir, "next").takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull()
            val total = File(applyDir, "last").takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull()
            if (cur != null && total != null) return cur to total
        }
        return null
    }

    override suspend fun stage(repoPath: String, paths: List<String>): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        val workTree = repo.workTree
        val newPaths = GitFileModes.notInIndex(repo, paths)
        for (p in paths) {
            if (File(workTree, p).exists()) git.add().addFilepattern(p).call()
            else git.rm().addFilepattern(p).call() // gelöschte Datei: Löschung vormerken
        }
        GitFileModes.markNewScripts(repo, fsOf(repo), newPaths)
        Unit
    }

    override suspend fun stageAll(repoPath: String): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        val newPaths = git.status().call().untracked.toList()
        git.add().addFilepattern(".").call()
        git.add().setUpdate(true).addFilepattern(".").call() // Löschungen
        GitFileModes.markNewScripts(repo, fsOf(repo), newPaths)
        Unit
    }

    override suspend fun setExecutable(repoPath: String, paths: List<String>, executable: Boolean): Result<List<String>> =
        git(repoPath) { git -> GitFileModes.setExecutable(git.repository, fsOf(git.repository), paths, executable) }

    override suspend fun restoreExecutableBits(repoPath: String): Result<Int> =
        git(repoPath) { git -> GitFileModes.restore(git.repository, fsOf(git.repository)) }

    override suspend fun unstage(repoPath: String, paths: List<String>): Result<Unit> = git(repoPath) { git ->
        if (hasCommits(git.repository)) {
            val reset = git.reset()
            paths.forEach { reset.addPath(it) }
            reset.call()
        } else {
            val rm = git.rm().setCached(true)
            paths.forEach { rm.addFilepattern(it) }
            rm.call()
        }
        Unit
    }

    override suspend fun remove(repoPath: String, paths: List<String>, cached: Boolean): Result<Unit> =
        git(repoPath) { git -> GitIndexOps.remove(git, paths, cached) }

    override suspend fun move(repoPath: String, from: String, to: String): Result<Int> =
        git(repoPath) { git -> GitIndexOps.move(git, from, to) }

    override suspend fun cleanPreview(repoPath: String, directories: Boolean, ignored: Boolean): Result<List<String>> =
        git(repoPath) { git -> GitIndexOps.cleanPreview(git, directories, ignored) }

    override suspend fun clean(repoPath: String, paths: List<String>, directories: Boolean, ignored: Boolean): Result<List<String>> =
        git(repoPath) { git -> GitIndexOps.clean(git, paths, directories, ignored) }

    override suspend fun discard(repoPath: String, paths: List<String>): Result<Unit> = git(repoPath) { git ->
        val untracked = git.status().call().untracked
        val checkout = git.checkout()
        var anyTracked = false
        for (p in paths) {
            if (p in untracked) File(git.repository.workTree, p).deleteRecursively()
            else { checkout.addPath(p); anyTracked = true }
        }
        if (anyTracked) checkout.call()
        Unit
    }

    // ---------------------------------------------------------------- Commit / Diff

    override suspend fun commit(repoPath: String, message: String, amend: Boolean): Result<String> = git(repoPath) { git ->
        require(message.isNotBlank()) { Res.string(R.string.data_commit_nachricht_darf_nicht_leer) }
        val ident = applyIdentity(git)
            ?: throw IllegalStateException(Res.string(R.string.data_bitte_zuerst_name_und_mail))
        check(!amend || hasCommits(git.repository)) { Res.string(R.string.common_noch_kein_commit_zum_aendern) }
        val inOperation = git.repository.repositoryState != RepositoryState.SAFE
        git.commit().setMessage(message.trim()).setCommitter(ident)
            .apply { if (!amend) setAuthor(ident) } // Amend behält den ursprünglichen Autor
            .setAmend(amend).setSign(false).setAllowEmpty(inOperation || amend).call().name
    }

    override suspend fun lastCommitMessage(repoPath: String): Result<String?> = git(repoPath) { git ->
        val head = git.repository.resolve(Constants.HEAD) ?: return@git null
        RevWalk(git.repository).use { it.parseCommit(head).fullMessage.trim() }
    }

    override suspend fun diff(repoPath: String, path: String?, staged: Boolean): Result<String> =
        git(repoPath) { git -> computeDiff(git, path, staged) }

    override suspend fun lineChanges(repoPath: String, filePath: String): Result<List<com.codeforge.core.domain.model.GitLineChange>> =
        git(repoPath) { git ->
            val repo = git.repository
            val file = File(filePath)
            if (!file.isFile) return@git emptyList()
            val rel = file.relative(repo)
            val head = runCatching {
                val commitId = repo.resolve(Constants.HEAD) ?: return@runCatching null
                RevWalk(repo).use { walk ->
                    val tree = walk.parseCommit(commitId).tree
                    org.eclipse.jgit.treewalk.TreeWalk.forPath(repo, rel, tree)?.let { tw ->
                        repo.open(tw.getObjectId(0)).bytes
                    }
                }
            }.getOrNull()
            com.codeforge.core.data.git.GitLineDiff.compute(head, file.readBytes())
        }

    private fun computeDiff(git: Git, path: String?, staged: Boolean): String {
        val repo = git.repository
        val out = StringBuilder()
        val tracked = hasCommits(repo) || !staged
        if (tracked) {
            val bytes = ByteArrayOutputStream()
            val cmd = git.diff().setOutputStream(bytes).setCached(staged).setContextLines(3)
            if (path != null) cmd.setPathFilter(PathFilter.create(path))
            cmd.call()
            out.append(bytes.toByteArray().toString(Charsets.UTF_8))
        }
        // Neue Dateien ohne HEAD-Vergleich: untracked (Arbeitsverzeichnis) bzw. alles Staged ohne ersten Commit
        val status = git.status().call()
        val newFiles = when {
            staged && !hasCommits(repo) -> (status.added + status.changed).toList()
            !staged -> status.untracked.toList()
            else -> emptyList()
        }.filter { path == null || it == path }
        for (p in newFiles) out.append(syntheticNewFileDiff(p, File(repo.workTree, p)))
        return out.toString()
    }

    private fun syntheticNewFileDiff(path: String, file: File): String {
        if (!file.isFile) return ""
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return ""
        val head = "diff --git a/${path} b/${path}\nnew file mode 100644\n"
        if (bytes.take(8000).any { it == 0.toByte() }) return head + "Binary files /dev/null and b/${path} differ\n"
        val lines = String(bytes, Charsets.UTF_8).split('\n').let { if (it.lastOrNull() == "") it.dropLast(1) else it }
        val capped = lines.take(MAX_SYNTHETIC_LINES)
        val sb = StringBuilder(head)
        sb.append("--- /dev/null\n+++ b/$path\n@@ -0,0 +1,${capped.size} @@\n")
        capped.forEach { sb.append('+').append(it.removeSuffix("\r")).append('\n') }
        if (lines.size > capped.size) sb.append("+… (${lines.size - capped.size} weitere Zeilen)\n")
        return sb.toString()
    }

    // ---------------------------------------------------------------- Branches / Merge

    override suspend fun branches(repoPath: String): Result<List<GitBranch>> = git(repoPath) { git ->
        val head = git.repository.fullBranch
        git.branchList().setListMode(ListBranchCommand.ListMode.ALL).call().mapNotNull { ref ->
            val name = ref.name
            when {
                name.startsWith(Constants.R_HEADS) ->
                    GitBranch(name.removePrefix(Constants.R_HEADS), name == head, false, ref.objectId.name.take(7))
                name.startsWith(Constants.R_REMOTES) && !name.endsWith("/HEAD") ->
                    GitBranch(name.removePrefix(Constants.R_REMOTES), false, true, ref.objectId.name.take(7))
                else -> null
            }
        }.sortedWith(compareBy({ it.isRemote }, { !it.isCurrent }, { it.name }))
    }

    override suspend fun createBranch(repoPath: String, name: String, checkout: Boolean, startPoint: String?): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        require(Repository.isValidRefName(Constants.R_HEADS + name)) { Res.string(R.string.data_ungueltiger_branch_name, name) }
        check(repo.findRef(Constants.R_HEADS + name) == null) { Res.string(R.string.data_branch_existiert_bereits, name) }
        if (!hasCommits(repo)) {
            // Noch kein Commit: nur HEAD auf den neuen (ungeborenen) Branch zeigen lassen
            check(checkout) { Res.string(R.string.data_zuerst_einen_commit_erstellen) }
            repo.updateRef(Constants.HEAD).link(Constants.R_HEADS + name)
        } else if (checkout) {
            git.checkout().setCreateBranch(true).setName(name).apply { if (startPoint != null) setStartPoint(startPoint) }.call()
        } else {
            git.branchCreate().setName(name).apply { if (startPoint != null) setStartPoint(startPoint) }.call()
        }
        Unit
    }

    override suspend fun renameBranch(repoPath: String, oldName: String, newName: String): Result<Unit> = git(repoPath) { git ->
        require(Repository.isValidRefName(Constants.R_HEADS + newName)) { Res.string(R.string.data_ungueltiger_branch_name, newName) }
        check(git.repository.findRef(Constants.R_HEADS + newName) == null) { Res.string(R.string.data_branch_existiert_bereits, newName) }
        git.branchRename().setOldName(oldName).setNewName(newName).call()
        Unit
    }

    override suspend fun checkoutCommit(repoPath: String, hash: String): Result<Unit> = git(repoPath) { git ->
        git.checkout().setName(hash).call()
        Unit
    }

    override suspend fun checkout(repoPath: String, branch: String): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        val remote = repo.remoteNames.firstOrNull { branch.startsWith("$it/") }
        if (remote != null && repo.findRef(Constants.R_REMOTES + branch) != null) {
            val local = branch.removePrefix("$remote/")
            if (repo.findRef(Constants.R_HEADS + local) != null) {
                git.checkout().setName(local).call()
            } else {
                git.checkout().setCreateBranch(true).setName(local)
                    .setStartPoint(Constants.R_REMOTES + branch)
                    .setUpstreamMode(CreateBranchCommand.SetupUpstreamMode.TRACK).call()
            }
        } else {
            git.checkout().setName(branch).call()
        }
        Unit
    }

    override suspend fun deleteBranch(repoPath: String, name: String, force: Boolean): Result<Unit> = git(repoPath) { git ->
        check(git.repository.branch != name) { Res.string(R.string.data_der_aktuell_ausgecheckte_branch_kann) }
        git.branchDelete().setBranchNames(name).setForce(force).call()
        Unit
    }

    override suspend fun merge(repoPath: String, branch: String): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        val ref = git.repository.findRef(branch) ?: error(Res.string(R.string.data_branch_nicht_gefunden, branch))
        mergeRef(git, ref, "Merge branch '${branch}'")
    }

    private fun mergeRef(git: Git, ref: Ref, message: String): GitMergeResult {
        val result = git.merge().include(ref).setCommit(true).setMessage(message).call()
        return when (result.mergeStatus) {
            MergeResult.MergeStatus.FAST_FORWARD, MergeResult.MergeStatus.FAST_FORWARD_SQUASHED -> GitMergeResult(GitMergeStatus.FAST_FORWARD)
            MergeResult.MergeStatus.MERGED, MergeResult.MergeStatus.MERGED_NOT_COMMITTED, MergeResult.MergeStatus.MERGED_SQUASHED,
            MergeResult.MergeStatus.MERGED_SQUASHED_NOT_COMMITTED -> GitMergeResult(GitMergeStatus.MERGED)
            MergeResult.MergeStatus.ALREADY_UP_TO_DATE -> GitMergeResult(GitMergeStatus.ALREADY_UP_TO_DATE)
            MergeResult.MergeStatus.CONFLICTING -> GitMergeResult(GitMergeStatus.CONFLICTING, result.conflicts?.keys?.sorted().orEmpty())
            else -> GitMergeResult(GitMergeStatus.FAILED, result.failingPaths?.keys?.sorted().orEmpty())
        }
    }

    override suspend fun abortMerge(repoPath: String): Result<Unit> = git(repoPath) { git ->
        git.reset().setMode(ResetCommand.ResetType.HARD).call()
        Unit
    }

    // ---------------------------------------------------------------- Remote

    override suspend fun fetch(repoPath: String): Result<Unit> = git(repoPath) { git ->
        fetchRemote(git)
        Unit
    }

    private suspend fun fetchRemote(git: Git): String {
        val repo = git.repository
        val remote = remoteName(repo, repo.branch)
        val url = remoteUrl(repo, remote) ?: error(Res.string(R.string.data_kein_remote_konfiguriert, remote))
        val creds = provider(url)
        git.fetch().setRemote(remote).setRemoveDeletedRefs(true).configure(creds, sshDirFor(url)).call()
        return remote
    }

    override suspend fun pull(repoPath: String, rebase: Boolean?): Result<GitMergeResult> = git(repoPath) { git ->
        val repo = git.repository
        val branch = repo.branch
        check(repo.fullBranch?.startsWith(Constants.R_HEADS) == true) { "Kein Branch ausgecheckt (loser HEAD)." }
        applyIdentity(git)
        val remote = fetchRemote(git)
        val mergeRef = repo.config.getString("branch", branch, "merge")?.removePrefix(Constants.R_HEADS) ?: branch
        val tracking = repo.findRef("${Constants.R_REMOTES}$remote/$mergeRef")
            ?: error(Res.string(R.string.data_auf_gibt_es_keinen_branch, remote, mergeRef))
        if (!hasCommits(repo)) {
            // Leeres Repo: Branch direkt auf den Remote-Stand setzen
            git.checkout().setCreateBranch(true).setName(branch).setStartPoint(tracking.name).setForced(true).call()
            return@git GitMergeResult(GitMergeStatus.FAST_FORWARD)
        }
        val cfg = repo.config
        val useRebase = rebase ?: runCatching {
            cfg.getBoolean("branch", branch, "rebase", cfg.getBoolean("pull", null, "rebase", false))
        }.getOrDefault(false)
        if (useRebase) mapRebase(git.rebase().setUpstream(tracking.name).call())
        else mergeRef(git, tracking, "Merge branch '${mergeRef}' of ${remote}")
    }

    override suspend fun push(repoPath: String): Result<Unit> = push(repoPath, com.codeforge.core.domain.model.GitPushOptions())

    override suspend fun push(repoPath: String, options: com.codeforge.core.domain.model.GitPushOptions): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        check(repo.fullBranch?.startsWith(Constants.R_HEADS) == true) { "Kein Branch ausgecheckt (loser HEAD)." }
        val branch = repo.branch
        val remote = options.remote?.takeIf { it.isNotBlank() } ?: remoteName(repo, branch)
        val url = remoteUrl(repo, remote) ?: error(Res.string(R.string.data_kein_remote_konfiguriert_git_panel, remote))
        val creds = provider(url)
        val ref = "${Constants.R_HEADS}$branch"
        val cmd = git.push().setRemote(remote)
            .setRefSpecs(RefSpec((if (options.forceWithLease) "+" else "") + "$ref:$ref"))
            .configure(creds, sshDirFor(url))
        if (options.forceWithLease) {
            // Erwarteter Remote-Stand = zuletzt geholter Tracking-Branch; fehlt er, darf der Branch dort nicht existieren.
            val expected = repo.findRef("${Constants.R_REMOTES}$remote/$branch")?.objectId ?: ObjectId.zeroId()
            cmd.setRefLeaseSpecs(org.eclipse.jgit.transport.RefLeaseSpec(ref, expected.name))
        }
        if (options.includeTags) cmd.setPushTags()
        checkPushResults(cmd.call())
        val cfg = repo.config
        if (options.setUpstream || cfg.getString("branch", branch, "remote") == null) {
            cfg.setString("branch", branch, "remote", remote)
            cfg.setString("branch", branch, "merge", ref)
            cfg.save()
        }
        Unit
    }

    override suspend fun fetchAll(repoPath: String): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        check(repo.remoteNames.isNotEmpty()) { Res.string(R.string.data_kein_remote_konfiguriert, Constants.DEFAULT_REMOTE_NAME) }
        for (remote in repo.remoteNames.sorted()) {
            val url = remoteUrl(repo, remote)
            git.fetch().setRemote(remote).setRemoveDeletedRefs(true).configure(provider(url), sshDirFor(url)).call()
        }
        Unit
    }

    private fun checkPushResults(results: Iterable<org.eclipse.jgit.transport.PushResult>) {
        for (r in results) for (u in r.remoteUpdates) {
            when (u.status) {
                RemoteRefUpdate.Status.OK, RemoteRefUpdate.Status.UP_TO_DATE -> Unit
                RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD, RemoteRefUpdate.Status.REJECTED_REMOTE_CHANGED ->
                    error(Res.string(R.string.data_push_abgelehnt_remote_hat_neuere))
                RemoteRefUpdate.Status.NON_EXISTING -> error(Res.string(R.string.data_auf_dem_remote_existiert_nicht, u.remoteName))
                else -> error(Res.string(R.string.data_push_fehlgeschlagen, u.status, u.message.orEmpty()).trim())
            }
        }
    }

    override suspend fun remotes(repoPath: String): Result<List<GitRemote>> = git(repoPath) { git ->
        git.remoteList().call().map { GitRemote(it.name, it.urIs.firstOrNull()?.toString().orEmpty()) }
    }

    override suspend fun setRemote(repoPath: String, name: String, url: String): Result<Unit> = git(repoPath) { git ->
        require(name.isNotBlank() && !name.contains(' ')) { Res.string(R.string.data_ungueltiger_remote_name) }
        require(url.isNotBlank()) { Res.string(R.string.data_url_darf_nicht_leer_sein) }
        val cfg = git.repository.config
        cfg.setString("remote", name, "url", url.trim())
        if (cfg.getString("remote", name, "fetch") == null) {
            cfg.setString("remote", name, "fetch", "+refs/heads/*:refs/remotes/$name/*")
        }
        cfg.save()
    }

    // ---------------------------------------------------------------- Log

    /** Ref-Beschriftungen je Commit (`HEAD -> main`, `origin/main`, `tag: v1`) und alle Ref-Spitzen. */
    private fun collectRefs(repo: Repository): Pair<Map<ObjectId, MutableList<String>>, Set<ObjectId>> {
        val refsByCommit = HashMap<ObjectId, MutableList<String>>()
        val tips = LinkedHashSet<ObjectId>()
        val headFull = repo.fullBranch
        for (ref in repo.refDatabase.getRefsByPrefix(Constants.R_HEADS, Constants.R_REMOTES, Constants.R_TAGS)) {
            if (ref.name.endsWith("/HEAD")) continue
            val peeled = repo.refDatabase.peel(ref)
            val id = peeled.peeledObjectId ?: peeled.objectId ?: continue
            val label = when {
                ref.name.startsWith(Constants.R_HEADS) -> {
                    val n = ref.name.removePrefix(Constants.R_HEADS)
                    if (ref.name == headFull) "HEAD -> $n" else n
                }
                ref.name.startsWith(Constants.R_REMOTES) -> ref.name.removePrefix(Constants.R_REMOTES)
                else -> "tag: " + ref.name.removePrefix(Constants.R_TAGS)
            }
            refsByCommit.getOrPut(id) { ArrayList() }.add(label)
            tips += id
        }
        repo.resolve(Constants.HEAD)?.let { head ->
            tips += head
            if (headFull?.startsWith(Constants.R_HEADS) != true) refsByCommit.getOrPut(head) { ArrayList() }.add(0, "HEAD")
        }
        return refsByCommit to tips
    }

    private fun toInfo(c: RevCommit, refs: List<String>) = GitCommitInfo(
        hash = c.name,
        shortHash = c.name.take(7),
        authorName = c.authorIdent.name,
        message = c.shortMessage,
        timestampEpochMillis = c.commitTime.toLong() * 1000L,
        parents = c.parents.map { it.name },
        refs = refs.sortedBy { if (it.startsWith("HEAD")) 0 else 1 },
        authorEmail = c.authorIdent.emailAddress.orEmpty(),
    )

    override suspend fun log(repoPath: String, limit: Int): Result<List<GitCommitInfo>> = git(repoPath) { git ->
        val repo = git.repository
        if (!hasCommits(repo)) return@git emptyList()
        val (refsByCommit, tips) = collectRefs(repo)
        RevWalk(repo).use { walk ->
            tips.forEach { id -> runCatching { walk.markStart(walk.parseCommit(id)) } }
            walk.sort(RevSort.TOPO)
            walk.sort(RevSort.COMMIT_TIME_DESC, true)
            val result = ArrayList<GitCommitInfo>()
            for (c in walk) {
                if (result.size >= limit) break
                result += toInfo(c, refsByCommit[c.id].orEmpty())
            }
            result
        }
    }

    // ---------------------------------------------------------------- Verlauf: Reflog, Suche, Vergleich, Rebase -i, Patches

    private fun infoFn(repo: Repository): (RevCommit) -> GitCommitInfo {
        val (refs, _) = collectRefs(repo)
        return { c -> toInfo(c, refs[c.id].orEmpty()) }
    }

    override suspend fun reflog(repoPath: String, limit: Int): Result<List<com.codeforge.core.domain.model.GitReflogEntry>> =
        git(repoPath) { git -> GitHistoryOps.reflog(git, limit) }

    override suspend fun searchLog(repoPath: String, query: com.codeforge.core.domain.model.GitLogQuery, limit: Int): Result<List<GitCommitInfo>> =
        git(repoPath) { git -> GitHistoryOps.searchLog(git, query, limit, infoFn(git.repository)) }

    override suspend fun compare(repoPath: String, base: String, target: String): Result<com.codeforge.core.domain.model.GitCompareResult> =
        git(repoPath) { git -> GitHistoryOps.compare(git, base, target, infoFn(git.repository)) }

    override suspend fun compareDiff(repoPath: String, base: String, target: String, path: String?): Result<String> =
        git(repoPath) { git -> GitHistoryOps.compareDiff(git, base, target, path) }

    override suspend fun rebasePlan(repoPath: String, base: String): Result<List<GitCommitInfo>> =
        git(repoPath) { git -> GitHistoryOps.rebasePlan(git, base, infoFn(git.repository)) }

    override suspend fun interactiveRebase(
        repoPath: String,
        base: String,
        steps: List<com.codeforge.core.domain.model.GitRebaseStep>,
    ): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        mapRebase(GitHistoryOps.interactiveRebase(git, base, steps))
    }

    override suspend fun formatPatch(repoPath: String, hashes: List<String>): Result<String> =
        git(repoPath) { git -> GitHistoryOps.formatPatch(git, hashes) }

    override suspend fun applyPatch(repoPath: String, patch: String): Result<com.codeforge.core.domain.model.GitApplyResult> =
        git(repoPath) { git -> GitHistoryOps.applyPatch(git, patch) }

    // ---------------------------------------------------------------- Remote-Verwaltung

    override suspend fun removeRemote(repoPath: String, name: String): Result<Unit> = git(repoPath) { git ->
        git.remoteRemove().setRemoteName(name).call()
        Unit
    }

    override suspend fun deleteRemoteBranch(repoPath: String, remoteBranch: String): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        val remote = repo.remoteNames.firstOrNull { remoteBranch.startsWith("$it/") }
            ?: error(Res.string(R.string.data_unbekannter_remote_in, remoteBranch))
        val branch = remoteBranch.removePrefix("$remote/")
        require(branch.isNotBlank() && branch != "HEAD") { Res.string(R.string.data_ungueltiger_branch) }
        val url = remoteUrl(repo, remote)
        val creds = provider(url)
        val results = git.push().setRemote(remote)
            .setRefSpecs(RefSpec(":${Constants.R_HEADS}$branch"))
            .configure(creds, sshDirFor(url))
            .call()
        checkPushResults(results)
        Unit
    }

    // ---------------------------------------------------------------- Rebase / Cherry-Pick / Revert / Reset

    private fun mapRebase(r: RebaseResult): GitMergeResult = when (r.status) {
        RebaseResult.Status.UP_TO_DATE -> GitMergeResult(GitMergeStatus.ALREADY_UP_TO_DATE)
        RebaseResult.Status.FAST_FORWARD -> GitMergeResult(GitMergeStatus.FAST_FORWARD)
        RebaseResult.Status.OK -> GitMergeResult(GitMergeStatus.MERGED)
        RebaseResult.Status.ABORTED -> GitMergeResult(GitMergeStatus.ABORTED)
        RebaseResult.Status.NOTHING_TO_COMMIT -> GitMergeResult(GitMergeStatus.NOTHING_TO_COMMIT)
        RebaseResult.Status.STOPPED, RebaseResult.Status.CONFLICTS, RebaseResult.Status.STASH_APPLY_CONFLICTS ->
            GitMergeResult(GitMergeStatus.CONFLICTING, r.conflicts?.sorted().orEmpty())
        else -> GitMergeResult(GitMergeStatus.FAILED, r.failingPaths?.keys?.sorted().orEmpty())
    }

    override suspend fun rebase(repoPath: String, onto: String): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        check(hasCommits(git.repository)) { Res.string(R.string.data_noch_kein_commit_vorhanden) }
        mapRebase(git.rebase().setUpstream(onto).call())
    }

    override suspend fun rebaseControl(repoPath: String, operation: GitRebaseOperation): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        val op = when (operation) {
            GitRebaseOperation.CONTINUE -> RebaseCommand.Operation.CONTINUE
            GitRebaseOperation.SKIP -> RebaseCommand.Operation.SKIP
            GitRebaseOperation.ABORT -> RebaseCommand.Operation.ABORT
        }
        mapRebase(git.rebase().setOperation(op).call())
    }

    override suspend fun cherryPick(repoPath: String, hash: String): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        val repo = git.repository
        val id = repo.resolve(hash) ?: error(Res.string(R.string.data_commit_nicht_gefunden, hash))
        val parents = RevWalk(repo).use { it.parseCommit(id).parentCount }
        check(parents <= 1) { Res.string(R.string.data_merge_commits_koennen_nicht_per) }
        val r = git.cherryPick().include(id).call()
        when (r.status) {
            CherryPickResult.CherryPickStatus.OK -> GitMergeResult(GitMergeStatus.MERGED)
            CherryPickResult.CherryPickStatus.CONFLICTING ->
                GitMergeResult(GitMergeStatus.CONFLICTING, git.status().call().conflicting.sorted())
            else -> GitMergeResult(GitMergeStatus.FAILED, r.failingPaths?.keys?.sorted().orEmpty())
        }
    }

    override suspend fun revert(repoPath: String, hash: String): Result<GitMergeResult> = git(repoPath) { git ->
        applyIdentity(git)
        val repo = git.repository
        val id = repo.resolve(hash) ?: error(Res.string(R.string.data_commit_nicht_gefunden, hash))
        val parents = RevWalk(repo).use { it.parseCommit(id).parentCount }
        check(parents <= 1) { Res.string(R.string.data_merge_commits_koennen_hier_nicht) }
        val cmd = git.revert().include(id)
        val commit = cmd.call()
        when {
            commit != null -> GitMergeResult(GitMergeStatus.MERGED)
            cmd.unmergedPaths?.isNotEmpty() == true -> GitMergeResult(GitMergeStatus.CONFLICTING, cmd.unmergedPaths.sorted())
            else -> GitMergeResult(GitMergeStatus.FAILED, cmd.failingResult?.failingPaths?.keys?.sorted().orEmpty())
        }
    }

    override suspend fun reset(repoPath: String, target: String, mode: GitResetMode): Result<Unit> = git(repoPath) { git ->
        val type = when (mode) {
            GitResetMode.SOFT -> ResetCommand.ResetType.SOFT
            GitResetMode.MIXED -> ResetCommand.ResetType.MIXED
            GitResetMode.HARD -> ResetCommand.ResetType.HARD
        }
        git.reset().setMode(type).setRef(target).call()
        Unit
    }

    // ---------------------------------------------------------------- Stash

    override suspend fun stashes(repoPath: String): Result<List<GitStash>> = git(repoPath) { git ->
        if (!hasCommits(git.repository)) return@git emptyList()
        git.stashList().call().mapIndexed { i, c ->
            GitStash(i, c.name, c.shortMessage.orEmpty(), c.commitTime.toLong() * 1000L)
        }
    }

    override suspend fun stashSave(repoPath: String, message: String?, includeUntracked: Boolean): Result<Boolean> = git(repoPath) { git ->
        check(hasCommits(git.repository)) { Res.string(R.string.data_noch_kein_commit_vorhanden_es) }
        val ident = applyIdentity(git)
            ?: throw IllegalStateException(Res.string(R.string.data_bitte_zuerst_name_und_mail))
        val cmd = git.stashCreate().setPerson(ident).setIncludeUntracked(includeUntracked)
        // JGit formatiert mit MessageFormat: {0}=Branch → Sonderzeichen der Nutzereingabe maskieren
        if (!message.isNullOrBlank()) {
            val safe = message.trim().replace("'", "''").replace("{", "'{'").replace("}", "'}'")
            cmd.setWorkingDirectoryMessage("On {0}: $safe")
        }
        cmd.call() != null
    }

    override suspend fun stashApply(repoPath: String, index: Int, drop: Boolean): Result<Unit> = git(repoPath) { git ->
        git.stashApply().setStashRef("stash@{$index}").call()
        if (drop) git.stashDrop().setStashRef(index).call()
        Unit
    }

    override suspend fun stashDrop(repoPath: String, index: Int): Result<Unit> = git(repoPath) { git ->
        git.stashDrop().setStashRef(index).call()
        Unit
    }

    // ---------------------------------------------------------------- Tags

    override suspend fun tags(repoPath: String): Result<List<GitTag>> = git(repoPath) { git ->
        val repo = git.repository
        RevWalk(repo).use { walk ->
            git.tagList().call().mapNotNull { ref ->
                val peeled = repo.refDatabase.peel(ref)
                val annotated = peeled.peeledObjectId != null
                val target = peeled.peeledObjectId ?: ref.objectId ?: return@mapNotNull null
                val message = if (annotated) runCatching { walk.parseTag(ref.objectId).fullMessage.trim() }.getOrDefault("") else ""
                val time = runCatching { walk.parseCommit(target).commitTime }.getOrDefault(0)
                Triple(time, ref.name.removePrefix(Constants.R_TAGS), GitTag(ref.name.removePrefix(Constants.R_TAGS), target.name, annotated, message))
            }.sortedWith(compareByDescending<Triple<Int, String, GitTag>> { it.first }.thenByDescending { it.second }).map { it.third }
        }
    }

    override suspend fun createTag(repoPath: String, name: String, message: String?, target: String?): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        require(Repository.isValidRefName(Constants.R_TAGS + name)) { Res.string(R.string.data_ungueltiger_tag_name_2, name) }
        check(repo.findRef(Constants.R_TAGS + name) == null) { Res.string(R.string.data_tag_existiert_bereits, name) }
        val id = repo.resolve(target ?: Constants.HEAD) ?: error(Res.string(R.string.data_noch_kein_commit_vorhanden))
        val annotated = !message.isNullOrBlank()
        val cmd = git.tag().setName(name).setAnnotated(annotated).setSigned(false)
        RevWalk(repo).use { cmd.setObjectId(it.parseAny(id)) }
        if (annotated) {
            val ident = applyIdentity(git) ?: throw IllegalStateException(Res.string(R.string.data_fuer_annotierte_tags_zuerst_name))
            cmd.setTagger(ident).setMessage(message!!.trim())
        }
        cmd.call()
        Unit
    }

    override suspend fun deleteTag(repoPath: String, name: String): Result<Unit> = git(repoPath) { git ->
        git.tagDelete().setTags(Constants.R_TAGS + name).call()
        Unit
    }

    override suspend fun pushTag(repoPath: String, name: String): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        check(repo.findRef(Constants.R_TAGS + name) != null) { Res.string(R.string.data_tag_existiert_nicht, name) }
        val remote = remoteName(repo, repo.branch.takeIf { repo.fullBranch?.startsWith(Constants.R_HEADS) == true })
        val url = remoteUrl(repo, remote) ?: error(Res.string(R.string.data_kein_remote_konfiguriert_git_panel, remote))
        val creds = provider(url)
        val results = git.push().setRemote(remote)
            .setRefSpecs(RefSpec("${Constants.R_TAGS}$name:${Constants.R_TAGS}$name"))
            .configure(creds, sshDirFor(url))
            .call()
        checkPushResults(results)
        Unit
    }

    // ---------------------------------------------------------------- Commit-Details, Verlauf, Blame

    private fun commitDiffEntries(repo: Repository, df: DiffFormatter, c: RevCommit): List<DiffEntry> {
        val parentTree = if (c.parentCount > 0) RevWalk(repo).use { it.parseCommit(c.getParent(0)).tree } else null
        return df.scan(parentTree, c.tree)
    }

    private fun newFormatter(repo: Repository, out: java.io.OutputStream = org.eclipse.jgit.util.io.NullOutputStream.INSTANCE): DiffFormatter =
        DiffFormatter(out).apply {
            setRepository(repo)
            setContext(3)
            isDetectRenames = true
        }

    override suspend fun commitDetail(repoPath: String, hash: String): Result<GitCommitDetail> = git(repoPath) { git ->
        val repo = git.repository
        val id = repo.resolve(hash) ?: error(Res.string(R.string.data_commit_nicht_gefunden, hash))
        val (refs, _) = collectRefs(repo)
        RevWalk(repo).use { walk ->
            val c = walk.parseCommit(id)
            val files = newFormatter(repo).use { df ->
                commitDiffEntries(repo, df, c).map { e ->
                    val kind = when (e.changeType) {
                        DiffEntry.ChangeType.ADD -> GitChangeKind.ADDED
                        DiffEntry.ChangeType.DELETE -> GitChangeKind.DELETED
                        DiffEntry.ChangeType.RENAME -> GitChangeKind.RENAMED
                        DiffEntry.ChangeType.COPY -> GitChangeKind.COPIED
                        else -> GitChangeKind.MODIFIED
                    }
                    val path = if (e.changeType == DiffEntry.ChangeType.DELETE) e.oldPath else e.newPath
                    GitChangedFile(path, e.oldPath.takeIf { kind == GitChangeKind.RENAMED || kind == GitChangeKind.COPIED }, kind)
                }.sortedBy { it.path }
            }
            GitCommitDetail(
                info = toInfo(c, refs[c.id].orEmpty()),
                fullMessage = c.fullMessage.trim(),
                committerName = c.committerIdent.name,
                files = files,
                isMerge = c.parentCount > 1,
            )
        }
    }

    override suspend fun commitDiff(repoPath: String, hash: String, path: String?): Result<String> = git(repoPath) { git ->
        val repo = git.repository
        val id = repo.resolve(hash) ?: error(Res.string(R.string.data_commit_nicht_gefunden, hash))
        val out = ByteArrayOutputStream()
        RevWalk(repo).use { walk ->
            val c = walk.parseCommit(id)
            newFormatter(repo, out).use { df ->
                if (path != null) df.pathFilter = PathFilter.create(path)
                df.format(commitDiffEntries(repo, df, c))
                df.flush()
            }
        }
        out.toByteArray().toString(Charsets.UTF_8)
    }

    override suspend fun fileHistory(repoPath: String, path: String, limit: Int): Result<List<GitCommitInfo>> = git(repoPath) { git ->
        if (!hasCommits(git.repository)) return@git emptyList()
        git.log().addPath(path).setMaxCount(limit).call().map { toInfo(it, emptyList()) }
    }

    override suspend fun blame(repoPath: String, path: String): Result<List<GitBlameLine>> = git(repoPath) { git ->
        val repo = git.repository
        val head = repo.resolve(Constants.HEAD) ?: error(Res.string(R.string.data_noch_kein_commit_vorhanden))
        val result = git.blame().setFilePath(path).setStartCommit(head).setFollowFileRenames(true).call()
            ?: error(Res.string(R.string.data_ist_im_letzten_commit_nicht, path))
        val contents = result.resultContents
        (0 until contents.size()).map { i ->
            val commit = result.getSourceCommit(i)
            val author = result.getSourceAuthor(i)
            GitBlameLine(
                lineNumber = i + 1,
                shortHash = commit?.name?.take(7) ?: "-------",
                commitHash = commit?.name.orEmpty(),
                author = author?.name.orEmpty(),
                timestampEpochMillis = author?.`when`?.time ?: 0L,
                text = contents.getString(i),
            )
        }
    }

    // ---------------------------------------------------------------- Hunks, Konflikte, Ignore

    private fun readBlob(repo: Repository, id: ObjectId): ByteArray = repo.open(id).bytes

    private fun decodeUtf8(bytes: ByteArray, path: String): String {
        val text = String(bytes, Charsets.UTF_8)
        check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) { Res.string(R.string.data_ist_nicht_utf_8_kodiert, path) }
        return text
    }

    /** Schreibt [bytes] als Blob in den Index; `null` entfernt den Eintrag. Dateimodus bleibt erhalten. */
    private fun writeIndex(repo: Repository, path: String, bytes: ByteArray?) {
        val blob = bytes?.let { b -> repo.newObjectInserter().use { ins -> ins.insert(Constants.OBJ_BLOB, b).also { ins.flush() } } }
        val dc = repo.lockDirCache()
        try {
            val editor = dc.editor()
            val mode = dc.getEntry(path)?.fileMode ?: FileMode.REGULAR_FILE
            if (blob == null) {
                editor.add(DirCacheEditor.DeletePath(path))
            } else {
                val size = bytes.size
                editor.add(object : DirCacheEditor.PathEdit(path) {
                    override fun apply(ent: DirCacheEntry) {
                        ent.fileMode = mode
                        ent.setObjectId(blob)
                        ent.length = size
                    }
                })
            }
            editor.commit()
        } finally {
            dc.unlock()
        }
    }

    override suspend fun applyHunks(repoPath: String, path: String, hunkIndices: List<Int>, action: GitHunkAction): Result<Unit> = git(repoPath) { git ->
        require(hunkIndices.isNotEmpty()) { Res.string(R.string.data_kein_hunk_gewaehlt) }
        val repo = git.repository
        val file = File(repo.workTree, path)
        val status = git.status().call()

        // Ganze Datei, wenn es keine Index-/HEAD-Basis gibt
        if (action != GitHunkAction.UNSTAGE && path in status.untracked) {
            if (action == GitHunkAction.STAGE) git.add().addFilepattern(path).call() else file.delete()
            return@git Unit
        }
        if (action == GitHunkAction.UNSTAGE && !hasCommits(repo)) {
            git.rm().setCached(true).addFilepattern(path).call()
            return@git Unit
        }

        val diffText = computeDiff(git, path, staged = action == GitHunkAction.UNSTAGE)
        val diffFile = UnifiedDiffParser.parse(diffText).firstOrNull() ?: error(Res.string(R.string.data_keine_aenderungen_in, path))
        check(!diffFile.isBinary) { Res.string(R.string.data_binaerdateien_lassen_sich_nicht_hunk) }
        val hunks = diffFile.hunks

        val indexId = repo.readDirCache().getEntry(path)?.objectId
        val indexText = indexId?.let { decodeUtf8(readBlob(repo, it), path) } ?: ""

        when (action) {
            GitHunkAction.STAGE -> {
                val result = HunkPatcher.apply(indexText, hunks, hunkIndices, HunkPatcher.Direction.FORWARD)
                val gone = result.isEmpty() && !file.exists()
                writeIndex(repo, path, if (gone) null else result.toByteArray(Charsets.UTF_8))
            }
            GitHunkAction.UNSTAGE -> {
                val result = HunkPatcher.apply(indexText, hunks, hunkIndices, HunkPatcher.Direction.REVERSE)
                val inHead = repo.resolve("${Constants.HEAD}:$path") != null
                writeIndex(repo, path, if (result.isEmpty() && !inHead) null else result.toByteArray(Charsets.UTF_8))
            }
            GitHunkAction.DISCARD -> {
                val current = if (file.exists()) decodeUtf8(file.readBytes(), path) else ""
                val result = HunkPatcher.apply(current, hunks, hunkIndices, HunkPatcher.Direction.REVERSE)
                if (result.isEmpty() && indexId == null) file.delete()
                else { file.parentFile?.mkdirs(); file.writeBytes(result.toByteArray(Charsets.UTF_8)) }
            }
        }
        Unit
    }

    override suspend fun resolveConflict(repoPath: String, path: String, side: GitConflictSide): Result<Unit> = git(repoPath) { git ->
        val repo = git.repository
        val wantedStage = if (side == GitConflictSide.OURS) DirCacheEntry.STAGE_2 else DirCacheEntry.STAGE_3
        val entries = ArrayList<DirCacheEntry>()
        repo.readDirCache().let { dc ->
            var i = dc.findEntry(path)
            while (i >= 0 && i < dc.entryCount && dc.getEntry(i).pathString == path) entries += dc.getEntry(i++)
        }
        check(entries.any { it.stage != DirCacheEntry.STAGE_0 }) { Res.string(R.string.data_ist_nicht_im_konflikt, path) }
        if (entries.none { it.stage == wantedStage }) {
            // Diese Seite hat die Datei gelöscht → Löschung übernehmen
            git.rm().addFilepattern(path).call()
        } else {
            git.checkout().setStage(if (side == GitConflictSide.OURS) CheckoutCommand.Stage.OURS else CheckoutCommand.Stage.THEIRS)
                .addPath(path).call()
            git.add().addFilepattern(path).call()
        }
        Unit
    }

    override suspend fun addToGitignore(repoPath: String, pattern: String): Result<Unit> = git(repoPath) { git ->
        val p = pattern.trim()
        require(p.isNotEmpty() && !p.contains('\n')) { Res.string(R.string.data_ungueltiges_muster) }
        val f = File(git.repository.workTree, ".gitignore")
        val existing = if (f.exists()) f.readText() else ""
        if (existing.lineSequence().any { it.trim() == p }) return@git Unit
        val prefix = if (existing.isEmpty() || existing.endsWith("\n")) "" else "\n"
        f.appendText("$prefix$p\n")
        Unit
    }

    // ---------------------------------------------------------------- Submodule, Bisect, LFS

    override suspend fun submodules(repoPath: String): Result<List<com.codeforge.core.domain.model.GitSubmodule>> =
        git(repoPath) { git -> GitSubmoduleOps.list(git) }

    override suspend fun updateSubmodules(repoPath: String, paths: List<String>): Result<List<String>> = git(repoPath) { git ->
        val init = git.submoduleInit()
        paths.forEach(init::addPath)
        init.call()
        val url = git.repository.config.getString("remote", Constants.DEFAULT_REMOTE_NAME, "url")
        git.submoduleUpdate()
            .apply { paths.forEach(::addPath) }
            .configure(provider(url), sshDirFor(url))
            .call()
            .toList()
    }

    override suspend fun syncSubmodules(repoPath: String): Result<Unit> = git(repoPath) { git ->
        git.submoduleSync().call()
        Unit
    }

    override suspend fun bisectState(repoPath: String): Result<com.codeforge.core.domain.model.GitBisectState> =
        git(repoPath) { git -> GitBisect.state(git, infoFn(git.repository)) }

    override suspend fun bisectStart(repoPath: String, bad: String, good: String): Result<com.codeforge.core.domain.model.GitBisectState> =
        git(repoPath) { git -> GitBisect.start(git, bad, good, infoFn(git.repository)) }

    override suspend fun bisectMark(
        repoPath: String,
        mark: com.codeforge.core.domain.model.GitBisectMark,
    ): Result<com.codeforge.core.domain.model.GitBisectState> =
        git(repoPath) { git -> GitBisect.mark(git, mark, infoFn(git.repository)) }

    override suspend fun bisectReset(repoPath: String): Result<Unit> = git(repoPath) { git -> GitBisect.reset(git) }

    override suspend fun fetchLfs(repoPath: String): Result<List<String>> = git(repoPath) { git -> GitLfs.fetchPointers(git) }

    private companion object {
        const val MAX_SYNTHETIC_LINES = 5_000
    }
}

// HEAD zeigt symbolisch auf den Standard-Branch; ohne Symref-Angabe des Servers über die gleiche Commit-ID.
internal fun remoteBranchesOf(refs: Map<String, org.eclipse.jgit.lib.Ref>): GitRemoteBranches {
    val heads = refs.filterKeys { it.startsWith(Constants.R_HEADS) }
    val branches = heads.keys.map { it.removePrefix(Constants.R_HEADS) }.sorted()
    val head = refs["HEAD"]
    val default = when {
        head == null -> null
        head.isSymbolic -> head.target.name.removePrefix(Constants.R_HEADS)
        else -> branches.firstOrNull { heads[Constants.R_HEADS + it]?.objectId == head.objectId }
    }
    return GitRemoteBranches(branches, default?.takeIf { it in branches })
}

