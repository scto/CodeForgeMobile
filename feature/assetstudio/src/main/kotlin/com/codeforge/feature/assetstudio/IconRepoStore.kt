package com.codeforge.feature.assetstudio

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.feature.assetstudio.logic.IconRepo
import com.codeforge.feature.assetstudio.logic.IconRepos
import com.codeforge.feature.assetstudio.logic.RepoIcon
import com.codeforge.feature.assetstudio.logic.SvgToVector
import com.codeforge.feature.assetstudio.logic.VectorXmlReader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Icon-Sammlungen aus GitHub: Liste der Sammlungen, Index je Sammlung (eine Anfrage an die Tree-API, danach
 * zwischengespeichert) und einzelne SVG-Dateien (raw.githubusercontent.com, Ersatz jsDelivr) im App-Ordner
 * `files/icon-repos/`. Alle Methoden blockieren (IO) – nur aus Dispatchers.IO aufrufen.
 */
@Singleton
class IconRepoStore @Inject constructor(@ApplicationContext context: Context) {
    private val base = File(context.filesDir, "icon-repos")
    private val sourcesFile = File(base, "sources.json")
    private val vectors: MutableMap<String, ImageVector?> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageVector?>(MEMORY_ICONS, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageVector?>) = size > MEMORY_ICONS
        }
    )

    /** Vom Nutzer hinzugefügte Sammlungen. */
    fun sources(): List<IconRepo> = runCatching { IconRepos.decode(sourcesFile.readText()) }.getOrDefault(emptyList())

    /** Speichert die Liste der Sammlungen. */
    fun saveSources(list: List<IconRepo>) {
        base.mkdirs()
        sourcesFile.writeText(IconRepos.encode(list))
    }

    /** Index der Sammlung; [refresh] lädt ihn neu von GitHub, sonst aus dem Cache (beim ersten Mal ebenfalls neu). */
    fun index(repo: IconRepo, refresh: Boolean = false): List<RepoIcon> {
        val cache = File(dir(repo), INDEX)
        if (!refresh && cache.isFile) return IconRepos.icons(cache.readLines(), repo)
        val json = get(repo.treeUrl, accept = "application/vnd.github+json")
        val icons = IconRepos.parseTree(json, repo)
        if (icons.isEmpty()) throw IOException("Keine SVG-/XML-Dateien unter „${repo.path.ifEmpty { "/" }}“ gefunden")
        cache.parentFile?.mkdirs()
        cache.writeText(icons.joinToString("\n") { it.path })
        return icons
    }

    /** SVG- oder Vector-XML-Text eines Icons (zwischengespeichert). */
    fun text(repo: IconRepo, icon: RepoIcon): String {
        val file = File(dir(repo), "files/" + icon.path)
        if (file.isFile) return file.readText()
        val text = runCatching { get(IconRepos.rawUrl(repo, icon.path)) }.getOrElse { get(IconRepos.cdnUrl(repo, icon.path)) }
        file.parentFile?.mkdirs()
        file.writeText(text)
        return text
    }

    /** Vector-Drawable-XML (SVG wird umgewandelt) oder `null`, wenn die Datei nicht lesbar ist. */
    fun vectorXml(repo: IconRepo, icon: RepoIcon): String? {
        val text = text(repo, icon)
        return if (SvgToVector.isSvg(text)) SvgToVector.convert(text)?.xml else text.takeIf { "<vector" in it }
    }

    /** Vektor für die Vorschau (im Speicher zwischengespeichert, Fehler als `null`). */
    fun vector(repo: IconRepo, icon: RepoIcon): ImageVector? {
        val key = repo.id + "/" + icon.path
        if (vectors.containsKey(key)) return vectors[key]
        val v = runCatching { vectorXml(repo, icon)?.let(VectorXmlReader::parse) }.getOrNull()
        vectors[key] = v
        return v
    }

    /** Entfernt den Cache einer Sammlung. */
    fun clear(repo: IconRepo) {
        dir(repo).deleteRecursively()
    }

    private fun dir(repo: IconRepo) = File(base, repo.id)

    private fun get(url: String, accept: String? = null): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "CodeForgeMobile-AssetStudio")
            accept?.let { setRequestProperty("Accept", it) }
        }
        try {
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_FORBIDDEN && conn.getHeaderField("X-RateLimit-Remaining") == "0") {
                throw IOException("GitHub-Anfragelimit erreicht (60 je Stunde ohne Anmeldung) – später erneut versuchen")
            }
            if (code !in HTTP_OK) throw IOException("HTTP $code: $url")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val INDEX = "index.txt"
        const val TIMEOUT_MS = 20_000
        const val MEMORY_ICONS = 600
        const val LOAD_FACTOR = 0.75f
        val HTTP_OK = 200..299
    }
}
