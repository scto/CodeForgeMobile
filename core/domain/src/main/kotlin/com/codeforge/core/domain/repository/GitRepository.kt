// Modul: :core:domain
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.GitBlameLine
import com.codeforge.core.domain.model.GitBranch
import com.codeforge.core.domain.model.GitCloneOptions
import com.codeforge.core.domain.model.GitCloneProgress
import com.codeforge.core.domain.model.GitRemoteBranches
import com.codeforge.core.domain.model.GitCommitDetail
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitConflictSide
import com.codeforge.core.domain.model.GitHunkAction
import com.codeforge.core.domain.model.GitInitResult
import com.codeforge.core.domain.model.GitMergeResult
import com.codeforge.core.domain.model.GitMergeStatus
import com.codeforge.core.domain.model.GitRebaseOperation
import com.codeforge.core.domain.model.GitRemote
import com.codeforge.core.domain.model.GitResetMode
import com.codeforge.core.domain.model.GitRepoStatus
import com.codeforge.core.domain.model.GitStash
import com.codeforge.core.domain.model.GitTag
import kotlinx.coroutines.flow.Flow

/**
 * Git-Operationen via JGit (reine Java-Implementierung, läuft direkt im App-Prozess).
 * Implementiert in :core:data. Commit-Identität und HTTPS-Zugangsdaten kommen aus [GitSettingsRepository].
 * HTTP(S)-Remotes nutzen Token aus den Einstellungen.
 */
interface GitRepository {
    /** Klont [url] nach [targetDir] (Branch und Submodule laut [options]) und meldet den Fortschritt. */
    fun clone(url: String, targetDir: String, options: GitCloneOptions = GitCloneOptions()): Flow<GitCloneProgress>

    /** Branches eines entfernten Repositories (`git ls-remote --heads`) samt Standard-Branch, ohne zu klonen. */
    suspend fun remoteBranches(url: String): Result<GitRemoteBranches>

    /** Ob [path] ein Git-Repository ist. */
    suspend fun isRepository(path: String): Boolean

    /** `git init` (Branch `main`), optional mit Initial-Commit, falls eine Identität gesetzt ist. */
    suspend fun init(repoPath: String, initialCommitMessage: String? = null): Result<GitInitResult>

    /**
     * Liefert den Zustand der Arbeitskopie (Branch, geänderte/gestagte Dateien).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun status(repoPath: String): Result<GitRepoStatus>

    /**
     * Stagt die angegebenen Dateien.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param paths relative Pfade.
     */
    suspend fun stage(repoPath: String, paths: List<String>): Result<Unit>
    /**
     * Stagt alle Änderungen.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun stageAll(repoPath: String): Result<Unit>
    /**
     * Nimmt Dateien aus dem Index (unstage).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param paths relative Pfade.
     */
    suspend fun unstage(repoPath: String, paths: List<String>): Result<Unit>

    /**
     * Setzt oder entfernt das Ausführrecht (Modus 100755) im Index, wie `git update-index --chmod=±x`, und – wo das
     * Dateisystem es kann – an den Dateien. Nur Dateien, die im Index stehen.
     * @return die tatsächlich geänderten Pfade.
     */
    suspend fun setExecutable(repoPath: String, paths: List<String>, executable: Boolean): Result<List<String>> =
        Result.success(emptyList())

    /**
     * Macht alle Dateien ausführbar, die im Index als ausführbar stehen (z. B. nach dem Kopieren eines Projekts).
     * Im gemeinsamen Speicher nicht möglich (Ergebnis 0).
     * @return Zahl der geänderten Dateien.
     */
    suspend fun restoreExecutableBits(repoPath: String): Result<Int> = Result.success(0)

    /**
     * Entfernt Dateien aus dem Index: [cached] `true` = `git rm --cached` (Datei bleibt, wird unversioniert),
     * sonst `git rm` (Datei wird gelöscht, Löschung vorgemerkt).
     */
    suspend fun remove(repoPath: String, paths: List<String>, cached: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException())

    /**
     * `git mv`: verschiebt [from] nach [to] (relativ; auch Ordner). Ist die Datei schon verschoben (z. B. im
     * Dateibaum umbenannt), wird nur der Index nachgezogen. @return Zahl der verschobenen Index-Einträge.
     */
    suspend fun move(repoPath: String, from: String, to: String): Result<Int> = Result.success(0)

    /** Vorschau von `git clean`: was gelöscht würde (Ordner enden auf `/`). */
    suspend fun cleanPreview(repoPath: String, directories: Boolean, ignored: Boolean): Result<List<String>> =
        Result.success(emptyList())

