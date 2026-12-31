// Modul: :core:domain
package com.codeforge.core.domain.extension

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * Wünsche an den Plugin-Store von außen (Befehl `cfm.store.open`, z. B. aus dem Empfehlungs-Plugin): Der Store
 * übernimmt eine anstehende Suche beim Öffnen und quittiert sie mit [consume].
 */
object StoreRequests {
    private val _pendingQuery = MutableStateFlow<String?>(null)

    /** Anstehende Suche (Plugin-ID oder Suchbegriff); `null` = nichts angefordert. */
    val pendingQuery: StateFlow<String?> = _pendingQuery.asStateFlow()

    /** Fordert eine Suche im Store an. */
    fun search(query: String) {
        _pendingQuery.value = query.trim().takeIf { it.isNotEmpty() }
    }

    /** Liefert die anstehende Suche einmal und leert sie. */
    fun consume(): String? = _pendingQuery.getAndUpdate { null }
}
