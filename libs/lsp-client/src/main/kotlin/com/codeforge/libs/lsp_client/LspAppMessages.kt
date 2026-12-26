// Modul: :libs:lsp-client
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Meldungen der Sprachserver für die Meldungsleiste der App (je Server eine Gruppe): Start, Startfehler, Absturz und
 * `window/showMessage` bzw. Fehler/Warnungen aus `window/logMessage`. Fehler und Warnungen blenden die Leiste ein.
 */
internal object LspAppMessages {
    private const val TYPE_ERROR = 1
    private const val TYPE_WARNING = 2
    private val filter = LspLogFilter()

    fun started(server: String, millis: Long) =
        note(server, Res.string(R.string.appmsg_lsp_started, millis), OutputLevel.SUCCESS)

    fun startFailed(server: String, reason: String, stderr: List<String>) {
        note(server, Res.string(R.string.appmsg_lsp_start_failed, reason), OutputLevel.ERROR)
        stderr.forEach { note(server, it, OutputLevel.INFO) }
    }

    fun crashed(server: String, exitCode: Int, stderr: List<String>) {
        stderr.forEach { note(server, it, OutputLevel.INFO) }
        note(server, Res.string(R.string.appmsg_lsp_crashed, exitCode), OutputLevel.ERROR)
    }

    /** `window/showMessage` (alle Stufen) und `window/logMessage` (nur Fehler/Warnungen). */
    fun serverMessage(server: String, method: String, params: JsonObject?) {
        val text = (params?.get("message") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return
        val type = (params["type"] as? JsonPrimitive)?.intOrNull
        val level = when (type) {
            TYPE_ERROR -> OutputLevel.ERROR
            TYPE_WARNING -> OutputLevel.WARNING
            else -> OutputLevel.INFO
        }
        if (method == "window/logMessage" && level == OutputLevel.INFO) return
        filter.lines(server, text).forEach { note(server, it, level) }
    }

    private fun note(server: String, text: String, level: OutputLevel) =
        IdeProgressRegistry.note(IdeProgressKind.LSP, server, text, level)
}
