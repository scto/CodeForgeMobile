/**
 * Plugin: SVG-Werkzeuge – Vorschau im WebView (ohne Netz, JavaScript aus) und Befehle Verkleinern/Formatieren.
 */
package com.codeforge.plugin.svgtools

import android.webkit.WebView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PreviewFile
import java.io.File

class SvgPreview : PluginPreview {
    override val id = "svg"
    override val title = "SVG-Vorschau"
    override val filePatterns = listOf("*.svg")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        val svg = file.text ?: runCatching { File(file.path).readText() }.getOrDefault("")
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    settings.blockNetworkLoads = true
                    settings.allowFileAccess = false
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                }
            },
            update = { it.loadDataWithBaseURL(null, Svg.previewHtml(svg), "text/html", "utf-8", null) },
            modifier = modifier.fillMaxWidth().height(HEIGHT.dp),
        )
    }

    private companion object {
        const val HEIGHT = 420
    }
}
