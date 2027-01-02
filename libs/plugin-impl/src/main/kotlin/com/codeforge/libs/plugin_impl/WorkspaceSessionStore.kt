// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.config.IdeConfigParser
import com.codeforge.core.domain.config.JsoncEdit
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.workspace.CfmWorkspaceFile
import com.codeforge.core.domain.workspace.WorkspaceFolderRef
import com.codeforge.core.domain.workspace.WorkspaceSession
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hält den geöffneten Workspace: Workspace-Datei (`*.cfm-workspace`, Ordner gleichrangig) oder einzelner Ordner
 * (zusätzliche Ordner aus `.codeforge/workspace.json → folders`). Ändert sich die Datei (Bearbeiten im Editor), wird
 * sie beim nächsten Zugriff neu gelesen.
 */
@Singleton
class WorkspaceSessionStore internal constructor(private val home: File) : WorkspaceSessionRepository {

    private val _current = MutableStateFlow<WorkspaceSession?>(null)
    private var stamp: Long = 0L

    override val current: StateFlow<WorkspaceSession?> = _current.asStateFlow()
    override val defaultDirectory: String get() = File(home, "$DIR/workspaces").path

    @Inject constructor() : this(File(TermuxEnvironment.home))

    @Synchronized
    override fun sessionFor(root: String?): WorkspaceSession? {
        if (root.isNullOrBlank()) return null
        val cur = _current.value
        return if (cur != null && cur.primary == normalize(root)) refreshed(cur) else openFolder(root)
    }

    @Synchronized
    override fun openFolder(path: String): WorkspaceSession {
        val root = normalize(path)
        val session = WorkspaceSession(null, listOf(WorkspaceFolderRef(root)) + extraFolders(root))
        stamp = stampOf(session)
        _current.value = session
        return session
    }

