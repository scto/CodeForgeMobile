/**
 * Plugin: Composable Map – Quelltext-Scanner (rein, ohne Android, testbar).
 *
 * Findet `@Composable`-Funktionen in `.kt`-Dateien und die Aufrufe anderer Composables des Projekts in ihren Rümpfen.
 * Kommentare und String-Inhalte werden vorher ausgeblendet, damit `@Composable` in einem Kommentar nicht zählt.
 */
package com.codeforge.plugin.composablemap

import java.io.File

/** Eine gefundene Composable-Funktion. */
data class ComposableNode(
    val id: String,
    val name: String,
    val path: String,
    val relativePath: String,
    val line: Int,
    val module: String,
    val preview: Boolean,
    val private: Boolean,
)

/** Composables und ihre Aufrufe (Kante: Aufrufer → Aufgerufener, jeweils [ComposableNode.id]). */
data class ComposableGraph(
    val root: String,
    val nodes: List<ComposableNode> = emptyList(),
    val edges: Set<Pair<String, String>> = emptySet(),
)

/** Einstellungen des Scans. */
data class ScanOptions(
    val exclude: Set<String> = DEFAULT_EXCLUDE,
    val includeTests: Boolean = false,
    val maxFileBytes: Long = DEFAULT_MAX_BYTES,
) {
    companion object {
        /** Standardmäßig übersprungene Ordner. */
        val DEFAULT_EXCLUDE = setOf("build", ".git", ".gradle", "node_modules", ".idea", ".kotlin", ".cxx", "out")

        /** Größte gelesene Datei. */
        const val DEFAULT_MAX_BYTES = 1_048_576L
    }
}

/** Scanner für Composables. */
object ComposableScanner {
    private val funRegex = Regex("""\bfun\s+(?:<[^>{}]*>\s*)?(?:[A-Za-z_][\w.]*(?:<[^>{}]*>)?\.)?([A-Za-z_]\w*)\s*\(""")
    private val callRegex = Regex("""\b([A-Z]\w*)\s*(?:\(|\{)""")
    private val testDirs = listOf("/src/test/", "/src/androidTest/", "/src/commonTest/", "/src/jvmTest/")

    /** Durchsucht [root] rekursiv; [cancelled] bricht ab. */
    fun scan(root: File, options: ScanOptions = ScanOptions(), cancelled: () -> Boolean = { false }): ComposableGraph {
        val files = root.walkTopDown()
            .onEnter { it == root || it.name !in options.exclude }
            .filter { it.isFile && it.extension == "kt" && it.length() <= options.maxFileBytes }
            .filter { options.includeTests || testDirs.none { d -> it.invariantSeparatorsPath.contains(d) } }
            .toList()
        val sources = buildList {
            for (file in files) {
                if (cancelled()) break
                runCatching { file.readText() }.getOrNull()?.let { add(file.absolutePath to it) }
            }
        }
        return build(root.absolutePath, sources)
    }

    /** Baut den Graphen aus [sources] (absoluter Pfad → Inhalt); rein, für Tests. */
    fun build(root: String, sources: List<Pair<String, String>>): ComposableGraph {
        val found = sources.flatMap { (path, text) -> declarations(root, path, text) }
        val byName = found.groupBy { it.node.name }
        val edges = buildSet {
            for (decl in found) {
                for (callee in decl.calls) {
                    val target = resolve(byName[callee].orEmpty(), decl.node) ?: continue
                    if (target.id != decl.node.id) add(decl.node.id to target.id)
                }
            }
        }
        return ComposableGraph(root, found.map { it.node }, edges)
    }

    /** Modul eines Pfads relativ zur Wurzel: alles vor `/src/`, sonst der erste Ordner oder „.“. */
    fun moduleOf(relativePath: String): String {
        val idx = relativePath.indexOf("/src/")
        return when {
            idx > 0 -> relativePath.substring(0, idx)
            relativePath.startsWith("src/") -> "."
            relativePath.contains('/') -> relativePath.substringBefore('/')
            else -> "."
        }
    }

