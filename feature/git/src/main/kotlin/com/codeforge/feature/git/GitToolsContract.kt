// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.GitBisectMark
import com.codeforge.core.domain.model.GitBisectState
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitCompareResult
import com.codeforge.core.domain.model.GitLogQuery
import com.codeforge.core.domain.model.GitRebaseAction
import com.codeforge.core.domain.model.GitReflogEntry
import com.codeforge.core.domain.model.GitSubmodule

/**
 * Werkzeug-Ansichten der Git-Seitenleiste, die über die Grundfunktionen hinausgehen (Aufräumen, Reflog,
 * Branch-Vergleich, interaktiver Rebase, Patches, Submodule, Remote-Optionen). Immer höchstens eines ist offen.
 */
@Immutable
sealed interface GitToolState {
    /** Läuft gerade ein Ladevorgang des Werkzeugs. */
    val isLoading: Boolean

    /** Fehlermeldung beim Laden, sonst `null`. */
    val error: String?

    /** `git clean` mit Vorschau und Auswahl. */
    data class Clean(
        val entries: List<String> = emptyList(),
        val selected: Set<String> = emptySet(),
        val directories: Boolean = true,
        val ignored: Boolean = false,
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState

    /** Reflog von HEAD mit Wiederherstellen. */
    data class Reflog(
        val entries: List<GitReflogEntry> = emptyList(),
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState

    /** Commit-Suche. */
    data class Search(
        val query: GitLogQuery = GitLogQuery(),
        val results: List<GitCommitInfo>? = null,
        override val isLoading: Boolean = false,
        override val error: String? = null,
    ) : GitToolState

    /** Vergleich zweier Revisionen ([refs] = wählbare Branches/Tags). */
    data class Compare(
        val refs: List<String> = emptyList(),
        val base: String = "",
        val target: String = "",
        val result: GitCompareResult? = null,
        val fileDiff: DiffViewState? = null,
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState

    /** Interaktiver Rebase auf [base]. */
    data class InteractiveRebase(
        val base: String = "",
        val baseLabel: String = "",
        val rows: List<RebaseRow> = emptyList(),
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState

    /** Patch eines Commits ansehen, kopieren, speichern. */
    data class PatchView(
        val hash: String = "",
        val text: String = "",
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState

    /** Patch anwenden (eingefügter Text oder Pfad einer Datei im Projekt). */
    data class ApplyPatch(
        val text: String = "",
        override val isLoading: Boolean = false,
        override val error: String? = null,
    ) : GitToolState

    /** SSH-Schlüssel anzeigen bzw. erzeugen. */
    data class SshKey(
        val directory: String = "",
        val publicKey: String? = null,
        val defaultComment: String = "",
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState
}

/** Submodule mit Zustand. */
@Immutable
data class GitSubmodulesTool(
    val items: List<GitSubmodule> = emptyList(),
    override val isLoading: Boolean = true,
    override val error: String? = null,
) : GitToolState

/** Fehlersuche per Halbierung; [recent] dient zur Wahl des guten Commits vor dem Start. */
@Immutable
data class GitBisectTool(
    val state: GitBisectState = GitBisectState(),
    val recent: List<GitCommitInfo> = emptyList(),
    val good: String? = null,
    override val isLoading: Boolean = true,
    override val error: String? = null,
) : GitToolState

/** Zeile im interaktiven Rebase: Commit, gewählte Aktion, ggf. neue Nachricht. */
@Immutable
data class RebaseRow(val commit: GitCommitInfo, val action: GitRebaseAction = GitRebaseAction.PICK, val message: String? = null)

/** Aktionen innerhalb der Werkzeug-Ansichten. */
sealed interface GitToolAction {
    /** Werkzeug schließen. */
    data object Close : GitToolAction

    /** Aufräumen öffnen. */
    data object OpenClean : GitToolAction

    /** Aufräumen: Optionen ändern (lädt die Vorschau neu). */
    data class CleanOptions(val directories: Boolean, val ignored: Boolean) : GitToolAction

    /** Aufräumen: Eintrag an-/abwählen. */
    data class CleanToggle(val path: String) : GitToolAction

    /** Aufräumen: alle bzw. keinen wählen. */
    data class CleanSelectAll(val all: Boolean) : GitToolAction

    /** Aufräumen: gewählte Einträge löschen. */
    data object CleanConfirm : GitToolAction

    /** SSH-Schlüssel öffnen. */
    data object OpenSshKey : GitToolAction

    /** SSH-Schlüssel erzeugen ([overwrite] ersetzt einen vorhandenen). */
    data class SshGenerate(val comment: String, val overwrite: Boolean) : GitToolAction

    /** Reflog öffnen. */
    data object OpenReflog : GitToolAction

    /** Suche öffnen. */
    data object OpenSearch : GitToolAction

    /** Suche ausführen. */
    data class RunSearch(val query: GitLogQuery) : GitToolAction

    /** Vergleich öffnen. */
    data object OpenCompare : GitToolAction

    /** Vergleich mit [base] und [target] neu berechnen. */
    data class CompareRefs(val base: String, val target: String) : GitToolAction

    /** Diff einer Datei im Vergleich öffnen (`null` schließt). */
    data class CompareFile(val path: String?) : GitToolAction

    /** Interaktiven Rebase ab Commit [base] öffnen. */
    data class OpenInteractiveRebase(val base: String, val label: String) : GitToolAction

    /** Aktion einer Rebase-Zeile ändern. */
    data class RebaseSetAction(val index: Int, val action: GitRebaseAction) : GitToolAction

    /** Neue Nachricht einer Rebase-Zeile. */
    data class RebaseSetMessage(val index: Int, val message: String) : GitToolAction

    /** Rebase-Zeile verschieben ([delta] −1 nach oben, +1 nach unten). */
    data class RebaseMove(val index: Int, val delta: Int) : GitToolAction

    /** Interaktiven Rebase starten. */
    data object RebaseStart : GitToolAction

    /** Patch eines Commits erzeugen. */
    data class OpenPatch(val hash: String) : GitToolAction

    /** Patch in `patches/` des Repositorys speichern. */
    data object SavePatch : GitToolAction

    /** „Patch anwenden“ öffnen. */
    data object OpenApplyPatch : GitToolAction

    /** Patch-Text ändern. */
    data class ApplyPatchText(val text: String) : GitToolAction

    /** Patch anwenden. */
    data object ApplyPatchConfirm : GitToolAction

    /** Submodule öffnen. */
    data object OpenSubmodules : GitToolAction

    /** `submodule update --init` ([paths] leer = alle). */
    data class SubmodulesUpdate(val paths: List<String> = emptyList()) : GitToolAction

    /** `submodule sync`. */
    data object SubmodulesSync : GitToolAction

    /** Fehlersuche öffnen. */
    data object OpenBisect : GitToolAction

    /** Guten Ausgangs-Commit wählen. */
    data class BisectPickGood(val hash: String) : GitToolAction

    /** Fehlersuche starten (HEAD = fehlerhaft). */
    data object BisectStart : GitToolAction

    /** Aktuellen Prüf-Commit markieren. */
    data class BisectMarkAs(val mark: GitBisectMark) : GitToolAction

    /** Fehlersuche beenden. */
    data object BisectReset : GitToolAction

    /** LFS-Dateien laden. */
    data object FetchLfs : GitToolAction
}
