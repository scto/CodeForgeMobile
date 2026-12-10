/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 *
 * Werkzeuge zum Finden und Zeigen: Dateibaum (`list_files`), Dateisuche nach Name (`search_files`, `glob`),
 * Regex-Suche (`grep`), Git-Stand (`git_status`, `git_diff`) und Öffnen im Editor (`open_in_editor`).
 */
package com.codeforge.libs.agent

import kotlinx.serialization.json.JsonObject

/** Git-Zugriff des Agenten (nur lesend). */
interface AgentGit {
    /** Kurzer Status (Branch, geänderte Dateien) oder `null`, wenn das Projekt kein Git-Repository ist. */
    suspend fun status(): String?

    /** Unified-Diff der nicht committeten Änderungen, optional nur für [path]; [staged] = Index statt Arbeitskopie. */
    suspend fun diff(path: String?, staged: Boolean): Result<String>
}

/** Öffnet Dateien im Editor der App. */
fun interface AgentEditor {
    /** Öffnet [path] (relativ zum Projekt) und springt zu [line] (1-basiert, `null` = Dateianfang). */
    suspend fun open(path: String, line: Int?)
}

private const val P_PATH = "path"
private const val P_LIMIT = "limit"
private const val P_PATTERN = "pattern"
private const val P_QUERY = "query"
private const val NO_HITS = "Keine Treffer"

private fun JsonObject.projectPathOrRoot(): String = normalizeProjectPath(optString(P_PATH) ?: "")

private fun shownPathOrDot(path: String): String = path.ifEmpty { "." }

private suspend fun AgentWorkspace.filesOrThrowIfMissing(root: String, max: Int): List<FileInfo> =
    listFiles(root, max) ?: throw ToolArgumentException("Pfad nicht gefunden: ${shownPathOrDot(root)}")

/** Fabrik der Navigationswerkzeuge. */
object NavigationTools {
    private const val MAX_TREE_ENTRIES = 400
    private const val MAX_FILES_SCAN = 20_000
    private const val MAX_RESULTS = 100
    private const val MAX_DIFF_CHARS = 60_000

    /** Erzeugt die Werkzeuge; ohne [git] bzw. [editor] entfallen die jeweiligen Werkzeuge. */
    fun create(workspace: AgentWorkspace, git: AgentGit? = null, editor: AgentEditor? = null): List<AgentTool> = listOfNotNull(
        ListFiles(workspace), SearchFiles(workspace), Glob(workspace), Grep(workspace),
        git?.let { GitStatus(it) }, git?.let { GitDiff(it) },
        editor?.let { OpenInEditor(workspace, it) },
    )

    /** Baut den eingerückten Dateibaum für `list_files`. */
    private class TreeBuilder(private val ws: AgentWorkspace, private val maxDepth: Int) {
        val out = StringBuilder()
        private var count = 0
        var truncated = false
            private set

        suspend fun walk(dir: String, level: Int) {
            val entries = ws.listDir(dir).orEmpty().sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            for (e in entries) {
                truncated = count >= MAX_TREE_ENTRIES
                if (truncated) break
                count++
                out.append("  ".repeat(level)).append(e.name).append(if (e.isDirectory) "/\n" else "\n")
                if (e.isDirectory && level < maxDepth) walk(if (dir.isEmpty()) e.name else "$dir/${e.name}", level + 1)
            }
        }
    }

    private class ListFiles(private val ws: AgentWorkspace) : AgentTool {
        override val name = "list_files"
        override val kind = ToolKind.READ
        override val description =
            "Shows the directory tree under a path, recursively up to max_depth (default 3, max 8). Generated folders " +
                "(build, .gradle, .git) are hidden. Use list_dir for a single folder, glob/search_files to find files."
        override val parameters = objectSchema(
            emptyList(),
            P_PATH to stringProp("Directory relative to the project root (default: root)"),
            "max_depth" to intProp("How many levels to descend (1–8, default 3)"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val root = arguments.projectPathOrRoot()
            if (ws.listDir(root) == null) return ToolResult.error("Ordner nicht gefunden: ${shownPathOrDot(root)}")
            val tree = TreeBuilder(ws, (arguments.optInt("max_depth") ?: 3).coerceIn(1, 8))
            tree.out.append(if (root.isEmpty()) "./\n" else "$root/\n")
            tree.walk(root, 1)
            if (tree.truncated) tree.out.append("[gekürzt nach $MAX_TREE_ENTRIES Einträgen – Pfad oder max_depth eingrenzen]")
            return ToolResult(tree.out.toString().trimEnd())
        }

        override fun describeCall(arguments: JsonObject) = "Dateibaum: ${shownPathOrDot(arguments.optString(P_PATH).orEmpty())}"
    }

