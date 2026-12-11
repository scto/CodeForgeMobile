/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 *
 * Erwähnungen in Nachrichten an den Agenten: `@file:pfad`, `@folder:pfad`, `@problems`, `@git`, `@selection` und
 * `@terminal` hängen den jeweiligen Inhalt direkt an die Nachricht an, damit der Agent ihn nicht erst suchen muss.
 */
package com.codeforge.libs.agent

/** Erkennen, Auflösen und Vorschlagen von Erwähnungen. */
object AgentMentions {
    /** Eine Erwähnung in der Nachricht. */
    sealed interface Mention {
        /** Datei relativ zum Projekt. */
        data class File(val path: String) : Mention

        /** Ordner relativ zum Projekt. */
        data class Folder(val path: String) : Mention

        /** Fehler und Warnungen des letzten Builds bzw. der Sprachserver. */
        data object Problems : Mention

        /** Nicht committeter Diff. */
        data object Git : Mention

        /** Markierter Text im Editor. */
        data object Selection : Mention

        /** Letzte Ausgabe des Terminals. */
        data object Terminal : Mention
    }

    /** Schlüsselwörter für Vorschläge, in dieser Reihenfolge. */
    val KEYWORDS = listOf("@file:", "@folder:", "@problems", "@git", "@selection", "@terminal")

    private const val MAX_FILE_CHARS = 20_000
    private const val MAX_DIFF_CHARS = 30_000
    private const val MAX_FOLDER_FILES = 300
    private const val MAX_PROBLEMS = 100
    private const val MAX_SUGGESTIONS = 8
    private const val MAX_TERMINAL_CHARS = 8_000
    private val PATTERN = Regex("""(?<![\w@])@(?:(file|folder):(\S+)|(problems|git|selection|terminal)\b)""")
    private const val TRAILING = ".,;:!?)]}\"'"
    private const val FENCE = "```"
    private const val NL = "\n"

    /** Alle Erwähnungen in [text], ohne Doppelte, in der Reihenfolge des Auftretens. */
    fun parse(text: String): List<Mention> = PATTERN.findAll(text).map { m ->
        val (kind, rawPath, keyword) = m.destructured
        val path = normalizeProjectPath(rawPath.trimEnd { it in TRAILING })
        when {
            keyword.isNotEmpty() -> keywordMention(keyword)
            kind == "file" -> Mention.File(path)
            else -> Mention.Folder(path)
        }
    }.distinct().toList()

    private fun keywordMention(keyword: String): Mention = when (keyword) {
        "problems" -> Mention.Problems
        "git" -> Mention.Git
        "selection" -> Mention.Selection
        else -> Mention.Terminal
    }

    /**
     * Stellt [text] die Inhalte aller Erwähnungen voran. Ohne Erwähnungen kommt [text] unverändert zurück.
     *
     * @param text Nachricht des Nutzers
     * @param workspace Projektzugriff für Dateien und Ordner
     * @param git Git-Zugriff; ohne ihn liefert `@git` einen Hinweis
     * @param ide Zustand von Editor und Terminal für `@selection` und `@terminal`
     * @param problems Lieferant der aktuellen Diagnosen
     */
    suspend fun expand(
        text: String,
        workspace: AgentWorkspace,
        git: AgentGit?,
        ide: AgentIdeState? = null,
        problems: suspend () -> List<AgentDiagnostic>,
    ): String {
        val mentions = parse(text)
        if (mentions.isEmpty()) return text
        val blocks = mentions.map { mention ->
            when (mention) {
                is Mention.File -> fileBlock(workspace, mention.path)
                is Mention.Folder -> folderBlock(workspace, mention.path)
                Mention.Problems -> problemsBlock(problems())
                Mention.Git -> gitBlock(git)
                Mention.Selection -> selectionBlock(ide)
                Mention.Terminal -> terminalBlock(ide)
            }
        }
        return (blocks + text).joinToString(NL + NL)
    }

