/**
 * Modul: :code-plugins:svg-tools
 *
 * Schreibt ein [VectorImage] als Android Vector Drawable (XML) oder als Compose-`ImageVector` (Kotlin) sowie
 * Hilfen für Namen, Größen und Data-URIs.
 */
package com.codeforge.plugin.svgtools

import com.codeforge.plugin.svgtools.SvgNumbers.fmt
import java.util.Base64

object SvgExport {
    private const val INDENT = "    "

    /** Vector Drawable; [sizeDp] ersetzt die Breite (Höhe im Seitenverhältnis), `null` = Originalgröße. */
    fun vectorDrawable(image: VectorImage, sizeDp: Float? = null): String {
        val (w, h) = size(image, sizeDp)
        val out = StringBuilder()
        out.append("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"")
        if (usesGradient(image.root)) out.append("\n").append(INDENT).append("xmlns:aapt=\"http://schemas.android.com/aapt\"")
        out.append("\n${INDENT}android:width=\"${fmt(w)}dp\"\n${INDENT}android:height=\"${fmt(h)}dp\"")
        out.append("\n${INDENT}android:viewportWidth=\"${fmt(image.viewportWidth)}\"\n${INDENT}android:viewportHeight=\"${fmt(image.viewportHeight)}\">\n")
        items(image.root).forEach { xmlItem(out, it, 1) }
        out.append("</vector>\n")
        return out.toString()
    }

    /** Kotlin-Datei mit `val <name>: ImageVector`; [pkg] leer = ohne `package`. */
    fun imageVector(image: VectorImage, name: String, pkg: String = "", sizeDp: Float? = null): String {
        val (w, h) = size(image, sizeDp)
        val body = StringBuilder()
        items(image.root).forEach { ktItem(body, it, 2) }
        val header = if (pkg.isBlank()) "" else "package $pkg\n\n"
        return header + KT_IMPORTS + "\n" +
            "val $name: ImageVector by lazy {\n" +
            "${INDENT}ImageVector.Builder(\n" +
            "${INDENT}${INDENT}name = \"$name\",\n" +
            "${INDENT}${INDENT}defaultWidth = ${fmt(w)}.dp,\n${INDENT}${INDENT}defaultHeight = ${fmt(h)}.dp,\n" +
            "${INDENT}${INDENT}viewportWidth = ${fmt(image.viewportWidth)}f,\n${INDENT}${INDENT}viewportHeight = ${fmt(image.viewportHeight)}f,\n" +
            "$INDENT).apply {\n" + body + "$INDENT}.build()\n}\n"
    }

    /** Ressourcen-Name: `ic_mein_logo` aus `Mein Logo.svg`. */
    fun resourceName(fileName: String): String {
        val base = fileName.substringBeforeLast('.').lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_')
        val name = base.ifEmpty { "vector" }
        return if (name.first().isDigit() || !name.startsWith("ic_")) "ic_$name" else name
    }

    /** Kotlin-Name: `MeinLogo` aus `mein-logo.svg`. */
    fun kotlinName(fileName: String): String {
        val parts = fileName.substringBeforeLast('.').split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }
        val name = parts.joinToString("") { p -> p.replaceFirstChar { it.uppercaseChar() } }.ifEmpty { "Vector" }
        return if (name.first().isDigit()) "Ic$name" else name
    }

    /** `data:image/svg+xml;base64,…` für HTML/CSS. */
    fun dataUri(svg: String): String = "data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg.toByteArray(Charsets.UTF_8))

    private fun size(image: VectorImage, sizeDp: Float?): Pair<Float, Float> {
        if (sizeDp == null || sizeDp <= 0f || image.width <= 0f) return image.width to image.height
        return sizeDp to sizeDp * image.height / image.width
    }

    // Wurzelgruppe ohne Wirkung wird weggelassen.
    private fun items(root: VectorGroup): List<VectorItem> = if (root.isPlain) root.children else listOf(root)

    private fun usesGradient(item: VectorItem): Boolean = when (item) {
        is VectorGroup -> item.children.any(::usesGradient)
        is VectorPath -> item.fill.isGradient() || item.stroke.isGradient()
    }

    private fun VectorPaint?.isGradient() = this is VectorPaint.Linear || this is VectorPaint.Radial

