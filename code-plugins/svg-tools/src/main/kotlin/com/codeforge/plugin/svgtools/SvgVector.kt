/**
 * Modul: :code-plugins:svg-tools
 *
 * Wandelt SVG in ein Vektormodell um, das Android (Vector Drawable) und Compose (ImageVector) direkt abbilden:
 * Pfade und Grundformen, Gruppen mit Transformationen, Clip-Pfade, `<use>`, lineare/radiale Verläufe, Deckkraft und
 * einfache CSS-Klassen. Was beide Formate nicht kennen (Text, Bilder, Filter, Masken, Muster, Schrägstellung), landet
 * als Hinweis in [VectorImage.warnings].
 */
package com.codeforge.plugin.svgtools

import kotlin.math.atan2
import kotlin.math.sqrt

/** Farbstopp eines Verlaufs. */
data class VectorStop(val offset: Float, val argb: Int)

/** Füllung oder Kontur. */
sealed interface VectorPaint {
    data class Solid(val argb: Int) : VectorPaint
    data class Linear(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val stops: List<VectorStop>) : VectorPaint
    data class Radial(val cx: Float, val cy: Float, val r: Float, val stops: List<VectorStop>) : VectorPaint
}

/** Element des Modells. */
sealed interface VectorItem

/** Pfad mit Darstellung (Deckkraft schon mit allen `opacity` verrechnet). */
data class VectorPath(
    val d: String,
    val fill: VectorPaint?,
    val fillAlpha: Float,
    val stroke: VectorPaint?,
    val strokeAlpha: Float,
    val strokeWidth: Float,
    val evenOdd: Boolean,
    val lineCap: String,
    val lineJoin: String,
    val miterLimit: Float,
) : VectorItem

/** Gruppe; Transformationen in der Reihenfolge von Vector Drawable (Skalieren, Drehen um Pivot, Verschieben). */
data class VectorGroup(
    val children: List<VectorItem>,
    val translateX: Float = 0f,
    val translateY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
    val pivotX: Float = 0f,
    val pivotY: Float = 0f,
    val clipPath: String? = null,
) : VectorItem {
    /** Ob die Gruppe nichts verändert (kann flach eingefügt werden). */
    val isPlain: Boolean get() = translateX == 0f && translateY == 0f && scaleX == 1f && scaleY == 1f && rotation == 0f && clipPath == null
}

/** Ergebnis der Umwandlung. */
data class VectorImage(
    val width: Float,
    val height: Float,
    val viewportWidth: Float,
    val viewportHeight: Float,
    val root: VectorGroup,
    val warnings: List<String>,
)

object SvgVector {
    private val UNSUPPORTED = mapOf(
        "text" to "Text", "image" to "Bilder", "filter" to "Filter", "mask" to "Masken", "pattern" to "Muster",
        "foreignObject" to "foreignObject", "marker" to "Marker", "switch" to "switch",
    )
    private val TRANSFORM = Regex("""(matrix|translate|scale|rotate|skewX|skewY)\s*\(([^)]*)\)""")
    private val URL = Regex("""url\(\s*['"]?#([^'")\s]+)['"]?\s*\)""")

    /** Wandelt [svg] um; `null`, wenn es kein `<svg>`-Element gibt. */
    fun convert(svg: String): VectorImage? {
        val root = SvgXml.parse(svg)?.takeIf { it.tag.substringAfter(':') == "svg" } ?: return null
        val box = SvgNumbers.list(root["viewBox"].orEmpty()).takeIf { it.size == VIEWBOX_PARTS }
        val width = root["width"]?.let { SvgNumbers.length(it, box?.get(2) ?: DEFAULT_SIZE) } ?: box?.get(2) ?: DEFAULT_SIZE
        val height = root["height"]?.let { SvgNumbers.length(it, box?.get(VIEWBOX_PARTS - 1) ?: DEFAULT_SIZE) }
            ?: box?.get(VIEWBOX_PARTS - 1) ?: DEFAULT_SIZE
        val ctx = Context(root, box?.get(2) ?: width, box?.get(VIEWBOX_PARTS - 1) ?: height)
        val children = ctx.children(root, SvgPaintStyle.resolve(root, SvgPaintStyle(), ctx.css))
        // viewBox mit Ursprung ≠ 0: als Verschiebung der Wurzelgruppe.
        val group = VectorGroup(children, translateX = -(box?.get(0) ?: 0f), translateY = -(box?.get(1) ?: 0f))
        return VectorImage(width, height, ctx.viewportWidth, ctx.viewportHeight, group, ctx.warnings.distinct())
    }

    private class Context(root: SvgNode, val viewportWidth: Float, val viewportHeight: Float) {
        val css = SvgCss.from(root)
        val ids: Map<String, SvgNode> = SvgXml.flatten(root).mapNotNull { n -> n["id"]?.let { it to n } }.toMap()
        val warnings = mutableListOf<String>()
        private var useDepth = 0

        fun children(node: SvgNode, style: SvgPaintStyle): List<VectorItem> = node.children.flatMap { item(it, style) }

