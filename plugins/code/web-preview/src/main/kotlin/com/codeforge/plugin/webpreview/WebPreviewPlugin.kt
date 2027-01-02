/**
 * Plugin: Web-Vorschau
 *
 * Zeigt HTML-Dateien und Markdown (über [MarkdownHtml]) in einer WebView. Sicher voreingestellt: JavaScript aus,
 * keine Netzwerkzugriffe, Dateizugriff nur innerhalb des Projektordners (bzw. des Ordners der Datei); beides lässt sich
 * je Vorschau einschalten. Links ins Netz öffnen den Browser, Links auf Projektdateien den Editor.
 */
package com.codeforge.plugin.webpreview

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSpace
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.delay

class WebPreviewPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginUiExtensionPoints.PREVIEW, HtmlPreview)
        context.register(PluginUiExtensionPoints.PREVIEW, MarkdownWebPreview)
    }

    override fun onUnload() = Unit
}

private object HtmlPreview : PluginPreview {
    override val id = "html"
    override val title = "Web-Vorschau (HTML)"
    override val filePatterns = listOf("*.{html,htm,xhtml}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        WebPreviewContent(file, host, modifier) { text, _ -> text }
    }
}

private object MarkdownWebPreview : PluginPreview {
    override val id = "markdown-web"
    override val title = "Web-Vorschau (Markdown)"
    override val filePatterns = listOf("*.{md,markdown,mdown}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        WebPreviewContent(file, host, modifier) { text, css ->
            MarkdownHtml.page(File(file.path).name, MarkdownHtml.render(text), css)
        }
    }
}

/** Einstellungen einer Vorschau. */
private data class WebOptions(val javaScript: Boolean = false, val network: Boolean = false)

@Composable
private fun WebPreviewContent(file: PreviewFile, host: PanelHost, modifier: Modifier, toHtml: (String, String) -> String) {
    // Hell/Dunkel: Die Theme-Farben fließen über themeCss in die Seite.
    PreviewThemed(modifier) { WebPreviewBody(file, host, Modifier, toHtml) }
}

@Composable
private fun WebPreviewBody(file: PreviewFile, host: PanelHost, modifier: Modifier, toHtml: (String, String) -> String) {
    var options by rememberSaveable(file.path, stateSaver = OptionsSaver) { mutableStateOf(WebOptions()) }
    val source = file.text ?: remember(file.path) { runCatching { File(file.path).readText() }.getOrDefault("") }
    // Kurz warten, damit nicht jeder Tastendruck die Seite neu lädt.
    var debounced by remember(file.path) { mutableStateOf(source) }
    LaunchedEffect(source) {
        delay(DEBOUNCE_MS)
        debounced = source
    }
    val css = themeCss(
        text = CfColors.text, muted = CfColors.textSecondary, background = CfColors.panel,
        border = CfColors.border, link = CfColors.brand, code = CfColors.elevated,
    )
    val html = remember(debounced, css) { toHtml(debounced, css) }
    val dir = File(file.path).parentFile
    val root = host.projectRoot?.let(::File)?.takeIf { dir?.canonicalPath?.startsWith(it.canonicalPath) == true } ?: dir
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
            CfChip("JavaScript", selected = options.javaScript, onClick = { options = options.copy(javaScript = !options.javaScript) })
            CfChip("Netzwerk", selected = options.network, onClick = { options = options.copy(network = !options.network) })
            PreviewThemeButton()
            Text(
                if (options.javaScript || options.network) "Nur für vertrauenswürdige Dateien" else "Sicher: ohne Skripte und Netz",
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
            )
        }
        WebPage(html = html, baseDir = dir, root = root, options = options, host = host)
    }
}

