// Modul: :feature:editor
package com.codeforge.feature.editor

import android.graphics.Canvas
import android.graphics.Typeface
import com.codeforge.core.domain.android.AndroidResources
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import io.github.rosemoe.sora.graphics.InlayHintRenderParams
import io.github.rosemoe.sora.graphics.Paint
import io.github.rosemoe.sora.graphics.inlayHint.InlayHintRenderer
import io.github.rosemoe.sora.lang.styling.inlayHint.InlayHint
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/** Inlay-Hinweis des Sprachservers oder eines Ressourcenwerts; trägt den Hinweis für das Antippen mit. */
internal class CfInlayHint(line: Int, column: Int, val hint: LspInlayHint) : InlayHint(line, column, TYPE_NAME) {
    companion object {
        const val TYPE_NAME = "cf-inlay"
    }
}

/**
 * Farben der Inlay-Hinweise aus dem App-Theme (CfColors); vom Composable gesetzt, vom Renderer gelesen.
 * [text] Typ/Parameter, [resource] Ressourcenwerte, [background] Fläche der Pille (mit Deckkraft).
 */
internal object InlayPalette {
    @Volatile
    var text: Int = 0xFF8B949E.toInt()

    @Volatile
    var resource: Int = 0xFF06B6D4.toInt()

    @Volatile
    var background: Int = 0x1F8B949E
}

/**
 * Zeichnet Hinweise wie Android Studio: Typ- und Parameterhinweise als dezente Pille in kleinerer Schrift,
 * Ressourcenwerte kursiv ohne Pille, Farbwerte als Farbfeld. Padding des Protokolls wird als Abstand übernommen.
 */
internal object CfInlayHintRenderer : InlayHintRenderer() {

    private const val TEXT_SCALE = 0.86f
    private const val CORNER = 0.25f
    private const val PAD_EM = 0.3f
    private const val SWATCH_SCALE = 0.7f
    private const val BORDER_ALPHA = 0x40000000
    private const val RGB_MASK = 0x00FFFFFF

    private val localPaint = android.graphics.Paint().also { it.isAntiAlias = true }

    override val typeName: String
        get() = CfInlayHint.TYPE_NAME

    override fun onMeasure(inlayHint: InlayHint, paint: Paint, params: InlayHintRenderParams): Float {
        val hint = (inlayHint as? CfInlayHint)?.hint ?: return 0f
        prepare(paint, hint)
        val space = localPaint.measureText(" ")
        val margins = (if (hint.paddingLeft) space else 0f) + if (hint.paddingRight) space else 0f
        val swatch = swatchColor(hint)
        if (swatch != null) return params.textHeight * SWATCH_SCALE + margins
        return localPaint.measureText(hint.label) + localPaint.textSize * PAD_EM * 2 + margins
    }

    override fun onRender(
        inlayHint: InlayHint,
        canvas: Canvas,
        paint: Paint,
        params: InlayHintRenderParams,
        colorScheme: EditorColorScheme,
        measuredWidth: Float
    ) {
        val hint = (inlayHint as? CfInlayHint)?.hint ?: return
        prepare(paint, hint)
        val space = localPaint.measureText(" ")
        val left = if (hint.paddingLeft) space else 0f
        val right = measuredWidth - if (hint.paddingRight) space else 0f
        val centerY = (params.textTop + params.textBottom) / 2f
        val swatch = swatchColor(hint)
        if (swatch != null) {
            drawSwatch(canvas, swatch, left, centerY, params.textHeight * SWATCH_SCALE)
            return
        }
        val height = localPaint.descent() - localPaint.ascent()
        if (hint.kind != LspInlayHintKind.RESOURCE) {
            localPaint.color = InlayPalette.background
            val radius = params.textHeight * CORNER
            canvas.drawRoundRect(left, centerY - height / 2f, right, centerY + height / 2f, radius, radius, localPaint)
        }
        localPaint.color = if (hint.kind == LspInlayHintKind.RESOURCE) InlayPalette.resource else InlayPalette.text
        canvas.drawText(hint.label, left + localPaint.textSize * PAD_EM, centerY + (height / 2f - localPaint.descent()), localPaint)
    }

    private fun drawSwatch(canvas: Canvas, argb: Int, left: Float, centerY: Float, size: Float) {
        val half = size / 2f
        localPaint.style = android.graphics.Paint.Style.FILL
        localPaint.color = argb
        canvas.drawRoundRect(left, centerY - half, left + size, centerY + half, size * CORNER, size * CORNER, localPaint)
        localPaint.style = android.graphics.Paint.Style.STROKE
        localPaint.color = (InlayPalette.text and RGB_MASK) or BORDER_ALPHA
        canvas.drawRoundRect(left, centerY - half, left + size, centerY + half, size * CORNER, size * CORNER, localPaint)
        localPaint.style = android.graphics.Paint.Style.FILL
    }

    private fun prepare(paint: Paint, hint: LspInlayHint) {
        val style = if (hint.kind == LspInlayHintKind.RESOURCE) Typeface.ITALIC else Typeface.NORMAL
        localPaint.typeface = Typeface.create(paint.typeface, style)
        localPaint.textSize = paint.textSize * TEXT_SCALE
    }

    // Ressourcen-Farbwerte (#RRGGBB …) erscheinen als Farbfeld statt als Text.
    private fun swatchColor(hint: LspInlayHint): Int? =
        if (hint.kind == LspInlayHintKind.RESOURCE) AndroidResources.argb(hint.label)?.toInt() else null
}
