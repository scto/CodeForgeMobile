/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings.packages

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSourceError
import com.codeforge.core.domain.model.AptSources

/** Formular einer Quelle (Texte wie eingegeben). [originalId] `null` = neue Quelle. */
@Immutable
data class AptSourceDraft(
    val originalId: String? = null,
    val name: String = "",
    val url: String = "",
    val flat: Boolean = true,
    val suite: String = "stable",
    val components: String = "main",
    val options: String = "",
    val enabled: Boolean = true,
    val error: AptSourceError? = null,
) {
    /** Haupt-Repo: Kennung bleibt `main`. */
    val isMain: Boolean get() = originalId == AptSources.MAIN_ID
}

/** Zustand der Seite „Paketquellen“. */
@Immutable
data class AptSourcesState(
    val sources: List<AptSource> = emptyList(),
    val isLoading: Boolean = true,
    /** Termux gewählt und installiert (im Ubuntu-Rootfs gelten dessen Quellen). */
    val editable: Boolean = true,
    val draft: AptSourceDraft? = null,
    val pendingDelete: AptSource? = null,
    /** Quellen geändert, Paketlisten noch nicht neu geladen. */
    val dirty: Boolean = false,
    /** `apt update` läuft; Fortschritt in Prozent. */
    val refreshing: Int? = null,
) {
    /** Vorlagen, die noch nicht eingetragen sind (nach URL verglichen). */
    val availablePresets: List<AptSource>
        get() = AptSources.presets.filter { p -> sources.none { it.url.trimEnd('/') == p.url } }
}

/** Aktionen der Seite „Paketquellen“. */
sealed interface AptSourcesEvent {
    /** Quelle ein- oder ausschalten. */
    data class Toggle(val id: String, val enabled: Boolean) : AptSourcesEvent
    /** Formular für eine bestehende Quelle öffnen. */
    data class Edit(val id: String) : AptSourcesEvent
    /** Formular für eine neue Quelle öffnen, optional mit Vorlage. */
    data class Add(val preset: AptSource? = null) : AptSourcesEvent
    /** Vorlage direkt eintragen (ohne Formular). */
    data class AddPreset(val preset: AptSource) : AptSourcesEvent
    /** Formular geändert. */
    data class DraftChanged(val draft: AptSourceDraft) : AptSourcesEvent
    /** Formular speichern. */
    data object SaveDraft : AptSourcesEvent
    /** Formular schließen. */
    data object CancelDraft : AptSourcesEvent
    /** Löschen anfordern. */
    data class DeleteRequested(val id: String) : AptSourcesEvent
    /** Löschen bestätigt. */
    data object DeleteConfirmed : AptSourcesEvent
    /** Löschen abgebrochen. */
    data object DeleteDismissed : AptSourcesEvent
    /** Paketlisten neu laden (`apt update`). */
    data object RefreshIndex : AptSourcesEvent
    /** Quellen neu einlesen. */
    data object Reload : AptSourcesEvent
}

/** Einmalige Effekte. */
sealed interface AptSourcesEffect {
    /** Meldung anzeigen. */
    data class ShowSnackbar(val message: String) : AptSourcesEffect
}

/** Formular aus einer Quelle. */
fun AptSource.toDraft(isNew: Boolean = false): AptSourceDraft = AptSourceDraft(
    originalId = if (isNew) null else id,
    name = name,
    url = url,
    flat = isFlat,
    suite = if (isFlat) "stable" else suite,
    components = if (isFlat) "main" else components.joinToString(" "),
    options = options,
    enabled = enabled,
)

/** Quelle aus dem Formular; neue Quellen bekommen eine freie Kennung aus dem Namen. */
fun AptSourceDraft.toSource(takenIds: Set<String>): AptSource = AptSource(
    id = originalId ?: AptSources.idFor(name, takenIds + AptSources.MAIN_ID),
    name = name.trim(),
    url = url.trim().trimEnd('/'),
    suite = if (flat) AptSources.FLAT_SUITE else suite.trim(),
    components = if (flat) emptyList() else AptSources.splitComponents(components),
    enabled = enabled,
    options = options.trim(),
)
