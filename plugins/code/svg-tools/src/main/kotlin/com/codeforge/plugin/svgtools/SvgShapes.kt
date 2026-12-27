/**
 * Modul: :plugins:code:svg-tools
 *
 * Grundformen als Pfaddaten (rect mit Rundung, circle, ellipse, line, polyline, polygon, path), ungefähre Grenzen
 * eines Pfads (für Verläufe in `objectBoundingBox`) und Verläufe (`linearGradient`/`radialGradient` mit `href`).
 */
package com.codeforge.plugin.svgtools

import com.codeforge.plugin.svgtools.SvgNumbers.fmt

/** Achsenparalleles Rechteck. */
data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

object SvgShapes {
    private val COMMAND = Regex("""([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)""")

    /** Pfaddaten des Elements oder `null`, wenn [tag] keine Form ist bzw. die Maße fehlen. */
    fun pathData(node: SvgNode, tag: String, viewportWidth: Float, viewportHeight: Float): String? {
        fun len(name: String, of: Float) = node[name]?.let { SvgNumbers.length(it, of) } ?: 0f
        return when (tag) {
            "path" -> node["d"]?.trim()?.takeIf { it.isNotEmpty() }
            "rect" -> rect(len("x", viewportWidth), len("y", viewportHeight), len("width", viewportWidth), len("height", viewportHeight), node)
            "circle" -> len("r", viewportWidth).takeIf { it > 0f }?.let { ellipse(len("cx", viewportWidth), len("cy", viewportHeight), it, it) }
            "ellipse" -> ellipse(len("cx", viewportWidth), len("cy", viewportHeight), len("rx", viewportWidth), len("ry", viewportHeight))
            "line" -> "M${fmt(len("x1", viewportWidth))},${fmt(len("y1", viewportHeight))} L${fmt(len("x2", viewportWidth))},${fmt(len("y2", viewportHeight))}"
            "polyline", "polygon" -> poly(SvgNumbers.list(node["points"].orEmpty()), closed = tag == "polygon")
            else -> null
        }
    }

    /** Ungefähre Grenzen von [d] (End- und Kontrollpunkte); `null` ohne Punkte. */
    fun bounds(d: String): Bounds? {
        val xs = mutableListOf<Float>()
        val ys = mutableListOf<Float>()
        var x = 0f
        var y = 0f
        COMMAND.findAll(d).forEach { m ->
            val cmd = m.groupValues[1][0]
            val n = SvgNumbers.list(m.groupValues[2])
            val rel = cmd.isLowerCase()
            val step = when (cmd.uppercaseChar()) {
                'H', 'V' -> 1
                'A' -> ARC_PARTS
                'C' -> CUBIC_PARTS
                'S', 'Q' -> QUAD_PARTS
                'Z' -> 0
                else -> 2
            }
            if (step == 0) return@forEach
            n.chunked(step).filter { it.size == step }.forEach { p ->
                when (cmd.uppercaseChar()) {
                    'H' -> x = if (rel) x + p[0] else p[0]
                    'V' -> y = if (rel) y + p[0] else p[0]
                    'A' -> { x = if (rel) x + p[ARC_X] else p[ARC_X]; y = if (rel) y + p[ARC_Y] else p[ARC_Y] }
                    else -> {
                        // Kontrollpunkte mitzählen, Endpunkt sind die letzten beiden Zahlen.
                        p.chunked(2).dropLast(1).forEach { c -> xs += if (rel) x + c[0] else c[0]; ys += if (rel) y + c[1] else c[1] }
                        x = if (rel) x + p[step - 2] else p[step - 2]
                        y = if (rel) y + p[step - 1] else p[step - 1]
                    }
                }
                xs += x
                ys += y
            }
        }
        if (xs.isEmpty()) return null
        return Bounds(xs.min(), ys.min(), xs.max(), ys.max())
    }

    private fun rect(x: Float, y: Float, w: Float, h: Float, node: SvgNode): String? {
        if (w <= 0f || h <= 0f) return null
        val rxRaw = node["rx"]?.let(SvgNumbers::length)
        val ryRaw = node["ry"]?.let(SvgNumbers::length)
        val rx = (rxRaw ?: ryRaw ?: 0f).coerceIn(0f, w / 2)
        val ry = (ryRaw ?: rxRaw ?: 0f).coerceIn(0f, h / 2)
        if (rx == 0f || ry == 0f) return "M${fmt(x)},${fmt(y)} h${fmt(w)} v${fmt(h)} h${fmt(-w)} Z"
        val arc = { dx: Float, dy: Float -> "a${fmt(rx)},${fmt(ry)} 0 0,1 ${fmt(dx)},${fmt(dy)}" }
        return "M${fmt(x + rx)},${fmt(y)} h${fmt(w - 2 * rx)} ${arc(rx, ry)} v${fmt(h - 2 * ry)} ${arc(-rx, ry)} " +
            "h${fmt(-(w - 2 * rx))} ${arc(-rx, -ry)} v${fmt(-(h - 2 * ry))} ${arc(rx, -ry)} Z"
    }

