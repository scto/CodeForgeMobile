package com.codeforge.core.domain.repository

/**
 * Sorgt dafür, dass ein Git-Repository in der Git-Konfiguration der App als sicher eingetragen ist.
 *
 * Git-Aufrufe der App laufen in der Termux-Umgebung; die Konfiguration liegt in deren Home-Verzeichnis.
 */
interface GitSafeDirectoryRepository {
    /**
     * Prüft und korrigiert den `safe.directory`-Eintrag für [repoRoot].
     *
     * Liefert `true`, wenn die Konfiguration geändert wurde.
     */
    fun ensure(repoRoot: String): Result<Boolean>
}
