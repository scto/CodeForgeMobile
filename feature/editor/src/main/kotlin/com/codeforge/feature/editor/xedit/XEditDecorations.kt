/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.android.AndroidResources
import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import x.github.module.editor.layout.Inlay

/** Diagnosen und Inlay-Hinweise für den xedit-Editor umrechnen (rein, testbar). */
internal object XEditDecorations {
    /** Darstellung der Diagnosen wie in Sora: 0 Welle, 1 Linie, 2 Doppellinie (als Linie), 3 keine. */
    const val STYLE_NONE = 3
    private const val STYLE_WAVE = 0

    /**
     * Diagnosen je 0-basierter Zeile; mehrzeilige Bereiche werden auf ihre Zeilen verteilt.
     * @param diagnostics Diagnosen der Datei.
     * @param style Darstellung wie `EditorDisplaySettings.diagnosticStyle`.
     * @param lineLength Länge einer 0-basierten Zeile.
     * @param color Farbe je Schweregrad.
     */
    fun squiggles(
        diagnostics: List<LspDiagnostic>,
        style: Int,
        lineLength: (Int) -> Int,
        color: (DiagnosticSeverity) -> Int,
    ): Map<Int, List<Squiggle>> {
        if (style == STYLE_NONE) return emptyMap()
        val out = HashMap<Int, MutableList<Squiggle>>()
        diagnostics.sortedByDescending { it.severity.ordinal }.forEach { d ->
            val start = d.range.start
            val end = d.range.end
            for (line in start.line..maxOf(start.line, end.line)) {
                val from = if (line == start.line) start.character else 0
                val to = if (line == end.line) end.character else lineLength(line)
                out.getOrPut(line) { mutableListOf() } += Squiggle(from, maxOf(to, from + 1), color(d.severity), style != STYLE_WAVE)
            }
        }
        return out
    }

    /** Inlay-Hinweise je 1-basierter Zeile; Ressourcen werden kursiv ohne Pille, Farben mit Farbfeld gezeigt. */
    fun inlays(hints: List<LspInlayHint>): Map<Int, List<Inlay>> = hints.groupBy({ it.position.line + 1 }) { hint ->
        val kind = when (hint.kind) {
            LspInlayHintKind.PARAMETER -> Inlay.KIND_PARAMETER
            LspInlayHintKind.RESOURCE -> Inlay.KIND_VALUE
            else -> Inlay.KIND_TYPE
        }
        val swatch = if (hint.kind == LspInlayHintKind.RESOURCE) AndroidResources.argb(hint.label)?.toInt() else null
        Inlay(hint.position.character + 1, hint.label.trim(), kind, swatch, hint)
    }

    /** Farbkästchen vor Farbliteralen (Zeilen 1-basiert); ohne Text, nur das Kästchen. */
    fun colorSwatches(matches: List<com.codeforge.feature.editor.overlay.ColorMatch>): Map<Int, List<Inlay>> =
        matches.groupBy({ it.line + 1 }) { Inlay(it.column + 1, "", Inlay.KIND_VALUE, it.argb) }
}