    private fun xmlItem(out: StringBuilder, item: VectorItem, depth: Int) {
        val pad = INDENT.repeat(depth)
        when (item) {
            is VectorGroup -> {
                out.append(pad).append("<group").append(groupAttrs(item)).append(">\n")
                item.clipPath?.let { out.append(pad).append(INDENT).append("<clip-path android:pathData=\"").append(it).append("\" />\n") }
                item.children.forEach { xmlItem(out, it, depth + 1) }
                out.append(pad).append("</group>\n")
            }
            is VectorPath -> VectorXml.path(out, item, pad)
        }
    }

    private fun groupAttrs(g: VectorGroup): String = buildString {
        if (g.translateX != 0f) append(" android:translateX=\"${fmt(g.translateX)}\"")
        if (g.translateY != 0f) append(" android:translateY=\"${fmt(g.translateY)}\"")
        if (g.scaleX != 1f) append(" android:scaleX=\"${fmt(g.scaleX)}\"")
        if (g.scaleY != 1f) append(" android:scaleY=\"${fmt(g.scaleY)}\"")
        if (g.rotation != 0f) append(" android:rotation=\"${fmt(g.rotation)}\"")
        if (g.pivotX != 0f) append(" android:pivotX=\"${fmt(g.pivotX)}\"")
        if (g.pivotY != 0f) append(" android:pivotY=\"${fmt(g.pivotY)}\"")
    }

    private fun ktItem(out: StringBuilder, item: VectorItem, depth: Int) {
        val pad = INDENT.repeat(depth)
        when (item) {
            is VectorGroup -> {
                val args = buildList {
                    if (item.rotation != 0f) add("rotate = ${fmt(item.rotation)}f")
                    if (item.pivotX != 0f) add("pivotX = ${fmt(item.pivotX)}f")
                    if (item.pivotY != 0f) add("pivotY = ${fmt(item.pivotY)}f")
                    if (item.scaleX != 1f) add("scaleX = ${fmt(item.scaleX)}f")
                    if (item.scaleY != 1f) add("scaleY = ${fmt(item.scaleY)}f")
                    if (item.translateX != 0f) add("translationX = ${fmt(item.translateX)}f")
                    if (item.translateY != 0f) add("translationY = ${fmt(item.translateY)}f")
                    item.clipPath?.let { add("clipPathData = addPathNodes(\"$it\")") }
                }
                out.append(pad).append("group(").append(args.joinToString(", ")).append(") {\n")
                item.children.forEach { ktItem(out, it, depth + 1) }
                out.append(pad).append("}\n")
            }
            is VectorPath -> VectorKotlin.path(out, item, pad)
        }
    }

    private val KT_IMPORTS = """
        import androidx.compose.ui.geometry.Offset
        import androidx.compose.ui.graphics.Brush
        import androidx.compose.ui.graphics.Color
        import androidx.compose.ui.graphics.PathFillType
        import androidx.compose.ui.graphics.SolidColor
        import androidx.compose.ui.graphics.StrokeCap
        import androidx.compose.ui.graphics.StrokeJoin
        import androidx.compose.ui.graphics.vector.ImageVector
        import androidx.compose.ui.graphics.vector.addPathNodes
        import androidx.compose.ui.graphics.vector.group
        import androidx.compose.ui.unit.dp
    """.trimIndent() + "\n"
}

/** Pfade als Vector-Drawable-XML. */
private object VectorXml {
    private const val INDENT = "    "

    fun path(out: StringBuilder, p: VectorPath, pad: String) {
        val attrs = mutableListOf("android:pathData=\"${p.d}\"")
        (p.fill as? VectorPaint.Solid)?.let { attrs += "android:fillColor=\"${SvgColors.toAndroid(it.argb)}\"" }
        if (p.fill != null && p.fillAlpha < 1f) attrs += "android:fillAlpha=\"${fmt(p.fillAlpha)}\""
        if (p.evenOdd) attrs += "android:fillType=\"evenOdd\""
        if (p.stroke != null) {
            (p.stroke as? VectorPaint.Solid)?.let { attrs += "android:strokeColor=\"${SvgColors.toAndroid(it.argb)}\"" }
            attrs += "android:strokeWidth=\"${fmt(p.strokeWidth)}\""
            if (p.strokeAlpha < 1f) attrs += "android:strokeAlpha=\"${fmt(p.strokeAlpha)}\""
            if (p.lineCap != "butt") attrs += "android:strokeLineCap=\"${p.lineCap}\""
            if (p.lineJoin != "miter") attrs += "android:strokeLineJoin=\"${p.lineJoin}\""
            if (p.miterLimit != DEFAULT_MITER) attrs += "android:strokeMiterLimit=\"${fmt(p.miterLimit)}\""
        }
        val gradients = listOfNotNull(
            p.fill?.takeIf { it !is VectorPaint.Solid }?.let { "android:fillColor" to it },
            p.stroke?.takeIf { it !is VectorPaint.Solid }?.let { "android:strokeColor" to it },
        )
        out.append(pad).append("<path\n")
        attrs.forEachIndexed { i, a -> out.append(pad).append(INDENT).append(a).append(if (i == attrs.lastIndex && gradients.isEmpty()) " />\n" else "\n") }
        if (gradients.isEmpty()) return
        out.append(pad).append(INDENT).append(">\n")
        gradients.forEach { (name, paint) -> gradient(out, name, paint, pad + INDENT) }
        out.append(pad).append("</path>\n")
    }

