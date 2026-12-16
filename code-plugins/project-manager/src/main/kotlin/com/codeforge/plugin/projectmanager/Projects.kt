package com.codeforge.plugin.projectmanager

import java.io.File

/** Projekt in der Liste: [favorite] angeheftet, [lastOpened] Millisekunden (0 = nie über dieses Plugin geöffnet). */
data class Project(
    val path: String,
    val name: String,
    val type: String?,
    val favorite: Boolean = false,
    val lastOpened: Long = 0L,
)

/** Reine Logik des Projekt-Managers: Projekttyp erkennen, Ordner durchsuchen, Liste speichern und filtern. */
object Projects {
    private val MARKERS = listOf(
        "Flutter" to listOf("pubspec.yaml"),
        "Gradle" to listOf("settings.gradle.kts", "settings.gradle", "build.gradle.kts", "build.gradle"),
        "Rust" to listOf("Cargo.toml"),
        "Go" to listOf("go.mod"),
        "Node" to listOf("package.json"),
        "Python" to listOf("pyproject.toml", "setup.py", "requirements.txt"),
        "CMake" to listOf("CMakeLists.txt"),
        "Maven" to listOf("pom.xml"),
        "Elixir" to listOf("mix.exs"),
        "Git" to listOf(".git"),
    )
    private val SKIP = setOf("node_modules", "build", ".gradle", "target", ".dart_tool", ".idea", "venv", ".venv")

    /** Projekttyp nach Markerdateien in [names] (Dateinamen eines Ordners) oder null. */
    fun type(names: Set<String>): String? = MARKERS.firstOrNull { (_, files) -> files.any { it in names } }?.first

    /** Projekte unter [roots] bis zur Tiefe [depth]; in ein erkanntes Projekt wird nicht weiter hineingesucht. */
    fun scan(roots: List<File>, depth: Int, limit: Int = 500): List<Project> {
        val out = ArrayList<Project>()
        fun walk(dir: File, level: Int) {
            if (out.size >= limit) return
            val children = dir.listFiles() ?: return
            val type = type(children.mapTo(HashSet()) { it.name })
            if (type != null && level > 0) {
                out += Project(dir.absolutePath, dir.name, type)
                return
            }
            if (level >= depth) return
            children.filter { it.isDirectory && !it.name.startsWith('.') && it.name !in SKIP }
                .sortedBy { it.name.lowercase() }
                .forEach { walk(it, level + 1) }
        }
        roots.filter { it.isDirectory }.forEach { walk(it, 0) }
        return out.distinctBy { it.path }
    }

    /** Gespeicherte Liste (Tab-getrennt: F/R, Pfad, Name, Zeit). */
    fun parse(text: String): List<Project> = text.lineSequence().mapNotNull { line ->
        val p = line.split('\t')
        if (p.size < 4 || p[1].isBlank()) null else Project(p[1], p[2].ifBlank { File(p[1]).name }, null, p[0] == "F", p[3].toLongOrNull() ?: 0L)
    }.distinctBy { it.path }.toList()

    fun serialize(projects: List<Project>): String = projects.joinToString("\n") {
        listOf(if (it.favorite) "F" else "R", it.path, it.name.replace('\t', ' '), it.lastOpened.toString()).joinToString("\t")
    }

    /** [list] mit [path] als zuletzt geöffnet (Zeit [now]); höchstens [keep] nicht angeheftete Einträge. */
    fun touch(list: List<Project>, path: String, now: Long, keep: Int = 30): List<Project> {
        val existing = list.firstOrNull { it.path == path }
        val updated = (existing ?: Project(path, File(path).name, null)).copy(lastOpened = now)
        val rest = list.filter { it.path != path }
        val recent = (rest.filter { !it.favorite } + updated.takeIf { !it.favorite }).filterNotNull()
            .sortedByDescending { it.lastOpened }.take(keep)
        return rest.filter { it.favorite } + listOfNotNull(updated.takeIf { it.favorite }) + recent
    }

    fun toggleFavorite(list: List<Project>, project: Project): List<Project> =
        if (list.any { it.path == project.path }) {
            list.map { if (it.path == project.path) it.copy(favorite = !it.favorite) else it }
        } else {
            list + project.copy(favorite = true)
        }

    /** Treffer für [query] in Name, Pfad oder Typ (Groß-/Kleinschreibung egal). */
    fun filter(list: List<Project>, query: String): List<Project> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) list else list.filter { p -> listOfNotNull(p.name, p.path, p.type).any { q in it.lowercase() } }
    }
}
