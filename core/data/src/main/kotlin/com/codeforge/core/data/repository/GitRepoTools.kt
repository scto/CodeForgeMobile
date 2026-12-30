// Modul: :core:data
package com.codeforge.core.data.repository

import com.codeforge.core.domain.model.GitBisectMark
import com.codeforge.core.domain.model.GitBisectState
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitSubmodule
import com.codeforge.core.domain.model.GitSubmoduleState
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lfs.BuiltinLFS
import org.eclipse.jgit.lib.ConfigConstants
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevSort
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.submodule.SubmoduleStatusType
import org.eclipse.jgit.submodule.SubmoduleWalk
import java.io.File

/** Submodule: Status, `update --init`, `sync`. */
internal object GitSubmoduleOps {

    /** Alle Submodule mit Zustand. */
    fun list(git: Git): List<GitSubmodule> {
        val urls = HashMap<String, String?>()
        SubmoduleWalk.forIndex(git.repository).use { walk ->
            while (walk.next()) urls[walk.path] = walk.modulesUrl ?: walk.configUrl
        }
        return git.submoduleStatus().call().map { (path, s) ->
            GitSubmodule(
                path = path,
                url = urls[path],
                expected = s.indexId?.name,
                actual = s.headId?.takeUnless { it == ObjectId.zeroId() }?.name,
                state = when (s.type) {
                    SubmoduleStatusType.UNINITIALIZED -> GitSubmoduleState.UNINITIALIZED
                    SubmoduleStatusType.REV_CHECKED_OUT -> GitSubmoduleState.REVISION_CHANGED
                    SubmoduleStatusType.INITIALIZED -> GitSubmoduleState.UP_TO_DATE
                    else -> GitSubmoduleState.MISSING
                },
            )
        }.sortedBy { it.path }
    }
}

/**
 * `git bisect` nachgebaut (JGit kennt es nicht): Zustand in `.git/codeforge-bisect`, Prüf-Commits werden losgelöst
 * ausgecheckt. Der nächste Kandidat ist die Mitte der noch möglichen Commits (Topologie, neueste zuerst).
 */
internal object GitBisect {

    private const val FILE = "codeforge-bisect"
    private const val KEY_START = "start"
    private const val KEY_BAD = "bad"
    private const val KEY_GOOD = "good"
    private const val KEY_SKIP = "skip"

    private data class Stored(val start: String, val bad: String, val goods: List<String>, val skips: List<String>)

    private fun file(repo: Repository) = File(repo.directory, FILE)

    private fun read(repo: Repository): Stored? {
        val f = file(repo).takeIf { it.isFile } ?: return null
        val lines = f.readLines().mapNotNull { l -> l.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }
        fun all(key: String) = lines.filter { it.first == key }.map { it.second }
        val start = all(KEY_START).firstOrNull()
        val bad = all(KEY_BAD).firstOrNull()
        return if (start == null || bad == null) null else Stored(start, bad, all(KEY_GOOD), all(KEY_SKIP))
    }

    private fun write(repo: Repository, s: Stored) {
        val text = buildString {
            appendLine("$KEY_START=${s.start}")
            appendLine("$KEY_BAD=${s.bad}")
            s.goods.forEach { appendLine("$KEY_GOOD=$it") }
            s.skips.forEach { appendLine("$KEY_SKIP=$it") }
        }
        file(repo).writeText(text)
    }

    private fun resolve(repo: Repository, rev: String): ObjectId =
        repo.resolve(rev) ?: error(Res.string(R.string.data_commit_nicht_gefunden, rev))

    /** Aktueller Stand; ohne laufende Suche ein leerer Zustand. */
    fun state(git: Git, info: (RevCommit) -> GitCommitInfo): GitBisectState {
        val s = read(git.repository) ?: return GitBisectState()
        return evaluate(git.repository, s, info).first
    }

    /** Startet die Suche und checkt den ersten Prüf-Commit aus. */
    fun start(git: Git, bad: String, good: String, info: (RevCommit) -> GitCommitInfo): GitBisectState {
        val repo = git.repository
        check(read(repo) == null) { Res.string(R.string.data_bisect_laeuft_bereits) }
        val badId = resolve(repo, bad)
        val goodId = resolve(repo, good)
        RevWalk(repo).use { w ->
            check(w.isMergedInto(w.parseCommit(goodId), w.parseCommit(badId)) && goodId != badId) {
                Res.string(R.string.data_bisect_gut_kein_vorfahr)
            }
        }
        val start = repo.fullBranch?.takeIf { it.startsWith(Constants.R_HEADS) } ?: resolve(repo, Constants.HEAD).name
        val s = Stored(start, badId.name, listOf(goodId.name), emptyList())
        write(repo, s)
        return checkoutNext(git, s, info)
    }