    /** `git clean` für die gewählten [paths] (nur Einträge aus der Vorschau). @return gelöschte Pfade. */
    suspend fun clean(repoPath: String, paths: List<String>, directories: Boolean, ignored: Boolean): Result<List<String>> =
        Result.success(emptyList())

    /** Verwirft Änderungen im Arbeitsverzeichnis (untracked Dateien werden gelöscht). */
    suspend fun discard(repoPath: String, paths: List<String>): Result<Unit>

    /** [amend] ersetzt den letzten Commit (Nachricht + vorgemerkte Änderungen). */
    suspend fun commit(repoPath: String, message: String, amend: Boolean = false): Result<String>

    /** Vollständige Nachricht des letzten Commits (Vorbelegung für „Amend“); `null` ohne Commits. */
    suspend fun lastCommitMessage(repoPath: String): Result<String?>

    /** Unified Diff einer Datei (oder aller Änderungen bei `path == null`); [staged] = Index gegen HEAD. */
    suspend fun diff(repoPath: String, path: String?, staged: Boolean): Result<String>

    /**
     * Zeilenänderungen von [filePath] (absolut) gegenüber HEAD. Neue (nicht versionierte) Dateien liefern
     * eine einzige ADDED-Änderung über alle Zeilen. Standard: keine Änderungen (z. B. für Fakes).
     */
    suspend fun lineChanges(repoPath: String, filePath: String): Result<List<com.codeforge.core.domain.model.GitLineChange>> =
        Result.success(emptyList())

    /**
     * Listet lokale und entfernte Branches.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun branches(repoPath: String): Result<List<GitBranch>>
    /** [startPoint] = Commit-Hash/Ref als Ausgangspunkt, `null` = HEAD. */
    suspend fun createBranch(repoPath: String, name: String, checkout: Boolean = true, startPoint: String? = null): Result<Unit>
    /**
     * Benennt einen Branch um.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param oldName bisheriger Name.
     * @param newName neuer Name.
     */
    suspend fun renameBranch(repoPath: String, oldName: String, newName: String): Result<Unit>

    /** Checkt einen Commit aus (loser HEAD). */
    suspend fun checkoutCommit(repoPath: String, hash: String): Result<Unit>
    /**
     * Wechselt auf einen Branch.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param branch Branch-Name.
     */
    suspend fun checkout(repoPath: String, branch: String): Result<Unit>
    /**
     * Löscht einen Branch.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param name Branch-Name.
     * @param force auch nicht gemergte Branches löschen.
     */
    suspend fun deleteBranch(repoPath: String, name: String, force: Boolean = false): Result<Unit>

    /**
     * Mergt [branch] in den aktuellen Branch.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @return Ergebnis inklusive Konflikten.
     */
    suspend fun merge(repoPath: String, branch: String): Result<GitMergeResult>

    /** Bricht einen laufenden Merge, Cherry-Pick oder Revert ab (setzt auf HEAD zurück). */
    suspend fun abortMerge(repoPath: String): Result<Unit>

    /**
     * Lädt Änderungen vom Remote (fetch).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun fetch(repoPath: String): Result<Unit>

    /** [rebase]: `true` = Rebase statt Merge, `null` = Git-Konfiguration (`pull.rebase`/`branch.<name>.rebase`). */
    suspend fun pull(repoPath: String, rebase: Boolean? = null): Result<GitMergeResult>
    /**
     * Veröffentlicht den aktuellen Branch (push).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun push(repoPath: String): Result<Unit>

    /** Push mit [options] (Remote wählen, force-with-lease, Tags, Upstream setzen). */
    suspend fun push(repoPath: String, options: com.codeforge.core.domain.model.GitPushOptions): Result<Unit> = push(repoPath)

    /** Holt alle Remotes (`git fetch --all --prune`). */
    suspend fun fetchAll(repoPath: String): Result<Unit> = fetch(repoPath)

    /**
     * Listet die konfigurierten Remotes.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun remotes(repoPath: String): Result<List<GitRemote>>
    /**
     * Legt einen Remote an oder ändert seine URL.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param name Remote-Name.
     * @param url Adresse.
     */
    suspend fun setRemote(repoPath: String, name: String, url: String): Result<Unit>
    /**
     * Entfernt einen Remote.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param name Remote-Name.
     */
    suspend fun removeRemote(repoPath: String, name: String): Result<Unit>

