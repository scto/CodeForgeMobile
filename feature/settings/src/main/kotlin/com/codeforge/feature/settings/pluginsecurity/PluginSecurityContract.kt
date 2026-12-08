// Modul: :feature:settings
package com.codeforge.feature.settings.pluginsecurity

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.security.VirusTotalMode
import com.codeforge.core.domain.security.VirusTotalResult

/** Stand einer Abfrage (Schlüsseltest oder Dateiprüfung). */
sealed interface VtCheck {
    /** Noch nichts geprüft. */
    data object Idle : VtCheck

    /** Läuft. */
    data object Running : VtCheck

    /** Ergebnis von VirusTotal; [fileName] nur bei der Dateiprüfung. */
    data class Done(val result: VirusTotalResult, val fileName: String? = null) : VtCheck
}

/** Zustand der Seite „Plugin-Sicherheit“. */
@Immutable
data class PluginSecurityUiState(
    val mode: VirusTotalMode = VirusTotalMode.OFF,
    val apiKey: String = "",
    val keyVisible: Boolean = false,
    val blockUnknown: Boolean = false,
    val keyTest: VtCheck = VtCheck.Idle,
    val fileCheck: VtCheck = VtCheck.Idle,
) {
    /** Ob ein Schlüssel eingetragen ist. */
    val hasKey: Boolean get() = apiKey.isNotBlank()
}

/** Aktionen der Seite. */
sealed interface PluginSecurityEvent {
    /** Modus gewählt. */
    data class ModeChanged(val mode: VirusTotalMode) : PluginSecurityEvent

    /** Schlüssel geändert. */
    data class ApiKeyChanged(val value: String) : PluginSecurityEvent

    /** Schlüssel ein-/ausblenden. */
    data object ToggleKeyVisible : PluginSecurityEvent

    /** Unbekannte Dateien ablehnen. */
    data class BlockUnknownChanged(val value: Boolean) : PluginSecurityEvent

    /** Schlüssel mit einer bekannten Testdatei prüfen. */
    data object TestKey : PluginSecurityEvent

    /** Eine Datei (Inhalts-URI) prüfen. */
    data class CheckFile(val uri: String) : PluginSecurityEvent
}
