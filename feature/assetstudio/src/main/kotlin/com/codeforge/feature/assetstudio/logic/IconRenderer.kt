package com.codeforge.feature.assetstudio.logic

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.ByteArrayOutputStream

/** Rendert Icons (Vektor oder Bitmap, mit Form und Hintergrund) zu PNG – für die Legacy-Launcher-Icons. */
object IconRenderer {

    /** Legacy-Launcher-Dichten und Kantenlängen in Pixel. */
    val LEGACY_SIZES = listOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)

    /** Motiv des Symbols. */
    sealed interface Motif {
        class Raster(val image: ImageBitmap) : Motif
        class Vector(val vector: ImageVector, val tint: Color?) : Motif
    }

    /** Hintergrund für das Rendern: Farbe, Bild oder Vektor (füllt die ganze Fläche). */
    sealed interface Background {
        /** Volltonfarbe. */
        class Solid(val argb: Int) : Background

        /** Bild, auf die Fläche gestreckt. */
        class Raster(val image: ImageBitmap) : Background

        /** Vektor, auf die Fläche skaliert. */
        class Vector(val vector: ImageVector) : Background
    }

    private const val ROUNDED_RADIUS = 0.22f
    private const val TEARDROP_CORNER = 0.1f

    /** Kantenlänge des Play-Store-Symbols. */
    const val PLAY_STORE_PX = 512

    /** Vergrößerung, mit der eine 108-dp-Ebene so erscheint wie auf dem Gerät (sichtbar sind die mittleren 72 dp). */
    const val ADAPTIVE_ZOOM = 1.5f

    /** Legacy-PNGs `mipmap-<dpi>/<name>.png` (gewählte Form), `<name>_round.png` (Kreis). */
    fun planLegacyPngs(name: String, motif: Motif, shape: IconShape, backgroundArgb: Int, scale: Float): List<PlannedFile> =
        planLegacyPngs(name, motif, shape, Background.Solid(backgroundArgb), scale)

    /**
     * Wie oben, mit beliebigem Hintergrund. [zoom] > 1 zeigt nur die Mitte der Ebenen (z. B. [ADAPTIVE_ZOOM] für
     * importierte 108-dp-Ebenen); [playStore] ergänzt `../<name>-playstore.png` (512 px, quadratisch, neben `res`).
     */
    fun planLegacyPngs(
        name: String,
        motif: Motif,
        shape: IconShape,
        background: Background,
        scale: Float,
        zoom: Float = 1f,
        playStore: Boolean = false,
        offset: Offset = Offset.Zero,
    ): List<PlannedFile> {
        val files = LEGACY_SIZES.flatMap { (dpi, px) ->
            listOf(
                PlannedFile("mipmap-$dpi/$name.png", renderPng(px, motif, shape, background, scale, zoom, offset)),
                PlannedFile("mipmap-$dpi/${name}_round.png", renderPng(px, motif, IconShape.CIRCLE, background, scale, zoom, offset)),
            )
        }
        val store = PlannedFile("../$name-playstore.png", renderPng(PLAY_STORE_PX, motif, IconShape.SQUARE, background, scale, zoom, offset))
        return if (playStore) files + store else files
    }

    /** Rendert das Symbol als PNG. */
    fun renderPng(px: Int, motif: Motif, shape: IconShape, backgroundArgb: Int, scale: Float): ByteArray =
        renderPng(px, motif, shape, Background.Solid(backgroundArgb), scale)

    /** Rendert das Symbol mit beliebigem Hintergrund als PNG. */
    fun renderPng(px: Int, motif: Motif, shape: IconShape, background: Background, scale: Float, zoom: Float = 1f, offset: Offset = Offset.Zero): ByteArray {
        val bmp = render(px, motif, shape, background, scale, zoom, offset).asAndroidBitmap()
        return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    /** Rendert das Symbol als Bitmap. */
    fun render(px: Int, motif: Motif, shape: IconShape, backgroundArgb: Int, scale: Float): ImageBitmap =
        render(px, motif, shape, Background.Solid(backgroundArgb), scale)

    /** Rendert das Symbol mit beliebigem Hintergrund als Bitmap. */
    fun render(px: Int, motif: Motif, shape: IconShape, background: Background, scale: Float, zoom: Float = 1f, offset: Offset = Offset.Zero): ImageBitmap {
        val target = ImageBitmap(px, px)
        val canvas = Canvas(target)
        val size = px.toFloat()
        canvas.save()
        canvas.clipPath(shapePath(shape, size))
        if (zoom != 1f) {
            canvas.translate(size / 2f, size / 2f)
            canvas.scale(zoom, zoom)
            canvas.translate(-size / 2f, -size / 2f)
        }
        drawBackground(canvas, background, size)
        val inner = size * scale.coerceIn(0.1f, 1f)
        val off = (size - inner) / 2f
        val offX = off + offset.x * size
        val offY = off + offset.y * size
        when (motif) {
            is Motif.Raster -> canvas.drawImageRect(
                image = motif.image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(motif.image.width, motif.image.height),
                dstOffset = IntOffset(offX.toInt(), offY.toInt()),
                dstSize = IntSize(inner.toInt(), inner.toInt()),
                paint = Paint().apply { isAntiAlias = true; filterQuality = androidx.compose.ui.graphics.FilterQuality.High },
            )
            is Motif.Vector -> {
                canvas.save()
                canvas.translate(offX, offY)
                drawVector(canvas, motif.vector, inner, motif.tint)
                canvas.restore()
            }
        }
        canvas.restore()
        return target
    }

    private fun drawBackground(canvas: Canvas, background: Background, size: Float) {
        when (background) {
            is Background.Solid -> canvas.drawRect(Rect(0f, 0f, size, size), Paint().apply { color = Color(background.argb) })
            is Background.Raster -> canvas.drawImageRect(
                image = background.image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(background.image.width, background.image.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.toInt(), size.toInt()),
                paint = Paint().apply { isAntiAlias = true; filterQuality = androidx.compose.ui.graphics.FilterQuality.High },
            )
            is Background.Vector -> drawVector(canvas, background.vector, size, null)
        }
    }

    /** Umriss der Maske [shape] in einem Quadrat der Kantenlänge [size] (auch für die Vorschau). */
    fun shapePath(shape: IconShape, size: Float): Path = Path().apply {
        val half = size / 2f
        when (shape) {
            IconShape.CIRCLE -> addOval(Rect(0f, 0f, size, size))
            IconShape.ROUNDED -> addRoundRect(RoundRect(Rect(0f, 0f, size, size), CornerRadius(size * ROUNDED_RADIUS)))
            IconShape.SQUARE -> addRect(Rect(0f, 0f, size, size))
            // Superellipse-Näherung: Kontrollpunkte in den Ecken.
            IconShape.SQUIRCLE -> {
                moveTo(0f, half)
                cubicTo(0f, 0f, 0f, 0f, half, 0f)
                cubicTo(size, 0f, size, 0f, size, half)
                cubicTo(size, size, size, size, half, size)
                cubicTo(0f, size, 0f, size, 0f, half)
                close()
            }
            // Tropfen: drei runde Ecken, unten rechts spitz.
            IconShape.TEARDROP -> addRoundRect(
                RoundRect(
                    Rect(0f, 0f, size, size),
                    topLeft = CornerRadius(half), topRight = CornerRadius(half),
                    bottomRight = CornerRadius(size * TEARDROP_CORNER), bottomLeft = CornerRadius(half),
                ),
            )
        }
    }


    /** Zeichnet [vector] quadratisch in [sizePx] (Viewport wird auf die Fläche skaliert). */
    fun drawVector(canvas: Canvas, vector: ImageVector, sizePx: Float, tint: Color?) {
        val s = sizePx / maxOf(vector.viewportWidth, vector.viewportHeight)
        canvas.save()
        canvas.scale(s, s)
        drawGroup(canvas, vector.root, tint)
        canvas.restore()
    }

    private fun drawGroup(canvas: Canvas, group: VectorGroup, tint: Color?) {
        canvas.save()
        canvas.translate(group.translationX + group.pivotX, group.translationY + group.pivotY)
        canvas.rotate(group.rotation)
        canvas.scale(group.scaleX, group.scaleY)
        canvas.translate(-group.pivotX, -group.pivotY)
        for (node in group) {
            when (node) {
                is VectorGroup -> drawGroup(canvas, node, tint)
                is VectorPath -> drawPath(canvas, node, tint)
            }
        }
        canvas.restore()
    }

    private fun drawPath(canvas: Canvas, node: VectorPath, tint: Color?) {
        val path = node.pathData.toPath().apply { fillType = node.pathFillType }
        node.fill?.let { brush ->
            canvas.drawPath(path, Paint().apply {
                isAntiAlias = true
                style = PaintingStyle.Fill
                applyBrush(brush, tint, node.fillAlpha)
            })
        }
        node.stroke?.takeIf { node.strokeLineWidth > 0f }?.let { brush ->
            canvas.drawPath(path, Paint().apply {
                isAntiAlias = true
                style = PaintingStyle.Stroke
                strokeWidth = node.strokeLineWidth
                strokeCap = node.strokeLineCap
                strokeJoin = node.strokeLineJoin
                strokeMiterLimit = node.strokeLineMiter
                applyBrush(brush, tint, node.strokeAlpha)
            })
        }
    }

    // Verläufe liegen in Viewport-Koordinaten (wie die Pfade); die Fläche spielt für sie keine Rolle.
    private fun Paint.applyBrush(brush: Brush, tint: Color?, alpha: Float) {
        when {
            tint != null -> color = tint.copy(alpha = alpha * tint.alpha)
            brush is SolidColor -> color = brush.value.copy(alpha = alpha * brush.value.alpha)
            else -> brush.applyTo(Size(1f, 1f), this, alpha)
        }
    }
}
