package com.codeforge.plugin.coveragegutters

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Abdeckung einer Zeile. */
enum class LineState { COVERED, PARTIAL, MISSED }

/** Abdeckung einer Quelldatei: Zeile (1-basiert) → Zustand. */
data class FileCoverage(val lines: Map<Int, LineState>) {
    val covered: Int get() = lines.values.count { it != LineState.MISSED }
    val total: Int get() = lines.size
    val percent: Int get() = if (total == 0) 0 else covered * PERCENT / total

    private companion object {
        const val PERCENT = 100
    }
}

/**
 * Gelesene Berichte: [byPackagePath] für JaCoCo/Kover (`com/x/A.kt`), [byAbsolutePath] für LCOV (Flutter, JS, Rust).
 */
data class CoverageData(
    val byPackagePath: Map<String, FileCoverage> = emptyMap(),
    val byAbsolutePath: Map<String, FileCoverage> = emptyMap(),
) {
    /** Abdeckung der Datei [path] mit Inhalt [text] (Paket aus der `package`-Zeile für Kotlin/Java). */
    fun forFile(path: String, text: String): FileCoverage? {
        byAbsolutePath[File(path).normalize().path]?.let { return it }
        val name = File(path).name
        val pkg = Regex("""^\s*package\s+([\w.]+)""", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)
        if (pkg != null) byPackagePath["${pkg.replace('.', '/')}/$name"]?.let { return it }
        // Ohne Paket: eindeutiger Dateiname
        return byPackagePath.filterKeys { it.substringAfterLast('/') == name }.values.singleOrNull()
    }

    val isEmpty: Boolean get() = byPackagePath.isEmpty() && byAbsolutePath.isEmpty()
}

/** Liest JaCoCo-/Kover-XML und LCOV. */
object Coverage {
    private const val MAX_DEPTH = 7
    private val SKIP = setOf(".git", ".gradle", "node_modules", ".idea", "src", "intermediates", "tmp", "generated", ".dart_tool")

    /** Berichtsdateien unter [root]: XML unter `build/reports/kover` bzw. `jacoco`, `lcov.info`. */
    fun find(root: File): List<File> {
        val out = ArrayList<File>()
        fun walk(dir: File, depth: Int, inCoverage: Boolean) {
            for (f in dir.listFiles().orEmpty()) {
                val n = f.name.lowercase()
                when {
                    f.isFile && n == "lcov.info" -> out += f
                    f.isFile && inCoverage && n.endsWith(".xml") -> out += f
                    f.isDirectory && depth < MAX_DEPTH && f.name !in SKIP ->
                        walk(f, depth + 1, inCoverage || n == "kover" || n == "jacoco" || n.startsWith("jacoco"))
                }
            }
        }
        walk(root, 0, false)
        return out
    }

    /** Alle Berichte unter [root] zusammengeführt (spätere überschreiben frühere nicht – erste gewinnt). */
    fun load(root: File): CoverageData {
        val pkg = LinkedHashMap<String, FileCoverage>()
        val abs = LinkedHashMap<String, FileCoverage>()
        find(root).sortedByDescending { it.lastModified() }.forEach { f ->
            runCatching {
                if (f.name.equals("lcov.info", true)) {
                    lcov(f.readText(), f.parentFile?.parentFile ?: root, root).forEach { (k, v) -> abs.putIfAbsent(k, v) }
                } else {
                    jacoco(f.readText()).forEach { (k, v) -> pkg.putIfAbsent(k, v) }
                }
            }
        }
        return CoverageData(pkg, abs)
    }

    private fun Element.children(tag: String): List<Element> {
        val list = getElementsByTagName(tag)
        return (0 until list.length).mapNotNull { list.item(it) as? Element }
    }

    /** JaCoCo-/Kover-XML: `package/sourcefile/line` mit mi/ci/mb/cb. */
    fun jacoco(xml: String): Map<String, FileCoverage> {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }.newDocumentBuilder().parse(xml.byteInputStream()).documentElement
        val out = HashMap<String, FileCoverage>()
        doc.children("package").forEach { p ->
            val pkg = p.getAttribute("name")
            p.children("sourcefile").forEach { sf ->
                val lines = sf.children("line").mapNotNull { l ->
                    val nr = l.getAttribute("nr").toIntOrNull() ?: return@mapNotNull null
                    val mi = l.getAttribute("mi").toIntOrNull() ?: 0
                    val ci = l.getAttribute("ci").toIntOrNull() ?: 0
                    val mb = l.getAttribute("mb").toIntOrNull() ?: 0
                    val state = when {
                        ci == 0 && mi > 0 -> LineState.MISSED
                        ci > 0 && (mi > 0 || mb > 0) -> LineState.PARTIAL
                        ci > 0 -> LineState.COVERED
                        else -> return@mapNotNull null
                    }
                    nr to state
                }.toMap()
                if (lines.isNotEmpty()) out["${if (pkg.isEmpty()) "" else "$pkg/"}${sf.getAttribute("name")}"] = FileCoverage(lines)
            }
        }
        return out
    }

    /** LCOV: `SF:`, `DA:zeile,treffer`, `BRDA:zeile,block,zweig,genommen`; relative Pfade gegen [base], sonst [root]. */
    fun lcov(text: String, base: File, root: File): Map<String, FileCoverage> {
        val out = HashMap<String, FileCoverage>()
        var file: String? = null
        val hits = HashMap<Int, Int>()
        val branchMissed = HashSet<Int>()
        fun flush() {
            val f = file ?: return
            val lines = hits.mapValues { (line, h) ->
                when {
                    h == 0 -> LineState.MISSED
                    line in branchMissed -> LineState.PARTIAL
                    else -> LineState.COVERED
                }
            }
            if (lines.isNotEmpty()) out[f] = FileCoverage(lines)
            hits.clear()
            branchMissed.clear()
            file = null
        }
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("SF:") -> {
                    val p = line.removePrefix("SF:")
                    val f = File(p)
                    file = (if (f.isAbsolute) f else File(base, p).takeIf { it.exists() } ?: File(root, p)).normalize().path
                }
                line.startsWith("DA:") -> line.removePrefix("DA:").split(',').let { parts ->
                    val n = parts.getOrNull(0)?.toIntOrNull() ?: return@let
                    hits[n] = (hits[n] ?: 0) + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
                }
                line.startsWith("BRDA:") -> line.removePrefix("BRDA:").split(',').let { parts ->
                    val n = parts.getOrNull(0)?.toIntOrNull() ?: return@let
                    val taken = parts.getOrNull(3)
                    if (taken == "-" || taken == "0") branchMissed += n
                }
                line == "end_of_record" -> flush()
            }
        }
        flush()
        return out
    }
}
