/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 */
package com.codeforge.libs.agent

import kotlinx.serialization.json.JsonObject

/** Liefert die aktuellen Einstellungen der App (Name → Wert), z. B. `theme.mode` → `DARK`. */
fun interface AgentAppSettings {
    /** Aktuelle Werte; leer, wenn nichts gelesen werden konnte. */
    suspend fun read(): Map<String, String>
}

/** Werkzeug `get_app_settings`: liest die Oberflächen- und Editor-Einstellungen der IDE selbst (nur lesend). */
class AppSettingsTool(private val settings: AgentAppSettings) : AgentTool {
    override val name = "get_app_settings"
    override val kind = ToolKind.READ
    override val description =
        "Reads CodeForge's own current settings: app theme (light/dark/system), color scheme, dynamic colors, UI density, " +
            "editor font, font size, tab size, word wrap, minimap and similar. These are settings of this IDE app, not of " +
            "the user's project. Use it before giving advice that depends on how the IDE looks or behaves. Read-only."
    override val parameters = objectSchema(emptyList())

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val values = settings.read()
        return if (values.isEmpty()) {
            ToolResult.error("App settings are not available.")
        } else {
            ToolResult(values.entries.sortedBy { it.key }.joinToString("\n") { (key, value) -> "$key: $value" })
        }
    }
}
