package com.codeforge.feature.assetstudio.logic

import java.io.File

/**
 * Löst einen gemeinsam ausgewählten Satz von Launcher-Dateien auf: `ic_launcher.xml` (`<adaptive-icon>`),
 * `ic_launcher_background.xml`, `ic_launcher_foreground.xml`, optional `ic_launcher_monochrome.xml` und `colors.xml`.
 * SVG-Dateien werden vorher in Vektor-XML umgewandelt.
 *
 * Verweise des `<adaptive-icon>` (`@drawable/…`, `@mipmap/…`, `@color/…`) werden zuerst in den ausgewählten Dateien
 * gesucht, dann im `res`-Ordner des Projekts ([resDir]). Ohne `<adaptive-icon>` werden die Ebenen am Dateinamen erkannt
 * (`…background`, `…foreground`, `…monochrome`). Reine Logik ohne Android-Abhängigkeit.
 */
object AdaptiveSetImport {

    /** Eine ausgewählte Datei. */
    data class Picked(val fileName: String, val text: String)

    /** Ergebnis: Name des Symbols, Ebenen und nicht gefundene Verweise. */
    data class Result(val iconName: String, val layers: AdaptiveIconImport.Result, val missing: List<String>)

    private const val PERCENT = 100f
    private const val MIN_SCALE = 0.1f
    private const val MAX_DEPTH = 4
    private const val ADAPTIVE = "adaptive-icon"
    private const val VECTOR = "vector"
    private const val COLOR = "color"
    private val PREFIX = Regex("^[0-9a-fA-F]{6,}[-_]")
    private val REF = Regex("""^@(?:\+)?(drawable|mipmap|color)/([A-Za-z0-9_]+)$""")
    private val NON_RES = Regex("[^a-z0-9_]")
    private val SOLID = Regex("""<solid[^>]*android:color="([^"]+)"""")
    private val ROOT_TAG = Regex("""<([A-Za-z][\w:-]*)""")
    private val COLOR_ENTRY = Regex("""<color\s+name="([^"]+)"\s*>\s*([^<\s]+)\s*</color>""")

    /** Ressourcenname einer Datei ohne Endung und ohne vorangestellte Upload-Kennung (`e8702a49-ic_launcher` → `ic_launcher`). */
    fun resourceName(fileName: String): String =
        fileName.substringAfterLast('/').substringBeforeLast('.').replace(PREFIX, "").lowercase().replace(NON_RES, "_")

    /** Löst [files] auf; `null`, wenn keine Vordergrund-Ebene gefunden wird. */
    fun resolve(files: List<Picked>, resDir: File?): Result? {
        val docs = files.map { p ->
            val text = if (SvgToVector.isSvg(p.text)) SvgToVector.convert(p.text)?.xml ?: p.text else p.text
            Doc(resourceName(p.fileName), p.fileName, text, rootTag(text))
        }
        val colors = docs.filter { it.root == "resources" }.flatMap { colorsOf(it.text) }.toMap()
        val adaptive = docs.filter { it.root == ADAPTIVE }.minByOrNull { if (it.name.endsWith("_round")) 1 else 0 }
        val missing = ArrayList<String>()
        val ctx = Ctx(docs, colors, resDir, missing)
        val layers = if (adaptive != null) fromAdaptive(adaptive, ctx) else byFileName(docs, ctx)
        val name = adaptive?.name?.removeSuffix("_round")
            ?: docs.firstOrNull { it.name.contains("foreground") }?.name?.substringBefore("_foreground")
            ?: "ic_launcher"
        return layers?.takeIf { it.foreground != null }?.let { Result(name, it, missing.distinct()) }
    }

    private fun fromAdaptive(adaptive: Doc, ctx: Ctx): AdaptiveIconImport.Result? =
        AdaptiveIconImport.parseRefs(adaptive.text)?.let { refs ->
            AdaptiveIconImport.Result(
                foreground = refs.foreground?.let { ctx.ref(it, 0) },
                background = refs.background?.let { ctx.ref(it, 0) },
                monochrome = refs.monochrome?.let { ctx.ref(it, 0) },
            )
        }

    private fun byFileName(docs: List<Doc>, ctx: Ctx): AdaptiveIconImport.Result {
        fun byName(vararg keys: String) =
            docs.firstOrNull { d -> d.root == VECTOR && keys.any { d.name.contains(it) } }?.let { ctx.layerOf(it, 0) }
        return AdaptiveIconImport.Result(
            foreground = byName("foreground", "_fg") ?: docs.singleOrNull { it.root == VECTOR }?.let { ctx.layerOf(it, 0) },
            background = byName("background", "_bg"),
            monochrome = byName("monochrome", "_mono"),
        )
    }

    private class Doc(val name: String, val fileName: String, val text: String, val root: String?)

    private class Ctx(val docs: List<Doc>, val colors: Map<String, Int>, val resDir: File?, val missing: MutableList<String>) {

        fun ref(ref: String, depth: Int): AdaptiveIconImport.Layer? {
            val r = ref.trim()
            if (r.startsWith("#")) return AssetFilePlanner.parseColor(r)?.let { AdaptiveIconImport.Layer.Solid(it) }
            val m = REF.find(r)
            val found = when {
                depth > MAX_DEPTH || m == null -> null
                m.groupValues[1] == COLOR -> (colors[m.groupValues[2]] ?: resDir?.let { AdaptiveIconImport.findColor(it, m.groupValues[2]) })
                    ?.let { AdaptiveIconImport.Layer.Solid(it) }
                else -> docs.firstOrNull { it.name == m.groupValues[2] && it.root != ADAPTIVE }?.let { layerOf(it, depth) }
                    ?: resDir?.let { AdaptiveIconImport.resolveRef(r, it, depth) }
            }
            if (found == null && !r.startsWith("inline:")) missing += r
            return found
        }

        fun layerOf(doc: Doc, depth: Int): AdaptiveIconImport.Layer? = when (doc.root) {
            VECTOR -> AdaptiveIconImport.Layer.VectorXml(doc.text, File(doc.fileName))
            "inset" -> inset(doc, depth)
            COLOR -> attr(doc.text, COLOR)?.let { ref(it, depth + 1) }
            "shape" -> SOLID.find(doc.text)?.groupValues?.get(1)?.let { ref(it, depth + 1) }
            else -> null
        }

        private fun inset(doc: Doc, depth: Int): AdaptiveIconImport.Layer? {
            val inner = attr(doc.text, "drawable")?.let { ref(it, depth + 1) } ?: return null
            val pct = listOf("insetLeft", "insetTop", "insetRight", "insetBottom", "inset")
                .mapNotNull { attr(doc.text, it)?.removeSuffix("%")?.toFloatOrNull() }
                .maxOrNull()
                ?: 0f
            val scale = (1f - 2f * pct / PERCENT).coerceIn(MIN_SCALE, 1f)
            return when (inner) {
                is AdaptiveIconImport.Layer.VectorXml -> inner.copy(scale = inner.scale * scale)
                is AdaptiveIconImport.Layer.Raster -> inner.copy(scale = inner.scale * scale)
                is AdaptiveIconImport.Layer.Solid -> inner
            }
        }
    }

    private fun attr(xml: String, name: String): String? = Regex("""android:$name="([^"]*)"""").find(xml)?.groupValues?.get(1)

    private fun rootTag(text: String): String? =
        ROOT_TAG.findAll(text).map { it.groupValues[1] }.firstOrNull { !it.startsWith("?") && !it.startsWith("!") }

    private fun colorsOf(xml: String): List<Pair<String, Int>> =
        COLOR_ENTRY.findAll(xml)
            .mapNotNull { m -> AssetFilePlanner.parseColor(m.groupValues[2])?.let { m.groupValues[1] to it } }
            .toList()

}
