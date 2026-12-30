package com.codeforge.core.data.repository

import com.codeforge.core.domain.model.GitApplyResult
import com.codeforge.core.domain.model.GitChangeKind
import com.codeforge.core.domain.model.GitChangedFile
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitCompareResult
import com.codeforge.core.domain.model.GitLogQuery
import com.codeforge.core.domain.model.GitRebaseAction
import com.codeforge.core.domain.model.GitRebaseStep
import com.codeforge.core.domain.model.GitReflogEntry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.RebaseCommand
import org.eclipse.jgit.api.RebaseResult
import org.eclipse.jgit.diff.DiffEntry
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.RebaseTodoLine
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevSort
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.revwalk.filter.AndRevFilter
import org.eclipse.jgit.revwalk.filter.AuthorRevFilter
import org.eclipse.jgit.revwalk.filter.MessageRevFilter
import org.eclipse.jgit.revwalk.filter.RevFilter
import org.eclipse.jgit.treewalk.filter.AndTreeFilter
import org.eclipse.jgit.treewalk.filter.PathFilterGroup
import org.eclipse.jgit.treewalk.filter.TreeFilter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Locale

/** Verlauf-Werkzeuge: Reflog, Suche, Vergleich, interaktiver Rebase, `format-patch` und `apply`. */
internal object GitHistoryOps {

    private const val DIFF_CONTEXT = 3
    private val PATCH_SIGNATURE = """
        |-- 
        |CodeForgeMobile
        |
        |
    """.trimMargin()

    private fun resolve(repo: Repository, rev: String): ObjectId =
        repo.resolve(rev) ?: error(Res.string(R.string.data_commit_nicht_gefunden, rev))

    /** Reflog von HEAD (neueste zuerst). */
    fun reflog(git: Git, limit: Int): List<GitReflogEntry> {
        if (git.repository.resolve(Constants.HEAD) == null) return emptyList()
        return git.reflog().call().take(limit).mapIndexed { i, e ->
            GitReflogEntry(
                index = i,
                hash = e.newId.name,
                shortHash = e.newId.name.take(7),
                message = e.comment.orEmpty(),
                timestampEpochMillis = e.who?.`when`?.time ?: 0L,
            )
        }
    }

    /** Commits nach [query]; Text und Autor ohne Groß-/Kleinschreibung, Pfad als Datei oder Ordner. */
    fun searchLog(git: Git, query: GitLogQuery, limit: Int, toInfo: (RevCommit) -> GitCommitInfo): List<GitCommitInfo> {
        val repo = git.repository
        if (repo.resolve(Constants.HEAD) == null) return emptyList()
        RevWalk(repo).use { walk ->
            val start = query.revision?.takeIf { it.isNotBlank() }
            if (start != null) {
                walk.markStart(walk.parseCommit(resolve(repo, start)))
            } else {
                repo.refDatabase.getRefsByPrefix(Constants.R_HEADS, Constants.R_REMOTES, Constants.R_TAGS).forEach { ref ->
                    val id = repo.refDatabase.peel(ref).let { it.peeledObjectId ?: it.objectId } ?: return@forEach
                    runCatching { walk.markStart(walk.parseCommit(id)) }
                }
                walk.markStart(walk.parseCommit(repo.resolve(Constants.HEAD)))
            }
            val filters = buildList<RevFilter> {
                if (query.text.isNotBlank()) add(MessageRevFilter.create(query.text.trim()))
                if (query.author.isNotBlank()) add(AuthorRevFilter.create(query.author.trim()))
            }
            walk.revFilter = when (filters.size) {
                0 -> RevFilter.ALL
                1 -> filters[0]
                else -> AndRevFilter.create(filters)
            }
            if (query.path.isNotBlank()) {
                walk.setTreeFilter(AndTreeFilter.create(PathFilterGroup.createFromStrings(query.path.trim().trimEnd('/')), TreeFilter.ANY_DIFF))
            }
            walk.sort(RevSort.COMMIT_TIME_DESC)
            return walk.asSequence().take(limit).map(toInfo).toList()
        }
    }