    /** Markiert den ausgecheckten Commit und checkt den nächsten aus (oder meldet den Schuldigen). */
    fun mark(git: Git, mark: GitBisectMark, info: (RevCommit) -> GitCommitInfo): GitBisectState {
        val repo = git.repository
        val s = read(repo) ?: error(Res.string(R.string.data_bisect_laeuft_nicht))
        val head = resolve(repo, Constants.HEAD).name
        val next = when (mark) {
            GitBisectMark.GOOD -> s.copy(goods = s.goods + head)
            GitBisectMark.BAD -> s.copy(bad = head)
            GitBisectMark.SKIP -> s.copy(skips = s.skips + head)
        }
        write(repo, next)
        return checkoutNext(git, next, info)
    }

    /** Beendet die Suche und kehrt zum Ausgangspunkt zurück. */
    fun reset(git: Git) {
        val repo = git.repository
        val s = read(repo) ?: return
        git.checkout().setName(Repository.shortenRefName(s.start)).call()
        file(repo).delete()
    }

    private fun checkoutNext(git: Git, s: Stored, info: (RevCommit) -> GitCommitInfo): GitBisectState {
        val (state, next) = evaluate(git.repository, s, info)
        val target = next ?: state.culprit?.hash
        if (target != null && target != git.repository.resolve(Constants.HEAD)?.name) {
            git.checkout().setName(target).call()
        }
        return state.copy(current = state.current ?: state.culprit)
    }

    // Liefert den Zustand und den nächsten zu prüfenden Commit (null = Suche beendet).
    private fun evaluate(repo: Repository, s: Stored, info: (RevCommit) -> GitCommitInfo): Pair<GitBisectState, String?> =
        RevWalk(repo).use { w ->
            w.sort(RevSort.TOPO)
            w.markStart(w.parseCommit(ObjectId.fromString(s.bad)))
            s.goods.forEach { w.markUninteresting(w.parseCommit(ObjectId.fromString(it))) }
            val candidates = w.toList()
            val testable = candidates.filter { it.name != s.bad && it.name !in s.skips }
            val base = GitBisectState(running = true, bad = s.bad, goods = s.goods, skipped = s.skips, remaining = candidates.size)
            if (testable.isEmpty()) {
                val culprit = candidates.firstOrNull { it.name == s.bad }?.let(info)
                base.copy(culprit = culprit) to null
            } else {
                val pick = testable[testable.size / 2]
                base.copy(current = info(pick)) to pick.name
            }
        }
}

/** Git LFS über den in JGit eingebauten Filter (ohne externes `git-lfs`). */
internal object GitLfs {

    private const val LFS = "lfs"
    private const val POINTER_PREFIX = "version https://git-lfs.github.com/spec/v1"
    private const val POINTER_MAX_SIZE = 1024L

    @Volatile private var registered = false

    /** Registriert die eingebauten LFS-Filter einmalig. */
    fun register() {
        if (registered) return
        synchronized(this) {
            if (!registered) {
                BuiltinLFS.register()
                registered = true
            }
        }
    }

    /** `true`, wenn `.gitattributes` des Repositories LFS verwendet. */
    fun usesLfs(repo: Repository): Boolean {
        val attrs = File(repo.workTree, Constants.DOT_GIT_ATTRIBUTES).takeIf { it.isFile } ?: return false
        return attrs.readText().contains("filter=$LFS")
    }

    /** Schaltet die eingebauten LFS-Filter für dieses Repository ein, falls es LFS nutzt. */
    fun ensureConfig(repo: Repository) {
        if (!usesLfs(repo)) return
        val cfg = repo.config
        if (cfg.getBoolean(ConfigConstants.CONFIG_FILTER_SECTION, LFS, ConfigConstants.CONFIG_KEY_USEJGITBUILTIN, false)) return
        register()
        cfg.setBoolean(ConfigConstants.CONFIG_FILTER_SECTION, LFS, ConfigConstants.CONFIG_KEY_USEJGITBUILTIN, true)
        cfg.setBoolean(ConfigConstants.CONFIG_FILTER_SECTION, LFS, ConfigConstants.CONFIG_KEY_REQUIRED, true)
        cfg.save()
    }

    /** Ersetzt LFS-Zeiger im Arbeitsbaum durch die echten Dateien (Download über den LFS-Server); liefert die Pfade. */
    fun fetchPointers(git: Git): List<String> {
        val repo = git.repository
        if (!usesLfs(repo)) return emptyList()
        ensureConfig(repo)
        val pointers = repo.readDirCache().let { dc -> (0 until dc.entryCount).map { dc.getEntry(it).pathString } }
            .filter { path -> File(repo.workTree, path).let { it.isFile && it.length() <= POINTER_MAX_SIZE && isPointer(it) } }
        if (pointers.isNotEmpty()) {
            pointers.forEach { File(repo.workTree, it).delete() }
            git.checkout().addPaths(pointers).call()
        }
        return pointers
    }

    private fun isPointer(file: File): Boolean = file.bufferedReader().use { it.readLine() } == POINTER_PREFIX
}
