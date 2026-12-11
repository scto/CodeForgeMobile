/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.agent

/** Liefert die letzte Ausgabe des Terminals (für `@terminal` im Agenten). */
fun interface TerminalTranscriptSource {
    /** Ende der Ausgabe der zuletzt geöffneten Terminalsitzung, höchstens [maxChars] Zeichen; `null` = keine Sitzung. */
    fun lastOutput(maxChars: Int): String?
}
