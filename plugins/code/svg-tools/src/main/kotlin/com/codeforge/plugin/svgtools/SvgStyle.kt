/**
 * Modul: :plugins:code:svg-tools
 *
 * Wirksame Darstellungs-Eigenschaften eines SVG-Elements: Präsentationsattribute < einfache CSS-Regeln aus `<style>`
 * (`.klasse`, `#id`, `tag`) < `style="…"`; vererbbare Eigenschaften kommen vom Elternelement.
 */
package com.codeforge.plugin.svgtools

/** Einfache CSS-Regeln aus allen `<style>`-Elementen. */
class SvgCss(rules: List<Pair<String, Map<String, String>>>) {
    private val rules = rules

    /** Deklarationen, die auf [node] passen (spätere Regeln gewinnen). */
    fun declarationsFor(node: SvgNode): Map<String, String> {
        val classes = node["class"].orEmpty().split(' ').filter { it.isNotBlank() }.toSet()
        val id = node["id"]
        val out = linkedMapOf<String, String>()
        rules.forEach { (selector, decls) ->
            val hit = when {
                selector.startsWith(".") -> selector.drop(1) in classes
                selector.startsWith("#") -> selector.drop(1) == id
                else -> selector == node.tag
            }
            if (hit) out.putAll(decls)
        }
        return out
    }

    companion object {
        private val RULE = Regex("""([^{}]+)\{([^}]*)\}""")
        private val COMMENT = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)

        /** Liest die `<style>`-Elemente unter [root]. */
        fun from(root: SvgNode): SvgCss {
            val css = SvgXml.flatten(root).filter { it.tag == "style" }.joinToString("\n") { it.text.toString() }
            val rules = RULE.findAll(css.replace(COMMENT, "")).flatMap { m ->
                val decls = declarations(m.groupValues[2])
                m.groupValues[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { it to decls }
            }.toList()
            return SvgCss(rules)
        }

        /** `a:b; c:d` als Map. */
        fun declarations(text: String): Map<String, String> = text.split(';').mapNotNull { part ->
            val idx = part.indexOf(':')
            if (idx <= 0) null else part.substring(0, idx).trim().lowercase() to part.substring(idx + 1).trim()
        }.toMap()
    }
}

/** Eigenschaften, die an Kinder weitergegeben werden, und die nicht vererbte Deckkraft. */
data class SvgPaintStyle(
    val fill: String = "black",
    val fillOpacity: Float = 1f,
    val stroke: String = "none",
    val strokeOpacity: Float = 1f,
    val strokeWidth: Float = 1f,
    val fillRule: String = "nonzero",
    val lineCap: String = "butt",
    val lineJoin: String = "miter",
    val miterLimit: Float = 4f,
    val visible: Boolean = true,
    /** Produkt der `opacity` aller Vorfahren und des Elements selbst. */
    val opacity: Float = 1f,
) {
    companion object {
        private val INHERITED = setOf(
            "fill", "fill-opacity", "stroke", "stroke-opacity", "stroke-width", "fill-rule", "stroke-linecap",
            "stroke-linejoin", "stroke-miterlimit", "visibility", "display", "opacity", "clip-rule",
        )

        /** Wirksamer Stil von [node] unter [parent]. */
        fun resolve(node: SvgNode, parent: SvgPaintStyle, css: SvgCss): SvgPaintStyle {
            val props = linkedMapOf<String, String>()
            node.attrs.filter { it.name in INHERITED }.forEach { props[it.name] = it.value.trim() }
            props.putAll(css.declarationsFor(node))
            node["style"]?.let { props.putAll(SvgCss.declarations(it)) }
            fun num(key: String, fallback: Float) = props[key]?.let(SvgNumbers::length) ?: fallback
            return parent.copy(
                fill = props["fill"] ?: parent.fill,
                fillOpacity = num("fill-opacity", parent.fillOpacity),
                stroke = props["stroke"] ?: parent.stroke,
                strokeOpacity = num("stroke-opacity", parent.strokeOpacity),
                strokeWidth = num("stroke-width", parent.strokeWidth),
                fillRule = props["fill-rule"] ?: parent.fillRule,
                lineCap = props["stroke-linecap"] ?: parent.lineCap,
                lineJoin = props["stroke-linejoin"] ?: parent.lineJoin,
                miterLimit = num("stroke-miterlimit", parent.miterLimit),
                visible = parent.visible && props["display"] != "none" && props["visibility"].let { it != "hidden" && it != "collapse" },
                opacity = parent.opacity * num("opacity", 1f).coerceIn(0f, 1f),
            )
        }
    }
}

/** Zahlen und Längen in SVG. */
object SvgNumbers {
    private val NUMBER = Regex("""[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""")
    private val LENGTH = Regex("""^\s*([-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?)\s*(px|pt|pc|mm|cm|in|em|%)?\s*$""")

    /** Alle Zahlen in [text] (Listen mit Komma/Leerzeichen, auch `1-2` oder `.5.5`). */
    fun list(text: String): List<Float> = NUMBER.findAll(text).mapNotNull { it.value.toFloatOrNull() }.toList()

    /** Länge in px; Prozent bezogen auf [percentOf]; `null` bei unlesbaren Werten. */
    fun length(text: String, percentOf: Float = 1f): Float? {
        val m = LENGTH.find(text) ?: return null
        val value = m.groupValues[1].toFloatOrNull() ?: return null
        return value * when (m.groupValues[2]) {
            "pt" -> PT
            "pc" -> PC
            "mm" -> MM
            "cm" -> CM
            "in" -> IN
            "em" -> EM
            "%" -> percentOf / PERCENT
            else -> 1f
        }
    }

    /** Kurze Zahl ohne überflüssige Nullen (höchstens 3 Nachkommastellen). */
    fun fmt(value: Float): String {
        val rounded = Math.round(value * ROUND) / ROUND
        val text = if (rounded == rounded.toLong().toFloat()) rounded.toLong().toString() else rounded.toString()
        return if (text == "-0") "0" else text
    }

    private const val PT = 1.3333334f
    private const val PC = 16f
    private const val MM = 3.7795277f
    private const val CM = 37.795277f
    private const val IN = 96f
    private const val EM = 16f
    private const val PERCENT = 100f
    private const val ROUND = 1000f
}
