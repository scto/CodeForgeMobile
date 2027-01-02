/**
 * Plugin: Bilder-Galerie (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Image Asset Manager (svg-icon-manager.svg-icon-manager, MIT) und Flutter Asset Viewer: alle
 * Bilder des Projekts als Raster in der Seitenleiste, Suche und Format-Filter, große Vorschau mit Abmessungen,
 * Pfad kopieren und Referenz (`R.drawable.x`, `@drawable/x`, Asset- oder Projektpfad) an der Cursorposition einfügen.
 */
package com.codeforge.plugin.imagegallery

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ImageGalleryPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val settings = context.settings()
        val state = GalleryState(s, ide) { settings.getBoolean(SEARCH_EVERYWHERE) }
        // Schalter in den Plugin-Einstellungen: sofort neu durchsuchen.
        settings.addChangeListener { key -> if (key == SEARCH_EVERYWHERE) s.launch { state.scan() } }
        context.register(PluginUiPoints.SIDEBAR, GallerySidebar(state))
        context.register(PluginUiPoints.SCREEN, GalleryScreen(state))
        ide.commands.register("rescan", "Bilder-Galerie: neu durchsuchen", IdeCommandHandler { state.scan(); null }, CATEGORY)
        ide.commands.register("open", "Bilder-Galerie öffnen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, GalleryScreen.ID))
            null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> state.scan(event.rootPath)
                is PluginEvent.ProjectClosed -> state.scan(null)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "Bilder-Galerie"
        const val SEARCH_EVERYWHERE = "searchEverywhere"
    }
}
