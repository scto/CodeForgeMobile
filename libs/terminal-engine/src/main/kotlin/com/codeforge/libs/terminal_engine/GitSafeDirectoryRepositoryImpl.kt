// Modul: :libs:terminal-engine
package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.git.SafeDirectory
import com.codeforge.core.domain.repository.GitSafeDirectoryRepository
import java.io.File
import javax.inject.Inject

/**
 * Schreibt `safe.directory` in die `~/.gitconfig` der Termux-Umgebung.
 *
 * Git liest diese Datei über `HOME`, das alle Git-Aufrufe der App nutzen. Andere Einträge bleiben erhalten.
 */
class GitSafeDirectoryRepositoryImpl @Inject constructor() : GitSafeDirectoryRepository {

    override fun ensure(repoRoot: String): Result<Boolean> = runCatching {
        val config = File(TermuxEnvironment.home, ".gitconfig")
        val text = if (config.isFile) config.readText() else ""
        val plan = SafeDirectory.plan(SafeDirectory.entries(text), repoRoot) { File(it).exists() }
        if (plan.changed) writeAtomically(config, SafeDirectory.rewrite(text, plan, repoRoot))
        plan.changed
    }

    private fun writeAtomically(target: File, content: String) {
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeText(content)
        check(temp.renameTo(target)) { "Git-Konfiguration konnte nicht geschrieben werden: ${target.path}" }
    }
}
