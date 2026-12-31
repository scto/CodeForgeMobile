/**
 * Plugin: draw.io-Editor – Bildschirm mit eingebettetem Editor (WebView, nur diagrams.net), Speichern in die Datei.
 */
package com.codeforge.plugin.drawioeditor

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

/** Einstellungen, die der Bildschirm beim Öffnen liest. */
data class DrawioOptions(
    val autosave: Boolean,
    val theme: Drawio.Theme = Drawio.Theme.AUTO,
    val sketch: Boolean = false,
    val grid: Boolean = true,
    val math: Boolean = false,
    val libraries: List<String> = emptyList(),
)

/** Export-Ziele im Kopf der Ansicht. */
internal enum class ExportTarget(val label: String, val format: String, val suffix: String) {
    SVG("SVG-Bild", "svg", ".svg"),
    PNG("PNG-Bild", "png", ".png"),
    EDITABLE_SVG("Bearbeitbares SVG (.drawio.svg)", "xmlsvg", ".drawio.svg"),
    EDITABLE_PNG("Bearbeitbares PNG (.drawio.png)", "xmlpng", ".drawio.png"),
}

class DrawioScreen(private val path: () -> String?, private val options: () -> DrawioOptions) : PluginScreen {
    override val id = ID
    override val title = "draw.io"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val file = remember { path()?.let(::File) }
        val dark = isSystemInDarkTheme()
        var status by remember { mutableStateOf<String?>(null) }
        val opts = remember { options() }
        val bridge = remember { file?.let { DrawioBridge(it, opts.autosave, onStatus = { s -> status = s }, onExit = scope::close) } }
        var menu by remember { mutableStateOf(false) }
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = listOfNotNull(file?.name ?: "draw.io", status).joinToString("  ·  ")) {
                if (bridge != null) {
                    Box {
                        CfIconButton(Icons.Filled.IosShare, "Exportieren", onClick = { menu = true })
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            ExportTarget.entries.forEach { t ->
                                DropdownMenuItem(text = { Text(t.label) }, onClick = { menu = false; bridge.exportTo(t) })
                            }
                        }
                    }
                }
            }
            if (file == null || bridge == null) {
                CfEmptyState(
                    title = "Kein Diagramm gewählt",
                    message = "Eine .drawio-, .drawio.svg- oder .drawio.png-Datei im Dateibaum öffnen.",
                    icon = Icons.Filled.Schema,
                )
                return@Column
            }
            DisposableEffect(Unit) { onDispose { bridge.detach() } }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val url = Drawio.embedUrl(
                        Drawio.UrlOptions(dark, Locale.getDefault().language, opts.autosave, opts.theme, opts.sketch, opts.grid, opts.math, opts.libraries),
                    )
                    createWebView(ctx, bridge, url)
                },
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(ctx: android.content.Context, bridge: DrawioBridge, url: String): WebView = WebView(ctx).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        addJavascriptInterface(bridge, "CfDrawio")
        webViewClient = DiagramsOnly(bridge)
        bridge.attach(this)
        loadUrl(url)
    }

    companion object {
        const val ID = "editor"
    }
}

/** Lässt nur diagrams.net zu; hängt nach dem Laden den Nachrichtenempfänger ein. */
private class DiagramsOnly(private val bridge: DrawioBridge) : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = !Drawio.allowed(request.url.host)

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (Drawio.allowed(request.url.host) || request.url.scheme == "data" || request.url.scheme == "blob") {
            null
        } else {
            WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
        }

    override fun onPageFinished(view: WebView, url: String) = bridge.pageReady()
}

