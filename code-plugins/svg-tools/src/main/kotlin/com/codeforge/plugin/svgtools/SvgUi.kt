/**
 * Plugin: SVG-Studio – Vorschau neben dem Text-Editor (Dateityp `*.svg`, auch ungespeichert).
 */
package com.codeforge.plugin.svgtools

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
        SvgPreviewPane(svg, fullscreen = false, modifier = modifier.fillMaxWidth().height(HEIGHT.dp))
    }

    private companion object {
        const val HEIGHT = 420
    }
}