    /** Ersetzt Kommentare und String-/Zeichen-Inhalte durch Leerzeichen (Zeilenumbrüche bleiben). */
    fun stripCommentsAndStrings(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val end = skipEnd(text, i)
            if (end > i) {
                for (k in i until end) out.append(if (text[k] == '\n') '\n' else ' ')
                i = end
            } else {
                out.append(text[i])
                i++
            }
        }
        return out.toString()
    }

    private class Declaration(val node: ComposableNode, val calls: Set<String>)

    private fun declarations(root: String, path: String, text: String): List<Declaration> {
        if (!text.contains("@Composable")) return emptyList()
        val clean = stripCommentsAndStrings(text)
        val relative = File(path).relativeToOrNull(File(root))?.invariantSeparatorsPath ?: File(path).name
        val module = moduleOf(relative)
        val matches = funRegex.findAll(clean).toList()
        return matches.mapIndexedNotNull { index, match ->
            val previousEnd = matches.getOrNull(index - 1)?.range?.last ?: -1
            val prefix = annotationPrefix(clean, match.range.first, previousEnd)
            if (!Regex("""@Composable\b""").containsMatchIn(prefix)) return@mapIndexedNotNull null
            val name = match.groupValues[1]
            val nextStart = matches.getOrNull(index + 1)?.range?.first ?: clean.length
            val body = body(clean, match.range.last, nextStart)
            val line = clean.substring(0, match.range.first).count { it == '\n' } + 1
            val calls = callRegex.findAll(body).map { it.groupValues[1] }.filter { it != name }.toSet()
            Declaration(
                ComposableNode(
                    id = "$relative#$name@$line",
                    name = name,
                    path = path,
                    relativePath = relative,
                    line = line,
                    module = module,
                    preview = Regex("""@\w*Preview\w*\b""").containsMatchIn(prefix),
                    private = Regex("""\bprivate\b""").containsMatchIn(prefix),
                ),
                calls,
            )
        }
    }

    // Text vor `fun` bis zur letzten Anweisungsgrenze: dort stehen Annotationen und Modifikatoren.
    private fun annotationPrefix(clean: String, funStart: Int, previousEnd: Int): String {
        val boundary = maxOf(clean.lastIndexOf('}', funStart - 1), clean.lastIndexOf(';', funStart - 1), clean.lastIndexOf('{', funStart - 1))
        val from = maxOf(boundary, previousEnd)
        return clean.substring(from + 1, funStart)
    }

    // Rumpf ab der öffnenden Klammer der Parameterliste: Block `{…}` oder Ausdruck `= …` bis zur nächsten Funktion.
    private fun body(clean: String, openParen: Int, limit: Int): String {
        val afterParams = matching(clean, openParen, '(', ')') ?: return ""
        var i = afterParams + 1
        while (i < limit && clean[i] != '{' && clean[i] != '=') i++
        if (i >= limit) return ""
        if (clean[i] == '=') return clean.substring(i + 1, limit)
        val close = matching(clean, i, '{', '}') ?: (limit - 1)
        return clean.substring(i + 1, close.coerceAtLeast(i + 1))
    }

    private fun matching(text: String, start: Int, open: Char, close: Char): Int? {
        var depth = 0
        for (k in start until text.length) {
            when (text[k]) {
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return k
                }
            }
        }
        return null
    }

    // Gleicher Name in mehreren Dateien: erst dieselbe Datei, dann dasselbe Modul, dann ein öffentlicher Treffer.
    private fun resolve(candidates: List<Declaration>, caller: ComposableNode): ComposableNode? =
        candidates.firstOrNull { it.node.path == caller.path }?.node
            ?: candidates.firstOrNull { it.node.module == caller.module && !it.node.private }?.node
            ?: candidates.firstOrNull { !it.node.private }?.node

    // Ende eines Kommentars/Strings ab [i], sonst [i].
    private fun skipEnd(text: String, i: Int): Int {
        val c = text[i]
        val next = text.getOrNull(i + 1)
        return when {
            c == '/' && next == '/' -> text.indexOf('\n', i).let { if (it < 0) text.length else it }
            c == '/' && next == '*' -> text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
            text.startsWith("\"\"\"", i) -> text.indexOf("\"\"\"", i + 3).let { if (it < 0) text.length else it + 3 }
            c == '"' -> quotedEnd(text, i, '"')
            c == '\'' -> quotedEnd(text, i, '\'')
            else -> i
        }
    }

    private fun quotedEnd(text: String, start: Int, quote: Char): Int {
        var k = start + 1
        while (k < text.length && text[k] != quote && text[k] != '\n') k += if (text[k] == '\\') 2 else 1
        return (k + 1).coerceAtMost(text.length)
    }
}
