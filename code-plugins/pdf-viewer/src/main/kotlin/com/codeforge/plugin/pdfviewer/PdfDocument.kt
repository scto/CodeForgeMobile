// Plugin: PDF-Viewer – Seiten mit android.graphics.pdf.PdfRenderer (eingebaut, ohne Netz).
package com.codeforge.plugin.pdfviewer

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Geöffnetes PDF; Zugriffe auf den Renderer sind nur nacheinander erlaubt (Mutex). */
class PdfDocument(file: File) : Closeable {
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private val lock = Mutex()
    val pageCount: Int = renderer.pageCount

    /** Seitenverhältnis (Höhe/Breite) jeder Seite in Punkten. */
    suspend fun ratio(index: Int): Float = lock.withLock {
        renderer.openPage(index).use { it.height.toFloat() / it.width.coerceAtLeast(1) }
    }

    /** Rendert Seite [index] mit [widthPx] Breite auf weißem Grund. */
    suspend fun render(index: Int, widthPx: Int): Bitmap = lock.withLock {
        renderer.openPage(index).use { page ->
            val w = widthPx.coerceIn(MIN_PX, MAX_PX)
            val h = (w.toFloat() * page.height / page.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                it.eraseColor(Color.WHITE)
                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { fd.close() }
    }

    private companion object {
        const val MIN_PX = 64
        const val MAX_PX = 4096
    }
}

/** Zoom-Stufen und Seitenbreite in Pixeln (reine Logik – ZoomTest). */
object Zoom {
    val STEPS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)

    fun next(current: Float, up: Boolean): Float =
        if (up) STEPS.firstOrNull { it > current + EPS } ?: STEPS.last() else STEPS.lastOrNull { it < current - EPS } ?: STEPS.first()

    /** Renderbreite: sichtbare Breite × Zoom, auf 64-px-Stufen gerundet (weniger neue Bitmaps beim Zoomen). */
    fun renderWidth(viewportPx: Int, zoom: Float): Int = ((viewportPx * zoom / STEP).toInt().coerceAtLeast(1)) * STEP

    private const val EPS = 0.01f
    private const val STEP = 64
}
