package com.codeforge.plugin.lintreports

import org.json.JSONObject
import org.w3c.dom.Element
import java.io.File
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory

/** Schweregrad eines Fundes. */
enum class Severity { ERROR, WARNING, INFO }

/** Fund aus einem Bericht: [path] absolut, [line]/[column] 1-basiert (0 = unbekannt). */
data class Finding(
    val tool: String,
    val rule: String,
    val severity: Severity,
    val message: String,
    val path: String,
    val line: Int,
    val column: Int,
)

/** Liest Berichte von Android Lint (XML), Detekt/ktlint (Checkstyle-XML) und SARIF (Detekt, Lint, andere). */
object Reports {
    private const val MAX_DEPTH = 7
    private val SKIP = setOf(".git", ".gradle", "node_modules", ".idea", "src", "intermediates", "tmp", "outputs", "generated")

    /** Berichtsdateien unter `build/reports` aller Module von [root]. */
    fun find(root: File): List<File> {
        val out = ArrayList<File>()
        fun walk(dir: File, depth: Int, inReports: Boolean) {
            val children = dir.listFiles() ?: return
            for (f in children) {
                when {
                    f.isFile && inReports && isReport(f.name) -> out += f
                    f.isDirectory && depth < MAX_DEPTH && f.name !in SKIP ->
                        walk(f, depth + 1, inReports || (f.name == "reports" && dir.name == "build"))
                }
            }
        }
        walk(root, 0, false)
        return out
    }

    fun isReport(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".sarif") || n.endsWith(".sarif.json") ||
            (n.endsWith(".xml") && (n.startsWith("lint-results") || n.contains("detekt") || n.contains("ktlint") || n.contains("checkstyle")))
    }

    /** Funde aus [file]; [root] löst relative Pfade auf. Unlesbare Berichte ergeben eine leere Liste. */
    fun parse(file: File, root: File): List<Finding> = runCatching {
        val text = file.readText()
        when {
            file.name.lowercase().contains("sarif") -> sarif(text, root)
            "<issues" in text -> androidLint(text, root)
            "<checkstyle" in text -> checkstyle(text, root, toolFor(file.name))
            else -> emptyList()
        }
    }.getOrDefault(emptyList())

    private fun toolFor(name: String) = when {
        name.contains("detekt", true) -> "detekt"
        name.contains("ktlint", true) -> "ktlint"
        else -> "checkstyle"
    }

    private fun xml(text: String) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
    }.newDocumentBuilder().parse(text.byteInputStream()).documentElement

    private fun Element.elements(tag: String): List<Element> {
        val list = getElementsByTagName(tag)
        return (0 until list.length).mapNotNull { list.item(it) as? Element }
    }

    fun androidLint(text: String, root: File): List<Finding> = xml(text).elements("issue").flatMap { issue ->
        val severity = when (issue.getAttribute("severity").lowercase()) {
            "fatal", "error" -> Severity.ERROR
            "warning" -> Severity.WARNING
            else -> Severity.INFO
        }
        val locations = issue.elements("location").ifEmpty { return@flatMap emptyList() }
        locations.take(1).map { loc ->
            Finding(
                tool = "lint",
                rule = issue.getAttribute("id"),
                severity = severity,
                message = issue.getAttribute("message"),
                path = resolve(loc.getAttribute("file"), root),
                line = loc.getAttribute("line").toIntOrNull() ?: 0,
                column = loc.getAttribute("column").toIntOrNull() ?: 0,
            )
        }
    }

    fun checkstyle(text: String, root: File, tool: String): List<Finding> = xml(text).elements("file").flatMap { f ->
        val path = resolve(f.getAttribute("name"), root)
        f.elements("error").map { e ->
            Finding(
                tool = tool,
                rule = e.getAttribute("source").substringAfterLast('.').ifBlank { e.getAttribute("source") },
                severity = when (e.getAttribute("severity").lowercase()) {
                    "error" -> Severity.ERROR
                    "warning" -> Severity.WARNING
                    else -> Severity.INFO
                },
                message = e.getAttribute("message"),
                path = path,
                line = e.getAttribute("line").toIntOrNull() ?: 0,
                column = e.getAttribute("column").toIntOrNull() ?: 0,
            )
        }
    }

    fun sarif(text: String, root: File): List<Finding> {
        val runs = JSONObject(text).optJSONArray("runs") ?: return emptyList()
        val out = ArrayList<Finding>()
        for (r in 0 until runs.length()) {
            val run = runs.getJSONObject(r)
            val tool = run.optJSONObject("tool")?.optJSONObject("driver")?.optString("name").orEmpty().ifBlank { "sarif" }.lowercase()
            val bases = run.optJSONObject("originalUriBaseIds")
            val results = run.optJSONArray("results") ?: continue
            for (i in 0 until results.length()) {
                val res = results.getJSONObject(i)
                val phys = res.optJSONArray("locations")?.optJSONObject(0)?.optJSONObject("physicalLocation") ?: continue
                val art = phys.optJSONObject("artifactLocation") ?: continue
                val base = art.optString("uriBaseId").takeIf { it.isNotBlank() }
                    ?.let { bases?.optJSONObject(it)?.optString("uri") }.orEmpty()
                val region = phys.optJSONObject("region")
                out += Finding(
                    tool = tool,
                    rule = res.optString("ruleId"),
                    severity = when (res.optString("level", "warning")) {
                        "error" -> Severity.ERROR
                        "warning" -> Severity.WARNING
                        else -> Severity.INFO
                    },
                    message = res.optJSONObject("message")?.optString("text").orEmpty(),
                    path = resolve(base + art.optString("uri"), root),
                    line = region?.optInt("startLine", 0) ?: 0,
                    column = region?.optInt("startColumn", 0) ?: 0,
                )
            }
        }
        return out
    }

    /** Absoluter Pfad aus `file://`-URI, absolutem oder relativem Pfad. */
    fun resolve(raw: String, root: File): String {
        val p = if (raw.startsWith("file:")) runCatching { File(URI(raw)).path }.getOrDefault(raw.removePrefix("file://")) else raw
        val f = File(p)
        return (if (f.isAbsolute) f else File(root, p)).normalize().path
    }
}
