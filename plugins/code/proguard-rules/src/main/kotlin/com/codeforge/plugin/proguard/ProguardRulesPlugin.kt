/**
 * Plugin: ProGuard/R8-Regeln (API 7, App-Prozess)
 *
 * Zeigt die Keep- und Optionsregeln aller `.pro`-Dateien des Projekts nach Gruppen geordnet mit Erklärung, was jede
 * Regel bewirkt, und Hinweisen auf zu breite, doppelte oder R8 abschaltende Regeln. Regeln lassen sich per Schalter
 * aus- und einschalten (auskommentieren); fertige Vorlagen (Gson, Retrofit, kotlinx.serialization, Parcelable …)
 * werden ausgewählt und in eine Regeldatei eingefügt.
 */
package com.codeforge.plugin.proguard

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

class ProguardRulesPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = RulesState(s, ide)
        context.register(PluginUiPoints.SIDEBAR, RulesSidebar(state))
        context.register(PluginUiPoints.SCREEN, TemplatesScreen(state))
        ide.commands.register("reload", "R8-Regeln neu laden", IdeCommandHandler { state.reload(); null }, CATEGORY)
        ide.commands.register("templates", "R8-Regeln: Vorlagen einfügen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, TemplatesScreen.ID))
            null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> state.reload(event.rootPath)
                is PluginEvent.ProjectClosed -> state.reload(null)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "R8-Regeln"
    }
}