    /** Löscht einen Branch auf dem Remote; [remoteBranch] im Format `origin/feature`. */
    suspend fun deleteRemoteBranch(repoPath: String, remoteBranch: String): Result<Unit>

    // ---- Rebase / Cherry-Pick / Revert / Reset

    /** Rebase des aktuellen Branches auf [onto] (Branch, Tag oder Hash). Bei Konflikten: Status [GitMergeStatus.CONFLICTING]. */
    suspend fun rebase(repoPath: String, onto: String): Result<GitMergeResult>
    /**
     * Steuert einen laufenden Rebase (fortsetzen, überspringen, abbrechen).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun rebaseControl(repoPath: String, operation: GitRebaseOperation): Result<GitMergeResult>
    /**
     * Übernimmt einen Commit (cherry-pick).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param hash Commit-Hash.
     */
    suspend fun cherryPick(repoPath: String, hash: String): Result<GitMergeResult>
    /**
     * Macht einen Commit rückgängig (revert).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param hash Commit-Hash.
     */
    suspend fun revert(repoPath: String, hash: String): Result<GitMergeResult>
    /**
     * Setzt den Branch auf [target] zurück.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param target Ziel (Commit/Branch).
     * @param mode Reset-Modus (soft, mixed, hard).
     */
    suspend fun reset(repoPath: String, target: String, mode: GitResetMode): Result<Unit>

    // ---- Stash

    /**
     * Listet die Stashes.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun stashes(repoPath: String): Result<List<GitStash>>

    /** `false` im Ergebnis = nichts zu stashen. */
    suspend fun stashSave(repoPath: String, message: String?, includeUntracked: Boolean = true): Result<Boolean>
    /**
     * Wendet einen Stash an.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param index Position des Stashes.
     * @param drop Stash danach löschen (pop).
     */
    suspend fun stashApply(repoPath: String, index: Int, drop: Boolean): Result<Unit>
    /**
     * Löscht einen Stash.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param index Position des Stashes.
     */
    suspend fun stashDrop(repoPath: String, index: Int): Result<Unit>

    // ---- Tags

    /**
     * Listet die Tags.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     */
    suspend fun tags(repoPath: String): Result<List<GitTag>>

    /** [message] nicht leer = annotierter Tag; [target] `null` = HEAD. */
    suspend fun createTag(repoPath: String, name: String, message: String?, target: String? = null): Result<Unit>
    /**
     * Löscht ein Tag lokal.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param name Tag-Name.
     */
    suspend fun deleteTag(repoPath: String, name: String): Result<Unit>
    /**
     * Veröffentlicht ein Tag.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param name Tag-Name.
     */
    suspend fun pushTag(repoPath: String, name: String): Result<Unit>

    // ---- Commit-Details, Verlauf, Blame

    /**
     * Liefert Details und geänderte Dateien eines Commits.
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param hash Commit-Hash.
     */
    suspend fun commitDetail(repoPath: String, hash: String): Result<GitCommitDetail>

    /** Unified Diff eines Commits gegen seinen ersten Elternteil, optional auf eine Datei beschränkt. */
    suspend fun commitDiff(repoPath: String, hash: String, path: String? = null): Result<String>

    /** Commits, die [path] geändert haben (neueste zuerst). */
    suspend fun fileHistory(repoPath: String, path: String, limit: Int = 100): Result<List<GitCommitInfo>>
    /**
     * Liefert die Blame-Zeilen (Autor und Commit je Zeile).
     * @param repoPath Wurzelverzeichnis des Git-Repositories.
     * @param path Dateipfad relativ zum Repository.
     */
    suspend fun blame(repoPath: String, path: String): Result<List<GitBlameLine>>

    // ---- Hunks, Konflikte, Ignore

    /** Wendet die gewählten Hunks (Indizes im aktuellen Diff der Datei) an; siehe [GitHunkAction]. */
    suspend fun applyHunks(repoPath: String, path: String, hunkIndices: List<Int>, action: GitHunkAction): Result<Unit>

    /** Löst eine Konfliktdatei komplett mit einer Seite und merkt sie vor. */
    suspend fun resolveConflict(repoPath: String, path: String, side: GitConflictSide): Result<Unit>

    /** Trägt [pattern] in die `.gitignore` im Repo-Root ein (ohne Duplikate). */
    suspend fun addToGitignore(repoPath: String, pattern: String): Result<Unit>

    /** Commits aller Branches, neueste zuerst (topologisch), inkl. Eltern und Ref-Namen. */
    suspend fun log(repoPath: String, limit: Int = 100): Result<List<GitCommitInfo>>

