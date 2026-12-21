package {{packageName}}

import com.codeforge.libs.plugin_api.ActionContribution
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.CommandArgs
import com.codeforge.libs.plugin_api.CommandContribution
import com.codeforge.libs.plugin_api.LayoutContribution
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.ThemeContribution
import com.codeforge.libs.plugin_api.ThemeShapes
import com.codeforge.libs.plugin_api.ThemeTypography
import com.codeforge.libs.plugin_api.WorkbenchActionLocation
import com.codeforge.libs.plugin_api.WorkbenchContext
import com.codeforge.libs.plugin_api.WorkbenchEvent
import com.codeforge.libs.plugin_api.WorkbenchEventListener
import com.codeforge.libs.plugin_api.WorkbenchPoints
import java.io.File

/** Werkbank-Plugin (API 9): Beiträge an den Andockstellen aus [WorkbenchPoints]. */
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val log = context.logger("werkbank")
        val commandId = "{{packageName}}.countKeys"

        // Befehl: erscheint in der Befehlspalette nur, wenn eine JSON-Datei aktiv ist.
        context.register(WorkbenchPoints.COMMAND, object : CommandContribution {
            override val id = commandId
            override val title = "JSON: Schlüssel zählen"
            override val category = "JSON"
            override fun isAvailable(context: WorkbenchContext) = context.languageId == "json"
            override suspend fun run(args: CommandArgs) {
                val path = args.activeFilePath ?: return
                log.info("$path: ${JsonKeys.count(File(path).readText())} Schlüssel")
            }
        })

        // Derselbe Befehl im Kontextmenü des Editors.
        context.register(WorkbenchPoints.ACTION, ActionContribution(commandId, WorkbenchActionLocation.EDITOR_CONTEXT, group = "json"))

        // Farbschema mit Schrift und Formen: Einstellungen → Darstellung → „Aus Erweiterungen“.
        context.register(
            WorkbenchPoints.THEME,
            ThemeContribution(
                id = "fokus",
                label = "Fokus",
                isDark = true,
                colors = mapOf("brand" to 0xFF60A5FA.toInt(), "surface" to 0xFF0F172A.toInt(), "background" to 0xFF0B1120.toInt()),
                typography = ThemeTypography(fontScale = 0.95f, headingWeight = 600),
                shapes = ThemeShapes(extraSmall = 3, small = 4, medium = 6, large = 10, extraLarge = 10),
            ),
        )

        // Layout-Vorlage: aktiv mit "workbench": { "layout": "fokus" } in settings.json oder workspace.json.
        context.register(WorkbenchPoints.LAYOUT, LayoutContribution("fokus", "Fokus", rail = listOf("files", "search", "git")))

        // Ereignisse kommen auf einem Hintergrund-Thread.
        context.register(WorkbenchPoints.EVENTS, WorkbenchEventListener { event ->
            if (event is WorkbenchEvent.FileSaved) log.info("Gespeichert: ${event.path}")
        })
    }

    // Beiträge aus register(...) entfernt die App beim Entladen selbst.
    override fun onUnload() = Unit
}
