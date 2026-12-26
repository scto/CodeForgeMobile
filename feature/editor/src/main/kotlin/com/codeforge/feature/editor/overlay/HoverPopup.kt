/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Hover-Dokumentation direkt im Editor: Tippt man auf ein Symbol, fragt die App nach kurzer Pause den Sprachserver
 * (`textDocument/hover`) und zeigt eine kleine Karte über (oder unter) der Zeile. Tippen auf die Karte öffnet die
 * vollständige Ansicht, Tippen woanders, Tippen ins Leere oder Schreiben schließt sie.
 */
package com.codeforge.feature.editor.overlay

import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.ui.HoverContent
import com.codeforge.feature.editor.ui.HoverPalette
import com.codeforge.ui3.CfColors
import io.github.rosemoe.sora.widget.CodeEditor
import kotlin.math.roundToInt
import kotlinx.coroutines.isActive
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Hover-Karte an Zeile [line], Spalte [col] mit dem Text des Sprachservers. */
@Immutable
data class HoverPopupState(
    val line: Int,
    val col: Int,
    val text: String,
    val linkTarget: String? = null,
    /** Änderungen eines Inlay-Hinweises; nicht leer = Knopf „Einfügen“ in der Karte. */
    val insertEdits: List<com.codeforge.core.domain.model.LspTextEdit> = emptyList(),
)

/** Reine Logik: wann die Hover-Karte angefragt wird und wo sie steht (testbar ohne Android). */
object HoverPopupRules {
    /** Pause nach dem Tippen auf ein Symbol, bevor der Sprachserver gefragt wird. */
    const val DELAY_MS = 450L

    private const val MAX_DIAGNOSTICS = 3
    private val SEVERITY_ICON = mapOf(
        DiagnosticSeverity.ERROR to "⛔",
        DiagnosticSeverity.WARNING to "⚠️",
        DiagnosticSeverity.INFORMATION to "ℹ️",
        DiagnosticSeverity.HINT to "💡",
    )

    /**
     * Meldungen an der getippten Stelle als Markdown (Schweregrad, Quelle fett, Text), höchstens drei; `null` ohne
     * Treffer. So zeigt eine einzige Karte Meldung und Dokumentation statt zweier sich überdeckender Fenster.
     */
    fun diagnosticsText(diagnostics: List<LspDiagnostic>, line: Int, col: Int): String? = diagnostics
        .filter { it.contains(line, col) }
        .sortedBy { it.severity.ordinal }
        .take(MAX_DIAGNOSTICS)
        .map { d -> "${SEVERITY_ICON.getValue(d.severity)} " + (d.source?.let { "**$it**: " } ?: "") + d.message.trim() }
        .takeIf { it.isNotEmpty() }
        ?.joinToString("\n\n")

    private fun LspDiagnostic.contains(line: Int, col: Int): Boolean {
        val s = range.start
        val e = range.end
        val afterStart = line > s.line || (line == s.line && col >= s.character)
        val beforeEnd = line < e.line || (line == e.line && col <= e.character)
        return afterStart && beforeEnd
    }

    /** `true`, wenn die Spalte [col] in [lineText] an oder direkt hinter einem Bezeichner-Zeichen steht. */
    fun isOnIdentifier(lineText: String, col: Int): Boolean {
        fun ident(i: Int) = i in lineText.indices && (lineText[i].isLetterOrDigit() || lineText[i] == '_')
        return ident(col) || ident(col - 1)
    }

