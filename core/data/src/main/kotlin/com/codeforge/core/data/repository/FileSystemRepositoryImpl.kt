// Modul: :core:data
package com.codeforge.core.data.repository

import com.codeforge.core.domain.files.CopyNames
import com.codeforge.core.domain.model.FileEntry
import com.codeforge.core.domain.model.FileHandle
import com.codeforge.core.domain.repository.FileSystemRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Dateisystem-Zugriff über `java.io.File`. */
@Singleton
class FileSystemRepositoryImpl @Inject constructor() : FileSystemRepository {

    override suspend fun readFile(path: String): Result<FileHandle> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.isFile) error(Res.string(R.string.data_datei_nicht_gefunden, path))
            // Große oder binäre Dateien nicht als Text laden: ein String braucht doppelt so viel Speicher wie die Datei,
            // der Editor hält weitere Kopien (Undo, Sprachserver) – eine 60-MB-Datei sprengte den App-Heap (256 MB).
            val size = file.length()
            if (size > TextFileLimits.MAX_TEXT_BYTES) {
                error(Res.string(R.string.data_datei_zu_gross, TextFileLimits.megabytes(size), TextFileLimits.megabytes(TextFileLimits.MAX_TEXT_BYTES)))
            }
            if (TextFileLimits.looksBinary(file)) error(Res.string(R.string.data_datei_binaer, file.name))
            FileHandle(path = path, content = file.readText())
        }
    }

    override suspend fun writeFile(path: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    override suspend fun listDirectory(path: String): Result<List<FileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.isDirectory) error(Res.string(R.string.data_kein_verzeichnis, path))
            dir.listFiles()
                ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                ?.map { file ->
                    FileEntry(
                        name = file.name,
                        path = file.path,
                        isDirectory = file.isDirectory,
                        sizeBytes = if (file.isFile) file.length() else 0L
                    )
                }
                ?: emptyList()
        }
    }

    override suspend fun createFile(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            file.parentFile?.mkdirs()
            if (!file.createNewFile()) error("Datei existiert bereits: $path")
        }
    }

    override suspend fun createDirectory(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!File(path).mkdirs()) error("Verzeichnis konnte nicht erstellt werden: $path")
        }
    }

    override suspend fun delete(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
            if (!deleted) error(Res.string(R.string.data_konnte_nicht_geloescht_werden, path))
        }
    }

    override suspend fun rename(path: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            val target = File(file.parentFile, newName)
            if (!file.renameTo(target)) error(Res.string(R.string.data_umbenennen_fehlgeschlagen, path))
        }
    }

    override suspend fun copy(path: String, targetDir: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val (source, target) = pasteTarget(path, targetDir)
            if (!source.copyRecursively(target, overwrite = false)) error(Res.string(R.string.data_kopieren_fehlgeschlagen, path))
            target.absolutePath
        }
    }

    override suspend fun move(path: String, targetDir: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(path)
            if (source.parentFile?.absolutePath == File(targetDir).absolutePath) return@runCatching source.absolutePath
            val (_, target) = pasteTarget(path, targetDir)
            // Umbenennen klappt nur auf demselben Datenträger; sonst kopieren und danach löschen.
            if (!source.renameTo(target)) {
                if (!source.copyRecursively(target, overwrite = false)) error(Res.string(R.string.data_kopieren_fehlgeschlagen, path))
                source.deleteRecursively()
            }
            target.absolutePath
        }
    }

    // Quelle prüfen und freien Zielnamen im Ordner bestimmen; Ordner nicht in sich selbst.
    private fun pasteTarget(path: String, targetDir: String): Pair<File, File> {
        val source = File(path).absoluteFile
        val dir = File(targetDir).absoluteFile
        require(source.exists()) { Res.string(R.string.data_kopieren_fehlgeschlagen, path) }
        require(!(source.isDirectory && CopyNames.isInside(dir.path, source.path))) {
            Res.string(R.string.data_kopieren_in_sich_selbst)
        }
        val name = CopyNames.unique(source.name) { File(dir, it).exists() }
        return source to File(dir, name)
    }
}
