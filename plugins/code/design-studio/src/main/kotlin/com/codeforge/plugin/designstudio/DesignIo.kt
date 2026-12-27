/**
 * Plugin: Design-Studio – Dateien: Design öffnen/anlegen, Bilder und SVG importieren, PDF/HTML/SVG exportieren.
 * Alles Blockierende läuft auf [Dispatchers.IO]; Rastern übernimmt [SvgRaster] (WebView).
 */
package com.codeforge.plugin.designstudio

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import com.codeforge.plugin.svgtools.SvgRaster
import java.io.File
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Was importiert werden kann. */
enum class ImportKind(val extensions: Set<String>) {
    DESIGN(setOf(DesignDoc.EXTENSION)),
    SVG(setOf("svg")),
    IMAGE(setOf("png", "jpg", "jpeg", "webp", "gif")),
    ;

    companion object {
        /** Art der Datei [path], sonst `null`. */
        fun of(path: String): ImportKind? = path.substringAfterLast('.', "").lowercase().let { ext ->
            entries.firstOrNull { ext in it.extensions }
        }
    }
}

object DesignIo {
    private val SKIP = setOf("build", ".git", ".gradle", ".idea", "node_modules", ".dart_tool", ".cxx")
    private const val MAX_FILES = 400
    private const val MAX_DEPTH = 8
    private const val MAX_IMAGE_BYTES = 6L * 1024 * 1024
    private const val PNG_SCALE = 2
    private const val PT_PER_PX = 0.75f

    /** Importierbare Dateien unter [root] (Build-/VCS-Ordner ausgenommen), höchstens [MAX_FILES]. */
    suspend fun importable(root: String): List<File> = withContext(Dispatchers.IO) {
        File(root).walkTopDown().maxDepth(MAX_DEPTH).onEnter { it.name !in SKIP }
            .filter { it.isFile && ImportKind.of(it.name) != null }.take(MAX_FILES).sortedBy { it.path.lowercase() }.toList()
    }

    /** Text einer Datei. */
    suspend fun readText(path: String): String = withContext(Dispatchers.IO) { File(path).readText() }

    /** Bild als Data-URI mit Pixelgröße. */
    suspend fun imageData(path: String): Triple<String, Int, Int> = withContext(Dispatchers.IO) {
        val file = File(path)
        require(file.length() <= MAX_IMAGE_BYTES) { "Bild ist größer als 6 MB" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Bild ist nicht lesbar" }
        val mime = when (file.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            else -> "image/png"
        }
        Triple("data:$mime;base64," + Base64.getEncoder().encodeToString(file.readBytes()), bounds.outWidth, bounds.outHeight)
    }

    /** PDF mit einer Seite je Frame (Seitengröße = Frame in pt, Inhalt doppelt gerastert). */
    suspend fun writePdf(context: Context, text: String, target: File): Int {
        val frames = DesignDoc.frames(text)
        require(frames.isNotEmpty()) { "Keine Frames im Design" }
        val pages = frames.map { f ->
            val svg = DesignDoc.frameSvg(text, f.index) ?: error("Frame „${f.name}“ ist nicht lesbar")
            Triple(f, SvgRaster.png(context, svg, (f.width * PNG_SCALE).toInt().coerceAtLeast(1), (f.height * PNG_SCALE).toInt().coerceAtLeast(1)), svg)
        }
        withContext(Dispatchers.IO) {
            val pdf = PdfDocument()
            try {
                pages.forEachIndexed { i, (frame, png, _) ->
                    val w = (frame.width * PT_PER_PX).toInt().coerceAtLeast(1)
                    val h = (frame.height * PT_PER_PX).toInt().coerceAtLeast(1)
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                    val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size)
                    page.canvas.drawBitmap(bitmap, null, Rect(0, 0, w, h), null)
                    bitmap.recycle()
                    pdf.finishPage(page)
                }
                target.parentFile?.mkdirs()
                target.outputStream().use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
        }
        return pages.size
    }

    /** HTML-Seite mit dem Frame-SVG (zentriert, skalierend). */
    fun html(title: String, svg: String): String = buildString {
        append("<!doctype html>\n<html lang=\"de\">\n<head>\n<meta charset=\"utf-8\">\n")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
        append("<title>").append(title.replace("<", "&lt;")).append("</title>\n")
        append("<style>html,body{margin:0;height:100%;background:#1e1e1e}body{display:grid;place-items:center}")
        append("svg{max-width:100vw;max-height:100vh;height:auto}</style>\n</head>\n<body>\n")
        append(svg.trim()).append("\n</body>\n</html>\n")
    }

    /** Freie Datei `base.ext` bzw. `base-2.ext` … in [dir]. */
    fun unique(dir: File, base: String, ext: String): File =
        generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "$base.$ext" else "$base-$it.$ext") }.first { !it.exists() }
}