    override suspend fun openWorkspace(file: String): Result<WorkspaceSession> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(file).absoluteFile
            if (!f.isFile) throw IOException("Workspace-Datei fehlt: ${f.path}")
            val session = load(f) ?: throw IOException("Workspace ${f.name} hat keinen vorhandenen Ordner")
            synchronized(this@WorkspaceSessionStore) {
                stamp = stampOf(session)
                _current.value = session
            }
            session
        }
    }

    override suspend fun createWorkspace(file: String, folders: List<String>): Result<WorkspaceSession> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(withExtension(file)).absoluteFile
            if (f.exists()) throw IOException("Datei gibt es schon: ${f.path}")
            val refs = folders.map { WorkspaceFolderRef(normalize(it)) }.distinctBy { it.path }.filter { File(it.path).isDirectory }
            if (refs.isEmpty()) throw IOException("Mindestens ein vorhandener Ordner nötig")
            f.parentFile?.mkdirs()
            f.writeText(CfmWorkspaceFile.render(refs, f))
            f.path
        }.mapCatching { openWorkspace(it).getOrThrow() }
    }

    override suspend fun saveAs(file: String): Result<WorkspaceSession> {
        val cur = _current.value ?: return Result.failure(IOException(NO_WORKSPACE))
        return createWorkspace(file, cur.folders.map { it.path })
    }

    override suspend fun addFolder(path: String): Result<WorkspaceSession> = changeFolders { cur ->
        val dir = normalize(path)
        if (!File(dir).isDirectory) throw IOException("Kein Ordner: $dir")
        if (cur.folders.any { it.path == dir }) throw IOException("Ordner ist schon im Workspace: $dir")
        cur.folders + WorkspaceFolderRef(dir)
    }

    override suspend fun removeFolder(path: String): Result<WorkspaceSession> = changeFolders { cur ->
        val dir = normalize(path)
        if (dir == cur.primary) throw IOException("Der Hauptordner bleibt im Workspace")
        val rest = cur.folders.filterNot { it.path == dir }
        if (rest.size == cur.folders.size) throw IOException("Ordner nicht im Workspace: $dir")
        rest
    }

    override fun stateDir(session: WorkspaceSession): File = session.file?.let { File(home, "$DIR/workspaceStorage/${hash(it)}") }
        ?: File(session.primary, STATE_DIR)

    // Ordner schreiben: Workspace-Datei (alle Ordner) bzw. workspace.json des Ordners (nur die zusätzlichen).
    private suspend fun changeFolders(change: (WorkspaceSession) -> List<WorkspaceFolderRef>): Result<WorkspaceSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cur = _current.value ?: throw IOException(NO_WORKSPACE)
                val next = change(cur)
                val target = File(cur.file ?: File(cur.primary, WORKSPACE_JSON).path)
                val value = if (cur.file != null) {
                    CfmWorkspaceFile.foldersJson(next, target)
                } else {
                    JsonArray(next.drop(1).map { JsonPrimitive(CfmWorkspaceFile.relativize(it.path, File(cur.primary))) })
                }
                val text = target.takeIf { it.isFile }?.readText() ?: "{}\n"
                val updated = JsoncEdit.set(text, listOf(FOLDERS), value) ?: throw IOException("${target.name} ist kein gültiges JSON")
                target.parentFile?.mkdirs()
                target.writeText(updated)
                val session = WorkspaceSession(cur.file, next)
                synchronized(this@WorkspaceSessionStore) {
                    stamp = stampOf(session)
                    _current.value = session
                }
                session
            }
        }

    private fun refreshed(cur: WorkspaceSession): WorkspaceSession {
        val now = stampOf(cur)
        if (now == stamp) return cur
        stamp = now
        // Workspace-Datei gelöscht, umbenannt oder ohne vorhandenen Ordner: als einzelner Hauptordner weiter.
        val next = cur.file?.let { load(File(it)) } ?: WorkspaceSession(null, listOf(cur.folders.first()) + extraFolders(cur.primary))
        _current.value = next
        return next
    }

    private fun load(file: File): WorkspaceSession? {
        val text = runCatching { file.takeIf { it.isFile }?.readText() }.getOrNull() ?: return null
        val folders = CfmWorkspaceFile.folders(text, file).filter { File(it.path).isDirectory }
        return if (folders.isEmpty()) null else WorkspaceSession(file.path, folders)
    }

    private fun extraFolders(root: String): List<WorkspaceFolderRef> {
        // settings.json des Projekts; vor der Übernahme noch die frühere workspace.json.
        val file = listOf(WORKSPACE_JSON, LEGACY_JSON).map { File(root, it) }.firstOrNull { it.isFile }
        val text = runCatching { file?.readText() }.getOrNull() ?: return emptyList()
        val folders = IdeConfigParser.parseSettings(text, root).folders
        return WorkspaceFolders.resolve(root, folders).map { WorkspaceFolderRef(it.path) }
    }

    private fun stampOf(session: WorkspaceSession): Long {
        val f = File(session.file ?: File(session.primary, WORKSPACE_JSON).path)
        return if (f.isFile) f.lastModified() xor f.length() else -1L
    }

    private fun withExtension(file: String): String =
        if (CfmWorkspaceFile.isWorkspaceFile(file)) file else file + CfmWorkspaceFile.EXTENSION

    private fun normalize(path: String): String = File(path).absoluteFile.normalize().path

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }.take(HASH_LENGTH)

    private companion object {
        const val DIR = ".codeforge"
        const val STATE_DIR = ".cfm"
        const val FOLDERS = "folders"
        const val NO_WORKSPACE = "Kein Workspace geöffnet"
        const val HASH_LENGTH = 16
        val WORKSPACE_JSON = "${WorkspaceFolders.DIR}/${WorkspaceFolders.FILE}"
        val LEGACY_JSON = "${WorkspaceFolders.DIR}/${WorkspaceFolders.LEGACY_FILE}"
    }
}
