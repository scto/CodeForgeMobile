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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schema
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
import com.codeforge.ui3.CfPanelHeader
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

/** Einstellungen, die der Bildschirm beim Öffnen liest. */
data class DrawioOptions(val autosave: Boolean)

class DrawioScreen(private val path: () -> String?, private val options: () -> DrawioOptions) : PluginScreen {
    override val id = ID
    override val title = "draw.io"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val file = remember { path()?.let(::File) }
        val dark = isSystemInDarkTheme()
        var status by remember { mutableStateOf<String?>(null) }
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = listOfNotNull(file?.name ?: "draw.io", status).joinToString("  ·  "))
            if (file == null) {
                CfEmptyState(title = "Kein Diagramm gewählt", message = "Eine .drawio-Datei im Dateibaum öffnen.", icon = Icons.Filled.Schema)
                return@Column
            }
            val opts = remember { options() }
            val bridge = remember { DrawioBridge(file, opts.autosave, onStatus = { status = it }, onExit = scope::close) }
            DisposableEffect(Unit) { onDispose { bridge.detach() } }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> createWebView(ctx, bridge, Drawio.embedUrl(dark, Locale.getDefault().language, opts.autosave)) },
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
                send(Drawio.load(runCatching { file.readText() }.getOrDefault(""), file.name, autosave))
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
            Drawio.Event.Exit -> onExit()
            is Drawio.Event.Unknown -> Unit
        }
    }

    private fun write(xml: String) {
        if (xml.isBlank()) return
        val ok = runCatching { file.writeText(xml) }.isSuccess
        onStatus(if (ok) "Gespeichert" else "Speichern fehlgeschlagen")
        if (ok) send(Drawio.saved())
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
