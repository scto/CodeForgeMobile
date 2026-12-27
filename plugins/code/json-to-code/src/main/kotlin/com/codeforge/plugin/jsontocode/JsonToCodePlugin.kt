/**
 * Plugin: JSON → Code (API 5, App-Prozess)
 *
 * Nach dem Vorbild von „Paste JSON as Code“ (quicktype.quicktype, Apache-2.0 – eigene Umsetzung): erzeugt aus JSON
 * Datenklassen für Kotlin (kotlinx.serialization, Moshi, Gson, ohne Bibliothek), Dart (fromJson/toJson oder
 * json_serializable) und TypeScript. Felder, die in Listen-Elementen fehlen oder `null` sind, werden nullbar;
 * Schlüssel wie `first_name` werden zu `firstName` mit Namens-Annotation.
 */
package com.codeforge.plugin.jsontocode

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_api.TextEdit
import com.codeforge.libs.plugin_ui_api.PluginUiPoints

class JsonToCodePlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        val defaultTarget = { runCatching { Target.valueOf(context.settings().getString("target")) }.getOrDefault(Target.KOTLINX) }
        context.register(PluginUiPoints.SCREEN, JsonScreen(ide, defaultTarget))
        ide.commands.register("open", "JSON in Code umwandeln …", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, JsonScreen.ID))
            null
        }, "JSON → Code")
        context.register(PluginExtensionPoints.EDITOR_ACTION, object : EditorAction {
            override val id = "convertSelection"
            override val title = "Markiertes JSON in Datenklassen umwandeln"
            override val kind = EditorAction.KIND_REFACTOR

            override fun isAvailable(context: EditorContext): Boolean =
                context.hasSelection && context.selectedText.trimStart().let { it.startsWith("{") || it.startsWith("[") }

            override suspend fun perform(context: EditorContext): List<EditorEffect> {
                val target = Generators.targetFor(context.filePath, defaultTarget())
                val code = runCatching { Generators.generate(context.selectedText, "Root", target) }
                    .getOrElse { return listOf(EditorEffect.ShowMessage("Ungültiges JSON: ${it.message}")) }
                return listOf(EditorEffect.ApplyEdits(listOf(TextEdit(context.selectionStart, context.selectionEnd, code))))
            }
        })
    }

    override fun onUnload() = Unit
}
