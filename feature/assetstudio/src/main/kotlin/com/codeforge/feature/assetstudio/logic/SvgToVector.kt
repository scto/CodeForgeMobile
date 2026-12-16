package com.codeforge.feature.assetstudio.logic

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Wandelt eine SVG-Datei in ein Android-`<vector>`-Drawable um (wie „Vector Asset“ in Android Studio, reduziert).
 *
 * Unterstützt: `svg` (viewBox/width/height), `g`, `path`, `rect` (auch abgerundet), `circle`, `ellipse`, `line`,
 * `polyline`, `polygon`; Füllung/Strich mit Hex-, `rgb()`- und Grundfarbnamen, Deckkraft, `fill-rule`, Linienenden und
 * -verbindungen, vererbt über Gruppen und `style="…"`; `transform` (translate, scale, rotate, matrix ohne Scherung)
 * als verschachtelte Gruppen; lineare und radiale Verläufe (`userSpaceOnUse` und `objectBoundingBox`, auch mit
 * `xlink:href`). Nicht unterstützt (wird übersprungen): Text, Bilder, Masken, Filter, Muster, `use`, CSS-Klassen.
 * Reine Logik ohne Android-Abhängigkeit.
 */
object SvgToVector {

    private const val MAX_DP = 192f
    private const val XLINK = "http://www.w3.org/1999/xlink"
    private const val DEFAULT_SIZE = 24f
    private const val INDENT = "    "
    private const val PERCENT = 100f
    private const val HALF = 0.5f
    private const val HREF_DEPTH = 4
    private const val ALPHA_SHIFT = 24
    private const val BYTE = 255
    private const val BYTE_F = 255f
    private const val RGB_MASK = 0xFFFFFF
    private const val ROUND = 1000f
    private const val OPAQUE_BLACK = 0xFF000000.toInt()
    private const val NONE = "none"
    private const val HREF = "href"
    private const val FILL_COLOR = "fillColor"
    private const val STROKE_COLOR = "strokeColor"
    private const val BLACK = "#000000"
    private const val SNIFF = 4096
    private const val LINEAR = "linearGradient"
    private const val RADIAL = "radialGradient"
    private const val MITER = "miter"
    private const val WIDTH = "width"
    private const val HEIGHT = "height"
    private val SKIP = setOf("text", "image", "mask", "filter", "pattern", "use", "clipPath", "foreignObject", "symbol", "marker")
    private val CONTAINERS = setOf("g", "a", "switch")
    private val SHAPES = setOf("path", "rect", "circle", "ellipse", "line", "polyline", "polygon")
    private val IGNORED = setOf("defs", "title", "desc", "metadata", "style", LINEAR, RADIAL)
    private val SEPARATORS = Regex("""[\s,]+""")
    private val RGB_SEPARATORS = Regex("""[\s,/]+""")
    private val URL_REF = Regex("""url\(\s*#([^)\s]+)\s*\)""")
    private val RGB_FN = Regex("""rgba?\(([^)]*)\)""")
    private val TRANSFORM_FN = Regex("""(\w+)\s*\(([^)]*)\)""")
    private val SVG_ROOT = Regex("""<svg[\s>]""")
    private val UNIT_SUFFIX = Regex("(px|pt|dp|em)$")
    private val WHITESPACE = Regex("""\s+""")

    private val NAMED = mapOf(
        "black" to 0xFF000000.toInt(), "currentcolor" to 0xFF000000.toInt(), "white" to 0xFFFFFFFF.toInt(), "red" to 0xFFFF0000.toInt(),
        "green" to 0xFF008000.toInt(), "lime" to 0xFF00FF00.toInt(), "blue" to 0xFF0000FF.toInt(),
        "yellow" to 0xFFFFFF00.toInt(), "cyan" to 0xFF00FFFF.toInt(), "aqua" to 0xFF00FFFF.toInt(),
        "magenta" to 0xFFFF00FF.toInt(), "fuchsia" to 0xFFFF00FF.toInt(), "gray" to 0xFF808080.toInt(),
        "grey" to 0xFF808080.toInt(), "silver" to 0xFFC0C0C0.toInt(), "maroon" to 0xFF800000.toInt(),
        "olive" to 0xFF808000.toInt(), "navy" to 0xFF000080.toInt(), "purple" to 0xFF800080.toInt(),
        "teal" to 0xFF008080.toInt(), "orange" to 0xFFFFA500.toInt(), "transparent" to 0,
        "currentcolor" to 0xFF000000.toInt(),
    )