    // ---- Verlauf: Reflog, Suche, Vergleich, interaktiver Rebase, Patches

    /** Reflog von HEAD, neueste zuerst. */
    suspend fun reflog(repoPath: String, limit: Int = 200): Result<List<com.codeforge.core.domain.model.GitReflogEntry>> =
        Result.success(emptyList())

    /** Commits, die [query] erfüllen (neueste zuerst). */
    suspend fun searchLog(repoPath: String, query: com.codeforge.core.domain.model.GitLogQuery, limit: Int = 200): Result<List<GitCommitInfo>> =
        Result.success(emptyList())

    /** Vergleicht [base] und [target] (Branch, Tag oder Hash), siehe [com.codeforge.core.domain.model.GitCompareResult]. */
    suspend fun compare(repoPath: String, base: String, target: String): Result<com.codeforge.core.domain.model.GitCompareResult> =
        Result.failure(UnsupportedOperationException())

    /** Unified Diff von der gemeinsamen Basis von [base] und [target] bis [target], optional nur [path]. */
    suspend fun compareDiff(repoPath: String, base: String, target: String, path: String? = null): Result<String> =
        Result.success("")

    /** Commits nach [base] bis HEAD in Rebase-Reihenfolge (älteste zuerst) – Vorlage für den interaktiven Rebase. */
    suspend fun rebasePlan(repoPath: String, base: String): Result<List<GitCommitInfo>> = Result.success(emptyList())

    /**
     * Interaktiver Rebase auf [base] mit den [steps] in der gewünschten Reihenfolge (fehlende Commits = DROP).
     * Bei Konflikten oder EDIT hält er an; fortgesetzt wird mit [rebaseControl].
     */
    suspend fun interactiveRebase(repoPath: String, base: String, steps: List<com.codeforge.core.domain.model.GitRebaseStep>): Result<GitMergeResult> =
        Result.failure(UnsupportedOperationException())

    /** Commits als Patches im Format von `git format-patch` (mbox), in der angegebenen Reihenfolge. */
    suspend fun formatPatch(repoPath: String, hashes: List<String>): Result<String> = Result.success("")

    /** Wendet einen Patch (unified/git-Diff, auch aus `format-patch`) auf das Arbeitsverzeichnis an. */
    suspend fun applyPatch(repoPath: String, patch: String): Result<com.codeforge.core.domain.model.GitApplyResult> =
        Result.failure(UnsupportedOperationException())

    // ---------------------------------------------------------------- Submodule, Bisect, LFS

    /** Submodule mit Zustand (`git submodule status`). */
    suspend fun submodules(repoPath: String): Result<List<com.codeforge.core.domain.model.GitSubmodule>> =
        Result.success(emptyList())

    /** `git submodule update --init` (optional nur [paths]); liefert die aktualisierten Pfade. */
    suspend fun updateSubmodules(repoPath: String, paths: List<String> = emptyList()): Result<List<String>> =
        Result.success(emptyList())

    /** `git submodule sync`: URLs aus `.gitmodules` in die Konfiguration übernehmen. */
    suspend fun syncSubmodules(repoPath: String): Result<Unit> = Result.success(Unit)

    /** Aktueller Stand von `bisect` (läuft nicht = leerer Zustand). */
    suspend fun bisectState(repoPath: String): Result<com.codeforge.core.domain.model.GitBisectState> =
        Result.success(com.codeforge.core.domain.model.GitBisectState())

    /** Startet `bisect` zwischen [bad] (fehlerhaft) und [good] (in Ordnung) und checkt den ersten Prüf-Commit aus. */
    suspend fun bisectStart(repoPath: String, bad: String, good: String): Result<com.codeforge.core.domain.model.GitBisectState> =
        Result.failure(UnsupportedOperationException())

    /** Markiert den aktuellen Prüf-Commit und checkt den nächsten aus. */
    suspend fun bisectMark(repoPath: String, mark: com.codeforge.core.domain.model.GitBisectMark): Result<com.codeforge.core.domain.model.GitBisectState> =
        Result.failure(UnsupportedOperationException())

    /** Beendet `bisect` und kehrt zum ursprünglichen Branch/Commit zurück. */
    suspend fun bisectReset(repoPath: String): Result<Unit> = Result.success(Unit)

    /** Lädt Git-LFS-Dateien, die im Arbeitsbaum noch als Zeiger liegen; liefert die geladenen Pfade. */
    suspend fun fetchLfs(repoPath: String): Result<List<String>> = Result.success(emptyList())
}