    private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): String? {
        if (rx <= 0f || ry <= 0f) return null
        return "M${fmt(cx - rx)},${fmt(cy)} a${fmt(rx)},${fmt(ry)} 0 1,0 ${fmt(2 * rx)},0 a${fmt(rx)},${fmt(ry)} 0 1,0 ${fmt(-2 * rx)},0 Z"
    }

    private fun poly(points: List<Float>, closed: Boolean): String? {
        val pairs = points.chunked(2).filter { it.size == 2 }
        if (pairs.size < 2) return null
        val body = pairs.mapIndexed { i, p -> (if (i == 0) "M" else "L") + "${fmt(p[0])},${fmt(p[1])}" }.joinToString(" ")
        return if (closed) "$body Z" else body
    }

    private const val ARC_PARTS = 7
    private const val ARC_X = 5
    private const val ARC_Y = 6
    private const val CUBIC_PARTS = 6
    private const val QUAD_PARTS = 4
}

/** Verläufe auflösen (Stopps und Attribute auch über `href` geerbt). */
object SvgGradients {
    /** Füllung zu [node] (`linearGradient`/`radialGradient`), bezogen auf den Pfad [d]. */
    fun paint(node: SvgNode, ids: Map<String, SvgNode>, d: String, warn: (String) -> Unit): VectorPaint? {
        val chain = generateSequence(node) { n -> (n["href"] ?: n["xlink:href"])?.removePrefix("#")?.let(ids::get) }.take(MAX_CHAIN).toList()
        fun attr(name: String) = chain.firstNotNullOfOrNull { it[name] }
        val stops = chain.firstOrNull { n -> n.children.any { it.tag == "stop" } }?.children.orEmpty()
            .filter { it.tag == "stop" }.mapNotNull(::stop)
        if (stops.isEmpty()) return null
        if (stops.size == 1) return VectorPaint.Solid(stops[0].argb)
        if (attr("gradientTransform") != null) warn("gradientTransform wird ignoriert")
        val userSpace = attr("gradientUnits") == "userSpaceOnUse"
        val box = if (userSpace) Bounds(0f, 0f, 1f, 1f) else SvgShapes.bounds(d) ?: return VectorPaint.Solid(stops[0].argb)
        fun coord(name: String, fallback: Float, horizontal: Boolean): Float {
            val raw = attr(name)
            val unit = if (userSpace) raw?.let { SvgNumbers.length(it) } ?: fallback else fraction(raw) ?: fallback
            return if (userSpace) unit else if (horizontal) box.left + unit * box.width else box.top + unit * box.height
        }
        return when (node.tag.substringAfter(':')) {
            "linearGradient" -> VectorPaint.Linear(
                coord("x1", 0f, true), coord("y1", 0f, false), coord("x2", if (userSpace) box.right else 1f, true), coord("y2", 0f, false), stops,
            )
            else -> {
                val half = 0.5f
                val r = if (userSpace) attr("r")?.let { SvgNumbers.length(it) } ?: half else (fraction(attr("r")) ?: half) * maxOf(box.width, box.height)
                VectorPaint.Radial(coord("cx", half, true), coord("cy", half, false), r, stops)
            }
        }
    }

    private fun fraction(raw: String?): Float? = raw?.trim()?.let { if (it.endsWith("%")) it.dropLast(1).toFloatOrNull()?.div(PERCENT) else it.toFloatOrNull() }

    private fun stop(node: SvgNode): VectorStop? {
        val decls = node["style"]?.let(SvgCss::declarations).orEmpty()
        val color = SvgColors.parse(decls["stop-color"] ?: node["stop-color"] ?: "black") ?: return null
        val opacity = (decls["stop-opacity"] ?: node["stop-opacity"])?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
        val alpha = ((color ushr ALPHA_SHIFT) * opacity).toInt()
        val offset = fraction(node["offset"])?.coerceIn(0f, 1f) ?: 0f
        return VectorStop(offset, (alpha shl ALPHA_SHIFT) or (color and RGB_MASK))
    }

    private const val MAX_CHAIN = 8
    private const val PERCENT = 100f
    private const val ALPHA_SHIFT = 24
    private const val RGB_MASK = 0xFFFFFF
}
