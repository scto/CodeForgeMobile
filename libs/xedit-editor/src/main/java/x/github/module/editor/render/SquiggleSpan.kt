/*
 * CodeForgeMobile: diagnostics for the xedit editor (Plugin-Basis-Plan, Phase 3c).
 * Licensed under the Apache License, Version 2.0.
 */
package x.github.module.editor.render

import android.text.TextPaint
import android.text.style.CharacterStyle

/**
 * A diagnostic under text (an error, a warning): a wavy line in [color], or a straight one with [straight].
 * Drawn by [StyledTextPainter]; changes nothing else of the text.
 */
class SquiggleSpan(val color: Int, val straight: Boolean = false) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) = Unit
}
