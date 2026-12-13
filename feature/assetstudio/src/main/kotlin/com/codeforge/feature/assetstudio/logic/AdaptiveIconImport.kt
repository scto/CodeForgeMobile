package com.codeforge.feature.assetstudio.logic

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Liest ein vorhandenes `<adaptive-icon>` (z. B. `mipmap-anydpi-v26/ic_launcher.xml`) und löst seine Ebenen im
 * `res`-Ordner des Projekts auf: `@color/…` aus den values-Ordnern, `@drawable/…` bzw. `@mipmap/…` als Vektor-XML oder
 * Bild. `<inset>`-Hüllen (wie sie das Asset Studio selbst schreibt) werden bis zum eigentlichen Motiv verfolgt; der
 * Inset-Anteil wird als Skalierung übernommen. Reine Logik ohne Android-Abhängigkeit.
 */
object AdaptiveIconImport {

    private const val DRAWABLE = "drawable"
    private const val COLOR = "color"
    private const val NS = "http://schemas.android.com/apk/res/android"
    private val RASTER = listOf("png", "webp", "jpg", "jpeg")
    private const val MAX_DEPTH = 4

    /** Eine aufgelöste Ebene. */
    sealed interface Layer {
        /** Volltonfarbe (ARGB). */
        data class Solid(val argb: Int) : Layer

        /** Vektor-XML; [scale] < 1, wenn eine `<inset>`-Hülle den Rand verkleinert. */
        data class VectorXml(val xml: String, val file: File, val scale: Float = 1f) : Layer

        /** Bilddatei (PNG/WebP/JPEG). */
        data class Raster(val file: File, val scale: Float = 1f) : Layer
    }

    /** Ergebnis: Vorder-, Hintergrund und optional die monochrome Ebene (Android 13 Themed Icons). */
    data class Result(val foreground: Layer?, val background: Layer?, val monochrome: Layer?)

    /** Verweise eines `<adaptive-icon>`-Dokuments (`@drawable/x`, `@color/y`, `#RRGGBB`). */
    data class Refs(val foreground: String?, val background: String?, val monochrome: String?)

    /** Liest die Verweise; `null`, wenn die Wurzel kein `<adaptive-icon>` ist. */
    fun parseRefs(xml: String): Refs? {
        val root = parse(xml) ?: return null
        if (root.tagName != "adaptive-icon") return null
        fun ref(tag: String): String? {
            val el = root.getElementsByTagName(tag).item(0) as? Element ?: return null
            return el.getAttributeNS(NS, DRAWABLE).takeIf { it.isNotBlank() }
                ?: (el.getElementsByTagName("*").item(0) as? Element)?.let { "inline:${it.tagName}" }
        }
        return Refs(ref("foreground"), ref("background"), ref("monochrome"))
    }

    /** Liest [xml] und löst alle Ebenen in [resDir] auf. */
    fun resolve(xml: String, resDir: File): Result? {
        val refs = parseRefs(xml) ?: return null
        return Result(
            foreground = refs.foreground?.let { resolveRef(it, resDir, 0) },
            background = refs.background?.let { resolveRef(it, resDir, 0) },
            monochrome = refs.monochrome?.let { resolveRef(it, resDir, 0) },
        )
    }

    /** Löst einen Verweis auf; `null`, wenn er nicht gefunden wird. */
    fun resolveRef(ref: String, resDir: File, depth: Int): Layer? {
        val trimmed = ref.trim()
        val m = Regex("^@(?:\\+)?(drawable|mipmap|color)/([A-Za-z0-9_]+)$").find(trimmed)
        return when {
            depth > MAX_DEPTH -> null
            trimmed.startsWith("#") -> AssetFilePlanner.parseColor(trimmed)?.let { Layer.Solid(it) }
            m == null -> null
            m.groupValues[1] == COLOR -> findColor(resDir, m.groupValues[2])?.let { Layer.Solid(it) }
            else -> findResourceFile(resDir, m.groupValues[1], m.groupValues[2])?.let { resolveFile(it, resDir, depth) }
        }
    }

