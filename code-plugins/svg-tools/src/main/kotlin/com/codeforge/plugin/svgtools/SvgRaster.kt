/**
 * Plugin: SVG-Studio – Rastern und Vorschau über die WebView des Systems (Chromium), damit PNG und Vorschau genau so
 * aussehen wie in Browsern. Gerastert wird in ein `<canvas>` einer unsichtbaren WebView; das SVG selbst läuft als Bild
 * (Skripte darin sind abgeschaltet), Netzzugriffe sind gesperrt.
 */
package com.codeforge.plugin.svgtools

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import java.util.Base64
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Hintergrund der Vorschau. */
enum class PreviewBackground(val label: String, val css: String) {
    CHECKER("Schachbrett", "background:#1c1c1c repeating-conic-gradient(#2a2a2a 0 25%,#1c1c1c 0 50%) 0 0/20px 20px"),
    LIGHT("Hell", "background:#ffffff"),
    DARK("Dunkel", "background:#121212"),
}

object SvgRaster {
    /**
     * HTML der Vorschau: das SVG direkt im Dokument (kein `data:`-Bild – manche WebView-Versionen laden das bei
     * gesperrtem Netz nicht), eingepasst und mittig auf [background]. JavaScript bleibt in der Vorschau aus.
     */
    fun previewHtml(svg: String, background: PreviewBackground): String = """
        <!doctype html><html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1, minimum-scale=0.25, maximum-scale=16">
        <style>html,body{margin:0;height:100%;overflow:hidden}body{display:flex;align-items:center;justify-content:center;${background.css}}
        .s{width:88vw;height:88vh;display:flex;align-items:center;justify-content:center}.s>svg{width:100%;height:100%;display:block}</style></head>
        <body><div class="s">${SvgEdits.forInline(svg)}</div></body></html>
    """.trimIndent()

    /** PNG-Bytes von [svg] in [width]×[height] px; wirft bei Fehlern oder nach 20 s. */
    suspend fun png(context: Context, svg: String, width: Int, height: Int): ByteArray = withContext(Dispatchers.Main) {
        val sized = SvgEdits.withSize(svg, width, height)
        val dataUrl = withTimeout(TIMEOUT_MS) { render(context, sized, width, height) }
        Base64.getDecoder().decode(dataUrl.substringAfter("base64,"))
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private suspend fun render(context: Context, svg: String, width: Int, height: Int): String =
        suspendCancellableCoroutine { cont ->
            val view = WebView(context.applicationContext)
            val bridge = Bridge { result ->
                view.post {
                    view.destroy()
                    if (cont.isActive) cont.resume(result)
                }
            }
            view.settings.javaScriptEnabled = true
            view.settings.blockNetworkLoads = true
            view.settings.allowFileAccess = false
            view.addJavascriptInterface(bridge, "cfm")
            val literal = jsString(svg)
            val html = """
                <!doctype html><html><body><canvas id="c" width="$width" height="$height"></canvas><script>
                var img = new Image();
                img.onload = function () {
                  try {
                    var c = document.getElementById('c');
                    c.getContext('2d').drawImage(img, 0, 0, $width, $height);
                    cfm.done(c.toDataURL('image/png'));
                  } catch (e) { cfm.fail(String(e)); }
                };
                img.onerror = function () { cfm.fail('SVG ist nicht darstellbar'); };
                img.src = URL.createObjectURL(new Blob([$literal], { type: 'image/svg+xml' }));
                </script></body></html>
            """.trimIndent()
            view.loadDataWithBaseURL("https://svg.codeforge.local/", html, "text/html", "utf-8", null)
            cont.invokeOnCancellation { view.post { view.destroy() } }
        }.let { result -> if (result.startsWith(DATA_PREFIX)) result else error(result) }

    // Text als JavaScript-Zeichenkette (sicher auch für </script> und Zeilenumbrüche).
    private fun jsString(text: String): String = buildString {
        append('"')
        text.forEach { c ->
            when {
                c == '"' || c == '\\' -> append('\\').append(c)
                c == '<' || c < ' ' || c == '\u2028' || c == '\u2029' -> append(String.format(java.util.Locale.ROOT, "\\u%04x", c.code))
                else -> append(c)
            }
        }
        append('"')
    }

    // Rückruf aus JavaScript (läuft im WebView-Thread).
    private class Bridge(private val onResult: (String) -> Unit) {
        @JavascriptInterface
        fun done(dataUrl: String) = onResult(dataUrl)

        @JavascriptInterface
        fun fail(message: String) = onResult(message)
    }

    private const val TIMEOUT_MS = 20_000L
    private const val DATA_PREFIX = "data:image/png"
}
