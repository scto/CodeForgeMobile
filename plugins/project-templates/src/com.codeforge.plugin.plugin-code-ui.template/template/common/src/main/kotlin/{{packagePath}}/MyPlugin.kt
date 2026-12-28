package {{packageName}}

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiPoints

/**
 * Code-Plugin mit Oberfläche (UI3). Registriert die Seitenleisten-Ansicht „TODOs“ (Symbol in der Seitenleiste des
 * Projekts) und den Befehl „TODOs zählen“. Die Oberfläche steht in [TodoView], die Suche in [TodoScanner].
 */
class MyPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SIDEBAR, TodoSidebar(ide))
        ide.commands.register("count", "TODOs zählen", IdeCommandHandler {
            val root = ide.files.projectRoot() ?: return@IdeCommandHandler "Kein Projekt geöffnet"
            "${TodoScanner.scan(java.io.File(root)).size} TODO/FIXME im Projekt"
        }, "Mein Plugin")
    }

    override fun onUnload() = Unit
}

/** Seitenleisten-Ansicht: Symbol, Titel und Inhalt. */
private class TodoSidebar(private val ide: IdeApi) : PluginSidebarView {
    override val id = "todos"
    override val title = "TODOs"
    override val icon: ImageVector = Icons.Filled.Checklist

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) = TodoView(scope.projectRoot, ide, modifier)
}