    /** Vergleich wie ein Pull-Request (drei Punkte): Commits auf beiden Seiten und Dateien seit der Basis. */
    fun compare(git: Git, base: String, target: String, toInfo: (RevCommit) -> GitCommitInfo): GitCompareResult {
        val repo = git.repository
        val baseId = resolve(repo, base)
        val targetId = resolve(repo, target)
        RevWalk(repo).use { walk ->
            val mergeBase = mergeBase(walk, baseId, targetId)
            val ahead = onlyIn(repo, targetId, baseId, toInfo)
            val behind = onlyIn(repo, baseId, targetId, toInfo)
            val files = DiffFormatter(org.eclipse.jgit.util.io.NullOutputStream.INSTANCE).use { df ->
                df.setRepository(repo)
                df.isDetectRenames = true
                val from = mergeBase?.let { walk.parseCommit(it).tree }
                df.scan(from, walk.parseCommit(targetId).tree).map(::changedFile).sortedBy { it.path }
            }
            return GitCompareResult(base, target, mergeBase?.name, ahead, behind, files)
        }
    }

    /** Unified Diff von der gemeinsamen Basis bis [target]. */
    fun compareDiff(git: Git, base: String, target: String, path: String?): String {
        val repo = git.repository
        val out = ByteArrayOutputStream()
        RevWalk(repo).use { walk ->
            val targetId = resolve(repo, target)
            val mergeBase = mergeBase(walk, resolve(repo, base), targetId)
            DiffFormatter(out).use { df ->
                df.setRepository(repo)
                df.setContext(DIFF_CONTEXT)
                df.isDetectRenames = true
                if (path != null) df.pathFilter = PathFilterGroup.createFromStrings(path)
                df.format(mergeBase?.let { walk.parseCommit(it).tree }, walk.parseCommit(targetId).tree)
                df.flush()
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun mergeBase(walk: RevWalk, a: ObjectId, b: ObjectId): ObjectId? {
        walk.reset()
        walk.revFilter = RevFilter.MERGE_BASE
        walk.markStart(walk.parseCommit(a))
        walk.markStart(walk.parseCommit(b))
        val base = walk.next()?.id
        walk.reset()
        walk.revFilter = RevFilter.ALL
        return base
    }

    private fun onlyIn(repo: Repository, include: ObjectId, exclude: ObjectId, toInfo: (RevCommit) -> GitCommitInfo): List<GitCommitInfo> =
        RevWalk(repo).use { w ->
            w.markStart(w.parseCommit(include))
            w.markUninteresting(w.parseCommit(exclude))
            w.sort(RevSort.TOPO)
            w.map(toInfo)
        }

    private fun changedFile(e: DiffEntry): GitChangedFile {
        val kind = when (e.changeType) {
            DiffEntry.ChangeType.ADD -> GitChangeKind.ADDED
            DiffEntry.ChangeType.DELETE -> GitChangeKind.DELETED
            DiffEntry.ChangeType.RENAME -> GitChangeKind.RENAMED
            DiffEntry.ChangeType.COPY -> GitChangeKind.COPIED
            else -> GitChangeKind.MODIFIED
        }
        val path = if (e.changeType == DiffEntry.ChangeType.DELETE) e.oldPath else e.newPath
        return GitChangedFile(path, e.oldPath.takeIf { kind == GitChangeKind.RENAMED || kind == GitChangeKind.COPIED }, kind)
    }

    /** Commits von [base] (exklusiv) bis HEAD, älteste zuerst; Merge-Commits werden wie bei `git rebase` übersprungen. */
    fun rebasePlan(git: Git, base: String, toInfo: (RevCommit) -> GitCommitInfo): List<GitCommitInfo> {
        val repo = git.repository
        return onlyIn(repo, resolve(repo, Constants.HEAD), resolve(repo, base), toInfo)
            .filter { it.parents.size <= 1 }
            .reversed()
    }

    /**
     * Interaktiver Rebase: Reihenfolge und Aktionen aus [steps]; nicht genannte Commits werden verworfen.
     * Nachrichten für REWORD/SQUASH werden in Schrittfolge vergeben (JGit fragt sie in dieser Reihenfolge ab).
     */
    fun interactiveRebase(git: Git, base: String, steps: List<GitRebaseStep>): RebaseResult {
        require(steps.isNotEmpty())
        require(steps.first().action != GitRebaseAction.SQUASH && steps.first().action != GitRebaseAction.FIXUP) {
            Res.string(R.string.data_rebase_erster_schritt_squash)
        }
        val repo = git.repository
        val byShort = steps.associateBy { it.hash }
        val messages = ArrayDeque<String>()
        steps.filter { it.action == GitRebaseAction.REWORD || it.action == GitRebaseAction.SQUASH }
            .forEach { messages.add(it.message.orEmpty()) }
        val handler = object : RebaseCommand.InteractiveHandler {
            override fun prepareSteps(lines: MutableList<RebaseTodoLine>) {
                val original = lines.filter { it.action != RebaseTodoLine.Action.COMMENT }
                val resolved = original.associateBy { line ->
                    byShort.keys.firstOrNull { h -> h.startsWith(line.commit.name()) }
                }
                lines.clear()
                for (step in steps.filter { it.action != GitRebaseAction.DROP }) {
                    val line = resolved[step.hash] ?: continue
                    line.action = when (step.action) {
                        GitRebaseAction.REWORD -> RebaseTodoLine.Action.REWORD
                        GitRebaseAction.EDIT -> RebaseTodoLine.Action.EDIT
                        GitRebaseAction.SQUASH -> RebaseTodoLine.Action.SQUASH
                        GitRebaseAction.FIXUP -> RebaseTodoLine.Action.FIXUP
                        else -> RebaseTodoLine.Action.PICK
                    }
                    lines += line
                }
            }

            override fun modifyCommitMessage(commit: String): String =
                messages.pollFirst()?.takeIf { it.isNotBlank() } ?: commit
        }
        return git.rebase().setUpstream(resolve(repo, base)).runInteractively(handler).call()
    }

    /** Patches wie `git format-patch --stdout` (mbox) für [hashes] in dieser Reihenfolge. */
    fun formatPatch(git: Git, hashes: List<String>): String {
        val repo = git.repository
        val date = SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z", Locale.US)
        val out = StringBuilder()
        RevWalk(repo).use { walk ->
            hashes.forEachIndexed { i, h ->
                val c = walk.parseCommit(resolve(repo, h))
                val author = c.authorIdent
                date.timeZone = author.timeZone
                val subject = c.shortMessage
                val body = c.fullMessage.removePrefix(subject).trim()
                val numbered = if (hashes.size > 1) "[PATCH ${i + 1}/${hashes.size}]" else "[PATCH]"
                out.append("From ${c.name} Mon Sep 17 00:00:00 2001\n")
                    .append("From: ${author.name} <${author.emailAddress}>\n")
                    .append("Date: ${date.format(author.`when`)}\n")
                    .append("Subject: $numbered $subject\n\n")
                if (body.isNotEmpty()) out.append(body).append("\n")
                out.append("---\n")
                val diff = ByteArrayOutputStream()
                DiffFormatter(diff).use { df ->
                    df.setRepository(repo)
                    df.setContext(DIFF_CONTEXT)
                    val parent = if (c.parentCount > 0) walk.parseCommit(c.getParent(0)).tree else null
                    df.format(parent, c.tree)
                    df.flush()
                }
                out.append(diff.toString(Charsets.UTF_8.name())).append(PATCH_SIGNATURE)
            }
        }
        return out.toString()
    }

    /** Wendet [patch] an (Patch-Kopfzeilen aus `format-patch` werden übersprungen). */
    fun applyPatch(git: Git, patch: String): GitApplyResult {
        require(patch.contains("diff --git") || patch.contains("\n+++ ") || patch.startsWith("--- ")) {
            Res.string(R.string.data_patch_ungueltig)
        }
        val result = git.apply().setPatch(ByteArrayInputStream(patch.toByteArray(Charsets.UTF_8))).call()
        val updated = result.updatedFiles.map { it.relativeTo(git.repository.workTree).path.replace('\\', '/') }
        return GitApplyResult(updated = updated.sorted())
    }
}