    private suspend fun fileBlock(ws: AgentWorkspace, path: String): String {
        val content = runCatching { ws.readFile(path) }.getOrNull() ?: return "[@file:$path – Datei nicht gefunden]"
        val clipped = if (content.length > MAX_FILE_CHARS) content.take(MAX_FILE_CHARS) + NL + "… (gekürzt)" else content
        return listOf("[@file:$path]", FENCE, clipped, FENCE).joinToString(NL)
    }

    private suspend fun folderBlock(ws: AgentWorkspace, path: String): String {
        val files = ws.listFiles(path, MAX_FOLDER_FILES + 1) ?: return "[@folder:${path.ifEmpty { "." }} – Ordner nicht gefunden]"
        val lines = listOf("[@folder:${path.ifEmpty { "." }} – Dateien]") + files.take(MAX_FOLDER_FILES).map { it.path } +
            listOfNotNull("… (weitere Dateien)".takeIf { files.size > MAX_FOLDER_FILES })
        return lines.joinToString(NL)
    }

    private fun problemsBlock(list: List<AgentDiagnostic>): String =
        if (list.isEmpty()) {
            "[@problems – keine Fehler oder Warnungen bekannt]"
        } else {
            (listOf("[@problems]") + list.take(MAX_PROBLEMS).map { "${it.path}:${it.line}: ${it.severity.name} ${it.message}" })
                .joinToString(NL)
        }

    private suspend fun gitBlock(git: AgentGit?): String {
        val diff = git?.diff(null, false)?.getOrNull()
        return when {
            git == null || diff == null -> "[@git – kein Git-Repository]"
            diff.isBlank() -> "[@git – keine nicht committeten Änderungen]"
            else -> listOf("[@git – nicht committeter Diff]", FENCE + "diff", diff.take(MAX_DIFF_CHARS), FENCE).joinToString(NL)
        }
    }

    private suspend fun selectionBlock(ide: AgentIdeState?): String {
        val sel = runCatching { ide?.editor()?.selection }.getOrNull()?.takeIf { it.text.isNotEmpty() }
            ?: return "[@selection – nichts markiert]"
        val range = if (sel.endLine != sel.startLine) "${sel.startLine}-${sel.endLine}" else "${sel.startLine}"
        val clipped = if (sel.text.length > MAX_FILE_CHARS) sel.text.take(MAX_FILE_CHARS) + NL + "… (gekürzt)" else sel.text
        return listOf("[@selection: ${sel.path}, Zeile $range]", FENCE, clipped, FENCE).joinToString(NL)
    }

    private suspend fun terminalBlock(ide: AgentIdeState?): String {
        val out = runCatching { ide?.terminal(MAX_TERMINAL_CHARS) }.getOrNull()?.trimEnd()?.takeIf { it.isNotEmpty() }
            ?: return "[@terminal – keine Terminalausgabe]"
        return listOf("[@terminal – letzte Ausgabe]", FENCE, out, FENCE).joinToString(NL)
    }

    /** Das Wort am Ende von [input], wenn es mit `@` beginnt (sonst `null`). */
    fun currentToken(input: String): String? =
        input.substringAfterLast(' ').substringAfterLast('\n').takeIf { it.startsWith("@") }

    /**
     * Vorschläge für das angefangene Wort [token]: Schlüsselwörter oder – nach `@file:`/`@folder:` – passende Pfade aus
     * [files] (relative Dateipfade). Liefert vollständige Ersetzungen für [token].
     */
    fun suggest(token: String, files: List<String>): List<String> {
        val kind = KEYWORDS.take(2).firstOrNull { token.startsWith(it) }
            ?: return KEYWORDS.filter { it.startsWith(token) && it != token }
        val query = token.removePrefix(kind)
        val candidates = if (kind == "@folder:") {
            files.flatMap { f -> f.split('/').dropLast(1).runningReduce { a, b -> "$a/$b" } }.distinct()
        } else {
            files
        }
        val ranked = if (query.isEmpty()) {
            candidates.sortedBy { it.length }
        } else {
            candidates.mapNotNull { c -> FuzzyName.score(query, c)?.let { c to it } }
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.length })
                .map { it.first }
        }
        return ranked.take(MAX_SUGGESTIONS).map { kind + it }
    }
}
