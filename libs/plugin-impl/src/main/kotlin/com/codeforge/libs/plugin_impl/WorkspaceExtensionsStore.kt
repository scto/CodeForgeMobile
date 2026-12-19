/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.WorkspaceExtensions
import com.codeforge.core.domain.repository.WorkspaceExtensionsRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Liest und schreibt `<projekt>/.codeforge/extensions.json` neben der `workspace.json` des offenen Projekts. */
@Singleton
class WorkspaceExtensionsStore @Inject constructor(private val config: IdeConfigRepository) : WorkspaceExtensionsRepository {

    override suspend fun load(): WorkspaceExtensions.Recommendations? = withContext(Dispatchers.IO) {
        file()?.let { f -> WorkspaceExtensions.parse(f.takeIf { it.isFile }?.readText()) }
    }

    override suspend fun setRecommended(pluginId: String, recommend: Boolean): Boolean = withContext(Dispatchers.IO) {
        val target = file() ?: return@withContext false
        runCatching {
            target.parentFile?.mkdirs()
            val text = WorkspaceExtensions.withRecommendation(target.takeIf { it.isFile }?.readText(), pluginId, recommend)
            val tmp = File(target.path + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(target)) {
                target.writeText(text)
                tmp.delete()
            }
        }.isSuccess
    }

    // extensions.json liegt im selben Ordner wie workspace.json.
    private fun file(): File? = config.workspaceFile()?.let { File(it).parentFile }?.let { File(it, WorkspaceExtensions.FILE_NAME) }
}
