package com.codeforge.feature.assetstudio.logic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import org.w3c.dom.Element
import org.w3c.dom.Node
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Liest ein Android-`<vector>`-Drawable in einen [ImageVector] (für Vorschau, Einfärben, PNG-Rendering).
 * Unterstützt `group`, `path`, Hex-Farben, Alpha, Striche, `fillType` und Verläufe (`<aapt:attr>` mit linearem, radialem
 * oder Sweep-`<gradient>`, auch mit `<item>`-Stopps). `@android:color/transparent` ist transparent; andere
 * `@color/…`-Referenzen werden als Schwarz gelesen.
 */
object VectorXmlReader {

    private const val NS = "http://schemas.android.com/apk/res/android"

    /** Liest Vektor-XML als [ImageVector]; `null` bei Fehler. */
    fun parse(xml: String): ImageVector? = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val root = factory.newDocumentBuilder().parse(xml.byteInputStream()).documentElement
        if (root.tagName != "vector") return null
        val vw = root.dim("viewportWidth") ?: return null
        val vh = root.dim("viewportHeight") ?: return null
        val builder = ImageVector.Builder(
            name = "imported",
            defaultWidth = (root.dim("width") ?: vw).dp,
            defaultHeight = (root.dim("height") ?: vh).dp,
            viewportWidth = vw,
            viewportHeight = vh,
        )
        readChildren(root, builder)
        builder.build()
    }.getOrNull()

    private fun readChildren(parent: Element, b: ImageVector.Builder) {
        var n: Node? = parent.firstChild
        while (n != null) {
            if (n is Element) when (n.tagName) {
                "group" -> {
                    b.addGroup(
                        rotate = n.dim("rotation") ?: 0f,
                        pivotX = n.dim("pivotX") ?: 0f,
                        pivotY = n.dim("pivotY") ?: 0f,
                        scaleX = n.dim("scaleX") ?: 1f,
                        scaleY = n.dim("scaleY") ?: 1f,
                        translationX = n.dim("translateX") ?: 0f,
                        translationY = n.dim("translateY") ?: 0f,
                    )
                    readChildren(n, b)
                    b.clearGroup()
                }
                "path" -> readPath(n, b)
            }
            n = n.nextSibling
        }
    }

    private fun readPath(e: Element, b: ImageVector.Builder) {
        val data = e.attr("pathData") ?: return
        val nodes = PathParser().parsePathString(data).toNodes()
        val fill = gradient(e, "fillColor") ?: e.attr("fillColor")?.let(::color)?.let { SolidColor(it) }
        val stroke = gradient(e, "strokeColor") ?: e.attr("strokeColor")?.let(::color)?.let { SolidColor(it) }
        b.addPath(
            pathData = nodes,
            pathFillType = if (e.attr("fillType") == "evenOdd") PathFillType.EvenOdd else PathFillType.NonZero,
            fill = fill,
            fillAlpha = e.dim("fillAlpha") ?: 1f,
            stroke = stroke,
            strokeAlpha = e.dim("strokeAlpha") ?: 1f,
            strokeLineWidth = e.dim("strokeWidth") ?: 0f,
            strokeLineCap = when (e.attr("strokeLineCap")) { "round" -> StrokeCap.Round; "square" -> StrokeCap.Square; else -> StrokeCap.Butt },
            strokeLineJoin = when (e.attr("strokeLineJoin")) { "round" -> StrokeJoin.Round; "bevel" -> StrokeJoin.Bevel; else -> StrokeJoin.Miter },
            strokeLineMiter = e.dim("strokeMiterLimit") ?: 4f,
        )
    }

    // Verlauf aus <aapt:attr name="android:[attr]"><gradient …/></aapt:attr>; null, wenn keiner vorhanden ist.
    private fun gradient(path: Element, attr: String): Brush? {
        val holder = path.childElements().firstOrNull { it.localName == "attr" && it.getAttribute("name").endsWith(attr) }
            ?: return null
        val g = holder.childElements().firstOrNull { it.localName == "gradient" } ?: return null
        val stops = gradientStops(g)
        if (stops.size < 2) return stops.firstOrNull()?.let { SolidColor(it.second) }
        val pairs = stops.toTypedArray()
        val cx = g.dim("centerX") ?: 0f
        val cy = g.dim("centerY") ?: 0f
        return when (g.attr("type")) {
            "radial" -> Brush.radialGradient(*pairs, center = Offset(cx, cy), radius = (g.dim("gradientRadius") ?: 1f).coerceAtLeast(0.01f))
            "sweep" -> Brush.sweepGradient(*pairs, center = Offset(cx, cy))
            else -> Brush.linearGradient(
                *pairs,
                start = Offset(g.dim("startX") ?: 0f, g.dim("startY") ?: 0f),
                end = Offset(g.dim("endX") ?: 0f, g.dim("endY") ?: 0f),
            )
        }
    }

    private fun gradientStops(g: Element): List<Pair<Float, Color>> {
        val items = g.childElements().filter { it.localName == "item" }
        if (items.isNotEmpty()) {
            return items.mapNotNull { item ->
                val c = item.attr("color") ?: return@mapNotNull null
                (item.dim("offset") ?: 0f).coerceIn(0f, 1f) to color(c)
            }.sortedBy { it.first }
        }
        val start = g.attr("startColor")?.let(::color)
        val center = g.attr("centerColor")?.let(::color)
        val end = g.attr("endColor")?.let(::color)
        return listOfNotNull(start?.let { 0f to it }, center?.let { 0.5f to it }, end?.let { 1f to it })
    }

    private fun Element.childElements(): List<Element> {
        val out = ArrayList<Element>()
        var n: Node? = firstChild
        while (n != null) {
            if (n is Element) out += n
            n = n.nextSibling
        }
        return out
    }

    private fun Element.attr(name: String): String? =
        getAttributeNS(NS, name).takeIf { it.isNotEmpty() } ?: getAttribute("android:$name").takeIf { it.isNotEmpty() }

    private fun Element.dim(name: String): Float? =
        attr(name)?.trim()?.removeSuffix("dp")?.removeSuffix("dip")?.removeSuffix("px")?.toFloatOrNull()

    private fun color(text: String): Color = when {
        text.trim() == "@android:color/transparent" -> Color.Transparent
        text.trim() == "@android:color/white" -> Color.White
        else -> AssetFilePlanner.parseColor(text.takeIf { it.startsWith("#") } ?: "#000000")?.let { Color(it) } ?: Color.Black
    }
}
