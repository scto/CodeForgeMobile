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
    CHECKER(
        "Schachbrett",
        // lineare Verläufe statt conic-gradient: den kennen ältere WebViews nicht
        "background-color:#1c1c1c;background-image:linear-gradient(45deg,#2a2a2a 25%,transparent 25%,transparent 75%,#2a2a2a 75%)," +
            "linear-gradient(45deg,#2a2a2a 25%,transparent 25%,transparent 75%,#2a2a2a 75%);background-size:20px 20px;" +
            "background-position:0 0,10px 10px",
    ),
    LIGHT("Hell", "background:#ffffff"),
    DARK("Dunkel", "background:#121212"),
}

object SvgRaster {
    /**
     * HTML der Vorschau für eine Fläche von [boxWidth]×[boxHeight] CSS-px (= dp): das SVG direkt im Dokument (kein
     * `data:`-Bild), eingepasst, mittig und in fester Pixelgröße – ohne `%`/`vh`, die in manchen WebViews 0 ergeben.
     * JavaScript bleibt in der Vorschau aus.
     */
    fun previewHtml(svg: String, background: PreviewBackground, boxWidth: Int, boxHeight: Int): String {
        val size = SvgEdits.size(svg)
        val aspect = if (size != null && size.width > 0f && size.height > 0f) size.width / size.height else 1f
        val maxW = boxWidth * FIT
        val maxH = boxHeight * FIT
        val w = if (maxW / aspect <= maxH) maxW else maxH * aspect
        val h = w / aspect
        val left = (boxWidth - w) / 2f
        val top = (boxHeight - h) / 2f
        val box = "left:${SvgNumbers.fmt(left)}px;top:${SvgNumbers.fmt(top)}px;width:${SvgNumbers.fmt(w)}px;height:${SvgNumbers.fmt(h)}px"
        return "<!doctype html><html><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1, minimum-scale=0.25, maximum-scale=16\">" +
            "<style>html,body{margin:0;padding:0}body{width:${boxWidth}px;height:${boxHeight}px;position:relative;${background.css}}" +
            ".s{position:absolute;$box}.s>svg{width:100%;height:100%;display:block}</style></head>" +
            "<body><div class=\"s\">${SvgEdits.forInline(svg)}</div></body></html>"
    }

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
    internal fun jsString(text: String): String = buildString {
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
    private const val FIT = 0.88f
    private const val DATA_PREFIX = "data:image/png"
}
