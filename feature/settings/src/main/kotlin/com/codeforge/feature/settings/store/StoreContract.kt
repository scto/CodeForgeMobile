// Modul: :feature:settings
package com.codeforge.feature.settings.store

import androidx.compose.runtime.Immutable

/** Zustand des Stores (Katalog, Kategorie, Installation, Meldungen). */
@Immutable
data class StoreUiState(
    val isLoading: Boolean = true,
    val catalog: StoreCatalog? = null,
    val selectedCategoryId: String? = null,
    /** Zeitpunkt der zwischengespeicherten Fassung, falls offline. */
    val cachedAt: String? = null,
    /** Im Hintergrund wird gerade nach einer neueren Fassung gefragt (Katalog wird schon angezeigt). */
    val refreshing: Boolean = false,
    val errorMessage: String? = null,
    val unsupportedSchema: Boolean = false,
    /** Bereits installierte Plugin-IDs (Item-ID = Plugin-ID), auch solche, die eine installierte Suite enthält. */
    val installedPluginIds: Set<String> = emptySet(),
    /** Für das offene Projekt empfohlene, noch nicht installierte Plugin-IDs (`.codeforge/extensions.json`). */
    val recommendedIds: List<String> = emptyList(),
    /** Plugin-ID → Name des installierten Plugins (z. B. Suite), das sie enthält (`contributes.provides`). */
    val providedBy: Map<String, String> = emptyMap(),
    /** Laufende Installation: Item-ID und Fortschritt 0..1 (null = unbestimmt). */
    val installingId: String? = null,
    val installProgress: Float? = null,
    /** Item-ID (LSP-Plugin) -> Zustand des Server-Programms; nur für Einträge mit passendem Extensions-Paket. */
    val serverStates: Map<String, LspServerState> = emptyMap(),
    /** Item-IDs, deren Server-Programm gerade nachinstalliert wird. */
    val installingServerIds: Set<String> = emptySet(),
    /** Einmalige Rückmeldung (fertiger Text) für die Snackbar. */
    val message: String? = null,
    /** Suchtext. */
    val query: String = "",
    /** Ausgewählte Tags (alle müssen passen). */
    val selectedTags: Set<String> = emptySet(),
    val sort: StoreSort = StoreSort.NAME,
    /** Downloads und Bewertungen (leer, solange nicht geladen). */
    val stats: StoreStats = StoreStats(),
    /** Geöffnete Detailansicht (Item-ID). */
    val detailId: String? = null,
) {
    /** Gewählter Filter: [FILTER_ALL] (Standard), [FILTER_INSTALLED] oder eine Kategorie-ID. */
    val filter: String
        get() = selectedCategoryId ?: FILTER_ALL

    companion object {
        /** Alle Einträge des Katalogs. */
        const val FILTER_ALL = "__all__"
        /** Installierte Plugins (Verwaltung: Aktivieren, Entfernen, Sideload). */
        const val FILTER_INSTALLED = "__installed__"
    }
}

/** Aktionen im Store. */
sealed interface StoreUiEvent {
    /** Katalog neu laden. */
    data object Reload : StoreUiEvent
    /** Kategorie wählen. */
    data class SelectCategory(val id: String) : StoreUiEvent
    /** Eintrag installieren; [chosen] = im Bundle-Dialog gewählte Plugins. */
    data class Install(val item: StoreItem, val chosen: List<String> = emptyList()) : StoreUiEvent
    /** Server-Programm eines Eintrags installieren. */
    data class InstallServer(val item: StoreItem) : StoreUiEvent
    /** Eintrag entfernen (Plugin und – bei Sprachservern – das Server-Programm). */
    data class Uninstall(val item: StoreItem) : StoreUiEvent
    /** Meldung (z. B. aus der Plugin-Verwaltung) anzeigen. */
    data class ShowMessage(val text: String) : StoreUiEvent
    /** Meldung wurde angezeigt. */
    data object MessageShown : StoreUiEvent
    /** Suchtext geändert. */
    data class Search(val query: String) : StoreUiEvent
    /** Tag an-/abwählen. */
    data class ToggleTag(val tag: String) : StoreUiEvent
    /** Sortierung wählen. */
    data class SetSort(val sort: StoreSort) : StoreUiEvent
    /** Detailansicht öffnen (`null` = schließen). */
    data class ShowDetail(val id: String?) : StoreUiEvent
    /** Suche, Tags und Kategorie zurücksetzen. */
    data object ClearFilters : StoreUiEvent
}

/** Zustand der Programme eines installierten LSP-Plugins (`requires`). */
enum class LspServerState { PRESENT, MISSING }
