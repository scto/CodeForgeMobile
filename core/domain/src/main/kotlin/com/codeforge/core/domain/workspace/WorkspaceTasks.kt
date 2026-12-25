/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.workspace

import com.codeforge.core.domain.config.IdeConfigParser
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/** Art einer Aufgabe bzw. Start-Konfiguration. */
enum class WorkspaceRunType {
    /** Shell-Befehl im Terminal. */
    SHELL,

    /** Gradle-Aufgabe im Build-Panel (`task`, z. B. `:app:assembleDebug`). */
    GRADLE,
}

/**
 * Aufgabe (Vorbild VS Code `tasks.json`): [command] (Shell) oder [task] (Gradle), Arbeitsordner [cwd] (absolut),
 * Gruppe [group] (`build`, `test`, `run` …), Umgebung [env]; [source] ist die Datei, aus der sie stammt.
 */
data class WorkspaceTask(
    val label: String,
    val type: WorkspaceRunType,
    val command: String = "",
    val task: String = "",
    val cwd: String,
    val group: String? = null,
    val env: Map<String, String> = emptyMap(),
    val source: String = "",
)

/**
 * Start-Konfiguration (Vorbild VS Code `launch.json`): wie eine Aufgabe, optional mit [preLaunchTask] (Label einer
 * Aufgabe, die vorher läuft).
 */
data class LaunchConfiguration(
    val name: String,
    val type: WorkspaceRunType,
    val command: String = "",
    val task: String = "",
    val cwd: String,
    val env: Map<String, String> = emptyMap(),
    val preLaunchTask: String? = null,
    val source: String = "",
)

/**
 * Liest Aufgaben und Start-Konfigurationen eines Workspace:
 *
 * - Workspace-Ebene: `tasks`/`launch` der Workspace-Datei bzw. der `.codeforge/workspace.json` des Ordners
 *   (Arbeitsordner relativ zum Hauptordner)
 * - Ordner-Ebene: `<ordner>/.codeforge/tasks.json` (`{ "tasks": [...] }`) und `launch.json`
 *   (`{ "configurations": [...] }`), relativ zum jeweiligen Ordner
 *
 * Platzhalter: `${workspaceFolder}` (Ordner der Quelle), `${primaryFolder}` (Hauptordner), `${file}` (aktive Datei).
 */
object WorkspaceTasks {
    /** Datei der Ordner-Aufgaben. */
    const val TASKS_FILE = ".codeforge/tasks.json"

    /** Datei der Ordner-Start-Konfigurationen. */
    const val LAUNCH_FILE = ".codeforge/launch.json"

    /** Vorlage für `tasks.json`. */
    val TASKS_TEMPLATE = """
        |// Aufgaben dieses Ordners (Befehlspalette: „Aufgabe ausführen“). type: "shell" (Terminal) oder "gradle" (Build-Panel).
        |// Platzhalter: ${'$'}{workspaceFolder}, ${'$'}{primaryFolder}, ${'$'}{file}
        |{
        |  "tasks": [
        |    { "label": "Debug-APK bauen", "type": "gradle", "task": ":app:assembleDebug", "group": "build" },
        |    { "label": "Tests", "type": "gradle", "task": "test", "group": "test" },
        |    { "label": "Git-Status", "type": "shell", "command": "git status" }
        |  ]
        |}
        |
    """.trimMargin()

    /** Vorlage für `launch.json`. */
    val LAUNCH_TEMPLATE = """
        |// Start-Konfigurationen dieses Ordners (Befehlspalette: „Start-Konfiguration ausführen“).
        |{
        |  "configurations": [
        |    { "name": "App installieren", "type": "gradle", "task": ":app:installDebug", "preLaunchTask": "Debug-APK bauen" }
        |  ]
        |}
        |
    """.trimMargin()

    private const val TASKS = "tasks"
    private const val COMMAND = "command"
    private const val TASK = "task"
    private const val LAUNCH = "launch"
    private const val CONFIGURATIONS = "configurations"

