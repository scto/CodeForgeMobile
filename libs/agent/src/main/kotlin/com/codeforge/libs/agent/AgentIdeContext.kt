/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 *
 * Zustand der IDE (Editor, Terminal) als Kontext für den Agenten und der automatisch mitgeschickte Kontext je Nachricht.
 */
package com.codeforge.libs.agent

/** Markierter Text im Editor; [path] relativ zum Projekt, Zeilen 1-basiert. */
data class AgentSelection(val path: String, val startLine: Int, val endLine: Int, val text: String)

/**
 * Stand des Editors.
 *
 * @property activePath aktive Datei relativ zum Projekt oder `null`
 * @property activeText Inhalt des Editor-Puffers der aktiven Datei (auch ungespeichert) oder `null`
 * @property openPaths offene Tabs relativ zum Projekt, in Tab-Reihenfolge
 * @property selection aktuelle Markierung oder `null`
 */
data class AgentEditorState(
    val activePath: String? = null,
    val activeText: String? = null,
    val openPaths: List<String> = emptyList(),
    val selection: AgentSelection? = null,
)

/** Liefert den aktuellen Zustand der IDE; alle Werte dürfen fehlen. */
interface AgentIdeState {
    /** Stand des Editors oder `null`, wenn kein Editor offen ist. */
    suspend fun editor(): AgentEditorState?

    /** Letzte Ausgabe der aktiven Terminalsitzung (höchstens [maxChars] Zeichen, Ende) oder `null`. */
    suspend fun terminal(maxChars: Int): String?
}

/**
 * Was jeder Nachricht automatisch mitgegeben wird.
 *
 * @property currentFile Inhalt der aktiven Datei
 * @property openTabs Pfade der offenen Tabs
 * @property relatedFiles verwandte Dateien (gleicher Ordner, gleicher Namensstamm)
 * @property projectFiles Dateiliste des Projekts
 * @property problems Fehler und Warnungen
 * @property gitStatus Git-Status
 */
data class AgentContextSettings(
    val currentFile: Boolean = true,
    val openTabs: Boolean = true,
    val relatedFiles: Boolean = false,
    val projectFiles: Boolean = false,
    val problems: Boolean = false,
    val gitStatus: Boolean = false,
)

/** Teil des automatischen Kontexts. */
enum class AgentContextPart { CURRENT_FILE, OPEN_TABS, RELATED_FILES, PROJECT_FILES, PROBLEMS, GIT_STATUS }

/** Ein gebauter Abschnitt des automatischen Kontexts. */
data class AgentContextSection(val part: AgentContextPart, val title: String, val body: String) {
    /** Grobe Schätzung der Token (4 Zeichen je Token). */
    val approxTokens: Int get() = (body.length + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN

    private companion object {
        const val CHARS_PER_TOKEN = 4
    }
}

/** Quellen für den automatischen Kontext; alle optional. */
data class AgentContextSources(
    val workspace: AgentWorkspace,
    val ide: AgentIdeState? = null,
    val git: AgentGit? = null,
    val problems: suspend () -> List<AgentDiagnostic> = { emptyList() },
)

/** Baut den automatischen Kontext einer Nachricht aus den [AgentContextSettings]. */
object AgentAutoContext {
    private const val MAX_FILE_CHARS = 12_000
    private const val MAX_PROJECT_FILES = 300
    private const val MAX_RELATED = 15
    private const val MAX_PROBLEMS = 30
    private const val MAX_INDEX = 5_000
    private const val MIN_STEM = 3
    private const val NL = "\n"
    private const val FENCE = "```"
    private const val OPEN = "<ide-context>"
    private const val CLOSE = "</ide-context>"
    private val SUFFIXES = listOf(
        "ViewModel", "Screen", "Contract", "Route", "Test", "Tests", "Impl", "Repository", "UseCase", "Activity",
        "Fragment", "Module",
    )

    /** Abschnitte für [settings]; Teile ohne Inhalt fehlen. [skipPaths] sind schon per `@file:` angehängt. */
    suspend fun sections(
        settings: AgentContextSettings,
        sources: AgentContextSources,
        skipPaths: Set<String> = emptySet(),
    ): List<AgentContextSection> {
        val editor = runCatching { sources.ide?.editor() }.getOrNull()
        val result = mutableListOf<AgentContextSection>()
        if (settings.currentFile) currentFile(editor, skipPaths)?.let(result::add)
        if (settings.openTabs) openTabs(editor)?.let(result::add)
        if (settings.relatedFiles) related(editor, sources.workspace)?.let(result::add)
        if (settings.projectFiles) projectFiles(sources.workspace)?.let(result::add)
        if (settings.problems) problems(sources.problems)?.let(result::add)
        if (settings.gitStatus) gitStatus(sources.git)?.let(result::add)
        return result
    }

