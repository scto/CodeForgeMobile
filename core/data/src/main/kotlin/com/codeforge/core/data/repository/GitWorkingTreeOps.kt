// Modul: :core:data
package com.codeforge.core.data.repository

import com.codeforge.core.data.git.GitLineDiff
import com.codeforge.core.domain.model.DiffHunk
import com.codeforge.core.domain.model.GitConflictSide
import com.codeforge.core.domain.model.GitHunkAction
import com.codeforge.core.domain.model.GitLineChange
import com.codeforge.core.domain.model.HunkPatcher
import com.codeforge.core.domain.model.UnifiedDiffParser
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import org.eclipse.jgit.api.CheckoutCommand
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.dircache.DirCacheEditor
import org.eclipse.jgit.dircache.DirCacheEntry
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.FileMode
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.treewalk.TreeWalk
import org.eclipse.jgit.treewalk.filter.PathFilter
import java.io.ByteArrayOutputStream
import java.io.File

/** Arbeitsbaum und Index: Diffs, Zeilenänderungen, Hunk-Staging und Konfliktlösung (aus `GitRepositoryImpl`). */
internal object GitWorkingTreeOps {

    private const val MAX_SYNTHETIC_LINES = 5_000

    private fun hasCommits(repo: Repository): Boolean = repo.resolve(Constants.HEAD) != null

    /** Geänderte Zeilen von [file] gegenüber HEAD (Editor-Rinne). */
    fun lineChanges(git: Git, file: File): List<GitLineChange> {
        val repo = git.repository
        if (!file.isFile) return emptyList()
        val rel = file.relativeTo(repo.workTree).path.replace(File.separatorChar, '/')
        val head = runCatching {
            val commitId = repo.resolve(Constants.HEAD) ?: return@runCatching null
            RevWalk(repo).use { walk ->
                val tree = walk.parseCommit(commitId).tree
                TreeWalk.forPath(repo, rel, tree)?.let { tw -> repo.open(tw.getObjectId(0)).bytes }
            }
        }.getOrNull()
        return GitLineDiff.compute(head, file.readBytes())
    }

    /** Diff von Arbeitsbaum oder Index ([staged]); neue Dateien als synthetischer Diff. */
    fun computeDiff(git: Git, path: String?, staged: Boolean): String {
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
        sb.append("--- /dev/null\n").append("+++ b/$path\n").append("@@ -0,0 +1,${capped.size} @@\n")
        capped.forEach { sb.append('+').append(it.removeSuffix("\r")).append('\n') }
        if (lines.size > capped.size) sb.append("+… (${lines.size - capped.size} weitere Zeilen)\n")
        return sb.toString()
    }

    private fun readBlob(repo: Repository, id: ObjectId): ByteArray = repo.open(id).bytes

    private fun decodeUtf8(bytes: ByteArray, path: String): String {
        val text = String(bytes, Charsets.UTF_8)
        check(text.toByteArray(Charsets.UTF_8).contentEquals(bytes)) { Res.string(R.string.data_ist_nicht_utf_8_kodiert, path) }
        return text
    }

    // Schreibt bytes als Blob in den Index; null entfernt den Eintrag. Dateimodus bleibt erhalten.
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

    /** Hunks stagen, unstagen oder verwerfen (Index/Datei direkt bearbeitet, Dateimodus bleibt). */
    fun applyHunks(git: Git, path: String, hunkIndices: List<Int>, action: GitHunkAction) {
        require(hunkIndices.isNotEmpty()) { Res.string(R.string.data_kein_hunk_gewaehlt) }
        if (applyWholeFile(git, path, action)) return
        val repo = git.repository
        val diffText = computeDiff(git, path, staged = action == GitHunkAction.UNSTAGE)
        val diffFile = UnifiedDiffParser.parse(diffText).firstOrNull() ?: error(Res.string(R.string.data_keine_aenderungen_in, path))
        check(!diffFile.isBinary) { Res.string(R.string.data_binaerdateien_lassen_sich_nicht_hunk) }
        val indexId = repo.readDirCache().getEntry(path)?.objectId
        val indexText = indexId?.let { decodeUtf8(readBlob(repo, it), path) }.orEmpty()
        val file = File(repo.workTree, path)
        when (action) {
            GitHunkAction.STAGE -> {
                val result = HunkPatcher.apply(indexText, diffFile.hunks, hunkIndices, HunkPatcher.Direction.FORWARD)
                val gone = result.isEmpty() && !file.exists()
                writeIndex(repo, path, if (gone) null else result.toByteArray(Charsets.UTF_8))
            }
            GitHunkAction.UNSTAGE -> {
                val result = HunkPatcher.apply(indexText, diffFile.hunks, hunkIndices, HunkPatcher.Direction.REVERSE)
                val inHead = repo.resolve("${Constants.HEAD}:$path") != null
                writeIndex(repo, path, if (result.isEmpty() && !inHead) null else result.toByteArray(Charsets.UTF_8))
            }
            GitHunkAction.DISCARD -> {
                discardHunks(file, path, diffFile.hunks, hunkIndices, keepEmpty = indexId != null)
            }
        }
    }

    // Ganze Datei, wenn es keine Index-/HEAD-Basis gibt; true = erledigt.
    private fun applyWholeFile(git: Git, path: String, action: GitHunkAction): Boolean {
        val untracked = action != GitHunkAction.UNSTAGE && path in git.status().call().untracked
        when {
            untracked && action == GitHunkAction.STAGE -> git.add().addFilepattern(path).call()
            untracked -> File(git.repository.workTree, path).delete()
            action == GitHunkAction.UNSTAGE && !hasCommits(git.repository) -> git.rm().setCached(true).addFilepattern(path).call()
            else -> return false
        }
        return true
    }

    private fun discardHunks(file: File, path: String, hunks: List<DiffHunk>, indices: List<Int>, keepEmpty: Boolean) {
        val current = if (file.exists()) decodeUtf8(file.readBytes(), path) else ""
        val result = HunkPatcher.apply(current, hunks, indices, HunkPatcher.Direction.REVERSE)
        if (result.isEmpty() && !keepEmpty) {
            file.delete()
        } else {
            file.parentFile?.mkdirs()
            file.writeBytes(result.toByteArray(Charsets.UTF_8))
        }
    }

    /** Konflikt mit einer Seite lösen; hat diese Seite gelöscht, wird die Löschung übernommen. */
    fun resolveConflict(git: Git, path: String, side: GitConflictSide) {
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
            val stage = if (side == GitConflictSide.OURS) CheckoutCommand.Stage.OURS else CheckoutCommand.Stage.THEIRS
            git.checkout()
                .setStage(stage)
                .addPath(path)
                .call()
            git.add().addFilepattern(path).call()
        }
    }
}
