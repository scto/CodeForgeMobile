/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.codeforge.core.domain.extension.ActivationEvents
import com.codeforge.core.domain.extension.ide.IdeEditorBridge
import com.codeforge.core.domain.extension.ide.IdeEditorRequest
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPanel
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginToolWindow
import com.codeforge.ui3.CfEmptyState
import java.io.File
import kotlinx.coroutines.launch

/**
 * Seitenleisten-Ansichten für Plugins ohne eigene Seitenleiste: Bildschirme, Werkzeugfenster, Bereiche und
 * Vorschauen (zeigen die aktive Datei) erscheinen als Einträge unter „Werkzeuge“ und lassen sich an die Rail heften.
 * Plugins mit eigener Seitenleiste behalten nur diese.
 */
internal object GeneratedSidebarViews {
    /** Präfix der erzeugten Ansichts-IDs (kollidiert nicht mit Plugin-IDs). */
    const val PREFIX = "cfm.auto."

    /** Erzeugte Beiträge; [own] = Plugins mit eigener Seitenleiste. */
    fun build(
        own: Set<String>,
        screens: List<Contribution<PluginScreen>>,
        tools: List<Contribution<PluginToolWindow>>,
        panels: List<Contribution<PluginPanel>>,
        previews: List<Contribution<PluginPreview>>,
        bridge: IdeEditorBridge?,
    ): List<Contribution<PluginSidebarView>> = buildList {
        screens.filter { it.pluginId !in own }.forEach { c ->
            add(Contribution<PluginSidebarView>(c.pluginId, ScreenView(c.value)))
        }
        tools.filter { it.pluginId !in own }.forEach { c ->
            add(Contribution<PluginSidebarView>(c.pluginId, ToolWindowView(c.value)))
        }
        if (bridge != null) {
            panels.filter { it.pluginId !in own }.forEach { c ->
                add(Contribution<PluginSidebarView>(c.pluginId, PanelView(c.value, bridge)))
            }
            previews.filter { it.pluginId !in own }.forEach { c ->
                add(Contribution<PluginSidebarView>(c.pluginId, PreviewView(c.value, bridge)))
            }
        }
    }.distinctBy { "${it.pluginId}/${it.value.id}" }

    /** `true`, wenn die Ansicht erzeugt (nicht vom Plugin selbst) ist. */
    fun isGenerated(view: PluginSidebarView): Boolean = view.id.startsWith(PREFIX)
}

private class ScreenView(private val screen: PluginScreen) : PluginSidebarView {
    override val id = "${GeneratedSidebarViews.PREFIX}screen.${screen.id}"
    override val title = screen.title
    override val icon: ImageVector = Icons.Filled.Widgets

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) = screen.Content(scope, modifier)
}

private class ToolWindowView(private val window: PluginToolWindow) : PluginSidebarView {
    override val id = "${GeneratedSidebarViews.PREFIX}tool.${window.id}"
    override val title = window.title
    override val icon: ImageVector = Icons.Filled.Dashboard

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) = window.Content(scope, modifier)
}

private class PanelView(private val panel: PluginPanel, private val bridge: IdeEditorBridge) : PluginSidebarView {
    override val id = "${GeneratedSidebarViews.PREFIX}panel.${panel.id}"
    override val title = panel.title
    override val icon: ImageVector = Icons.Filled.Web

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val snapshot by bridge.snapshot.collectAsState()
        val host = rememberHost(scope, snapshot.path, bridge)
        panel.Content(host, modifier)
    }
}

// Vorschau der aktiven Datei (Editor-Inhalt, auch ungespeichert); passt sie nicht, ein Hinweis.
private class PreviewView(private val preview: PluginPreview, private val bridge: IdeEditorBridge) : PluginSidebarView {
    override val id = "${GeneratedSidebarViews.PREFIX}preview.${preview.id}"
    override val title = preview.title
    override val icon: ImageVector = Icons.Filled.Preview

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val snapshot by bridge.snapshot.collectAsState()
        val path = snapshot.path
        val matches = path != null && preview.filePatterns.any { ActivationEvents.globMatches(it, File(path).name) }
        if (!matches) {
            CfEmptyState(
                title = preview.title,
                message = com.codeforge.core.resources.stringRes(
                    com.codeforge.core.resources.R.string.sidebar_preview_no_file,
                    preview.filePatterns.joinToString(", "),
                ),
                modifier = modifier,
            )
            return
        }
        val host = rememberHost(scope, path, bridge)
        val file = remember(path, snapshot.text) { com.codeforge.libs.plugin_ui_api.PreviewFile(path, snapshot.text.ifEmpty { null }) }
        preview.Content(file, host, modifier)
    }
}

@Composable
private fun rememberHost(scope: PluginSidebarScope, activePath: String?, bridge: IdeEditorBridge): PanelHost {
    val context = LocalContext.current
    val coroutines = rememberCoroutineScope()
    return remember(scope, activePath) {
        object : PanelHost {
            override val activeFilePath: String? = activePath
            override val projectRoot: String? = scope.projectRoot.ifBlank { null }
            override fun openFile(path: String) {
                coroutines.launch { bridge.request(IdeEditorRequest.Open(path)) }
                scope.close()
            }
            override fun showMessage(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            override fun close() = scope.close()
        }
    }
}