    /** Text für den Prompt (leer ohne Abschnitte). */
    fun render(sections: List<AgentContextSection>): String =
        if (sections.isEmpty()) {
            ""
        } else {
            (listOf(OPEN) + sections.map { "[${it.title}]$NL${it.body}" } + CLOSE).joinToString(NL + NL)
        }

    /** Entfernt einen vorangestellten Kontextblock aus [message] (Anzeige gespeicherter Verläufe). */
    fun strip(message: String): String {
        if (!message.startsWith(OPEN)) return message
        val end = message.indexOf(CLOSE)
        return if (end < 0) message else message.substring(end + CLOSE.length).trimStart()
    }

    private fun currentFile(editor: AgentEditorState?, skip: Set<String>): AgentContextSection? {
        val path = editor?.activePath?.takeIf { it !in skip } ?: return null
        val text = editor.activeText
        val body = when {
            text == null -> "(Inhalt nicht verfügbar)"
            text.length > MAX_FILE_CHARS -> listOf(FENCE, text.take(MAX_FILE_CHARS), "… (gekürzt)", FENCE).joinToString(NL)
            else -> listOf(FENCE, text, FENCE).joinToString(NL)
        }
        return AgentContextSection(AgentContextPart.CURRENT_FILE, "Aktive Datei: $path", body)
    }

    private fun openTabs(editor: AgentEditorState?): AgentContextSection? {
        val tabs = editor?.openPaths?.takeIf { it.isNotEmpty() } ?: return null
        return AgentContextSection(AgentContextPart.OPEN_TABS, "Offene Tabs", tabs.joinToString(NL))
    }

    private suspend fun related(editor: AgentEditorState?, ws: AgentWorkspace): AgentContextSection? {
        val active = editor?.activePath ?: return null
        val files = ws.listFiles("", MAX_INDEX).orEmpty().map { it.path }
        val found = relatedPaths(active, files)
        return if (found.isEmpty()) null else AgentContextSection(AgentContextPart.RELATED_FILES, "Verwandte Dateien", found.joinToString(NL))
    }

    /** Dateien mit gleichem Namensstamm, danach Dateien im selben Ordner wie [active] (ohne [active]). */
    fun relatedPaths(active: String, files: List<String>): List<String> {
        val dir = active.substringBeforeLast('/', "")
        val stem = stemOf(active.substringAfterLast('/').substringBefore('.'))
        val sameStem = files.filter { f ->
            f != active && stem.length >= MIN_STEM && stemOf(f.substringAfterLast('/').substringBefore('.')) == stem
        }
        val siblings = files.filter { it != active && it.substringBeforeLast('/', "") == dir }
        return (sameStem + siblings).distinct().take(MAX_RELATED)
    }

    private tailrec fun stemOf(name: String): String {
        val suffix = SUFFIXES.firstOrNull { name.endsWith(it) && name.length > it.length } ?: return name
        return stemOf(name.removeSuffix(suffix))
    }

    private suspend fun projectFiles(ws: AgentWorkspace): AgentContextSection? {
        val files = ws.listFiles("", MAX_PROJECT_FILES + 1)?.takeIf { it.isNotEmpty() } ?: return null
        val lines = files.take(MAX_PROJECT_FILES).map { it.path } +
            listOfNotNull("… (weitere Dateien)".takeIf { files.size > MAX_PROJECT_FILES })
        return AgentContextSection(AgentContextPart.PROJECT_FILES, "Projektdateien", lines.joinToString(NL))
    }

    private suspend fun problems(source: suspend () -> List<AgentDiagnostic>): AgentContextSection? {
        val list = runCatching { source() }.getOrDefault(emptyList()).takeIf { it.isNotEmpty() } ?: return null
        val body = list.take(MAX_PROBLEMS).joinToString(NL) { "${it.path}:${it.line}: ${it.severity.name} ${it.message}" }
        return AgentContextSection(AgentContextPart.PROBLEMS, "Probleme (${list.size})", body)
    }

    private suspend fun gitStatus(git: AgentGit?): AgentContextSection? {
        val status = git?.let { runCatching { it.status() }.getOrNull() }?.takeIf { it.isNotBlank() } ?: return null
        return AgentContextSection(AgentContextPart.GIT_STATUS, "Git-Status", status)
    }
}
