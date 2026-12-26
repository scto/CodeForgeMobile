/**
 * Plugin: Composable Map – SVG-Ausgabe der Szene (rein, testbar).
 */
package com.codeforge.plugin.composablemap

import java.util.Locale

/** Schreibt eine [Scene] als eigenständiges SVG. */
object SvgRenderer {
    private const val RADIUS = 8
    private const val CONTROL = 0.5f

    /** SVG-Dokument der Szene. */
    fun render(scene: Scene): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<svg xmlns="http://www.w3.org/2000/svg" width="${n(scene.width)}" height="${n(scene.height)}" """)
        append("""viewBox="0 0 ${n(scene.width)} ${n(scene.height)}" font-family="Inter, Roboto, 'Segoe UI', sans-serif">""").append('\n')
        append("""<rect width="100%" height="100%" fill="${hex(scene.background)}"/>""").append('\n')
        for (shape in scene.shapes) {
            when (shape) {
                is Shape.Box -> append(box(shape))
                is Shape.Label -> append(label(shape))
                is Shape.Curve -> append(curve(shape))
            }
            append('\n')
        }
        append("</svg>\n")
    }

    /** `#rrggbb` einer ARGB-Farbe. */
    fun hex(color: Int): String = String.format(Locale.ROOT, "#%06x", color and 0xFFFFFF)

    /** Maskiert XML-Sonderzeichen. */
    fun escape(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun box(b: Shape.Box): String {
        val stroke = if (b.strokeWidth > 0f) """ stroke="${hex(b.stroke)}" stroke-width="${n(b.strokeWidth)}"""" else ""
        val r = if (b.w <= RADIUS * 2) 2 else RADIUS
        return """<rect x="${n(b.x)}" y="${n(b.y)}" width="${n(b.w)}" height="${n(b.h)}" rx="$r" fill="${hex(b.fill)}"$stroke/>"""
    }

    private fun label(l: Shape.Label): String {
        val weight = if (l.bold) """ font-weight="600"""" else ""
        return """<text x="${n(l.x)}" y="${n(l.y)}" font-size="${n(l.size)}" fill="${hex(l.color)}"$weight>${escape(l.text)}</text>"""
    }

    private fun curve(c: Shape.Curve): String {
        val dx = (c.x2 - c.x1) * CONTROL
        val d = "M${n(c.x1)},${n(c.y1)} C${n(c.x1 + dx)},${n(c.y1)} ${n(c.x2 - dx)},${n(c.y2)} ${n(c.x2)},${n(c.y2)}"
        return """<path d="$d" fill="none" stroke="${hex(c.color)}" stroke-opacity="${n(c.alpha)}" stroke-width="1.2"/>"""
    }

    private fun n(v: Float): String = if (v == v.toLong().toFloat()) v.toLong().toString() else String.format(Locale.ROOT, "%.1f", v)
}
