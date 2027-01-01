/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 *
 * [AptSourceRepository] über die Dateien von apt in `$PREFIX/etc/apt` (die App besitzt das Präfix, kein Skript nötig).
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSources
import com.codeforge.core.domain.repository.AptSourceRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Paketquellen der Termux-Umgebung. */
@Singleton
class TermuxAptSourceRepository internal constructor(private val etcApt: () -> File) : AptSourceRepository {

    private val lock = Mutex()

    override val isEditable: Boolean
        get() = !UbuntuEnvironment.isActive && TermuxEnvironment.isBootstrapInstalled()

    @Inject constructor() : this({ File(TermuxEnvironment.prefix, "etc/apt") })

    override suspend fun list(): Result<List<AptSource>> = onIo {
        val dir = etcApt()
        val main = File(dir, MAIN_FILE).takeIf { it.isFile }?.let { AptSources.parse(AptSources.MAIN_ID, it.readText()) }
        val others = File(dir, LIST_DIR).listFiles { f -> f.isFile && f.name.endsWith(LIST_EXT) }.orEmpty()
            .sortedBy { it.name }
            .mapNotNull { f -> AptSources.parse(f.name.removeSuffix(LIST_EXT), f.readText()) }
        listOfNotNull(main ?: AptSources.main.copy(enabled = false)) + others
    }

    override suspend fun save(source: AptSource, previousId: String?): Result<Unit> = onIo {
        require(source.isMain || AptSources.isValidId(source.id)) { "Ungültige Kennung: ${source.id}" }
        AptSources.validate(source)?.let { error(it.name) }
        val target = fileOf(source.id)
        target.parentFile?.mkdirs()
        // Erst schreiben, dann umbenennen: apt liest nie eine halbe Datei.
        val tmp = File(target.parentFile, ".${target.name}.tmp")
        tmp.writeText(AptSources.render(source))
        check(tmp.renameTo(target)) { "Konnte ${target.path} nicht schreiben" }
        if (previousId != null && previousId != source.id && previousId != AptSources.MAIN_ID) {
            fileOf(previousId).delete()
        }
    }

    override suspend fun delete(id: String): Result<Unit> = onIo {
        require(id != AptSources.MAIN_ID) { "Das Haupt-Repo kann nicht gelöscht werden" }
        require(AptSources.isValidId(id)) { "Ungültige Kennung: $id" }
        val f = fileOf(id)
        check(!f.exists() || f.delete()) { "Konnte ${f.path} nicht löschen" }
    }

    private fun fileOf(id: String): File =
        if (id == AptSources.MAIN_ID) File(etcApt(), MAIN_FILE) else File(etcApt(), "$LIST_DIR/$id$LIST_EXT")

    private suspend fun <T> onIo(block: () -> T): Result<T> =
        withContext(Dispatchers.IO) { lock.withLock { runCatching(block) } }

    private companion object {
        const val MAIN_FILE = "sources.list"
        const val LIST_DIR = "sources.list.d"
        const val LIST_EXT = ".list"
    }
}
