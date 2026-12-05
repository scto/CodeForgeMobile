/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel

/** Schreibt die Ausgabe von `codeforge-env --machine` ins Ausgabefenster: Protokollzeilen lesbar, alles andere roh. */
internal object ScriptOutputLog {

    /** Protokolliert [raw] für den Vorgang [progressId] und liefert die erkannte Protokollzeile (oder `null`). */
    fun line(progressId: Long, raw: String): SdkScriptLine? {
        val parsed = SdkScriptProtocol.parse(raw)
        when (parsed) {
            is SdkScriptLine.Progress -> {
                IdeProgressRegistry.update(progressId, parsed.message, parsed.percent)
                IdeProgressRegistry.log(progressId, parsed.message)
            }
            is SdkScriptLine.Error -> {
                IdeProgressRegistry.log(progressId, parsed.message, OutputLevel.ERROR)
            }
            is SdkScriptLine.Ok -> {
                IdeProgressRegistry.log(progressId, "OK ${parsed.id}", OutputLevel.SUCCESS)
            }
            null -> {
                if (raw.isNotBlank()) IdeProgressRegistry.log(progressId, raw)
            }
            else -> {
                Unit
            }
        }
        return parsed
    }

    /** Fehlerzeile (Exit-Code, Ausnahme). */
    fun error(progressId: Long, message: String) = IdeProgressRegistry.log(progressId, message, OutputLevel.ERROR)
}
