// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeCommandInfo
import com.codeforge.core.domain.extension.ide.IdeEditorRequest
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.core.domain.workspace.LaunchConfiguration
import com.codeforge.core.domain.workspace.WorkspaceRunType
import com.codeforge.core.domain.workspace.WorkspaceSession
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.core.domain.workspace.WorkspaceTask
import com.codeforge.core.domain.workspace.WorkspaceTasks
import com.codeforge.core.domain.workspace.WorkspaceTrustRepository
import com.codeforge.core.navigation.TestRunRequestBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Aufgaben und Start-Konfigurationen des Workspace (`cfm.task.*`, `cfm.launch.*`, Vorbild VS Code): Shell-Aufgaben
 * laufen im Terminal, Gradle-Aufgaben im Build-Panel des Hauptordners.
 */
internal class TaskCommands(
    private val host: IdeHost,
    private val config: IdeConfigRepository,
    private val sessions: WorkspaceSessionRepository,
    private val testRuns: TestRunRequestBridge,
    private val projectRoot: () -> String?,
    private val trust: WorkspaceTrustRepository,
) {
    /** Meldet die Befehle über [add] an. */
    fun register(add: (IdeCommandInfo, IdeCommandHandler) -> Unit) {
        add(info("cfm.task.run", "Aufgabe ausführen", mapOf(LABEL to "Name der Aufgabe (leer = Liste)"))) { a -> runTask(a[LABEL]) }
        add(info("cfm.task.build", "Standard-Build-Aufgabe ausführen (group: build)")) { runGroup(BUILD) }
        add(info("cfm.task.test", "Standard-Test-Aufgabe ausführen (group: test)")) { runGroup(TEST) }
        add(info("cfm.task.list", "Aufgaben anzeigen")) { listTasks() }
        add(info("cfm.task.configure", "Aufgaben konfigurieren (tasks.json)")) { configure(WorkspaceTasks.TASKS_FILE, WorkspaceTasks.TASKS_TEMPLATE) }
        add(info("cfm.launch.run", "Start-Konfiguration ausführen", mapOf(NAME to "Name (leer = Liste)"), LAUNCH_CATEGORY)) { a -> runLaunch(a[NAME]) }
        add(info("cfm.launch.list", "Start-Konfigurationen anzeigen", category = LAUNCH_CATEGORY)) { listLaunches() }
        add(info("cfm.launch.configure", "Start-Konfigurationen bearbeiten (launch.json)", category = LAUNCH_CATEGORY)) {
            configure(WorkspaceTasks.LAUNCH_FILE, WorkspaceTasks.LAUNCH_TEMPLATE)
        }
    }

    private fun info(id: String, title: String, args: Map<String, String> = emptyMap(), category: String = CATEGORY) =
        IdeCommandInfo(id, title, category, args = args)

    private fun session(): WorkspaceSession = sessions.sessionFor(projectRoot()) ?: throw IOException("Kein Projekt geöffnet")

    private suspend fun tasks(): List<WorkspaceTask> = withContext(Dispatchers.IO) {
        val ws = config.workspaceFile()
        WorkspaceTasks.tasks(session(), ws?.let(::readOrNull), ws.orEmpty(), ::readOrNull)
    }

    private suspend fun launches(): List<LaunchConfiguration> = withContext(Dispatchers.IO) {
        val ws = config.workspaceFile()
        WorkspaceTasks.launches(session(), ws?.let(::readOrNull), ws.orEmpty(), ::readOrNull)
    }

    private fun readOrNull(path: String): String? = File(path).takeIf { it.isFile }?.readText()

    private fun readOrNull(file: File): String? = file.takeIf { it.isFile }?.readText()

    private suspend fun runTask(label: String?): String {
        val all = tasks()
        val name = label?.trim().orEmpty()
        if (name.isEmpty()) return summary(all.map { describe(it) }, NO_TASKS)
        val task = all.firstOrNull { it.label.equals(name, ignoreCase = true) } ?: throw IOException("Aufgabe „$name“ nicht gefunden")
        return run(spec(task), task.label)
    }

    private suspend fun runGroup(group: String): String {
        val task = tasks().firstOrNull { it.group.equals(group, ignoreCase = true) }
            ?: throw IOException("""Keine Aufgabe mit "group": "$group" – „Aufgaben konfigurieren“ legt eine an.""")
        return run(spec(task), task.label)
    }

    private suspend fun runLaunch(raw: String?): String {
        val all = launches()
        val name = raw?.trim().orEmpty()
        if (name.isEmpty()) return summary(all.map { "${it.name} (${it.type.name.lowercase()})" }, NO_LAUNCHES)
        val launch = all.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: throw IOException("Start-Konfiguration „$name“ nicht gefunden")
        val pre = launch.preLaunchTask?.let { p -> tasks().firstOrNull { it.label.equals(p, ignoreCase = true) } ?: throw IOException("preLaunchTask „$p“ fehlt") }
        return when {
            pre == null -> {
                run(spec(launch), launch.name)
            }
            // Beide Gradle: ein Aufruf, Gradle führt die Aufgaben nacheinander aus.
            pre.type == WorkspaceRunType.GRADLE && launch.type == WorkspaceRunType.GRADLE -> {
                run(spec(launch).copy(task = "${pre.task} ${launch.task}".trim()), launch.name)
            }
            else -> {
                // Gemischt: beides als Shell-Zeile nacheinander (Gradle über den Wrapper des Hauptordners).
                val line = listOf(shellOf(spec(pre)), shellOf(spec(launch)))
                ensureTrusted()
                host.navigator.navigate(IdeNavTarget.Terminal(line.joinToString(" && ") { "( $it )" }))
                "Start: ${launch.name} (vorher ${pre.label})"
            }
        }
    }

    // Was ausgeführt wird (Aufgabe oder Start-Konfiguration).
    private data class RunSpec(val type: WorkspaceRunType, val task: String, val command: String, val cwd: String, val env: Map<String, String>)

    private fun spec(t: WorkspaceTask) = RunSpec(t.type, t.task, t.command, t.cwd, t.env)

    private fun spec(l: LaunchConfiguration) = RunSpec(l.type, l.task, l.command, l.cwd, l.env)

    // Eingeschränkter Modus: Aufgaben und Start-Konfigurationen eines fremden Workspace laufen erst nach Vertrauen.
    private fun ensureTrusted() {
        if (!trust.isTrusted(session())) throw IOException(RESTRICTED)
    }

    private suspend fun run(spec: RunSpec, title: String): String {
        ensureTrusted()
        if (spec.type == WorkspaceRunType.GRADLE && spec.command.isBlank()) {
            testRuns.requestRunTest(gradleCommand = spec.task)
            host.navigator.navigate(IdeNavTarget.BuildPanel)
        } else {
            host.navigator.navigate(IdeNavTarget.Terminal(shellOf(spec)))
        }
        return "Gestartet: $title"
    }

    private fun shellOf(spec: RunSpec): String {
        val active = host.editor.snapshot.value.path
        val cmd = when {
            spec.command.isNotBlank() -> WorkspaceTasks.expand(spec.command, spec.cwd, session().primary, active)
            spec.type == WorkspaceRunType.GRADLE -> "./gradlew ${spec.task}"
            else -> spec.task
        }
        return WorkspaceTasks.shellLine(spec.cwd, spec.env, cmd)
    }

    private suspend fun listTasks(): String = summary(tasks().map { describe(it) }, NO_TASKS)

    private suspend fun listLaunches(): String =
        summary(launches().map { l -> "${l.name} – ${l.task.ifBlank { l.command }}" + (l.preLaunchTask?.let { " (vorher $it)" } ?: "") }, NO_LAUNCHES)

    private fun describe(t: WorkspaceTask): String =
        "${t.label}${t.group?.let { " [$it]" }.orEmpty()} – ${if (t.type == WorkspaceRunType.GRADLE) "gradle ${t.task}" else t.command}"

    private fun summary(lines: List<String>, empty: String): String = lines.joinToString("\n").ifBlank { empty }

    // Ordnerdatei im Hauptordner anlegen (Vorlage) und öffnen.
    private suspend fun configure(relative: String, template: String): String? {
        // Wer Aufgaben selbst anlegt, vertraut dem Workspace (sonst liefen sie im eingeschränkten Modus nicht).
        session().let { if (!trust.isDecided(it)) trust.setTrusted(it, true) }
        val file = File(session().primary, relative)
        withContext(Dispatchers.IO) {
            if (!file.isFile) {
                file.parentFile?.mkdirs()
                file.writeText(template)
            }
        }
        host.fileSync.notifyDirectoryChange(file.parent.orEmpty())
        return if (host.editor.request(IdeEditorRequest.Open(file.path))) null else "Datei: ${file.path}"
    }

    private companion object {
        const val CATEGORY = "Aufgaben"
        const val RESTRICTED = "Eingeschränkter Modus: Aufgaben laufen erst, wenn du dem Workspace vertraust (Workspace: Vertrauen)."
        const val LAUNCH_CATEGORY = "Start"
        const val LABEL = "label"
        const val NAME = "name"
        const val BUILD = "build"
        const val TEST = "test"
        const val NO_TASKS = "Keine Aufgaben – „Aufgaben konfigurieren“ legt .codeforge/tasks.json an."
        const val NO_LAUNCHES = "Keine Start-Konfigurationen – „Start-Konfigurationen bearbeiten“ legt .codeforge/launch.json an."
    }
}