    /**
     * Platzierung der Karte (Pixel): bevorzugt über der Zeile ([lineTop]), sonst darunter ([lineBottom]); waagerecht
     * am Anker [anchorX] ausgerichtet und in [areaWidth] gehalten. Liefert x und y der linken oberen Ecke.
     */
    fun place(
        anchorX: Int,
        lineTop: Int,
        lineBottom: Int,
        cardWidth: Int,
        cardHeight: Int,
        areaWidth: Int,
        areaHeight: Int,
        gap: Int,
    ): Pair<Int, Int> {
        val x = (anchorX - gap * 2).coerceAtMost(areaWidth - cardWidth - gap).coerceAtLeast(gap)
        val above = lineTop - gap - cardHeight
        val below = lineBottom + gap
        val y = when {
            above >= 0 -> above
            below + cardHeight <= areaHeight -> below
            else -> (areaHeight - cardHeight).coerceAtLeast(0)
        }
        return x to y
    }
}

/** Karte mit der Hover-Dokumentation, verankert am Symbol und Frame für Frame mit dem Editor verschoben. */
@Composable
internal fun HoverPopupLayer(
    editor: CodeEditor?,
    state: HoverPopupState?,
    palette: HoverPalette?,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    onInsert: () -> Unit = {},
) {
    if (editor == null) return
    HoverPopupLayer(
        state = state,
        palette = palette,
        onExpand = onExpand,
        frameKey = { (editor.offsetX.toLong() * 31 + editor.offsetY) * 31 + editor.rowHeight },
        anchorOf = { line, col ->
            runCatching {
                val bottom = editor.getCharOffsetY(line, col).roundToInt()
                Triple(editor.getCharOffsetX(line, col).roundToInt(), bottom - editor.rowHeight, bottom)
            }.getOrNull()
        },
        modifier = modifier,
        onInsert = onInsert,
    )
}

/**
 * Hover-Karte für ein beliebiges Editor-Widget: [anchorOf] liefert zu Zeile/Spalte x, oberen und unteren Rand der
 * Zeile (oder `null`), [frameKey] ändert sich, wenn Scrollen oder Zoom die Lage verschieben.
 */
@Composable
internal fun HoverPopupLayer(
    state: HoverPopupState?,
    palette: HoverPalette?,
    onExpand: () -> Unit,
    frameKey: () -> Long,
    anchorOf: (line: Int, col: Int) -> Triple<Int, Int, Int>?,
    modifier: Modifier = Modifier,
    onInsert: () -> Unit = {},
) {
    if (state == null) return
    val frame = remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        var last = 0L
        while (isActive) {
            withFrameNanos { }
            val key = frameKey()
            if (key != last) {
                last = key
                frame.intValue++
            }
        }
    }
    val density = LocalDensity.current
    val gap = with(density) { 6.dp.roundToPx() }
    val maxWidth = with(density) { 420.dp.roundToPx() }
    val tick by frame
    val description = stringRes(R.string.lsp_hover_title)
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Surface(
                color = CfColors.panel,
                shape = androidx.compose.material3.MaterialTheme.shapes.small,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .border(1.dp, CfColors.border, androidx.compose.material3.MaterialTheme.shapes.small)
                    .clickable(onClick = onExpand)
                    .semantics { contentDescription = description },
            ) {
                androidx.compose.foundation.layout.Column {
                    Box(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(10.dp)) {
                        HoverContent(text = state.text, palette = palette, compact = true)
                    }
                    if (state.insertEdits.isNotEmpty()) {
                        com.codeforge.ui3.CfSecondaryButton(
                            stringRes(R.string.editor_inlay_insert),
                            onInsert,
                            Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val width = minOf(constraints.maxWidth - gap * 2, maxWidth).coerceAtLeast(0)
        val card = measurables.first().measure(Constraints(maxWidth = width, maxHeight = constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            @Suppress("UNUSED_EXPRESSION") tick
            val anchor = anchorOf(state.line, state.col)
            // Zeile nicht (mehr) sichtbar: Karte ausblenden statt am Rand kleben.
            if (anchor != null && anchor.third > 0 && anchor.second < constraints.maxHeight) {
                val (x, y) = HoverPopupRules.place(
                    anchor.first, anchor.second, anchor.third, card.width, card.height,
                    constraints.maxWidth, constraints.maxHeight, gap,
                )
                card.place(x, y)
            }
        }
    }
}
