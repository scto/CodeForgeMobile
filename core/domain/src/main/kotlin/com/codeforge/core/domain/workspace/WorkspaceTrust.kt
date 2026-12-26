/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.workspace

import com.codeforge.core.domain.config.IdeConfig
import com.codeforge.core.domain.config.IdeConfigParser
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * Workspace-Vertrauen (Vorbild VS Code „Restricted Mode“): Ein fremder Workspace kann über seine Einstellungen
 * Programme starten (eigene Werkzeugpfade, Sprachserver-Kommandos, Aufgaben). Bis der Nutzer ihm vertraut, gelten
 * diese Teile nicht.
 */
interface WorkspaceTrustRepository {
    /** Zählt jede Änderung hoch (Konfiguration neu laden, Oberfläche aktualisieren). */
    val revision: StateFlow<Int>

    /** Ob dem Workspace vertraut wird. */
    fun isTrusted(session: WorkspaceSession): Boolean

    /** Ob der Nutzer schon entschieden hat (vertraut oder eingeschränkt). */
    fun isDecided(session: WorkspaceSession): Boolean

    /** Entscheidung speichern. */
    fun setTrusted(session: WorkspaceSession, trusted: Boolean)
}

/** Was der eingeschränkte Modus abschaltet und woran man erkennt, ob ein Workspace das überhaupt nutzt. */
object WorkspaceTrustPolicy {
    private val EXECUTING_LSP_KEYS = setOf("command", "args", "env")

    /** Kennung eines Workspace für die Vertrauensliste: Datei bzw. Hauptordner. */
    fun keyOf(session: WorkspaceSession): String = session.file ?: session.primary

    /**
     * Workspace-/Ordner-Einstellungen ohne die Teile, die Programme starten: `tools` (Pfade, Umgebung, Suchpfad) und
     * Sprachserver-Kommandos, -Argumente und -Umgebung. Aus/An, Optionen und Editor-Einstellungen bleiben.
     */
    fun restrict(config: IdeConfig): IdeConfig = config.copy(
        toolPaths = emptyMap(),
        toolEnv = emptyMap(),
        extraPath = emptyList(),
        lsp = config.lsp.mapValues { (_, l) -> l.copy(command = null, args = emptyList(), env = emptyMap()) },
    )

    /**
     * Gründe, warum der Workspace eine Entscheidung braucht, aus den Texten seiner Dateien (Workspace-Datei bzw.
     * `workspace.json`, Ordnerdateien, `tasks.json`, `launch.json`); leer = nichts Ausführbares.
     */
    fun restrictedContent(texts: List<String?>): List<String> = texts.filterNotNull().flatMap { text ->
        val o = IdeConfigParser.parseObject(text) ?: return@flatMap emptyList<String>()
        buildList {
            if ((o["tools"] as? JsonObject)?.values?.any { it.isNotEmptyJson() } == true) add("tools")
            if ((o["lsp"] as? JsonObject)?.values?.any { s -> (s as? JsonObject)?.keys?.any { it in EXECUTING_LSP_KEYS } == true } == true) add("lsp")
            listOf("tasks", "launch", "configurations").filter { (o[it] as? JsonArray)?.isNotEmpty() == true }.forEach { add(it) }
        }
    }.distinct()

    private fun kotlinx.serialization.json.JsonElement.isNotEmptyJson(): Boolean = when (this) {
        is JsonObject -> isNotEmpty()
        is JsonArray -> isNotEmpty()
        else -> toString().trim('"').isNotEmpty()
    }
}
