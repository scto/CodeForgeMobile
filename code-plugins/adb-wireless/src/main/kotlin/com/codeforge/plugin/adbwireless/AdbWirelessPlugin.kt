/**
 * Plugin: ADB über WLAN (API 5, App-Prozess)
 *
 * Kopplung und Verbindung über „Kabelloses Debugging“ (Android 11+), auch mit dem eigenen Gerät über 127.0.0.1;
 * Installieren der gebauten APK, Start der App und Logcat im Terminal. Braucht das Paket android-tools (adb).
 */
package com.codeforge.plugin.adbwireless

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class AdbWirelessPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = AdbState(s, context) { ide.files.projectRoot() }
        context.register(PluginUiPoints.SCREEN, AdbScreen(state, ide))
        context.register(PluginUiPoints.SIDEBAR, AdbSidebar(state, ide))
        ide.commands.register("open", "ADB über WLAN öffnen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, AdbScreen.ID))
            null
        }, CATEGORY)
        ide.commands.register("installLatest", "Neueste APK installieren und starten", IdeCommandHandler {
            state.installLatest()
            null
        }, CATEGORY)
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "ADB"
    }
}