    private class SearchFiles(private val ws: AgentWorkspace) : AgentTool {
        override val name = "search_files"
        override val kind = ToolKind.READ
        override val description =
            "Finds files and folders by name, fuzzily (e.g. 'mainvm' finds MainViewModel.kt). Use this when you know " +
                "roughly what a file is called. Best matches first."
        override val parameters = objectSchema(
            listOf(P_QUERY),
            P_QUERY to stringProp("Part of the file or folder name"),
            P_PATH to stringProp("Directory to search in (default: project root)"),
            P_LIMIT to intProp("Maximum results (default 30, max 100)"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val query = arguments.requireString(P_QUERY).trim()
            if (query.isEmpty()) throw ToolArgumentException("query darf nicht leer sein")
            val limit = (arguments.optInt(P_LIMIT) ?: 30).coerceIn(1, MAX_RESULTS)
            val files = ws.filesOrThrowIfMissing(arguments.projectPathOrRoot(), MAX_FILES_SCAN)
            // Ordner aus den Dateipfaden ableiten, damit auch sie gefunden werden.
            val dirs = files.flatMap { f -> f.path.split('/').dropLast(1).runningReduce { a, b -> "$a/$b" } }.toSet()
            val ranked = (files.map { it.path } + dirs.map { "$it/" })
                .mapNotNull { p -> FuzzyName.score(query, p)?.let { p to it } }
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.length })
            return ToolResult(if (ranked.isEmpty()) NO_HITS else ranked.take(limit).joinToString("\n") { it.first })
        }

        override fun describeCall(arguments: JsonObject) = "Dateien suchen: ${arguments.optString(P_QUERY)}"
    }

    private class Glob(private val ws: AgentWorkspace) : AgentTool {
        override val name = "glob"
        override val kind = ToolKind.READ
        override val description =
            """Finds files by glob pattern, newest first. Supports **, *, ?, [abc] and {a,b}, e.g. "**/*.kt" or """ +
                """"app/src/**/res/layout/*.xml". Patterns are relative to path (default: project root)."""
        override val parameters = objectSchema(
            listOf(P_PATTERN),
            P_PATTERN to stringProp("Glob pattern"),
            P_PATH to stringProp("Directory the pattern is relative to (default: project root)"),
            P_LIMIT to intProp("Maximum results (default 100)"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val pattern = arguments.requireString(P_PATTERN).trim().removePrefix("./")
            if (pattern.isEmpty()) throw ToolArgumentException("pattern darf nicht leer sein")
            val limit = (arguments.optInt(P_LIMIT) ?: MAX_RESULTS).coerceIn(1, 500)
            val root = arguments.projectPathOrRoot()
            val regex = GlobPattern.toRegex(pattern)
            val prefix = if (root.isEmpty()) "" else "$root/"
            val matches = ws.filesOrThrowIfMissing(root, MAX_FILES_SCAN)
                .filter { regex.matches(it.path.removePrefix(prefix)) }
                .sortedWith(compareByDescending<FileInfo> { it.lastModified }.thenBy { it.path })
            val shownList = matches.take(limit).joinToString("\n") { it.path }
            return ToolResult(
                when {
                    matches.isEmpty() -> "Keine Dateien passen zu $pattern"
                    matches.size > limit -> "$shownList\n[${matches.size - limit} weitere]"
                    else -> shownList
                },
            )
        }

        override fun describeCall(arguments: JsonObject) = "Glob: ${arguments.optString(P_PATTERN)}"
    }

