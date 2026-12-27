package com.codeforge.feature.assetstudio

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import com.codeforge.feature.assetstudio.logic.IconRasterizer
import com.codeforge.feature.assetstudio.logic.IconRenderer
import com.codeforge.feature.assetstudio.logic.IconShape
import com.codeforge.feature.assetstudio.logic.IconStyle
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/** Zeichnet das Launcher-Motiv für iOS, macOS, Windows und Web (siehe [IconStyle]). */
internal class PlatformRasterizer(
    private val motif: IconRenderer.Motif,
    private val shape: IconShape,
    private val background: IconRenderer.Background,
    private val scale: Float,
    private val zoom: Float,
    private val offset: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset.Zero,
) : IconRasterizer {

    override fun png(px: Int, style: IconStyle): ByteArray {
        val bitmap = when (style) {
            IconStyle.SQUARE -> {
                IconRenderer.render(px, motif, IconShape.SQUARE, background, scale, zoom, offset).asAndroidBitmap()
            }
            IconStyle.SHAPED -> {
                IconRenderer.render(px, motif, shape, background, scale, zoom, offset).asAndroidBitmap()
            }
            IconStyle.MAC -> {
                // macOS-Raster: abgerundetes Quadrat mit 824/1024 der Kantenlänge, mittig auf transparenter Fläche.
                val inner = (px * MAC_CONTENT).roundToInt().coerceAtLeast(1)
                val content = IconRenderer.render(inner, motif, IconShape.ROUNDED, background, scale, zoom, offset).asAndroidBitmap()
                Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also {
                    val offset = (px - inner) / 2f
                    Canvas(it).drawBitmap(content, offset, offset, null)
                }
            }
        }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }.toByteArray()
    }

    private companion object {
        const val MAC_CONTENT = 824f / 1024f
        const val PNG_QUALITY = 100
    }
}
