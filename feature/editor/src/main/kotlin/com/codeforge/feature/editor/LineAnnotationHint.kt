// Modul: :feature:editor
package com.codeforge.feature.editor

import android.graphics.Canvas
import com.codeforge.libs.plugin_api.LineAnnotation
import io.github.rosemoe.sora.graphics.InlayHintRenderParams
import io.github.rosemoe.sora.graphics.Paint
import io.github.rosemoe.sora.graphics.inlayHint.InlayHintRenderer
import io.github.rosemoe.sora.lang.styling.inlayHint.CharacterSide
import io.github.rosemoe.sora.lang.styling.inlayHint.InlayHint
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/** Zeilenhinweis eines Plugins am Zeilenende (Error Lens, Git Blame); [kind] aus [LineAnnotation]. */
internal class LineAnnotationHint(line: Int, column: Int, val text: String, val kind: Int) :
    InlayHint(line, column, TYPE_NAME, CharacterSide.RIGHT) {
    companion object {
        const val TYPE_NAME = "cf-line-annotation"
    }
}

/**
 * Zeichnet [LineAnnotationHint] kursiv und etwas kleiner als der Code, mit Abstand zum Zeilenende und einer schwach
 * getönten Fläche in der Farbe der Art (Fehler, Warnung, Info, Hinweis, gedämpft).
 */
internal object LineAnnotationHintRenderer : InlayHintRenderer() {

    private const val TEXT_SCALE = 0.85f
    private const val CORNER = 0.15f
    private const val GAP_SPACES = 3
    private const val RGB_MASK = 0x00FFFFFF
    private const val BACKGROUND_ALPHA = 0x1F000000

    private val localPaint = Paint().also { it.isAntiAlias = true }

    override val typeName: String
        get() = LineAnnotationHint.TYPE_NAME

    override fun onMeasure(inlayHint: InlayHint, paint: Paint, params: InlayHintRenderParams): Float {
        prepare(paint)
        val text = (inlayHint as? LineAnnotationHint)?.text.orEmpty()
        return localPaint.measureText(text) + localPaint.measureText(" ") * (GAP_SPACES + 2)
    }

    override fun onRender(
        inlayHint: InlayHint,
        canvas: Canvas,
        paint: Paint,
        params: InlayHintRenderParams,
        colorScheme: EditorColorScheme,
        measuredWidth: Float
    ) {
        val hint = inlayHint as? LineAnnotationHint ?: return
        prepare(paint)
        val space = localPaint.measureText(" ")
        val start = space * GAP_SPACES
        val centerY = (params.textTop + params.textBottom) / 2f
        val height = localPaint.descent() - localPaint.ascent()
        val argb = colorOf(hint.kind)
        localPaint.color = (argb and RGB_MASK) or BACKGROUND_ALPHA
        canvas.drawRoundRect(
            start, centerY - height / 2f, measuredWidth, centerY + height / 2f,
            params.textHeight * CORNER, params.textHeight * CORNER, localPaint
        )
        localPaint.color = argb
        canvas.drawText(hint.text, start + space, centerY + (height / 2f - localPaint.descent()), localPaint)
    }

    private fun prepare(paint: Paint) {
        localPaint.typeface = android.graphics.Typeface.create(paint.typeface, android.graphics.Typeface.ITALIC)
        localPaint.textSize = paint.textSize * TEXT_SCALE
    }

    // Kräftig genug auf hellem und dunklem Hintergrund; die Fläche bekommt dieselbe Farbe mit wenig Deckkraft.
    private fun colorOf(kind: Int): Int = when (kind) {
        LineAnnotation.KIND_ERROR -> 0xFFE5484D.toInt()
        LineAnnotation.KIND_WARNING -> 0xFFD4A017.toInt()
        LineAnnotation.KIND_INFO -> 0xFF3B82F6.toInt()
        LineAnnotation.KIND_HINT -> 0xFF8B949E.toInt()
        else -> 0xFF7D8590.toInt()
    }
}
