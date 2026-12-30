// Modul: :core:domain
package com.codeforge.core.domain.model

/** Zustand eines Submoduls im Vergleich zum Commit, den das übergeordnete Repository erwartet. */
enum class GitSubmoduleState {
    /** In `.gitmodules` eingetragen, aber noch nicht initialisiert/geklont. */
    UNINITIALIZED,

    /** Ausgecheckt auf dem erwarteten Commit. */
    UP_TO_DATE,

    /** Ausgecheckt, aber auf einem anderen Commit (neu committen oder aktualisieren). */
    REVISION_CHANGED,

    /** Eintrag fehlt oder Verzeichnis ist kein Repository. */
    MISSING,
}

/** Submodul eines Repositories. */
data class GitSubmodule(
    val path: String,
    val url: String?,
    /** Commit, den das übergeordnete Repository erwartet (Index). */
    val expected: String?,
    /** Tatsächlich ausgecheckter Commit, falls vorhanden. */
    val actual: String?,
    val state: GitSubmoduleState,
)

/** Markierung eines Commits während `bisect`. */
enum class GitBisectMark { GOOD, BAD, SKIP }

/**
 * Stand einer Fehlersuche per Halbierung (`git bisect`).
 *
 * @property running Suche läuft (HEAD steht losgelöst auf [current])
 * @property bad zuletzt als schlecht markierter Commit
 * @property goods als gut markierte Commits
 * @property skipped übersprungene (nicht prüfbare) Commits
 * @property current aktuell ausgecheckter Prüf-Commit
 * @property remaining Anzahl noch möglicher Kandidaten
 * @property culprit erster schlechter Commit, sobald eindeutig gefunden
 */
data class GitBisectState(
    val running: Boolean = false,
    val bad: String? = null,
    val goods: List<String> = emptyList(),
    val skipped: List<String> = emptyList(),
    val current: GitCommitInfo? = null,
    val remaining: Int = 0,
    val culprit: GitCommitInfo? = null,
)

/** Rest-Schritte einer Halbierungssuche bei [GitBisectState.remaining] Kandidaten (≈ log₂). */
val GitBisectState.stepsLeft: Int
    get() = if (remaining <= 1) 0 else Int.SIZE_BITS - Integer.numberOfLeadingZeros(remaining - 1)
