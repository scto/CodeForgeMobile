package {{packageName}}

import java.io.File

/** Ein gefundener Eintrag. */
data class Todo(val path: String, val line: Int, val text: String) {
    /** `FIXME` statt `TODO`. */
    val fixme: Boolean get() = text.startsWith("FIXME")
}

/** Sucht TODO/FIXME in Quelltexten – reine Logik ohne Android (siehe src/test). */
object TodoScanner {
    private val SKIP = setOf("build", ".git", ".gradle", ".idea")
    private val EXTENSIONS = setOf("kt", "kts", "java", "xml", "md")
    private val MARK = Regex("(TODO|FIXME)\\b.*")
    private const val MAX_RESULTS = 500

    /** Alle Treffer unter [root] (höchstens 500). */
    fun scan(root: File): List<Todo> = root.walkTopDown()
        .onEnter { it.name !in SKIP }
        .filter { it.isFile && it.extension in EXTENSIONS }
        .flatMap { file -> find(file.path, file.readLines()).asSequence() }
        .take(MAX_RESULTS)
        .toList()

    /** Treffer in den Zeilen [lines] einer Datei. */
    fun find(path: String, lines: List<String>): List<Todo> = lines.mapIndexedNotNull { i, line ->
        MARK.find(line)?.let { Todo(path, i + 1, it.value.trim()) }
    }

    /** Treffer, deren Text [query] enthält (leer = alle). */
    fun filter(todos: List<Todo>, query: String): List<Todo> =
        if (query.isBlank()) todos else todos.filter { it.text.contains(query.trim(), ignoreCase = true) }
}