/** Vermittelt zwischen draw.io (postMessage) und der Datei. */
internal class DrawioBridge(
    private val file: File,
    private val autosave: Boolean,
    private val onStatus: (String?) -> Unit,
    private val onExit: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val format = Drawio.formatOf(file.name) ?: Drawio.Format.DRAWIO
    private val pendingExports = HashMap<String, File>()
    private var exportCounter = 0
    private var web: WebView? = null
    private var loaded = false
    private var attempts = 0

    fun attach(view: WebView) {
        web = view
    }

    fun detach() {
        main.removeCallbacksAndMessages(null)
        web?.destroy()
        web = null
    }

    /** Seite geladen: Empfänger einhängen, Diagramm senden (wiederholt, bis draw.io „load“ meldet). */
    fun pageReady() {
        web?.evaluateJavascript(LISTENER, null)
        scheduleLoad(0)
    }

    private fun scheduleLoad(delay: Long) {
        main.postDelayed({
            if (!loaded && attempts < MAX_ATTEMPTS && web != null) {
                attempts++
                send(Drawio.load(runCatching { Drawio.readDiagram(file) }.getOrDefault(""), file.name, autosave))
                scheduleLoad(RETRY_MS)
            }
        }, delay)
    }

    private fun send(message: String) {
        val js = "window.postMessage(${org.json.JSONObject.quote(message)}, '*');"
        main.post { web?.evaluateJavascript(js, null) }
    }

    @JavascriptInterface
    fun post(message: String) {
        val event = Drawio.parse(message) ?: return
        main.post { handle(event) }
    }

    private fun handle(event: Drawio.Event) {
        when (event) {
            Drawio.Event.Init -> if (!loaded) scheduleLoad(0)
            Drawio.Event.Loaded -> {
                loaded = true
                onStatus(null)
            }
            is Drawio.Event.Save -> {
                write(event.xml)
                if (event.exit) onExit()
            }
            is Drawio.Event.Autosave -> write(event.xml)
            is Drawio.Event.Export -> writeExport(event)
            Drawio.Event.Exit -> onExit()
            is Drawio.Event.Unknown -> Unit
        }
    }

    // .drawio: XML direkt; .drawio.svg/.png: draw.io erzeugt das Bild mit eingebettetem Diagramm (Export-Antwort).
    private fun write(xml: String) {
        if (xml.isBlank()) return
        val exportFormat = format.exportFormat
        if (exportFormat != null) {
            request(exportFormat, file)
            return
        }
        val ok = runCatching { file.writeText(xml) }.isSuccess
        onStatus(if (ok) "Gespeichert" else "Speichern fehlgeschlagen")
        if (ok) send(Drawio.saved())
    }

    /** Diagramm als [target] neben die Datei exportieren (freier Name). */
    fun exportTo(target: ExportTarget) {
        val dest = Drawio.freeFile(file.parentFile ?: File("."), Drawio.baseName(file.name), target.suffix)
        main.post { request(target.format, dest) }
    }

    private fun request(exportFormat: String, dest: File) {
        val tag = "e${++exportCounter}"
        pendingExports[tag] = dest
        send(Drawio.export(exportFormat, tag))
    }

    private fun writeExport(event: Drawio.Event.Export) {
        val dest = event.tag?.let { pendingExports.remove(it) } ?: return
        val bytes = Drawio.decodeDataUri(event.data)
        val ok = bytes != null && runCatching { dest.writeBytes(bytes) }.isSuccess
        val own = dest == file
        onStatus(
            when {
                !ok -> "Export fehlgeschlagen"
                own -> "Gespeichert"
                else -> "Exportiert: ${dest.name}"
            },
        )
        if (ok && own) send(Drawio.saved())
    }

    private companion object {
        const val MAX_ATTEMPTS = 8
        const val RETRY_MS = 1_500L
        // Nur Nachrichten des Editors weiterreichen (eigene Aktionen enthalten "action", keine "event").
        const val LISTENER = "(function(){if(window.__cfDrawio)return;window.__cfDrawio=true;" +
            "window.addEventListener('message',function(e){if(typeof e.data==='string'&&e.data.indexOf('\"event\"')>=0)" +
            "{CfDrawio.post(e.data);}});})();"
    }
}
