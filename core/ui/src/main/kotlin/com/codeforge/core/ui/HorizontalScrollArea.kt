package com.codeforge.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.codeforge.ui3.CfColors

// Höchstzahl Zeichen, nach der eine Zeile für die Breite der Fläche nicht mehr zählt.
private const val MAX_COUNTED_CHARS = 4_000

/**
 * Fläche, die waagerecht scrollt, wenn [enabled] gilt: Der Inhalt bekommt die Breite [contentWidth]
 * (mindestens die verfügbare Breite), darunter zeigt ein schmaler Balken die Position.
 * Ohne [enabled] erhält der Inhalt genau die verfügbare Breite.
 *
 * Für Lazy-Listen gedacht, die selbst keine Breite aus ihrem Inhalt ermitteln können.
 */
@Composable
fun HorizontalScrollArea(
    enabled: Boolean,
    contentWidth: Dp,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val width = max(maxWidth, contentWidth)
        if (!enabled || width <= maxWidth) {
            content(Modifier.fillMaxSize())
            return@BoxWithConstraints
        }
        Box(Modifier.fillMaxSize().horizontalScroll(scrollState)) {
            content(Modifier.width(width).fillMaxHeight())
        }
        ScrollIndicator(scrollState, visible = maxWidth, total = width, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun ScrollIndicator(state: ScrollState, visible: Dp, total: Dp, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val thumb = visible * (visible / total)
    val travel = visible - thumb
    val fraction = if (state.maxValue > 0) state.value.toFloat() / state.maxValue else 0f
    Box(modifier.fillMaxWidth().height(3.dp).background(CfColors.border.copy(alpha = 0.4f))) {
        Box(
            Modifier
                .offset { IntOffset(with(density) { (travel * fraction).roundToPx() }, 0) }
                .width(thumb)
                .fillMaxHeight()
                .background(CfColors.textSecondary.copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * Breite, die [maxChars] Zeichen in Monospace mit [fontSize] brauchen, zuzüglich [extra]
 * (Abstände, Symbole). Die Zeichenbreite wird einmal je Schriftgröße gemessen.
 */
@Composable
fun monospaceWidth(maxChars: Int, fontSize: TextUnit, extra: Dp = 0.dp): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charWidth = remember(fontSize, density) {
        val layout = measurer.measure("M".repeat(10), TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSize))
        val px = layout.size.width / 10f
        with(density) { px.toDp() }
    }
    return charWidth * maxChars.coerceAtMost(MAX_COUNTED_CHARS) + extra
}
