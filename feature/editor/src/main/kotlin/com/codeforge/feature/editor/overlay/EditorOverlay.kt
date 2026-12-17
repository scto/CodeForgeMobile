/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Compose-Overlay über dem sora-[CodeEditor]: Update-Chips („4.0.1 -> 4.0.3“) und Test-Starter
 * rechts neben der jeweiligen Zeile. Farbmarken und LSP-Inlay-Hints zeichnet sora 0.24 selbst
 * (siehe `SoraInlayHints.kt`); die Chips bleiben hier, weil sie antippbar sind. Die Positionen kommen aus
 * der verifizierten Public-API:
 *  - `getCharOffsetX(line, column)`: x auf der View (inkl. Zeilennummern-Gutter, abzgl. Scroll-X)
 *  - `getCharOffsetY(line, column)`: UNTERKANTE der Zeile/Visual-Row auf der View (abzgl. Scroll-Y)
 *  - `getRowHeight()`; Updates bei `ScrollEvent` und `ContentChangeEvent`.
 */
package com.codeforge.feature.editor.overlay

import androidx.compose.foundation.Canvas
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.codeforge.libs.dependency_updater_api.DependencyUpdate
import io.github.rosemoe.sora.widget.CodeEditor
import kotlin.math.roundToInt

/** Ein Overlay-Element rechts neben einer Zeile. */
sealed interface OverlayItem {
    @Immutable data class Swatch(val argb: Int) : OverlayItem
    @Immutable data class UpdateChip(val update: DependencyUpdate) : OverlayItem
    /** Code-Lens des Sprachservers (antippbarer Hinweis über der Zeile). */
    @Immutable data class CodeLens(val lens: com.codeforge.core.domain.model.LspCodeLens) : OverlayItem
}

/** Overlay-Elemente einer Zeile. */
@Immutable
data class LineOverlay(val line: Int, val items: List<OverlayItem>)

/** Gruppiert Farben und Update-Hinweise je Zeile (Tests stehen als Symbol in der Randspalte). */
fun buildLineOverlays(
    colors: List<ColorMatch>,
    updates: List<Pair<Int, DependencyUpdate>>,
    lenses: List<com.codeforge.core.domain.model.LspCodeLens> = emptyList(),
): List<LineOverlay> {
    val byLine = sortedMapOf<Int, MutableList<OverlayItem>>()
    lenses.forEach { l -> byLine.getOrPut(l.range.start.line) { ArrayList() } += OverlayItem.CodeLens(l) }
    updates.forEach { (line, u) -> byLine.getOrPut(line) { ArrayList() } += OverlayItem.UpdateChip(u) }
    colors.forEach { c -> byLine.getOrPut(c.line) { ArrayList() } += OverlayItem.Swatch(c.argb) }
    return byLine.map { (line, items) -> LineOverlay(line, items) }
}

/**
 * Positionsermittlung — bewusst in einer Klasse gekapselt, damit bei einem sora-Update nur hier
 * angepasst werden muss. Gibt `null` zurück, wenn die Zeile (noch) nicht im Layout existiert.
 */
internal class EditorOverlayGeometry(private val editor: CodeEditor) {
    /** Zeilenhöhe in Pixeln. */
    val rowHeightPx: Int get() = editor.rowHeight

    /** Obere Kante der letzten Visual-Row der Zeile + x direkt hinter dem Zeilenende (View-Koordinaten). */
    fun lineEnd(line: Int): Pair<Float, Float>? = runCatching {
        if (line < 0 || line >= editor.lineCount) return null
        val endColumn = editor.text.getColumnCount(line)
        val bottom = editor.getCharOffsetY(line, endColumn)
        val x = editor.getCharOffsetX(line, endColumn)
        x to (bottom - editor.rowHeight)
    }.getOrNull()
}

