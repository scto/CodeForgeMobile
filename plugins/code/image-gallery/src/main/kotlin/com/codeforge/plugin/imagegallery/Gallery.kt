/**
 * Modul: :plugins:code:image-gallery
 *
 * Bilder im Projekt finden, filtern und beschreiben (reine Logik mit java.io – GalleryTest).
 */
package com.codeforge.plugin.imagegallery

import java.io.File
import java.util.Locale

/** Ein Bild im Projekt: [relativePath] zur Wurzel, [format] = Endung in Kleinbuchstaben. */
data class GalleryImage(val file: File, val relativePath: String, val format: String, val size: Long) {
    /** Ordner relativ zur Wurzel („“ = Wurzel). */
    val folder: String get() = relativePath.substringBeforeLast('/', "")
}

object Gallery {
    /** Bildformate (Raster und Vektor). */
    val FORMATS = listOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "ico", "svg")
    const val VECTOR_XML = "xml"
    private const val MAX_IMAGES = 5_000
    private const val MAX_IMAGES_EVERYWHERE = 20_000
    private const val KB = 1024L
    private const val SNIFF = 512
    private val SKIP = setOf("build", ".git", ".gradle", "node_modules", ".idea", ".kotlin", ".cxx", "target", ".dart_tool", "Pods")
    private val RASTER = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    /**
     * Sucht Bilder unter [root]; Vector-Drawables (XML in `res/drawable…` mit `<vector`) zählen als Format `xml`.
     * Build-, Git- und Abhängigkeitsordner werden übersprungen, höchstens 5 000 Treffer. Mit [everywhere] wird jeder
     * Ordner durchsucht (auch build, .gradle, node_modules und versteckte), Vector-Drawables auch außerhalb von
     * `drawable…`, höchstens 20 000 Treffer.
     */
    fun scan(root: File, includeVectorXml: Boolean = true, everywhere: Boolean = false): List<GalleryImage> {
        val base = root.absoluteFile
        return base.walkTopDown()
            .onEnter { it == base || everywhere || it.name !in SKIP }
            .filter { it.isFile }
            .mapNotNull { f -> classify(f, includeVectorXml, everywhere)?.let { GalleryImage(f, f.relativeTo(base).invariantSeparatorsPath, it, f.length()) } }
            .take(if (everywhere) MAX_IMAGES_EVERYWHERE else MAX_IMAGES)
            .sortedBy { it.relativePath.lowercase(Locale.ROOT) }
            .toList()
    }

    private fun classify(f: File, includeVectorXml: Boolean, everywhere: Boolean): String? {
        val ext = f.extension.lowercase(Locale.ROOT)
        val inDrawable = f.parentFile?.name?.startsWith("drawable") == true
        return when {
            ext in FORMATS -> ext
            includeVectorXml && ext == VECTOR_XML && (inDrawable || everywhere) && isVector(f) -> VECTOR_XML
            else -> null
        }
    }

    private fun isVector(f: File): Boolean =
        runCatching { f.bufferedReader().use { r -> CharArray(SNIFF).let { buf -> String(buf, 0, r.read(buf).coerceAtLeast(0)) } } }
            .getOrDefault("").contains("<vector")

    /** Filter: Formate (leer = alle) und Suchtext (alle Wörter in Pfad). */
    fun filter(images: List<GalleryImage>, formats: Set<String>, query: String): List<GalleryImage> {
        val words = query.lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
        val wanted = formats.flatMap { if (it == "jpg") listOf("jpg", "jpeg") else listOf(it) }.toSet()
        return images.filter { img ->
            (wanted.isEmpty() || img.format in wanted) && words.all { it in img.relativePath.lowercase(Locale.ROOT) }
        }
    }

    /** Vorhandene Formate in fester Reihenfolge (für die Filter-Chips; jpeg zählt als jpg). */
    fun formatsIn(images: List<GalleryImage>): List<String> {
        val present = images.map { if (it.format == "jpeg") "jpg" else it.format }.toSet()
        return (FORMATS - "jpeg" + VECTOR_XML).filter { it in present }
    }

    /** Ob das Format als Bitmap dekodierbar ist (Vorschau); SVG/XML/ICO zeigen ein Symbol. */
    fun isRaster(format: String): Boolean = format in RASTER

    /**
     * Pfad zum Einfügen in Code: in Android-Ressourcen als Referenz (`@drawable/name`, `R.drawable.name` für Kotlin/Java),
     * in `assets/` relativ dazu, sonst relativ zur Wurzel.
     */
    fun referenceFor(image: GalleryImage, languageId: String?): String {
        val parts = image.relativePath.split('/')
        val resIndex = parts.indexOf("res")
        val type = parts.getOrNull(resIndex + 1)?.substringBefore('-')
        if (resIndex >= 0 && parts.size == resIndex + 3 && type in setOf("drawable", "mipmap")) {
            val name = parts.last().substringBefore('.')
            return when (languageId) {
                "kotlin", "java" -> "R.$type.$name"
                else -> "@$type/$name"
            }
        }
        val assets = image.relativePath.indexOf("/assets/")
        return if (assets >= 0) image.relativePath.substring(assets + "/assets/".length) else image.relativePath
    }

    /** „812 B“, „24 KB“, „1,3 MB“. */
    fun size(bytes: Long): String = when {
        bytes < KB -> "$bytes B"
        bytes < KB * KB -> "${bytes / KB} KB"
        else -> String.format(Locale.GERMANY, "%.1f MB", bytes / (KB * KB).toDouble())
    }
}
