# Beispiel: Werkbank-Beiträge (API 9, Entwurf)

Dieses Code-Plugin zeigt die Andockstellen aus `WorkbenchSpi.kt`: einen Befehl, der nur für JSON-Dateien angeboten
wird, einen Eintrag im Editor-Kontextmenü, ein Farbschema, eine Layout-Vorlage und einen Empfänger für
Werkbank-Ereignisse. Die Namen können sich bis zur Freigabe von API 9 noch ändern.

Was die App heute schon liest: Befehle (`COMMAND`), Aktionen in den Kontextmenüs von Editor und Dateibaum
(`ACTION`), Ereignisse (`EVENTS`), Farbschemata (`THEME`) und Layout-Vorlagen (`LAYOUT`). Editoren (`EDITOR`) und
Ansichten (`VIEW`) folgen später.

## plugin.json

```json
{
  "id": "dev.example.workbench",
  "name": "Werkbank-Beispiel",
  "version": "1.0.0",
  "publisher": "example",
  "apiVersion": 8,
  "main": "dev.example.workbench.WorkbenchPlugin",
  "permissions": ["commands", "menus", "editor", "project-events"],
  "repository": "https://github.com/example/workbench-plugin",
  "license": "MIT"
}
```

## Code

```kotlin
package dev.example.workbench

import com.codeforge.libs.plugin_api.ActionContribution
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.CommandArgs
import com.codeforge.libs.plugin_api.CommandContribution
import com.codeforge.libs.plugin_api.LayoutContribution
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.ThemeContribution
import com.codeforge.libs.plugin_api.WorkbenchActionLocation
import com.codeforge.libs.plugin_api.WorkbenchContext
import com.codeforge.libs.plugin_api.WorkbenchEvent
import com.codeforge.libs.plugin_api.WorkbenchEventListener
import com.codeforge.libs.plugin_api.WorkbenchPoints

class WorkbenchPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val log = context.logger("workbench")

        // Befehl: erscheint in der Palette nur bei einer JSON-Datei.
        context.register(WorkbenchPoints.COMMAND, object : CommandContribution {
            override val id = "dev.example.workbench.countKeys"
            override val title = "JSON: Schlüssel zählen"
            override val category = "JSON"
            override fun isAvailable(context: WorkbenchContext) = context.languageId == "json"
            override suspend fun run(args: CommandArgs) {
                log.info("Datei: ${args.activeFilePath}")
            }
        })

        // Derselbe Befehl im Kontextmenü des Editors.
        context.register(
            WorkbenchPoints.ACTION,
            ActionContribution("dev.example.workbench.countKeys", WorkbenchActionLocation.EDITOR_CONTEXT, group = "json"),
        )

        // Farbschema: erscheint in Einstellungen → Darstellung als „ext:dev.example.workbench/dusk“.
        context.register(
            WorkbenchPoints.THEME,
            ThemeContribution("dusk", "Dusk", isDark = true, colors = mapOf("brand" to 0xFFF59E0B.toInt(), "surface" to 0xFF111827.toInt())),
        )

        // Layout-Vorlage: aktiv mit "workbench": { "layout": "minimal" } in settings.json oder workspace.json.
        context.register(WorkbenchPoints.LAYOUT, LayoutContribution("minimal", "Minimal", rail = listOf("files", "git"), hidden = setOf("assets", "layouts", "modules")))

        // Ereignisse: kommen auf einem Hintergrund-Thread.
        context.register(WorkbenchPoints.EVENTS, WorkbenchEventListener { event ->
            if (event is WorkbenchEvent.FileSaved) log.info("Gespeichert: ${event.path}")
        })
    }

    override fun onUnload() = Unit
}
```

Alles Angemeldete meldet die App beim Deaktivieren oder Entfernen des Plugins automatisch ab.

## Hinweise

- `isAvailable` wird bei jedem Öffnen der Palette aufgerufen: schnell halten, keine Datei- oder Netzwerkzugriffe.
- Layout-Vorlagen gelten erst, wenn der Nutzer sie in `settings.json` bzw. `workspace.json` wählt (`workbench.layout`).
  Die ID ist die `id` der Vorlage.
- Farbrollen: Material-3-Namen wie in `contributes.colorThemes` oder die Aliasse `brand`, `blueprint`, `text`,
  `textSecondary`, `border`.