        fun item(node: SvgNode, parent: SvgPaintStyle): List<VectorItem> {
            val tag = node.tag.substringAfter(':')
            val style = SvgPaintStyle.resolve(node, parent, css)
            UNSUPPORTED[tag]?.let { warnings += "$it werden nicht übernommen" }
            if (!style.visible || tag in SKIPPED || tag in UNSUPPORTED) return emptyList()
            if (node["mask"] != null || node["filter"] != null) warnings += "Masken und Filter werden ignoriert"
            val inner: List<VectorItem> = when (tag) {
                "g", "a", "svg", "symbol" -> children(node, style)
                "use" -> use(node, style)
                else -> SvgShapes.pathData(node, tag, viewportWidth, viewportHeight)?.let { listOf(path(it, style)) }.orEmpty()
            }
            return wrap(node, inner)
        }

        private fun use(node: SvgNode, style: SvgPaintStyle): List<VectorItem> {
            val ref = (node["href"] ?: node["xlink:href"])?.removePrefix("#")?.let(ids::get) ?: return emptyList()
            if (useDepth > MAX_USE_DEPTH) return emptyList()
            useDepth++
            val items = if (ref.tag == "symbol") children(ref, SvgPaintStyle.resolve(ref, style, css)) else item(ref, style)
            useDepth--
            val x = node["x"]?.let(SvgNumbers::length) ?: 0f
            val y = node["y"]?.let(SvgNumbers::length) ?: 0f
            return if (x == 0f && y == 0f) items else listOf(VectorGroup(items, translateX = x, translateY = y))
        }

        private fun wrap(node: SvgNode, inner: List<VectorItem>): List<VectorItem> {
            if (inner.isEmpty()) return inner
            var items = inner
            clip(node)?.let { items = listOf(VectorGroup(items, clipPath = it)) }
            // Liste „A B“: B wirkt zuerst → B innen, A außen.
            transforms(node["transform"].orEmpty()).asReversed().forEach { t -> items = listOf(t.copy(children = items)) }
            return items
        }

        private fun clip(node: SvgNode): String? {
            val id = node["clip-path"]?.let { URL.find(it)?.groupValues?.get(1) } ?: return null
            val clip = ids[id] ?: return null
            val parts = clip.children.mapNotNull { SvgShapes.pathData(it, it.tag.substringAfter(':'), viewportWidth, viewportHeight) }
            return parts.joinToString(" ").takeIf { it.isNotBlank() }
        }

        private fun path(d: String, style: SvgPaintStyle): VectorPath = VectorPath(
            d = d,
            fill = paint(style.fill, d),
            fillAlpha = style.fillOpacity * style.opacity,
            stroke = paint(style.stroke, d)?.takeIf { style.strokeWidth > 0f },
            strokeAlpha = style.strokeOpacity * style.opacity,
            strokeWidth = style.strokeWidth,
            evenOdd = style.fillRule == "evenodd",
            lineCap = style.lineCap,
            lineJoin = style.lineJoin,
            miterLimit = style.miterLimit,
        )

        private fun paint(value: String, d: String): VectorPaint? {
            val id = URL.find(value)?.groupValues?.get(1)
            if (id == null) return SvgColors.parse(value.substringBefore('!').trim())?.let { VectorPaint.Solid(it) }
            return ids[id]?.let { SvgGradients.paint(it, ids, d) { msg -> warnings += msg } }
        }

        fun transforms(text: String): List<VectorGroup> = TRANSFORM.findAll(text).mapNotNull { m ->
            val n = SvgNumbers.list(m.groupValues[2])
            when (m.groupValues[1]) {
                "translate" -> VectorGroup(emptyList(), translateX = n.getOrElse(0) { 0f }, translateY = n.getOrElse(1) { 0f })
                "scale" -> VectorGroup(emptyList(), scaleX = n.getOrElse(0) { 1f }, scaleY = n.getOrElse(1) { n.getOrElse(0) { 1f } })
                "rotate" -> VectorGroup(emptyList(), rotation = n.getOrElse(0) { 0f }, pivotX = n.getOrElse(1) { 0f }, pivotY = n.getOrElse(2) { 0f })
                "matrix" -> matrix(n)
                else -> null.also { warnings += "Schrägstellung (skewX/skewY) wird ignoriert" }
            }
        }.toList()

        private fun matrix(n: List<Float>): VectorGroup? {
            if (n.size < MATRIX_PARTS) return null
            val (a, b, c, d) = n
            val sx = sqrt(a * a + b * b)
            val det = a * d - b * c
            if (kotlin.math.abs(a * c + b * d) > SKEW_EPSILON * (sx * sx).coerceAtLeast(1f)) {
                warnings += "Matrix mit Schrägstellung wird nur angenähert"
            }
            val rotation = Math.toDegrees(atan2(b, a).toDouble()).toFloat()
            return VectorGroup(emptyList(), translateX = n[4], translateY = n[5], scaleX = sx, scaleY = if (sx == 0f) 0f else det / sx, rotation = rotation)
        }
    }

    private val SKIPPED = setOf("defs", "title", "desc", "metadata", "style", "clipPath", "linearGradient", "radialGradient", "script", "namedview")
    private const val VIEWBOX_PARTS = 4
    private const val MATRIX_PARTS = 6
    private const val DEFAULT_SIZE = 24f
    private const val MAX_USE_DEPTH = 8
    private const val SKEW_EPSILON = 0.001f
}
