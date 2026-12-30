package com.codeforge.core.data.repository

import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.dircache.DirCacheEditor
import org.eclipse.jgit.dircache.DirCacheEntry
import java.io.File

/**
 * Index-Operationen, die JGit nicht direkt anbietet oder die zusätzliche Regeln brauchen:
 * `git rm`, `git rm --cached`, `git mv` und `git clean` mit Vorschau.
 */
internal object GitIndexOps {

    /**
     * Entfernt [paths] aus dem Index (`git rm`). [cached] = Datei bleibt erhalten und wird nur nicht mehr verfolgt
     * (`git rm --cached`); sonst wird sie auch gelöscht. Ordner werden rekursiv behandelt.
     */
    fun remove(git: Git, paths: List<String>, cached: Boolean) {
        require(paths.isNotEmpty())
        val rm = git.rm().setCached(cached)
        paths.forEach { rm.addFilepattern(it.trimEnd('/')) }
        rm.call()
    }

    /**
     * Verschiebt bzw. benennt [from] nach [to] um wie `git mv`: die Datei (sofern noch nicht verschoben) und alle
     * Index-Einträge darunter, mit Blob und Modus (auch 100755). Nicht verfolgte Dateien werden nur verschoben.
     * @return Zahl der verschobenen Index-Einträge.
     */
    fun move(git: Git, from: String, to: String): Int {
        val repo = git.repository
        val src = from.trimEnd('/')
        val dst = to.trimEnd('/')
        require(src.isNotEmpty() && dst.isNotEmpty() && src != dst)
        require(!dst.startsWith("$src/")) { Res.string(R.string.data_git_mv_ziel_im_quellordner, dst) }
        val srcFile = File(repo.workTree, src)
        val dstFile = File(repo.workTree, dst)
        if (srcFile.exists()) {
            check(!dstFile.exists()) { Res.string(R.string.data_git_mv_ziel_existiert, dst) }
            dstFile.parentFile?.mkdirs()
            check(srcFile.renameTo(dstFile)) { Res.string(R.string.data_git_mv_fehlgeschlagen, src, dst) }
        }
        val dc = repo.lockDirCache()
        try {
            val moves = ArrayList<DirCacheEntry>()
            for (i in 0 until dc.entryCount) {
                val e = dc.getEntry(i)
                val p = e.pathString
                if (e.stage == DirCacheEntry.STAGE_0 && (p == src || p.startsWith("$src/"))) moves += e
            }
            if (moves.isEmpty()) return 0
            val editor = dc.editor()
            for (e in moves) {
                val newPath = dst + e.pathString.removePrefix(src)
                editor.add(DirCacheEditor.DeletePath(e.pathString))
                editor.add(object : DirCacheEditor.PathEdit(newPath) {
                    override fun apply(ent: DirCacheEntry) {
                        ent.fileMode = e.fileMode
                        ent.setObjectId(e.objectId)
                        ent.length = e.length
                        ent.setLastModified(e.lastModifiedInstant)
                    }
                })
            }
            editor.commit()
            return moves.size
        } finally {
            dc.unlock()
        }
    }

    /**
     * Vorschau von `git clean`: nicht verfolgte Dateien (und mit [directories] Ordner), mit [ignored] auch ignorierte.
     */
    fun cleanPreview(git: Git, directories: Boolean, ignored: Boolean): List<String> =
        git.clean().setDryRun(true).setCleanDirectories(directories).setIgnore(!ignored).call().sorted()

    /**
     * Löscht die gewählten [paths] – aber nur solche, die auch in der Vorschau stehen (Schutz vor veralteten Listen).
     * @return die gelöschten Pfade.
     */
    fun clean(git: Git, paths: Collection<String>, directories: Boolean, ignored: Boolean): List<String> {
        val allowed = cleanPreview(git, directories, ignored).toSet()
        val workTree = git.repository.workTree
        // Einzeln löschen: JGits Pfadfilter greift bei Ordnern nicht; erlaubt ist nur, was die Vorschau nennt.
        return paths.filter { it in allowed }.distinct().filter { entry ->
            val target = File(workTree, entry.trimEnd('/'))
            target.canonicalPath.startsWith(workTree.canonicalPath + File.separator) && target.deleteRecursively()
        }.sorted()
    }
}