    /** Aufgaben aus [workspaceText] (Workspace-Ebene) und den Ordnerdateien aller [session]-Ordner. */
    fun tasks(session: WorkspaceSession, workspaceText: String?, workspaceSource: String, read: (File) -> String?): List<WorkspaceTask> {
        val own = array(workspaceText, TASKS).mapNotNull { task(it, session.primary, session.primary, workspaceSource) }
        val perFolder = session.folders.flatMap { f ->
            val file = File(f.path, TASKS_FILE)
            array(read(file), TASKS).mapNotNull { task(it, f.path, session.primary, file.path) }
        }
        return (own + perFolder).distinctBy { it.label }
    }

    /** Start-Konfigurationen, aufgebaut wie [tasks]. */
    fun launches(session: WorkspaceSession, workspaceText: String?, workspaceSource: String, read: (File) -> String?): List<LaunchConfiguration> {
        val own = array(workspaceText, LAUNCH).mapNotNull { launch(it, session.primary, session.primary, workspaceSource) }
        val perFolder = session.folders.flatMap { f ->
            val file = File(f.path, LAUNCH_FILE)
            array(read(file), CONFIGURATIONS).mapNotNull { launch(it, f.path, session.primary, file.path) }
        }
        return (own + perFolder).distinctBy { it.name }
    }

    /** Ersetzt die Platzhalter in [text]. */
    fun expand(text: String, folder: String, primary: String, activeFile: String?): String = text
        .replace("\${workspaceFolder}", folder)
        .replace("\${primaryFolder}", primary)
        .replace("\${file}", activeFile.orEmpty())

    /** Shell-Zeile für das Terminal: in den Arbeitsordner wechseln, Umgebung setzen, Befehl ausführen. */
    fun shellLine(cwd: String, env: Map<String, String>, command: String): String {
        val exports = env.entries.joinToString("") { (k, v) -> "export $k=${quote(v)}; " }
        return "cd ${quote(cwd)} && $exports$command"
    }

    private fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    private fun task(e: JsonElement, folder: String, primary: String, source: String): WorkspaceTask? {
        val o = e as? JsonObject ?: return null
        val label = o.str("label") ?: return null
        val type = typeOf(o)
        val command = o.str(COMMAND).orEmpty()
        val task = o.str(TASK).orEmpty()
        if (command.isBlank() && task.isBlank()) return null
        return WorkspaceTask(
            label = label,
            type = type,
            command = expand(command, folder, primary, null),
            task = task,
            cwd = cwdOf(o, folder, primary),
            group = o.str("group"),
            env = o.env(folder, primary),
            source = source,
        )
    }

    private fun launch(e: JsonElement, folder: String, primary: String, source: String): LaunchConfiguration? {
        val o = e as? JsonObject ?: return null
        val name = o.str("name") ?: return null
        val command = o.str(COMMAND).orEmpty()
        val task = o.str(TASK).orEmpty()
        val pre = o.str("preLaunchTask")
        if (command.isBlank() && task.isBlank() && pre == null) return null
        return LaunchConfiguration(
            name = name,
            type = typeOf(o),
            command = expand(command, folder, primary, null),
            task = task,
            cwd = cwdOf(o, folder, primary),
            env = o.env(folder, primary),
            preLaunchTask = pre,
            source = source,
        )
    }

    private fun typeOf(o: JsonObject): WorkspaceRunType =
        if (o.str("type").equals("gradle", ignoreCase = true) || (o.str(COMMAND) == null && o.str(TASK) != null)) {
            WorkspaceRunType.GRADLE
        } else {
            WorkspaceRunType.SHELL
        }

    private fun cwdOf(o: JsonObject, folder: String, primary: String): String {
        val raw = o.str("cwd")?.let { expand(it, folder, primary, null) } ?: return folder
        return CfmWorkspaceFile.resolve(File(folder), raw)
    }

    private fun JsonObject.env(folder: String, primary: String): Map<String, String> =
        (this["env"] as? JsonObject).orEmpty().mapNotNull { (k, v) ->
            (v as? JsonPrimitive)?.contentOrNull?.let { k to expand(it, folder, primary, null) }
        }.toMap()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun array(text: String?, key: String): List<JsonElement> =
        (text?.let(IdeConfigParser::parseObject)?.get(key) as? JsonArray).orEmpty()
}