private val OptionsSaver = androidx.compose.runtime.saveable.Saver<WebOptions, List<Boolean>>(
    save = { listOf(it.javaScript, it.network) },
    restore = { WebOptions(it[0], it[1]) },
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPage(html: String, baseDir: File?, root: File?, options: WebOptions, host: PanelHost) {
    val base = baseDir?.let { "file://${it.absolutePath}/" }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(PAGE_HEIGHT.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.allowFileAccess = true
                settings.allowContentAccess = false
                @Suppress("DEPRECATION")
                settings.allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                settings.allowUniversalAccessFromFileURLs = false
                settings.domStorageEnabled = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = GuardedClient(root, host)
            }
        },
        update = { view ->
            view.settings.javaScriptEnabled = options.javaScript
            view.settings.blockNetworkLoads = !options.network
            val key = "${html.hashCode()}|${options.javaScript}|${options.network}"
            if (view.tag != key) {
                view.tag = key
                (view.webViewClient as? GuardedClient)?.restoreScrollY = view.scrollY
                view.loadDataWithBaseURL(base, html, "text/html", "utf-8", null)
            }
        },
        onRelease = { it.destroy() },
    )
}

/** Sperrt Dateien außerhalb von [root]; Netzlinks öffnen den Browser, Projektdateien den Editor. */
private class GuardedClient(private val root: File?, private val host: PanelHost) : WebViewClient() {
    var restoreScrollY = 0

    override fun onPageFinished(view: WebView, url: String?) {
        if (restoreScrollY > 0) view.scrollTo(0, restoreScrollY)
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val uri = request.url
        if (uri.scheme != "file") return null
        val path = uri.path ?: return blocked()
        return if (allowed(File(path))) null else blocked()
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        return when (uri.scheme) {
            "http", "https", "mailto" -> {
                runCatching { view.context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                true
            }
            "file" -> {
                val target = uri.path?.let(::File)
                // Anker in derselben Seite bleiben in der WebView, andere Projektdateien öffnet der Editor.
                if (target != null && target.isFile && allowed(target)) host.openFile(target.absolutePath)
                target == null || target.isFile
            }
            else -> true
        }
    }

    private fun allowed(file: File): Boolean {
        val r = root ?: return false
        return runCatching { file.canonicalPath.startsWith(r.canonicalPath + File.separator) }.getOrDefault(false)
    }

    private fun blocked() = WebResourceResponse("text/plain", "utf-8", HTTP_FORBIDDEN, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}

private fun hex(c: Color): String = "#%06X".format(c.toArgb() and RGB_MASK)

/** Stylesheet in den Farben des App-Themes (hell und dunkel). */
internal fun themeCss(text: Color, muted: Color, background: Color, border: Color, link: Color, code: Color): String = """
    :root { color-scheme: light dark; }
    body { margin: 0; padding: 12px 16px; background: ${hex(background)}; color: ${hex(text)};
           font: 15px/1.6 system-ui, -apple-system, Roboto, sans-serif; word-wrap: break-word; }
    h1, h2 { border-bottom: 1px solid ${hex(border)}; padding-bottom: .3em; }
    h1, h2, h3, h4, h5, h6 { line-height: 1.25; margin: 1.2em 0 .6em; }
    a { color: ${hex(link)}; }
    img { max-width: 100%; }
    code { background: ${hex(code)}; border-radius: 6px; padding: .15em .4em; font: 13px ui-monospace, monospace; }
    pre { background: ${hex(code)}; border-radius: 8px; padding: 12px; overflow-x: auto; }
    pre code { background: none; padding: 0; }
    blockquote { margin: 0; padding: 0 1em; color: ${hex(muted)}; border-left: 4px solid ${hex(border)}; }
    table { border-collapse: collapse; display: block; overflow-x: auto; }
    th, td { border: 1px solid ${hex(border)}; padding: 6px 12px; }
    hr { border: 0; border-top: 1px solid ${hex(border)}; }
    li.task { list-style: none; margin-left: -1.3em; }
    .footnotes { font-size: .9em; color: ${hex(muted)}; }
""".trimIndent()

private const val DEBOUNCE_MS = 300L
private const val PAGE_HEIGHT = 560
private const val HTTP_FORBIDDEN = 403
private const val RGB_MASK = 0xFFFFFF