    private fun gradient(out: StringBuilder, name: String, paint: VectorPaint, pad: String) {
        val (head, stops) = when (paint) {
            is VectorPaint.Linear -> "android:type=\"linear\" android:startX=\"${fmt(paint.x1)}\" android:startY=\"${fmt(paint.y1)}\" " +
                "android:endX=\"${fmt(paint.x2)}\" android:endY=\"${fmt(paint.y2)}\"" to paint.stops
            is VectorPaint.Radial -> "android:type=\"radial\" android:centerX=\"${fmt(paint.cx)}\" android:centerY=\"${fmt(paint.cy)}\" " +
                "android:gradientRadius=\"${fmt(paint.r)}\"" to paint.stops
            is VectorPaint.Solid -> return
        }
        out.append(pad).append("<aapt:attr name=\"").append(name).append("\">\n")
        out.append(pad).append(INDENT).append("<gradient ").append(head).append(">\n")
        stops.forEach { s ->
            out.append(pad).append(INDENT).append(INDENT)
                .append("<item android:offset=\"${fmt(s.offset)}\" android:color=\"${SvgColors.toAndroid(s.argb)}\" />\n")
        }
        out.append(pad).append(INDENT).append("</gradient>\n").append(pad).append("</aapt:attr>\n")
    }

    private const val DEFAULT_MITER = 4f
}

/** Pfade als Compose-Builder-Aufrufe. */
private object VectorKotlin {
    fun path(out: StringBuilder, p: VectorPath, pad: String) {
        val args = mutableListOf("pathData = addPathNodes(\"${p.d}\")")
        p.fill?.let { args += "fill = ${brush(it)}" }
        if (p.fill != null && p.fillAlpha < 1f) args += "fillAlpha = ${fmt(p.fillAlpha)}f"
        if (p.evenOdd) args += "pathFillType = PathFillType.EvenOdd"
        p.stroke?.let {
            args += "stroke = ${brush(it)}"
            args += "strokeLineWidth = ${fmt(p.strokeWidth)}f"
            if (p.strokeAlpha < 1f) args += "strokeAlpha = ${fmt(p.strokeAlpha)}f"
            args += "strokeLineCap = StrokeCap.${p.lineCap.replaceFirstChar { c -> c.uppercaseChar() }.let { c -> if (c == "Butt" || c == "Round" || c == "Square") c else "Butt" }}"
            args += "strokeLineJoin = StrokeJoin.${p.lineJoin.replaceFirstChar { c -> c.uppercaseChar() }.let { j -> if (j == "Round" || j == "Bevel") j else "Miter" }}"
            args += "strokeLineMiter = ${fmt(p.miterLimit)}f"
        }
        out.append(pad).append("addPath(\n")
        args.forEach { out.append(pad).append("    ").append(it).append(",\n") }
        out.append(pad).append(")\n")
    }

    private fun color(argb: Int) = "Color(0x%08X)".format(argb)

    private fun stops(stops: List<VectorStop>) = stops.joinToString(", ") { "${fmt(it.offset)}f to ${color(it.argb)}" }

    private fun brush(paint: VectorPaint): String = when (paint) {
        is VectorPaint.Solid -> "SolidColor(${color(paint.argb)})"
        is VectorPaint.Linear -> "Brush.linearGradient(${stops(paint.stops)}, start = Offset(${fmt(paint.x1)}f, ${fmt(paint.y1)}f), " +
            "end = Offset(${fmt(paint.x2)}f, ${fmt(paint.y2)}f))"
        is VectorPaint.Radial -> "Brush.radialGradient(${stops(paint.stops)}, center = Offset(${fmt(paint.cx)}f, ${fmt(paint.cy)}f), " +
            "radius = ${fmt(paint.r)}f)"
    }
}
