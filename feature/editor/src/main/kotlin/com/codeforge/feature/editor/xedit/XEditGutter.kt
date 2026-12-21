/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.codeforge.core.domain.model.Breakpoint
import com.codeforge.core.domain.model.GitLineChange
import com.codeforge.core.domain.model.GitLineChangeKind
import x.github.module.editor.render.Gutter

/** Farben der Randmarken (ARGB). */
internal data class GutterColors(
    val breakpoint: Int,
    val disabled: Int,
    val paused: Int,
    val added: Int,
    val modified: Int,
    val deleted: Int,
)

/** Was am Rand einer 1-basierten Zeile steht. */
internal data class GutterMarks(
    val breakpoints: Map<Int, Boolean> = emptyMap(),
    val git: Map<Int, GitLineChangeKind> = emptyMap(),
    val pausedLine: Int? = null,
) {
    companion object {
        /** Haltepunkte (1-basiert, `enabled`), Git-Änderungen (0-basiert) und angehaltene Zeile (1-basiert). */
        fun build(breakpoints: List<Breakpoint>, changes: List<GitLineChange>, pausedLine: Int?): GutterMarks {
            val git = HashMap<Int, GitLineChangeKind>()
            changes.forEach { c ->
                if (c.kind == GitLineChangeKind.DELETED) {
                    git.putIfAbsent(c.startLine + 1, c.kind)
                } else {
                    for (line in c.startLine + 1..c.startLine + c.lineCount) git[line] = c.kind
                }
            }
            return GutterMarks(breakpoints.associate { it.line to it.enabled }, git, pausedLine?.takeIf { it > 0 })
        }
    }
}

/** Zeichnet Haltepunkte, angehaltene Zeile und Git-Änderungen in den Rand des xedit-Editors. */
internal class XEditGutter(private val density: Float) : Gutter.Decoration {
    @Volatile var marks: GutterMarks = GutterMarks()

    @Volatile var colors: GutterColors = GutterColors(0, 0, 0, 0, 0, 0)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun draw(canvas: Canvas, line: Int, left: Float, top: Float, right: Float, bottom: Float) {
        val m = marks
        val c = colors
        if (m.pausedLine == line) {
            paint.color = c.paused
            paint.alpha = PAUSED_ALPHA
            canvas.drawRect(left, top, right, bottom, paint)
        }
        m.breakpoints[line]?.let { enabled ->
            val radius = (bottom - top) * DOT
            paint.color = if (enabled) c.breakpoint else c.disabled
            canvas.drawCircle(left + radius + density * EDGE_DP, (top + bottom) / 2f, radius, paint)
        }
        m.git[line]?.let { kind ->
            val barRight = right - density * EDGE_DP
            val barLeft = barRight - density * BAR_DP
            when (kind) {
                GitLineChangeKind.ADDED -> bar(canvas, c.added, barLeft, top, barRight, bottom)
                GitLineChangeKind.MODIFIED -> bar(canvas, c.modified, barLeft, top, barRight, bottom)
                GitLineChangeKind.DELETED -> deleted(canvas, c.deleted, barLeft, top, barRight + density * BAR_DP)
            }
        }
    }

    private fun bar(canvas: Canvas, color: Int, l: Float, t: Float, r: Float, b: Float) {
        paint.color = color
        canvas.drawRect(l, t, r, b, paint)
    }

    // kleines Dreieck an der Oberkante: hier wurden Zeilen entfernt
    private fun deleted(canvas: Canvas, color: Int, l: Float, t: Float, r: Float) {
        paint.color = color
        path.reset()
        path.moveTo(l, t)
        path.lineTo(r, t)
        path.lineTo(l, t + (r - l))
        path.close()
        canvas.drawPath(path, paint)
    }

    private companion object {
        const val DOT = 0.26f
        const val EDGE_DP = 2f
        const val BAR_DP = 3f
        const val PAUSED_ALPHA = 60
    }
}
