// Plugin: Todo Tree
package com.codeforge.plugin.todotree

import java.io.File

/** Ein Treffer: Markierung [tag] in [path] (absolut), Zeile [line] (0-basiert), Text danach. */
data class TodoItem(val path: String, val line: Int, val tag: String, val text: String)

/** Einstellungen der Suche. */
data class TodoSettings(
    val tags: List<String> = DEFAULT_TAGS,
    val exclude: Set<String> = DEFAULT_EXCLUDE,
    val maxFileBytes: Long = DEFAULT_MAX_KB * KB
) {
    companion object {
        val DEFAULT_TAGS = listOf("TODO", "FIXME", "HACK", "BUG", "XXX", "NOTE")
        val DEFAULT_EXCLUDE = setOf("build", ".git", ".gradle", "node_modules", ".idea", ".kotlin", ".cxx", "target")
        const val DEFAULT_MAX_KB = 512L
        const val KB = 1024L

        /** Komma-Liste → Einträge (leer bleibt beim Standard). */
        fun list(value: String, fallback: Collection<String>): List<String> =
            value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { fallback.toList() }
    }
}

/** Reine Logik: Kommentar-Markierungen finden (Kommentare in //, #, /* */, <!-- -->, --, ; und *-Fortsetzungszeilen). */
object TodoScanner {

    private val TEXT_EXTENSIONS = setOf(
        "kt", "kts", "java", "xml", "gradle", "groovy", "js", "ts", "jsx", "tsx", "vue", "svelte", "py", "rb", "go",
        "rs", "c", "h", "cc", "cpp", "hpp", "cs", "swift", "dart", "php", "sh", "bash", "zsh", "lua", "sql", "yaml",
        "yml", "toml", "properties", "md", "html", "css", "scss", "proto", "aidl", "cmake", "txt", "json5", "pro"
    )
    private val TEXT_NAMES = setOf("CMakeLists.txt", "Makefile", "Dockerfile", "gradlew")
    private const val COMMENT_PREFIX = """(?://+|#+|/\*+|\*+|<!--|--|;+|%)"""

    /** Regex für eine Zeile mit [tags]: Markierung nach einem Kommentarzeichen, optional `(name)` und `:`. */
    fun pattern(tags: List<String>): Regex {
        val alternatives = tags.joinToString("|") { Regex.escape(it) }
        return Regex("""$COMMENT_PREFIX\s*(?:\[?)($alternatives)\b(?:\([^)]*\))?\]?\s*:?\s*(.*)""")
    }

    /** Treffer in [text] der Datei [path]. */
    fun scanText(path: String, text: String, regex: Regex): List<TodoItem> = text.lineSequence().mapIndexedNotNull { i, line ->
        regex.find(line)?.let { m ->
            val rest = m.groupValues[2].removeSuffix("*/").removeSuffix("-->").trim()
            TodoItem(path, i, m.groupValues[1], rest)
        }
    }.toList()

    /** Durchsucht [root] (ohne ausgeschlossene Ordner und zu große Dateien); [cancelled] bricht ab. */
    fun scan(root: File, settings: TodoSettings, cancelled: () -> Boolean = { false }): List<TodoItem> {
        val regex = pattern(settings.tags)
        val result = ArrayList<TodoItem>()
        root.walkTopDown()
            .onEnter { dir -> dir == root || dir.name !in settings.exclude }
            .filter { it.isFile && isText(it) && it.length() <= settings.maxFileBytes }
            .forEach { file ->
                if (cancelled()) return result
                runCatching { file.readText() }.getOrNull()?.let { result += scanText(file.absolutePath, it, regex) }
            }
        return result
    }

    private fun isText(file: File) = file.extension.lowercase() in TEXT_EXTENSIONS || file.name in TEXT_NAMES
}
