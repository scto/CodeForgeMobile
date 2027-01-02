package com.codeforge.core.domain.repository

import com.codeforge.core.domain.runtime.OutputViewSettings
import kotlinx.coroutines.flow.StateFlow

/** Darstellung der Ausgabe-Reiter (Build, Logcat, Probleme, Tests). */
interface OutputViewSettingsRepository {
    /** Aktuelle Einstellungen. */
    val settings: StateFlow<OutputViewSettings>

    /** Ändert und speichert die Einstellungen. */
    suspend fun update(change: (OutputViewSettings) -> OutputViewSettings)
}
