// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.JsoncEdit
import com.codeforge.core.domain.config.VsCodeWorkspace
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.config.WorkspaceProfiles
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeCommandInfo
import com.codeforge.core.domain.extension.ide.IdeEditorRequest
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Workspace-Befehle (`cfm.workspace.*`) wie in VS Code: Profile (offene Dateien + Werkbank je Projekt speichern und
 * wechseln), zusätzliche Wurzelordner (Multi-Root, `workspace.json → folders`) und Ordner-Einstellungen
 * (`<ordner>/.codeforge/workspace.json`).
 */
internal class WorkspaceCommands(
    private val host: IdeHost,
    private val config: IdeConfigRepository,
    private val projectRoot: () -> String?,
) {
    /** Meldet die Befehle über [add] an. */
    fun register(add: (IdeCommandInfo, IdeCommandHandler) -> Unit) {
        val name = mapOf(NAME to "Profilname")
        add(info("cfm.workspace.profile.save", "Workspace: Profil speichern (offene Dateien, Werkbank)", name)) { a -> save(a[NAME]) }
        add(info("cfm.workspace.profile.switch", "Workspace: Profil wechseln", mapOf(NAME to "Profilname (leer = Liste)"))) { a -> switch(a[NAME]) }
        add(info("cfm.workspace.profile.delete", "Workspace: Profil löschen", name)) { a -> delete(a[NAME]) }
        add(info("cfm.workspace.profile.list", "Workspace: Profile anzeigen")) { WorkspaceProfiles.summary(readProfiles()) }
        val path = mapOf(PATH to "Ordner (relativ zum Projekt oder absolut)")
        add(info("cfm.workspace.folder.add", "Workspace: Ordner hinzufügen (Multi-Root)", path)) { a -> addFolder(a[PATH]) }
        add(info("cfm.workspace.folder.remove", "Workspace: Ordner entfernen", path)) { a -> removeFolder(a[PATH]) }
        add(info("cfm.workspace.folder.list", "Workspace: Ordner anzeigen")) { listFolders() }
        add(
            info("cfm.workspace.folder.settings", "Workspace: Ordner-Einstellungen öffnen (workspace.json im Ordner)", mapOf(PATH to "Ordner (leer = Ordner der aktiven Datei)")),
        ) { a -> openFolderSettings(a[PATH]) }
        add(
            info("cfm.workspace.importVsCode", "Workspace: VS-Code-Workspace übernehmen (.code-workspace)", mapOf(PATH to "Datei (leer = aktive oder im Projekt)")),
        ) { a -> importCodeWorkspace(a[PATH]) }
    }

    private fun info(id: String, title: String, args: Map<String, String> = emptyMap()) = IdeCommandInfo(id, title, CATEGORY, args = args)

    private fun root(): String = projectRoot() ?: throw IOException(NO_PROJECT)

    private fun profilesFile(): File = File(root(), "${WorkspaceFolders.DIR}/${WorkspaceProfiles.FILE}")

    private fun readProfiles() = WorkspaceProfiles.parse(profilesFile().takeIf { it.isFile }?.readText())

    // ---- Profile ----

    private suspend fun save(rawName: String?): String = withContext(Dispatchers.IO) {
        val name = WorkspaceProfiles.cleanName(rawName) ?: throw IOException("Profilname fehlt")
        val snap = host.editor.snapshot.value
        val profile = WorkspaceProfiles.capture(
            root(), snap.openFiles, snap.path, config.config.value.workbench, LocalDateTime.now().format(STAMP),
            host.navigator.activeView,
        )
        val file = readProfiles()
        writeProfiles(file.copy(active = name, profiles = file.profiles + (name to profile)))
        "Profil „$name“ gespeichert (${profile.openFiles.size} Dateien)."
    }

    private suspend fun switch(rawName: String?): String {
        val file = withContext(Dispatchers.IO) { readProfiles() }
        val name = WorkspaceProfiles.cleanName(rawName) ?: return WorkspaceProfiles.summary(file)
        val profile = file.profiles[name] ?: throw IOException("Profil „$name“ nicht gefunden\n" + WorkspaceProfiles.summary(file))
        val root = root()
        // Werkbank des Profils in workspace.json (wirkt wie eine Projekteinstellung, Rail ordnet sich sofort neu).
        withContext(Dispatchers.IO) { writeWorkbench(WorkspaceProfiles.workbenchOf(profile)) }
        config.reload()
        // Ungespeichertes sichern, dann Dateien außerhalb des Profils schließen und die des Profils öffnen.
        host.editor.request(IdeEditorRequest.Save(null))
        val target = WorkspaceProfiles.filesToOpen(root, profile).filter { File(it).isFile }
        host.editor.snapshot.value.openFiles.filter { it !in target }.forEach { host.editor.request(IdeEditorRequest.Close(it)) }
        target.forEach { host.editor.request(IdeEditorRequest.Open(it)) }
        profile.activeView?.let { host.navigator.navigate(IdeNavTarget.SidebarView(it)) }
        withContext(Dispatchers.IO) { writeProfiles(file.copy(active = name)) }
        return "Profil „$name“ aktiv (${target.size} Dateien)."
    }

    private suspend fun delete(rawName: String?): String = withContext(Dispatchers.IO) {
        val name = WorkspaceProfiles.cleanName(rawName) ?: throw IOException("Profilname fehlt")
        val file = readProfiles()
        if (name !in file.profiles) throw IOException("Profil „$name“ nicht gefunden")
        writeProfiles(file.copy(active = file.active.takeIf { it != name }, profiles = file.profiles - name))
        "Profil „$name“ gelöscht."
    }

    private fun writeProfiles(file: com.codeforge.core.domain.config.WorkspaceProfileFile) {
        val f = profilesFile()
        f.parentFile?.mkdirs()
        f.writeText(WorkspaceProfiles.render(file))
    }

    private suspend fun writeWorkbench(wb: com.codeforge.core.domain.config.WorkbenchLayoutConfig) {
        val value = buildJsonObject {
            wb.layout?.let { put("layout", it) }
            wb.rail?.let { r -> put("rail", buildJsonArray { r.forEach { add(JsonPrimitive(it)) } }) }
            wb.hidden?.let { h -> put("hidden", buildJsonArray { h.sorted().forEach { add(JsonPrimitive(it)) } }) }
        }
        editWorkspace { text -> JsoncEdit.set(text, listOf(WORKBENCH), value) }
    }

    // ---- Ordner (Multi-Root) ----

    private suspend fun addFolder(raw: String?): String {
        val root = root()
        val path = raw?.trim()?.takeIf { it.isNotEmpty() } ?: throw IOException("Ordner fehlt")
        val dir = WorkspaceFolders.resolve(root, listOf(path)).firstOrNull() ?: throw IOException("Kein Ordner: $path")
        val current = currentFolders()
        if (current.any { WorkspaceFolders.resolve(root, listOf(it)).firstOrNull() == dir }) return "Ordner ist schon im Workspace: $dir"
        writeFolders(current + path)
        return "Ordner hinzugefügt: $dir"
    }

    private suspend fun removeFolder(raw: String?): String {
        val root = root()
        val path = raw?.trim()?.takeIf { it.isNotEmpty() } ?: throw IOException("Ordner fehlt")
        val dir = WorkspaceFolders.resolve(root, listOf(path)).firstOrNull()
        val current = currentFolders()
        val rest = current.filterNot { it == path || (dir != null && WorkspaceFolders.resolve(root, listOf(it)).firstOrNull() == dir) }
        if (rest.size == current.size) throw IOException("Ordner nicht im Workspace: $path")
        writeFolders(rest)
        return "Ordner entfernt: $path"
    }

    private fun listFolders(): String {
        val root = root()
        val dirs = WorkspaceFolders.resolve(root, config.config.value.folders)
        return (listOf("Projekt: $root") + dirs.map { "Ordner: ${it.path}" }).joinToString("\n")
    }

    private fun currentFolders(): List<String> {
        val text = config.workspaceFile()?.let(::File)?.takeIf { it.isFile }?.readText() ?: return emptyList()
        val obj = com.codeforge.core.domain.config.IdeConfigParser.parseObject(text) ?: return emptyList()
        return (obj["folders"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
    }

    private suspend fun writeFolders(folders: List<String>) {
        editWorkspace { text -> JsoncEdit.set(text, listOf(FOLDERS), JsonArray(folders.map(::JsonPrimitive))) }
    }

    private suspend fun editWorkspace(change: (String) -> String?) {
        val path = config.ensureFile(config.workspaceFile() ?: throw IOException(NO_PROJECT))
        withContext(Dispatchers.IO) {
            val f = File(path)
            val updated = change(f.readText()) ?: throw IOException("workspace.json ist kein gültiges JSON")
            f.writeText(updated)
        }
        config.reload()
        host.fileSync.notifyDirectoryChange(File(path).parent.orEmpty())
    }

    // ---- VS-Code-Workspace ----

    private suspend fun importCodeWorkspace(raw: String?): String {
        val root = root()
        val source = listOfNotNull(
            raw?.trim()?.takeIf { it.isNotEmpty() }?.let { p -> if (p.startsWith("/")) File(p) else File(root, p) },
            host.editor.snapshot.value.path?.takeIf { it.endsWith(VsCodeWorkspace.EXTENSION) }?.let(::File),
        ).firstOrNull { it.isFile }
            ?: withContext(Dispatchers.IO) { File(root).listFiles { f -> f.name.endsWith(VsCodeWorkspace.EXTENSION) }?.minByOrNull { it.name } }
            ?: throw IOException("Keine ${VsCodeWorkspace.EXTENSION}-Datei gefunden (im Editor öffnen oder Pfad angeben)")
        val path = config.ensureFile(config.workspaceFile() ?: throw IOException(NO_PROJECT))
        val result = withContext(Dispatchers.IO) {
            val target = File(path)
            val r = VsCodeWorkspace.migrate(source.readText(), source.absoluteFile.parentFile, root, target.readText())
            target.copyTo(File(target.path + ".bak"), overwrite = true)
            target.writeText(r.workspaceJson)
            r
        }
        config.reload()
        host.fileSync.notifyExternalChange(listOf(path))
        return "Übernommen aus ${source.name}: ${result.folders.size} Ordner, ${result.mapped.size} Einstellungen" +
            if (result.unmapped.isEmpty()) "." else ", ${result.unmapped.size} unter \"vscode\" abgelegt."
    }

    // ---- Ordner-Einstellungen ----

    private suspend fun openFolderSettings(raw: String?): String? {
        val root = root()
        val dir = raw?.trim()?.takeIf { it.isNotEmpty() }?.let { p -> if (p.startsWith("/")) File(p) else File(root, p) }
            ?: host.editor.snapshot.value.path?.let { File(it).parentFile }
            ?: throw IOException("Keine aktive Datei – Ordner angeben")
        if (!dir.isDirectory) throw IOException("Kein Ordner: ${dir.path}")
        if (dir.absoluteFile.normalize() == File(root).absoluteFile.normalize()) {
            return open(config.workspaceFile()!!)
        }
        val file = File(dir, "${WorkspaceFolders.DIR}/${WorkspaceFolders.FILE}")
        withContext(Dispatchers.IO) {
            if (!file.isFile) {
                file.parentFile?.mkdirs()
                file.writeText(FOLDER_TEMPLATE)
            }
        }
        return open(file.path)
    }

    private suspend fun open(path: String): String? =
        if (host.editor.request(IdeEditorRequest.Open(path))) null else "Datei: $path"

    private companion object {
        const val CATEGORY = "Workspace"
        const val NO_PROJECT = "Kein Projekt geöffnet"
        const val NAME = "name"
        const val PATH = "path"
        const val WORKBENCH = "workbench"
        const val FOLDERS = "folders"
        val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        val FOLDER_TEMPLATE = """
            // Ordner-Einstellungen: gelten für Dateien in diesem Ordner und haben Vorrang vor der workspace.json des
            // Projekts (wie die Ordner-Ebene in VS Code). Gleiche Abschnitte: plugins, lsp, tools, editor.
            {
              "plugins": {},
              "lsp": {},
              "tools": { "paths": {}, "env": {}, "path": [] }
            }
        """.trimIndent() + "\n"
    }
}