    private class Grep(private val ws: AgentWorkspace) : AgentTool {
        override val name = "grep"
        override val kind = ToolKind.READ
        override val description =
            """Searches file contents with a regular expression (Java syntax). Returns path:line: text for each match. """ +
                """Optional include glob limits the files (e.g. "**/*.kt"). Use search_text for plain text."""
        override val parameters = objectSchema(
            listOf(P_PATTERN),
            P_PATTERN to stringProp("Regular expression"),
            P_PATH to stringProp("Directory or file to search (default: project root)"),
            "include" to stringProp("Glob for file paths relative to the project root, e.g. **/*.kt"),
            "ignore_case" to boolProp("Case-insensitive match"),
            P_LIMIT to intProp("Maximum matches (default 100)"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val source = arguments.requireString(P_PATTERN)
            if (source.isEmpty()) throw ToolArgumentException("pattern darf nicht leer sein")
            val options = if (arguments.optBoolean("ignore_case") == true) setOf(RegexOption.IGNORE_CASE) else emptySet()
            val regex = runCatching { Regex(source, options) }.getOrElse {
                throw ToolArgumentException("Ungültiger regulärer Ausdruck: ${it.message?.lineSequence()?.firstOrNull()}")
            }
            val include = arguments.optString("include")?.trim()?.takeIf { it.isNotEmpty() }?.let(GlobPattern::toRegex)
            val limit = (arguments.optInt(P_LIMIT) ?: MAX_RESULTS).coerceIn(1, 500)
            val hits = ws.searchRegex(regex, arguments.projectPathOrRoot(), include, limit + 1)
            val shownList = hits.take(limit).joinToString("\n") { "${it.path}:${it.line}: ${it.text.take(200)}" }
            return ToolResult(
                when {
                    hits.isEmpty() -> NO_HITS
                    hits.size > limit -> "$shownList\n[weitere Treffer – Suche eingrenzen]"
                    else -> shownList
                },
            )
        }

        override fun describeCall(arguments: JsonObject) = "Grep: ${arguments.optString(P_PATTERN)}"
    }

    private class GitStatus(private val git: AgentGit) : AgentTool {
        override val name = "git_status"
        override val kind = ToolKind.READ
        override val description = "Shows the current branch and which files are modified, staged or untracked."
        override val parameters = objectSchema(emptyList())

        override suspend fun execute(arguments: JsonObject): ToolResult =
            git.status()?.let { ToolResult(it) } ?: ToolResult.error("Das Projekt ist kein Git-Repository")

        override fun describeCall(arguments: JsonObject) = "Git-Status"
    }

    private class GitDiff(private val git: AgentGit) : AgentTool {
        override val name = "git_diff"
        override val kind = ToolKind.READ
        override val description =
            "Shows the uncommitted diff of the project, or of one path. staged=true shows what is staged for commit."
        override val parameters = objectSchema(
            emptyList(),
            P_PATH to stringProp("File or folder relative to the project root (default: whole project)"),
            "staged" to boolProp("Show staged changes instead of the working tree"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val path = arguments.projectPathOrRoot().ifEmpty { null }
            val diff = git.diff(path, arguments.optBoolean("staged") == true)
                .getOrElse { throw IllegalStateException("Git-Diff fehlgeschlagen: ${it.message}", it) }
            return ToolResult(
                when {
                    diff.isBlank() -> "Keine Änderungen"
                    diff.length > MAX_DIFF_CHARS -> diff.take(MAX_DIFF_CHARS) + "\n[gekürzt – path angeben]"
                    else -> diff
                },
            )
        }

        override fun describeCall(arguments: JsonObject) = "Git-Diff: ${arguments.optString(P_PATH) ?: "Projekt"}"
    }

    private class OpenInEditor(private val ws: AgentWorkspace, private val editor: AgentEditor) : AgentTool {
        override val name = "open_in_editor"
        override val kind = ToolKind.READ
        override val description =
            "Opens a file in the IDE's editor, optionally scrolled to a line, so the user is looking at the code you " +
                "are talking about. Does not change the file."
        override val parameters = objectSchema(
            listOf(P_PATH),
            P_PATH to stringProp("File path relative to the project root"),
            "line" to intProp("1-based line to jump to"),
        )

        override suspend fun execute(arguments: JsonObject): ToolResult {
            val path = normalizeProjectPath(arguments.requireString(P_PATH))
            if (path.isEmpty() || ws.listDir(path) != null) throw ToolArgumentException("path muss eine Datei sein")
            if (ws.readFile(path) == null) return ToolResult.error("Datei nicht gefunden: $path")
            val line = arguments.optInt("line")?.coerceAtLeast(1)
            editor.open(path, line)
            return ToolResult("Im Editor geöffnet: $path" + (line?.let { ":$it" } ?: ""))
        }

