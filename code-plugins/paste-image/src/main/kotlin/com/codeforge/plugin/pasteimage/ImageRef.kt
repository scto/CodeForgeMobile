package com.codeforge.plugin.pasteimage

import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Dateinamen, Pfade und Verweise für eingefügte Bilder. */
object ImageRef {
    private val DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val TIME = DateTimeFormatter.ofPattern("HHmmss")
    private val UNSAFE = Regex("""[^A-Za-z0-9._-]+""")

    /** Dateiname ohne Endung aus [template] mit `{date}`, `{time}`, `{file}`. */
    fun name(template: String, currentFile: String?, now: LocalDateTime = LocalDateTime.now()): String {
        val base = currentFile?.let { File(it).nameWithoutExtension }.orEmpty().ifEmpty { "image" }
        return template.ifBlank { "{file}-{date}-{time}" }
            .replace("{date}", now.format(DATE)).replace("{time}", now.format(TIME)).replace("{file}", base)
            .replace(UNSAFE, "-").trim('-').ifEmpty { "image" }
    }

    /** Pfad von [image] relativ zum Ordner von [from], mit `/`. */
    fun relative(image: File, from: File?): String {
        val dir = from?.parentFile ?: return image.path.replace(File.separatorChar, '/')
        return runCatching { image.relativeTo(dir).invariantSeparatorsPath }.getOrElse { image.invariantSeparatorsPath }
    }

    /** Verweis passend zum Dateityp von [targetFile]. */
    fun reference(path: String, alt: String, targetFile: String?): String = when (targetFile?.substringAfterLast('.', "")?.lowercase()) {
        "html", "htm", "vue", "svelte", "jsx", "tsx" -> "<img src=\"$path\" alt=\"${alt.replace("\"", "&quot;")}\">"
        "adoc", "asciidoc" -> "image::$path[${alt.replace("]", "")}]"
        "rst" -> ".. image:: $path\n   :alt: $alt"
        "tex" -> "\\includegraphics{$path}"
        else -> "![${alt.replace("]", "")}]($path)"
    }

    /** Endung aus dem MIME-Typ. */
    fun extension(mime: String?): String = when (mime?.lowercase()) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/svg+xml" -> "svg"
        else -> "png"
    }

    /** Freier Dateiname in [dir]: `name.ext`, sonst `name-2.ext` usw. */
    fun unique(dir: File, name: String, ext: String): File {
        var f = File(dir, "$name.$ext")
        var n = 2
        while (f.exists()) f = File(dir, "$name-${n++}.$ext")
        return f
    }
}