/** Overlay-Ebene über dem Editor. */
@Composable
internal fun EditorOverlayLayer(
    modifier: Modifier = Modifier,
    editor: CodeEditor?,
    /** Zusätzlicher Anstoß (Scroll/Textänderung); die Positionen werden zusätzlich pro Frame abgeglichen. */
    tick: Int,
    overlays: List<LineOverlay>,
    onUpdateChipClick: (DependencyUpdate) -> Unit,
    onCodeLensClick: (com.codeforge.core.domain.model.LspCodeLens) -> Unit = {},
) {
    if (editor == null || overlays.isEmpty()) return
    val geometry = remember(editor) { EditorOverlayGeometry(editor) }
    val density = LocalDensity.current

    // Layout-Signatur des Editors (Scroll, Zoom, Umbruch, Größe, Zeilenzahl). Wird pro Frame verglichen und
    // bei Änderung hochgezählt: die Positionen werden in der Platzierungsphase (offset-Lambda) neu gelesen,
    // dadurch laufen die Overlays Frame für Frame synchron mit dem Editor-Inhalt mit (auch bei Fling/Zoom).
    val sync = remember(editor) { mutableIntStateOf(0) }
    LaunchedEffect(editor) {
        var last = 0L
        while (isActive) {
            withFrameNanos { }
            var key = editor.offsetX.toLong()
            key = key * 31 + editor.offsetY
            key = key * 31 + editor.rowHeight
            key = key * 31 + editor.width
            key = key * 31 + editor.height
            key = key * 31 + editor.lineCount
            key = key * 31 + editor.textSizePx.toBits()
            key = key * 31 + if (editor.isWordwrap) 1 else 0
            if (key != last) {
                last = key
                sync.intValue++
            }
        }
    }

    // Sichtbarer Zeilenbereich: nur dafür werden Composables erzeugt (Neukomposition nur bei Bereichswechsel).
    val visibleRange by remember(editor) {
        derivedStateOf {
            sync.intValue
            val first = (editor.firstVisibleLine - 1).coerceAtLeast(0)
            val last = (editor.lastVisibleLine + 1).coerceAtMost(editor.lineCount - 1)
            first..last
        }
    }
    @Suppress("UNUSED_VARIABLE") val unusedTick = tick
    val rowHeight = geometry.rowHeightPx
    val swatchSizeDp = with(density) { (rowHeight * 0.7f).toDp() }.coerceIn(10.dp, 28.dp)
    val gapPx = with(density) { 8.dp.toPx() }
    val rowHeightDp = with(density) { rowHeight.toDp() }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        for (overlay in overlays) {
            if (overlay.line !in visibleRange) continue
            Row(
                modifier = Modifier
                    .offset {
                        sync.intValue // Platzierungsphase: neu positionieren, ohne Neukomposition
                        val pos = geometry.lineEnd(overlay.line)
                        if (pos == null) {
                            IntOffset(0, -100_000) // Zeile (noch) nicht im Layout -> außerhalb verstecken
                        } else {
                            IntOffset((pos.first + gapPx).roundToInt(), pos.second.roundToInt())
                        }
                    }
                    .height(rowHeightDp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (item in overlay.items) {
                    when (item) {
                        is OverlayItem.UpdateChip -> UpdateChipView(item.update, onUpdateChipClick)
                        is OverlayItem.CodeLens -> CodeLensView(item.lens, onCodeLensClick)
                        is OverlayItem.Swatch -> ColorSwatch(item.argb, swatchSizeDp)
                    }
                }
            }
        }
    }
}

// Code-Lens als leiser Hinweis neben der Zeile (antippbar, 48-dp-Ziel über das Padding des Chips hinaus nicht möglich).
@Composable
private fun CodeLensView(lens: com.codeforge.core.domain.model.LspCodeLens, onClick: (com.codeforge.core.domain.model.LspCodeLens) -> Unit) {
    Text(
        text = lens.title,
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        maxLines = 1,
        modifier = Modifier
            .padding(end = 6.dp)
            .background(CfColors.elevated, RoundedCornerShape(8.dp))
            .clickable { onClick(lens) }
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun UpdateChipView(update: DependencyUpdate, onClick: (DependencyUpdate) -> Unit) {
    Text(
        text = update.label,
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.blueprint,
        maxLines = 1,
        modifier = Modifier
            .padding(end = 6.dp)
            .background(CfColors.blueprint.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .clickable { onClick(update) }
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** Quadratisches Kästchen in exakt der Literal-Farbe (inkl. Alpha, bei Transparenz über Schachbrett). */
@Composable
private fun ColorSwatch(argb: Int, size: androidx.compose.ui.unit.Dp) {
    val shape = RoundedCornerShape(3.dp)
    val color = Color(argb)
    Box(
        modifier = Modifier
            .padding(end = 4.dp)
            .size(size)
            .border(1.dp, CfColors.textSecondary, shape)
            .padding(1.dp)
            .clipToBounds()
    ) {
        if (color.alpha < 1f) {
            Canvas(Modifier.fillMaxSize()) {
                val cell = this.size.width / 2f
                drawRect(Color.White)
                drawRect(Color(0xFFBDBDBD), Offset(cell, 0f), Size(cell, cell))
                drawRect(Color(0xFFBDBDBD), Offset(0f, cell), Size(cell, cell))
            }
        }
        Box(Modifier.fillMaxSize().background(color))
    }
}
