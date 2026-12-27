/**
 * Plugin: Composable Map – PNG-Ausgabe der Szene mit android.graphics.
 */
package com.codeforge.plugin.composablemap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import kotlin.math.min

/** Zeichnet eine [Scene] in eine PNG-Datei. */
object PngRenderer {
    private const val RADIUS = 8f
    private const val CONTROL = 0.5f
    private const val EDGE_WIDTH = 1.2f
    private const val ALPHA_MAX = 255
    private const val PNG_QUALITY = 100

    /** Schreibt die Szene nach [target]; liefert den verwendeten Maßstab. */
    fun render(scene: Scene, target: File): Float {
        val scale = PngRendererScale.of(scene.width, scene.height)
        val bitmap = Bitmap.createBitmap(
            (scene.width * scale).toInt().coerceAtLeast(1),
            (scene.height * scale).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        try {
            val canvas = Canvas(bitmap)
            canvas.scale(scale, scale)
            canvas.drawColor(scene.background)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (shape in scene.shapes) draw(canvas, paint, shape)
            target.parentFile?.mkdirs()
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        } finally {
            bitmap.recycle()
        }
        return scale
    }

    private fun draw(canvas: Canvas, paint: Paint, shape: Shape) {
        paint.reset()
        paint.isAntiAlias = true
        when (shape) {
            is Shape.Box -> {
                val rect = RectF(shape.x, shape.y, shape.x + shape.w, shape.y + shape.h)
                val r = min(RADIUS, shape.w / 4)
                paint.style = Paint.Style.FILL
                paint.color = shape.fill
                canvas.drawRoundRect(rect, r, r, paint)
                if (shape.strokeWidth > 0f) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = shape.strokeWidth
                    paint.color = shape.stroke
                    canvas.drawRoundRect(rect, r, r, paint)
                }
            }
            is Shape.Label -> {
                paint.color = shape.color
                paint.textSize = shape.size
                paint.typeface = if (shape.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                canvas.drawText(shape.text, shape.x, shape.y, paint)
            }
            is Shape.Curve -> {
                val dx = (shape.x2 - shape.x1) * CONTROL
                val path = Path().apply {
                    moveTo(shape.x1, shape.y1)
                    cubicTo(shape.x1 + dx, shape.y1, shape.x2 - dx, shape.y2, shape.x2, shape.y2)
                }
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = EDGE_WIDTH
                paint.color = shape.color
                paint.alpha = (shape.alpha * ALPHA_MAX).toInt()
                canvas.drawPath(path, paint)
            }
        }
    }
}

/** Maßstab der PNG-Ausgabe (rein, testbar). */
object PngRendererScale {
    private const val MAX_SIDE = 8192f
    private const val MAX_PIXELS = 40_000_000f
    private const val PREFERRED_SCALE = 2f

    /** Doppelte Auflösung, begrenzt auf 8192 px Seitenlänge und 40 Mio. Pixel (große Projekte werden verkleinert). */
    fun of(width: Float, height: Float): Float =
        minOf(PREFERRED_SCALE, MAX_SIDE / maxOf(width, height), kotlin.math.sqrt(MAX_PIXELS / (width * height)))
}
