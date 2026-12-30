// Modul: :core:domain
package com.codeforge.core.domain.model

/** Eintrag des Reflogs von HEAD: wohin HEAD wann und warum gezeigt hat (Rettungsanker nach Reset/Rebase). */
data class GitReflogEntry(
    /** Position (`HEAD@{index}`). */
    val index: Int,
    val hash: String,
    val shortHash: String,
    /** Grund, z. B. `commit: Fix`, `reset: moving to HEAD~1`, `checkout: moving from a to b`. */
    val message: String,
    val timestampEpochMillis: Long,
)

/** Filter für die Commit-Suche; leere Felder filtern nicht. */
data class GitLogQuery(
    /** Teil der Commit-Nachricht (ohne Groß-/Kleinschreibung). */
    val text: String = "",
    /** Teil von Name oder E-Mail des Autors. */
    val author: String = "",
    /** Datei oder Ordner (relativ), der geändert wurde. */
    val path: String = "",
    /** Nur Commits, die von dieser Revision aus erreichbar sind; `null` = alle Branches. */
    val revision: String? = null,
)

/**
 * Vergleich zweier Revisionen wie ein Pull-Request: [ahead] = Commits nur in [target], [behind] = nur in [base],
 * [files] = Änderungen von der gemeinsamen Basis ([mergeBase]) bis [target].
 */
data class GitCompareResult(
    val base: String,
    val target: String,
    val mergeBase: String?,
    val ahead: List<GitCommitInfo>,
    val behind: List<GitCommitInfo>,
    val files: List<GitChangedFile>,
)

/** Aktion eines Schritts im interaktiven Rebase. */
enum class GitRebaseAction {
    /** Commit übernehmen. */
    PICK,

    /** Übernehmen, Nachricht ändern. */
    REWORD,

    /** Übernehmen und anhalten (Änderungen ergänzen, dann fortsetzen). */
    EDIT,

    /** Mit dem vorherigen Commit zusammenfassen, Nachrichten zusammenführen. */
    SQUASH,

    /** Mit dem vorherigen Commit zusammenfassen, eigene Nachricht verwerfen. */
    FIXUP,

    /** Commit weglassen. */
    DROP,
}

/** Schritt im interaktiven Rebase; [message] ersetzt bei REWORD/SQUASH die Nachricht (`null` = unverändert). */
data class GitRebaseStep(
    val hash: String,
    val action: GitRebaseAction = GitRebaseAction.PICK,
    val message: String? = null,
)

/** Ergebnis von „Patch anwenden“: geänderte, neue und gelöschte Dateien. */
data class GitApplyResult(
    val updated: List<String> = emptyList(),
    val added: List<String> = emptyList(),
    val deleted: List<String> = emptyList(),
)
