// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.runtime.Immutable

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

    /** SSH-Schlüssel anzeigen bzw. erzeugen. */
    data class SshKey(
        val directory: String = "",
        val publicKey: String? = null,
        val defaultComment: String = "",
        override val isLoading: Boolean = true,
        override val error: String? = null,
    ) : GitToolState
}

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
}