    /** Ergebnis: Vektor-XML und Hinweise auf übersprungene Elemente. */
    data class Result(val xml: String, val skipped: List<String>)

    /** Ob [text] eine SVG-Datei ist. */
    fun isSvg(text: String): Boolean = SVG_ROOT.containsMatchIn(text.take(SNIFF))

    /** Wandelt [svg] um; `null`, wenn es keine lesbare SVG-Datei ist. */
    fun convert(svg: String): Result? {
        val root = runCatching {
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            }.newDocumentBuilder().parse(svg.byteInputStream()).documentElement
        }.getOrNull()
        return root?.takeIf { it.localName == "svg" }?.let { Converter(it).run() }
    }

    /** `transform`-Liste → Attribute je Gruppe (äußere zuerst). Scherung wird ignoriert. */
    fun transformGroups(transform: String): List<String> {
        if (transform.isBlank()) return emptyList()
        return TRANSFORM_FN.findAll(transform).mapNotNull { m ->
            val a = m.groupValues[2].split(SEPARATORS).mapNotNull { it.toFloatOrNull() }
            when (m.groupValues[1]) {
                "translate" -> """ android:translateX="${num(a.getOrElse(0) { 0f })}" android:translateY="${num(a.getOrElse(1) { 0f })}""""
                "scale" -> """ android:scaleX="${num(a.getOrElse(0) { 1f })}" android:scaleY="${num(a.getOrElse(1) { a.getOrElse(0) { 1f } })}""""
                "rotate" -> rotate(a)
                "matrix" -> a.takeIf { it.size == 6 }?.let(::matrix)
                else -> null
            }
        }.toList()
    }

    /** Ungefähre Grenzen eines Pfads (End- und Kontrollpunkte) als `[minX, minY, maxX, maxY]`. */
    fun bounds(d: String): FloatArray {
        val nodes = runCatching { PathParser().parsePathString(d).toNodes() }.getOrDefault(emptyList())
        val tracker = BoundsTracker()
        nodes.forEach(tracker::visit)
        return tracker.result()
    }

    /** Farbe aus SVG-Schreibweise (`#rgb`, `#rrggbb`, `#rrggbbaa`, `rgb()`, `rgba()`, Grundnamen) als ARGB; sonst `null`. */
    fun parseColor(text: String): Int? {
        val t = text.trim().lowercase(Locale.ROOT)
        return NAMED[t] ?: if (t.startsWith("#")) hexColor(t.removePrefix("#")) else rgbFunction(t)
    }

    private fun hexColor(h: String): Int? = when (h.length) {
        3, 6 -> AssetFilePlanner.parseColor(h)
        8 -> h.toLongOrNull(16)?.let { (((it and BYTE.toLong()) shl ALPHA_SHIFT) or (it ushr 8)).toInt() }
        else -> null
    }

    private fun channel(s: String): Int =
        (if (s.endsWith("%")) s.removeSuffix("%").toFloat() * BYTE_F / PERCENT else s.toFloat()).toInt().coerceIn(0, BYTE)

    private fun rgbFunction(t: String): Int? {
        val parts = RGB_FN.find(t)?.groupValues?.get(1)?.split(RGB_SEPARATORS)?.filter { it.isNotEmpty() }.orEmpty()
        return parts.takeIf { it.size >= 3 }?.let { p ->
            runCatching {
                val a = p.getOrNull(3)?.let(::fraction) ?: 1f
                withAlpha((channel(p[0]) shl 16) or (channel(p[1]) shl 8) or channel(p[2]), a)
            }.getOrNull()
        }
    }

    private fun rotate(a: List<Float>): String = if (a.size >= 3) {
        """ android:rotation="${num(a[0])}" android:pivotX="${num(a[1])}" android:pivotY="${num(a[2])}""""
    } else {
        """ android:rotation="${num(a.getOrElse(0) { 0f })}""""
    }

    // matrix(a b c d e f) = T(e,f)·R(θ)·S(sx,sy), Scherung wird verworfen.
    private fun matrix(m: List<Float>): String {
        val sx = sqrt(m[0] * m[0] + m[1] * m[1])
        val rot = Math.toDegrees(atan2(m[1], m[0]).toDouble()).toFloat()
        val sy = if (sx == 0f) 0f else (m[0] * m[3] - m[1] * m[2]) / sx
        return """ android:translateX="${num(m[4])}" android:translateY="${num(m[5])}" android:rotation="${num(rot)}" """ +
            """android:scaleX="${num(sx)}" android:scaleY="${num(sy)}""""
    }

    private fun withAlpha(rgb: Int, alpha: Float): Int {
        val base = if (rgb ushr ALPHA_SHIFT != 0) ((rgb ushr ALPHA_SHIFT) and BYTE) / BYTE_F else 1f
        return ((base * alpha * BYTE_F + HALF).toInt().coerceIn(0, BYTE) shl ALPHA_SHIFT) or (rgb and RGB_MASK)
    }

    private fun hex(argb: Int): String = "#%08X".format(argb)

    private fun attrOrStyle(e: Element, name: String): String {
        val fromStyle = e.getAttribute("style").split(';')
            .map { it.split(':', limit = 2) }
            .firstOrNull { it.size == 2 && it[0].trim() == name }
            ?.get(1)
            ?.trim()
        return fromStyle ?: e.getAttribute(name).trim()
    }

    private fun length(text: String?): Float? =
        text?.trim()?.takeIf { it.isNotEmpty() && !it.endsWith("%") }?.replace(UNIT_SUFFIX, "")?.toFloatOrNull()

    private fun fraction(raw: String): Float =
        if (raw.endsWith("%")) (raw.removeSuffix("%").toFloatOrNull() ?: 0f) / PERCENT else raw.toFloatOrNull() ?: 0f

    private fun Element.elements(): List<Element> {
        val list = ArrayList<Element>()
        var n: Node? = firstChild
        while (n != null) {
            if (n is Element) list += n
            n = n.nextSibling
        }
        return list
    }

    private fun num(v: Float): String {
        val r = Math.round(v * ROUND) / ROUND
        return if (r == r.toLong().toFloat()) r.toLong().toString() else String.format(Locale.ROOT, "%s", r)
    }

    private class Style(
        val fill: String = BLACK,
        val stroke: String = NONE,
        val strokeWidth: Float = 1f,
        val opacity: Float = 1f,
        val fillOpacity: Float = 1f,
        val strokeOpacity: Float = 1f,
        val fillRule: String = "nonzero",
        val lineCap: String = "butt",
        val lineJoin: String = MITER,
    )

    // Pfaddaten und – bei Grundformen – ihre exakten Grenzen (für Verläufe in objectBoundingBox).
    private class Shape(val d: String, val box: FloatArray?)

    private class BoundsTracker {
        private var x = 0f
        private var y = 0f
        private var sx = 0f
        private var sy = 0f
        private val xs = ArrayList<Float>()
        private val ys = ArrayList<Float>()

        private fun point(px: Float, py: Float) {
            xs += px
            ys += py
        }

        private fun advance(px: Float, py: Float, start: Boolean = false) {
            x = px
            y = py
            if (start) {
                sx = px
                sy = py
            }
            point(x, y)
        }

        private fun curve(c1x: Float, c1y: Float, c2x: Float, c2y: Float, ex: Float, ey: Float) {
            point(c1x, c1y)
            point(c2x, c2y)
            advance(ex, ey)
        }

        @Suppress("CyclomaticComplexMethod")
        fun visit(n: PathNode) {
            when (n) {
                is PathNode.MoveTo -> advance(n.x, n.y, start = true)
                is PathNode.RelativeMoveTo -> advance(x + n.dx, y + n.dy, start = true)
                is PathNode.LineTo -> advance(n.x, n.y)
                is PathNode.RelativeLineTo -> advance(x + n.dx, y + n.dy)
                is PathNode.HorizontalTo -> advance(n.x, y)
                is PathNode.RelativeHorizontalTo -> advance(x + n.dx, y)
                is PathNode.VerticalTo -> advance(x, n.y)
                is PathNode.RelativeVerticalTo -> advance(x, y + n.dy)
                is PathNode.CurveTo -> curve(n.x1, n.y1, n.x2, n.y2, n.x3, n.y3)
                is PathNode.RelativeCurveTo -> curve(x + n.dx1, y + n.dy1, x + n.dx2, y + n.dy2, x + n.dx3, y + n.dy3)
                is PathNode.ReflectiveCurveTo -> curve(n.x1, n.y1, n.x1, n.y1, n.x2, n.y2)
                is PathNode.RelativeReflectiveCurveTo -> curve(x + n.dx1, y + n.dy1, x + n.dx1, y + n.dy1, x + n.dx2, y + n.dy2)
                is PathNode.QuadTo -> curve(n.x1, n.y1, n.x1, n.y1, n.x2, n.y2)
                is PathNode.RelativeQuadTo -> curve(x + n.dx1, y + n.dy1, x + n.dx1, y + n.dy1, x + n.dx2, y + n.dy2)
                is PathNode.ReflectiveQuadTo -> advance(n.x, n.y)
                is PathNode.RelativeReflectiveQuadTo -> advance(x + n.dx, y + n.dy)
                is PathNode.ArcTo -> advance(n.arcStartX, n.arcStartY)
                is PathNode.RelativeArcTo -> advance(x + n.arcStartDx, y + n.arcStartDy)
                PathNode.Close -> advance(sx, sy)
            }
        }

        fun result(): FloatArray =
            if (xs.isEmpty()) floatArrayOf(0f, 0f, 1f, 1f) else floatArrayOf(xs.min(), ys.min(), xs.max(), ys.max())
    }

    private class Converter(private val root: Element) {
        private val out = StringBuilder()
        private val skipped = LinkedHashSet<String>()
        private val gradients = HashMap<String, Element>()

        fun run(): Result {
            collectGradients(root)
            val box = viewBox()
            val (w, h) = size(box)
            out.appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            out.appendLine("""<vector xmlns:android="http://schemas.android.com/apk/res/android"""")
            out.appendLine("""    xmlns:aapt="http://schemas.android.com/aapt"""")
            out.appendLine("""    android:width="${num(w)}dp"""")
            out.appendLine("""    android:height="${num(h)}dp"""")
            out.appendLine("""    android:viewportWidth="${num(box[2])}"""")
            out.appendLine("""    android:viewportHeight="${num(box[3])}">""")
            val shifted = box[0] != 0f || box[1] != 0f
            if (shifted) out.appendLine("""    <group android:translateX="${num(-box[0])}" android:translateY="${num(-box[1])}">""")
            children(root, style(root, Style()), if (shifted) INDENT + INDENT else INDENT)
            if (shifted) out.appendLine("    </group>")
            out.appendLine("</vector>")
            return Result(out.toString(), skipped.toList())
        }

        private fun viewBox(): FloatArray {
            val vb = root.getAttribute("viewBox").split(SEPARATORS).mapNotNull { it.toFloatOrNull() }
            if (vb.size == 4 && vb[2] > 0f && vb[3] > 0f) return vb.toFloatArray()
            return floatArrayOf(0f, 0f, length(root.getAttribute(WIDTH)) ?: DEFAULT_SIZE, length(root.getAttribute(HEIGHT)) ?: DEFAULT_SIZE)
        }

        // Ausgabegröße in dp: width/height der SVG (px ≈ dp), sonst die viewBox; höchstens MAX_DP.
        private fun size(box: FloatArray): Pair<Float, Float> {
            val w = length(root.getAttribute(WIDTH)) ?: box[2]
            val h = length(root.getAttribute(HEIGHT)) ?: box[3]
            val f = minOf(1f, MAX_DP / maxOf(w, h))
            return w * f to h * f
        }

        private fun collectGradients(e: Element) {
            if (e.localName == LINEAR || e.localName == RADIAL) {
                e.getAttribute("id").takeIf { it.isNotEmpty() }?.let { gradients[it] = e }
            }
            e.elements().forEach(::collectGradients)
        }

        private fun children(parent: Element, inherited: Style, indent: String) {
            for (child in parent.elements()) element(child, inherited, indent)
        }

        private fun hidden(e: Element) = attrOrStyle(e, "display") == NONE || attrOrStyle(e, "visibility") == "hidden"

        private fun element(e: Element, inherited: Style, indent: String) {
            val tag = e.localName ?: return
            if (tag in SKIP) skipped += tag
            if (tag in SKIP || hidden(e)) return
            val st = style(e, inherited)
            val groups = transformGroups(e.getAttribute("transform"))
            var ind = indent
            groups.forEach {
                out.appendLine("$ind<group$it>")
                ind += INDENT
            }
            when (tag) {
                in CONTAINERS -> children(e, st, ind)
                in SHAPES -> shape(e)?.let { path(it, st, ind) }
                in IGNORED -> Unit
                else -> skipped += tag
            }
            repeat(groups.size) {
                ind = ind.dropLast(INDENT.length)
                out.appendLine("$ind</group>")
            }
        }

        private fun pathAttrs(d: String, st: Style, fill: String?, stroke: String?): List<String> = buildList {
            add("""android:pathData="${d.replace(WHITESPACE, " ").trim()}"""")
            if (fill != null) {
                colorAttr(FILL_COLOR, fill)?.let(::add)
                alpha(st.opacity * st.fillOpacity * colorAlpha(fill))?.let { add("""android:fillAlpha="$it"""") }
            }
            if (st.fillRule == "evenodd") add("""android:fillType="evenOdd"""")
            if (stroke != null) {
                colorAttr(STROKE_COLOR, stroke)?.let(::add)
                add("""android:strokeWidth="${num(st.strokeWidth)}"""")
                alpha(st.opacity * st.strokeOpacity * colorAlpha(stroke))?.let { add("""android:strokeAlpha="$it"""") }
                if (st.lineCap != "butt") add("""android:strokeLineCap="${st.lineCap}"""")
                if (st.lineJoin != MITER) add("""android:strokeLineJoin="${st.lineJoin}"""")
            }
        }

        private fun path(shape: Shape, st: Style, indent: String) {
            val fill = st.fill.takeIf { it != NONE }
            val stroke = st.stroke.takeIf { it != NONE && st.strokeWidth > 0f }
            if (fill == null && stroke == null) return
            val gradientFills = listOfNotNull(
                fill?.let(::gradientRef)?.let { FILL_COLOR to it },
                stroke?.let(::gradientRef)?.let { STROKE_COLOR to it },
            )
            val inner = indent + INDENT
            val attrs = pathAttrs(shape.d, st, fill, stroke).joinToString("\n") { "$inner$it" }
            out.appendLine("$indent<path")
            if (gradientFills.isEmpty()) {
                out.appendLine("$attrs />")
                return
            }
            out.appendLine("$attrs>")
            val box = shape.box ?: bounds(shape.d)
            gradientFills.forEach { (attr, g) -> writeGradient(attr, g, box, inner) }
            out.appendLine("$indent</path>")
        }

        private fun linearGeometry(g: Element, box: FloatArray, bbox: Boolean): String {
            fun pos(name: String, def: String, horizontal: Boolean) = coord(attrInherited(g, name).ifEmpty { def }, box, bbox, horizontal)
            return """android:type="linear" android:startX="${num(pos("x1", "0%", true))}" android:startY="${num(pos("y1", "0%", false))}" """ +
                """android:endX="${num(pos("x2", "100%", true))}" android:endY="${num(pos("y2", "0%", false))}""""
        }

        private fun radialGeometry(g: Element, box: FloatArray, bbox: Boolean): String {
            val r = attrInherited(g, "r").ifEmpty { "50%" }
            val radius = if (bbox) fraction(r) * maxOf(box[2] - box[0], box[3] - box[1]) else r.toFloatOrNull() ?: 1f
            val cx = coord(attrInherited(g, "cx").ifEmpty { "50%" }, box, bbox, true)
            val cy = coord(attrInherited(g, "cy").ifEmpty { "50%" }, box, bbox, false)
            return """android:type="radial" android:centerX="${num(cx)}" android:centerY="${num(cy)}" android:gradientRadius="${num(radius)}""""
        }

        private fun coord(raw: String, box: FloatArray, bbox: Boolean, horizontal: Boolean): Float {
            val v = fraction(raw)
            return when {
                !bbox -> v
                horizontal -> box[0] + v * (box[2] - box[0])
                else -> box[1] + v * (box[3] - box[1])
            }
        }

        private fun writeGradient(attr: String, g: Element, box: FloatArray, indent: String) {
            val bbox = attrInherited(g, "gradientUnits") != "userSpaceOnUse"
            val geometry = if (g.localName == RADIAL) radialGeometry(g, box, bbox) else linearGeometry(g, box, bbox)
            out.appendLine("""$indent<aapt:attr name="android:$attr">""")
            out.appendLine("""$indent    <gradient $geometry>""")
            stops(g).forEach { (offset, color) ->
                out.appendLine("""$indent        <item android:offset="${num(offset)}" android:color="$color" />""")
            }
            out.appendLine("""$indent    </gradient>""")
            out.appendLine("""$indent</aapt:attr>""")
        }

        private fun stop(s: Element): Pair<Float, String> {
            val color = parseColor(attrOrStyle(s, "stop-color").ifEmpty { BLACK }) ?: OPAQUE_BLACK
            val op = attrOrStyle(s, "stop-opacity").toFloatOrNull() ?: 1f
            return fraction(s.getAttribute("offset")).coerceIn(0f, 1f) to hex(withAlpha(color, op))
        }

        private fun chain(g: Element): Sequence<Element> = generateSequence(g) { href(it)?.let(gradients::get) }.take(HREF_DEPTH)

        private fun stops(g: Element): List<Pair<Float, String>> {
            val own = chain(g).map { el -> el.elements().filter { it.localName == "stop" } }.firstOrNull { it.isNotEmpty() }
            return own?.map(::stop) ?: listOf(0f to hex(OPAQUE_BLACK), 1f to hex(OPAQUE_BLACK))
        }

        private fun attrInherited(g: Element, name: String): String =
            chain(g).map { it.getAttribute(name) }.firstOrNull { it.isNotEmpty() }.orEmpty()

        private fun href(e: Element): String? =
            e.getAttributeNS(XLINK, HREF).ifEmpty { e.getAttribute(HREF) }.removePrefix("#").takeIf { it.isNotEmpty() }

        private fun gradientRef(paint: String): Element? = URL_REF.find(paint)?.groupValues?.get(1)?.let(gradients::get)

        private fun colorAttr(attr: String, paint: String): String? =
            paint.takeIf { !it.startsWith("url(") }?.let(::parseColor)?.let { """android:$attr="${hex(it or OPAQUE_BLACK)}"""" }

        private fun colorAlpha(paint: String): Float = parseColor(paint)?.let { ((it ushr ALPHA_SHIFT) and BYTE) / BYTE_F } ?: 1f

        private fun alpha(a: Float): String? = a.coerceIn(0f, 1f).takeIf { it < 1f }?.let(::num)

        private fun style(e: Element, parent: Style): Style {
            fun value(name: String) = attrOrStyle(e, name).takeIf { it.isNotEmpty() && it != "inherit" }
            return Style(
                fill = value("fill") ?: parent.fill,
                stroke = value("stroke") ?: parent.stroke,
                strokeWidth = value("stroke-width")?.let(::length) ?: parent.strokeWidth,
                opacity = parent.opacity * (value("opacity")?.toFloatOrNull() ?: 1f),
                fillOpacity = value("fill-opacity")?.toFloatOrNull() ?: parent.fillOpacity,
                strokeOpacity = value("stroke-opacity")?.toFloatOrNull() ?: parent.strokeOpacity,
                fillRule = value("fill-rule") ?: parent.fillRule,
                lineCap = value("stroke-linecap")?.takeIf { it in setOf("butt", "round", "square") } ?: parent.lineCap,
                lineJoin = value("stroke-linejoin")?.takeIf { it in setOf(MITER, "round", "bevel") } ?: parent.lineJoin,
            )
        }

        private fun shape(e: Element): Shape? {
            fun dim(n: String) = length(e.getAttribute(n)) ?: 0f
            return when (e.localName) {
                "path" -> e.getAttribute("d").takeIf { it.isNotBlank() }?.let { Shape(it, null) }
                "rect" -> rect(floatArrayOf(dim("x"), dim("y"), dim("width"), dim("height")), length(e.getAttribute("rx")), length(e.getAttribute("ry")))
                "circle" -> ellipse(dim("cx"), dim("cy"), dim("r"), dim("r"))
                "ellipse" -> ellipse(dim("cx"), dim("cy"), dim("rx"), dim("ry"))
                "line" -> Shape("M${num(dim("x1"))},${num(dim("y1"))} L${num(dim("x2"))},${num(dim("y2"))}", null)
                else -> poly(e)
            }
        }

        private fun poly(e: Element): Shape? {
            val p = e.getAttribute("points").split(SEPARATORS).mapNotNull { it.toFloatOrNull() }.chunked(2).filter { it.size == 2 }
            if (p.size < 2) return null
            val close = if (e.localName == "polygon") " Z" else ""
            return Shape("M" + p.joinToString(" L") { "${num(it[0])},${num(it[1])}" } + close, null)
        }

        // r = [x, y, width, height]
        private fun rect(r: FloatArray, rxIn: Float?, ryIn: Float?): Shape? {
            val x = r[0]
            val y = r[1]
            val w = r[2]
            val h = r[3]
            val rx = (rxIn ?: ryIn ?: 0f).coerceIn(0f, w / 2f)
            val ry = (ryIn ?: rxIn ?: 0f).coerceIn(0f, h / 2f)
            val a = "a${num(rx)},${num(ry)} 0 0 1"
            val d = if (rx == 0f || ry == 0f) {
                "M${num(x)},${num(y)} h${num(w)} v${num(h)} h${num(-w)} Z"
            } else {
                "M${num(x + rx)},${num(y)} h${num(w - 2 * rx)} $a ${num(rx)},${num(ry)} v${num(h - 2 * ry)} " +
                    "$a ${num(-rx)},${num(ry)} h${num(-(w - 2 * rx))} $a ${num(-rx)},${num(-ry)} v${num(-(h - 2 * ry))} " +
                    "$a ${num(rx)},${num(-ry)} Z"
            }
            return Shape(d, floatArrayOf(x, y, x + w, y + h)).takeIf { w > 0f && h > 0f }
        }

        private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): Shape? {
            if (rx <= 0f || ry <= 0f) return null
            val d = "M${num(cx - rx)},${num(cy)} a${num(rx)},${num(ry)} 0 1,0 ${num(2 * rx)},0 a${num(rx)},${num(ry)} 0 1,0 ${num(-2 * rx)},0 Z"
            return Shape(d, floatArrayOf(cx - rx, cy - ry, cx + rx, cy + ry))
        }
    }
}
