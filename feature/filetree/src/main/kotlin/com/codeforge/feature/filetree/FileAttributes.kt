/**
 * Modul: :feature:filetree
 * @author Thomas Schmid
 */
package com.codeforge.feature.filetree

import java.io.File
import java.net.URLConnection
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFileAttributes
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
import java.util.Locale

/** Rohdaten aus dem Dateisystem (Zeiten in ms, 0 = unbekannt). */
data class FileAttributesInfo(
    val created: Long = 0L,
    val accessed: Long = 0L,
    val posix: String = "",
    val owner: String = "",
    val linkTarget: String = "",
)

/** Rekursiver Inhalt eines Ordners; [truncated] = Obergrenze erreicht. */
data class FolderContents(val files: Int, val folders: Int, val bytes: Long, val truncated: Boolean)

/** Liest Zeiten, Rechte, Besitzer und Verknüpfungen über java.nio (Android 8+); Fehlendes bleibt leer. */
object FileAttributesReader {
    private const val MAX_ENTRIES = 20_000
    private const val OCTAL_RADIX = 8

    /** Attribute von [file], ohne Verknüpfungen aufzulösen. */
    fun read(file: File): FileAttributesInfo {
        val path = file.toPath()
        val basic = runCatching {
            Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        }.getOrNull()
        val posix = runCatching {
            Files.readAttributes(path, PosixFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        }.getOrNull()
        val link = if (basic?.isSymbolicLink == true) runCatching { Files.readSymbolicLink(path).toString() }.getOrDefault("") else ""
        return FileAttributesInfo(
            created = basic?.creationTime()?.toMillis() ?: 0L,
            accessed = basic?.lastAccessTime()?.toMillis() ?: 0L,
            posix = posix?.permissions()?.let(::formatPosix).orEmpty(),
            owner = posix?.let { "${it.owner().name} : ${it.group().name}" }.orEmpty(),
            linkTarget = link,
        )
    }

    /** `rwxr-x--- (750)`. */
    fun formatPosix(perms: Set<PosixFilePermission>): String {
        val last = PosixFilePermission.entries.size - 1
        val octal = PosixFilePermission.entries.fold(0) { acc, p -> if (p in perms) acc or (1 shl last - p.ordinal) else acc }
        return "${PosixFilePermissions.toString(perms)} (${octal.toString(OCTAL_RADIX).padStart(3, '0')})"
    }

    /** Zählt Dateien, Ordner und Bytes unter [dir] bis [MAX_ENTRIES] Einträge. */
    fun contents(dir: File): FolderContents {
        var files = 0
        var folders = 0
        var bytes = 0L
        var seen = 0
        val walk = dir.walkTopDown().onEnter { !Files.isSymbolicLink(it.toPath()) }.drop(1)
        for (f in walk) {
            if (++seen > MAX_ENTRIES) return FolderContents(files, folders, bytes, truncated = true)
            if (f.isDirectory) {
                folders++
            } else {
                files++
                bytes += f.length()
            }
        }
        return FolderContents(files, folders, bytes, truncated = false)
    }
}

/** MIME-Typ aus dem Namen: eigene Liste für Quelltexte, dann Android-Tabelle, dann JDK. */
object FileMimeTypes {
    private val CODE = mapOf(
        "kt" to "text/x-kotlin", "kts" to "text/x-kotlin", "java" to "text/x-java", "gradle" to "text/x-groovy",
        "groovy" to "text/x-groovy", "xml" to "text/xml", "json" to "application/json", "md" to "text/markdown",
        "yaml" to "application/yaml", "yml" to "application/yaml", "toml" to "application/toml",
        "properties" to "text/x-java-properties", "py" to "text/x-python", "rs" to "text/x-rust", "dart" to "text/x-dart",
        "c" to "text/x-c", "h" to "text/x-c", "cpp" to "text/x-c++", "hpp" to "text/x-c++", "js" to "text/javascript",
        "ts" to "text/typescript", "sh" to "application/x-sh", "apk" to "application/vnd.android.package-archive",
        "aab" to "application/x-authorware-bin", "aar" to "application/java-archive", "jar" to "application/java-archive",
        "dex" to "application/x-dex", "svg" to "image/svg+xml", "txt" to "text/plain", "log" to "text/plain",
    )

    /** MIME-Typ von [name]; Ordner = `inode/directory`, Unbekanntes = `application/octet-stream`. */
    fun forName(name: String, isDirectory: Boolean): String {
        if (isDirectory) return "inode/directory"
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isEmpty()) return "application/octet-stream"
        return CODE[ext]
            ?: runCatching { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) }.getOrNull()
            ?: runCatching { URLConnection.guessContentTypeFromName(name) }.getOrNull()
            ?: "application/octet-stream"
    }
}
