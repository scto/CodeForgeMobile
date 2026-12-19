/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.model.PluginDetails
import com.codeforge.core.domain.model.PluginDocument
import java.io.File

/**
 * Dateien eines entpackten Plugin-Pakets: README, CHANGELOG, LICENSE und Icon finden sowie die Angaben für den
 * Info-Block ([PluginDetails]) zusammenstellen. Reine Dateilogik ohne Android, daher testbar.
 */
object PluginPackageFiles {
    /** Repository der mitgelieferten CodeForge-Plugins (Herausgeber `codeforge`). */
    const val FIRST_PARTY_REPOSITORY = "https://github.com/scto/CodeForgeMobile"

    /** Lizenz der mitgelieferten CodeForge-Plugins (wie die App). */
    const val FIRST_PARTY_LICENSE = "GPL-3.0"

    /** Name des Manifests im Paket. */
    const val MANIFEST_FILE = "plugin.json"

    /** Höchstgröße eines Textdokuments, das angezeigt wird. */
    const val MAX_DOCUMENT_CHARS = 64 * 1024

    private const val FIRST_PARTY_PUBLISHER = "codeforge"
    private const val MAX_ICON_BYTES = 512L * 1024
    private val ICON_EXTENSIONS = setOf("png", "webp", "jpg", "jpeg")
    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    /** Ob [url] eine HTTPS-Adresse ist (andere Schemata werden nicht verlinkt). */
    fun isWebUrl(url: String): Boolean = url.startsWith("https://") && url.length in 12..300 && url.none { it.isWhitespace() }

    /** Ob [path] ein relativer Icon-Pfad im Paket ist (kein Ausbruch, erlaubte Endung). */
    fun isIconPath(path: String): Boolean =
        path.isNotBlank() && !path.startsWith("/") && ".." !in path.split('/', '\\') &&
            path.substringAfterLast('.').lowercase() in ICON_EXTENSIONS

    /** Dateinamen, die für [kind] in dieser Reihenfolge gesucht werden ([language] z. B. `de`). */
    fun candidates(kind: PluginDocument, language: String): List<String> = when (kind) {
        PluginDocument.README -> listOf("README.$language.md", "README.md", "README.txt", "README")
        PluginDocument.CHANGELOG -> listOf("CHANGELOG.$language.md", "CHANGELOG.md", "CHANGELOG.txt", "CHANGELOG")
        PluginDocument.LICENSE -> listOf("LICENSE", "LICENSE.md", "LICENSE.txt", "COPYING", "licenses/NOTICE.md")
    }

    /** Datei für [kind] im Plugin-Ordner [dir]; `null`, wenn keine vorliegt. */
    fun document(dir: File, kind: PluginDocument, language: String): File? =
        candidates(kind, language).map { File(dir, it) }.firstOrNull { it.isFile }

    /** Text für [kind] (gekürzt auf [MAX_DOCUMENT_CHARS]); `null`, wenn keiner vorliegt oder er leer ist. */
    fun readDocument(dir: File, kind: PluginDocument, language: String): String? =
        document(dir, kind, language)?.let { file ->
            file.bufferedReader().use { reader ->
                val buffer = CharArray(MAX_DOCUMENT_CHARS)
                val read = reader.read(buffer)
                if (read <= 0) null else String(buffer, 0, read)
            }
        }?.takeIf { it.isNotBlank() }

    /** Angaben für den Info-Block aus dem Ordner [dir] und dem Manifest [manifest]. */
    fun details(dir: File, manifest: PluginManifest, language: String): PluginDetails {
        val firstParty = manifest.publisher == FIRST_PARTY_PUBLISHER
        val repository = manifest.repository.ifBlank { if (firstParty) FIRST_PARTY_REPOSITORY else "" }
        return PluginDetails(
            repository = repository,
            homepage = manifest.homepage.takeIf { it.trimEnd('/') != repository.trimEnd('/') }.orEmpty(),
            license = manifest.license.ifBlank { if (firstParty) FIRST_PARTY_LICENSE else "" },
            builtAt = builtAt(File(dir, PluginBuildInfo.FILE_NAME)),
            iconPath = iconFile(dir, manifest.icon)?.absolutePath,
            hasChangelog = document(dir, PluginDocument.CHANGELOG, language) != null,
            hasLicenseFile = document(dir, PluginDocument.LICENSE, language) != null,
        )
    }

    /** Build-Datum (`JJJJ-MM-TT`) aus `build-info.json`; leer, wenn unbekannt. */
    fun builtAt(file: File): String {
        if (!file.isFile) return ""
        val raw = Regex(""""builtAt"\s*:\s*"([^"]{10})""").find(file.readText().take(4096))?.groupValues?.get(1)
        return raw?.takeIf { DATE.matches(it) }.orEmpty()
    }

    // Icon nur innerhalb des Plugin-Ordners und bis 512 KB.
    private fun iconFile(dir: File, path: String): File? {
        if (!isIconPath(path)) return null
        val file = File(dir, path)
        val inside = file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
        return file.takeIf { inside && it.isFile && it.length() in 1..MAX_ICON_BYTES }
    }
}
