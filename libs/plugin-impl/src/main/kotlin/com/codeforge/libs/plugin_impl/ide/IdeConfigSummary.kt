// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfig

/** Kurzübersicht der wirksamen Konfiguration für die Befehlspalette. */
internal object IdeConfigSummary {
    private const val PREFIX = "com.codeforge.plugin."

    /** Text mit Plugins, Sprachservern, Programmpfaden, Umgebung und Fehlern. */
    fun summarize(c: IdeConfig): String = listOf(
        line("Plugins", c.plugins.entries.map { (id, v) -> "${id.removePrefix(PREFIX)} (${v.size})" }),
        line("Sprachserver", c.lsp.entries.map { (id, l) -> if (l.enabled == false) "$id (aus)" else id }),
        line("Programme", c.toolPaths.keys.toList()),
        line("Umgebung", c.toolEnv.keys.toList()),
        line("PATH", c.extraPath),
        line("Editor", c.editor.entries.map { "${it.key}=${it.value}" }),
        line("Ordner", c.folders),
    ).filter { it.isNotEmpty() }.plus(c.errors)
        .joinToString("\n")
        .ifBlank { "Keine Einträge in den settings.json (Benutzer, Workspace, Ordner)." }

    private fun line(label: String, values: List<String>) = if (values.isEmpty()) "" else "$label: " + values.joinToString()
}
