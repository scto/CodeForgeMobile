/**
 * Plugin: PlantUML-Vorschau – WebView lädt nur Bilder vom eingestellten Server (alles andere wird blockiert).
 */
package com.codeforge.plugin.plantumlpreview

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfSpace
import java.io.ByteArrayInputStream
import java.io.File

class PlantUmlPreview(private val server: () -> String) : PluginPreview {
    override val id = "plantuml"
    override val title = "PlantUML-Vorschau"
    override val filePatterns = listOf("*.{puml,plantuml,pu,iuml,wsd}", "*.{md,markdown}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        val text = file.text ?: runCatching { File(file.path).readText() }.getOrDefault("")
        val diagrams = PlantUml.diagrams(text, markdown = file.path.endsWith(".md") || file.path.endsWith(".markdown"))
        val base = server()
        if (diagrams.isEmpty()) {
            CfEmptyState("Kein PlantUML-Diagramm", modifier, message = "@startuml … @enduml oder ```plantuml einfügen.")
            return
        }
        val html = diagrams.joinToString(
            "",
            prefix = "<!doctype html><html><head><meta name=viewport content='width=device-width'><style>body{margin:8px;background:#fff}" +
                "img{max-width:100%;display:block;margin:0 auto 24px}</style></head><body>",
            postfix = "</body></html>",
        ) { "<img src=\"${PlantUml.svgUrl(base, it)}\">" }
        Column(modifier) {
            Text("${diagrams.size} Diagramm(e) · Server: ${Uri.parse(base).host}", color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.S))
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        webViewClient = OnlyHost(Uri.parse(base).host.orEmpty())
                    }
                },
                update = { it.loadDataWithBaseURL(base, html, "text/html", "utf-8", null) },
                modifier = Modifier.fillMaxWidth().height(HEIGHT.dp),
            )
        }
    }

    private companion object {
        const val HEIGHT = 520
    }
}

// Lässt nur Anfragen an den PlantUML-Server durch.
private class OnlyHost(private val host: String) : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (request.url.host == host) null else WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
}
