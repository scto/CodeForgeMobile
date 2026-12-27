/**
 * Plugin: Design-Studio (API 11, App-Prozess)
 *
 * Designs wie in Figma: Frames in festen Größen (Smartphone, Tablet, Desktop, Icon, A4 …) auf einer Zeichenfläche mit
 * Formen, Text, Bildern, Verläufen und Ebenen; Frames anlegen, umbenennen, in der Größe ändern, löschen; Vorschau je
 * Frame; Quellcode als SVG, Vector Drawable und Compose; Import von SVG, PNG, JPG, WebP und GIF; Export als SVG, PNG
 * (frei und je Dichte), PDF (alle Frames), HTML, Vector Drawable und Compose-ImageVector; KI-Entwurf eines Frames.
 * Gespeichert wird als `.cfdesign` (ein lesbares SVG), das aus dem Dateibaum direkt im Design-Studio öffnet.
 */
package com.codeforge.plugin.designstudio

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.WorkbenchPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import com.codeforge.plugin.svgtools.SvgSession
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class DesignStudioPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    @Volatile private var newFileDir: String? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val parts = DesignParts(SvgSession(s, ide), SvgSession(s, ide), ide, context.pluginId)
        context.register(PluginUiPoints.SCREEN, DesignStudioScreen(parts))
        context.register(PluginUiPoints.SCREEN, DesignNewScreen(parts) { newFileDir ?: ide.files.projectRoot() })
        context.register(WorkbenchPoints.EDITOR, DesignEditorProvider(parts.session))
        context.register(PluginUiPoints.EDITOR_VIEW, DesignStudioView(parts))
        ide.commands.register("new", "Neues Design", IdeCommandHandler { args ->
            val target = args["path"]?.let(::File)
            newFileDir = (if (target?.isDirectory == true) target else target?.parentFile)?.absolutePath
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DesignNewScreen.ID))
            null
        }, CATEGORY)
        ide.commands.register("open", "Im Design-Studio öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                ImportKind.of(path) == ImportKind.DESIGN -> {
                    parts.session.open(path)
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DesignStudioScreen.ID))
                    null
                }
                else -> "Keine .cfdesign-Datei"
            }
        }, CATEGORY)
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "Design"
    }
}