    private fun resolveFile(file: File, resDir: File, depth: Int): Layer? {
        if (file.extension.lowercase() in RASTER) return Layer.Raster(file)
        val text = file.readText()
        return when (parse(text)?.tagName) {
            "vector" -> Layer.VectorXml(text, file)
            "inset" -> parse(text)?.let { resolveInset(it, resDir, depth) }
            COLOR -> parse(text)?.getAttributeNS(NS, COLOR)?.let { c -> resolveRef(c, resDir, depth + 1) }
            "shape" -> parse(text)?.let { shapeColor(it, resDir, depth) }
            else -> null
        }
    }

    private fun resolveInset(root: Element, resDir: File, depth: Int): Layer? {
        val inner = resolveRef(root.getAttributeNS(NS, DRAWABLE), resDir, depth + 1) ?: return null
        val insetPct = listOf("insetLeft", "insetTop", "insetRight", "insetBottom", "inset")
            .mapNotNull { root.getAttributeNS(NS, it).removeSuffix("%").toFloatOrNull() }
            .maxOrNull()
            ?: 0f
        val scale = (1f - 2f * insetPct / 100f).coerceIn(0.1f, 1f)
        return when (inner) {
            is Layer.VectorXml -> inner.copy(scale = inner.scale * scale)
            is Layer.Raster -> inner.copy(scale = inner.scale * scale)
            is Layer.Solid -> inner
        }
    }

    // <shape><solid android:color="…"/></shape> als Hintergrund
    private fun shapeColor(root: Element, resDir: File, depth: Int): Layer? {
        val solid = root.getElementsByTagName("solid").item(0) as? Element ?: return null
        return resolveRef(solid.getAttributeNS(NS, COLOR), resDir, depth + 1)
    }

    /** Sucht `<type>[-qualifier]/<name>.<ext>`; bevorzugt Vektoren, dann die höchste Dichte. */
    fun findResourceFile(resDir: File, type: String, name: String): File? {
        val dirs = resDir.listFiles { f -> f.isDirectory && (f.name == type || f.name.startsWith("$type-")) }.orEmpty()
        val candidates = dirs.flatMap { d -> d.listFiles { f -> f.nameWithoutExtension == name }.orEmpty().toList() }
        return candidates.firstOrNull { it.extension == "xml" && it.parentFile?.name?.contains("night") != true }
            ?: candidates.maxByOrNull { densityRank(it.parentFile?.name.orEmpty()) }
    }

    private fun densityRank(dir: String): Int = listOf("ldpi", "mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
        .indexOfLast { dir.endsWith("-$it") || dir.contains("-$it-") } + 1

    /** Sucht `<color name="…">` in den values-Ordnern (ohne Nacht-Varianten) und löst Verweise auf andere Farben auf. */
    fun findColor(resDir: File, name: String, depth: Int = 0): Int? {
        if (depth > MAX_DEPTH) return null
        val files = resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") && !f.name.contains("night") }
            .orEmpty()
            .sortedBy { it.name.length }
            .flatMap { it.listFiles { f -> f.extension == "xml" }.orEmpty().toList() }
        for (f in files) {
            val root = runCatching { parse(f.readText()) }.getOrNull() ?: continue
            val nodes = root.getElementsByTagName(COLOR)
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as Element
                if (el.getAttribute("name") != name) continue
                val value = el.textContent.trim()
                return AssetFilePlanner.parseColor(value)
                    ?: Regex("^@color/([A-Za-z0-9_]+)$").find(value)?.let { findColor(resDir, it.groupValues[1], depth + 1) }
            }
        }
        return null
    }

    private fun parse(xml: String): Element? = runCatching {
        DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(xml.byteInputStream())
            .documentElement
    }.getOrNull()
}