        override fun describeCall(arguments: JsonObject) =
            "Im Editor öffnen: ${arguments.optString(P_PATH)}" + (arguments.optInt("line")?.let { ":$it" } ?: "")
    }
}

/** Wandelt Glob-Muster in reguläre Ausdrücke für `/`-getrennte relative Pfade. */
object GlobPattern {
    /**
     * `**` passt auf beliebig viele Ordner (auch keinen), `*` auf alles außer `/`, `?` auf ein Zeichen außer `/`,
     * `[abc]`/`[!abc]` auf Zeichenklassen, `{a,b}` auf Alternativen. Ein Muster ohne `/` passt auf den Dateinamen in
     * jedem Ordner (als stünde `**` und ein Schrägstrich davor).
     */
    fun toRegex(glob: String): Regex {
        val pattern = if ('/' !in glob && !glob.startsWith("**")) "**/$glob" else glob
        val conv = Converter(pattern)
        while (conv.hasMore()) conv.step()
        return Regex(conv.result())
    }

    private class Converter(private val p: String) {
        private val sb = StringBuilder()
        private var i = 0
        private var braces = 0

        fun hasMore() = i < p.length

        fun result(): String = sb.toString() + ")".repeat(braces)

        fun step() {
            val c = p[i]
            i += when (c) {
                '*' -> star()
                '[' -> charClass()
                else -> { sb.append(simple(c)); 1 }
            }
        }

        private fun star(): Int = when {
            p.startsWith("**/", i) -> { sb.append("(?:.*/)?"); 3 }
            p.startsWith("**", i) -> { sb.append(".*"); 2 }
            else -> { sb.append("[^/]*"); 1 }
        }

        private fun charClass(): Int {
            val end = p.indexOf(']', i + 1)
            if (end < 0) {
                sb.append("\\[")
                return 1
            }
            val body = p.substring(i + 1, end)
            sb.append('[').append(if (body.startsWith("!")) "^" + body.drop(1) else body).append(']')
            return end - i + 1
        }

        private fun simple(c: Char): String = when {
            c == '?' -> "[^/]"
            c == '{' -> "(?:".also { braces++ }
            c == '}' && braces > 0 -> ")".also { braces-- }
            c == ',' && braces > 0 -> "|"
            c.isLetterOrDigit() || c == '/' || c == '_' -> c.toString()
            else -> Regex.escape(c.toString())
        }
    }
}

/** Einfache unscharfe Namenssuche (Teilfolge, Bonus für Treffer im Dateinamen und an Wortanfängen). */
internal object FuzzyName {
    /** Bewertung von [path] für [query]; `null`, wenn die Zeichen der Anfrage nicht der Reihe nach vorkommen. */
    fun score(query: String, path: String): Int? {
        val q = query.lowercase().filterNot { it.isWhitespace() }
        val trimmed = path.trimEnd('/')
        val rawName = trimmed.substringAfterLast('/')
        val name = rawName.lowercase()
        val p = path.lowercase()
        return when {
            name.contains(q) -> 1000 - name.length + if (name.startsWith(q)) 200 else 0
            p.contains(q) -> 600 - p.length / 4
            // Zuerst nur im Namen suchen (mainvm → MainViewModel), sonst im ganzen Pfad.
            else -> subsequence(q, rawName)?.plus(400) ?: subsequence(q, trimmed)?.minus(p.length / 8)
        }
    }

    private fun subsequence(q: String, text: String): Int? {
        val lower = text.lowercase()
        var score = 0
        var qi = 0
        var last = -2
        for ((i, ch) in lower.withIndex()) {
            if (qi < q.length && ch == q[qi]) {
                score += 10 + (if (i == last + 1) 15 else 0) + if (isWordStart(text, i)) 20 else 0
                last = i
                qi++
            }
        }
        return if (qi == q.length) score else null
    }

    private fun isWordStart(text: String, i: Int): Boolean {
        val prev = text.getOrNull(i - 1) ?: return true
        return prev in "/_-. " || (text[i].isUpperCase() && prev.isLowerCase())
    }
}
