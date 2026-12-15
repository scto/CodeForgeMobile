/**
 * Plugin: Mermaid-Vorschau (API 5, App-Prozess)
 *
 * Vorschau „Mermaid“ für Markdown (```mermaid-Blöcke) und .mmd-Dateien in einer WebView. JavaScript läuft nur für die
 * geprüfte Mermaid-Bibliothek; Netz ist in der WebView gesperrt, Dateizugriff nur auf diese eine Datei.
 */
package com.codeforge.plugin.mermaid

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSpace
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MermaidPreviewPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val dir = File(context.hostServices.homeDir, ".cache/codeforge/mermaid")
        context.register(PluginUiExtensionPoints.PREVIEW, MermaidPreview(MermaidLibrary(dir)))
    }

    override fun onUnload() = Unit
}

private class MermaidPreview(private val library: MermaidLibrary) : PluginPreview {
    override val id = "mermaid"
    override val title = "Mermaid"
    override val filePatterns = listOf("*.{md,markdown,mmd,mermaid}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        val state by library.state.collectAsState()
        val scope = rememberCoroutineScope()
        val source = file.text ?: remember(file.path) { runCatching { File(file.path).readText() }.getOrDefault("") }
        var debounced by remember(file.path) { mutableStateOf(source) }
        LaunchedEffect(source) {
            delay(DEBOUNCE_MS)
            debounced = source
        }
        val blocks = remember(debounced) { Mermaid.blocks(File(file.path).name, debounced) }
        Column(modifier.fillMaxWidth()) {
            when (val s = state) {
                LibraryState.Missing, is LibraryState.Failed -> {
                    CfEmptyState(
                        title = "Mermaid ${Mermaid.VERSION} laden",
                        message = (s as? LibraryState.Failed)?.message
                            ?: "Einmalig 5,7 MB von jsDelivr bzw. unpkg (MIT-Lizenz), danach ohne Netz.",
                        action = { CfPrimaryButton("Laden", onClick = { scope.launch { library.download() } }) },
                    )
                }
                is LibraryState.Loading -> {
                    Text("Mermaid wird geladen … ${s.percent} %", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(CfSpace.M))
                    LinearProgressIndicator(progress = { s.percent / PERCENT_F }, modifier = Modifier.fillMaxWidth())
                }
                LibraryState.Ready -> if (blocks.isEmpty()) {
                    CfEmptyState(title = "Keine Mermaid-Diagramme", message = "```mermaid-Block in Markdown oder eine .mmd-Datei")
                } else {
                    val panel = CfColors.panel
                    val text = CfColors.text
                    val muted = CfColors.textSecondary
                    val dark = panel.luminance() < DARK_LUMINANCE
                    val html = remember(blocks, dark, panel, text, muted) {
                        Mermaid.page(blocks, dark, hex(panel), hex(text), hex(muted))
                    }
                    Diagrams(html, library.path)
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Diagrams(html: String, script: File) {
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(PAGE_HEIGHT.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowFileAccess = true
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = OnlyLibraryClient(script)
            }
        },
        update = { view ->
            if (view.tag != html.hashCode()) {
                view.tag = html.hashCode()
                view.loadDataWithBaseURL("file://${script.parentFile?.absolutePath}/", html, "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

/** Erlaubt nur die geprüfte Bibliothek; jede andere Anfrage und jeder Link wird blockiert. */
private class OnlyLibraryClient(private val script: File) : WebViewClient() {
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val path = request.url.path
        return if (request.url.scheme == "file" && path != null && File(path).canonicalPath == script.canonicalPath) null else blocked()
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true

    private fun blocked() = WebResourceResponse("text/plain", "utf-8", HTTP_FORBIDDEN, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}

private fun hex(c: Color): String = "#%06X".format(c.toArgb() and RGB_MASK)

private const val DEBOUNCE_MS = 400L
private const val PAGE_HEIGHT = 560
private const val HTTP_FORBIDDEN = 403
private const val RGB_MASK = 0xFFFFFF
private const val PERCENT_F = 100f
private const val DARK_LUMINANCE = 0.5f
