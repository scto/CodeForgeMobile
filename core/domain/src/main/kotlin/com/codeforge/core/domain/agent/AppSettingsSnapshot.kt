/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.agent

/** Aktuelle Einstellungen der App als Name → Wert (für das Agenten-Werkzeug `get_app_settings`). */
fun interface AppSettingsSnapshot {
    /** Werte wie `theme.mode` → `DARK`; leer, wenn nichts gelesen werden konnte. */
    suspend fun read(): Map<String, String>
}
