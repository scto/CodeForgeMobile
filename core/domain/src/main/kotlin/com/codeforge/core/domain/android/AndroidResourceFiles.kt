/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.android

import java.io.File

/** Dateizugriff für [AndroidResources]: `res`-Ordner eines Moduls finden und values-Ordner lesen. */
object AndroidResourceFiles {
    private const val VALUES = "values"
    private val LOCALE_DIR = Regex("""values-([a-z]{2,3}(?:-r[A-Z]{2})?|b\+[A-Za-z0-9+]+)""")

    /** `res`-Ordner des Moduls von [file] (`<modul>/src/main/res`); `null` außerhalb eines Android-Moduls. */
    fun resDirOf(file: File): File? = generateSequence(file.parentFile) { it.parentFile }
        .firstOrNull { it.name == "src" }
        ?.let { File(it, "main/res") }
        ?.takeIf { it.isDirectory }

    /** Liest alle values-Ordner von [resDir]: `values` als Standard, `values-de`, `values-pt-rBR` … je Sprache. */
    fun load(resDir: File): AndroidResources.Index {
        val dirs = resDir.listFiles().orEmpty().filter { it.isDirectory && it.name.startsWith(VALUES) }
        val default = dirs.firstOrNull { it.name == VALUES }?.let(::readDir).orEmpty()
        val locales = dirs.mapNotNull { d -> LOCALE_DIR.matchEntire(d.name)?.groupValues?.get(1)?.let { it to readDir(d) } }
            .filter { it.second.isNotEmpty() }
            .toMap()
        return AndroidResources.Index(default, locales)
    }

    /** Stempel für den Zwischenspeicher: jüngste Änderung einer values-Datei. */
    fun stamp(resDir: File): Long = resDir.listFiles().orEmpty()
        .filter { it.name.startsWith(VALUES) }
        .flatMap { it.listFiles().orEmpty().toList() }
        .maxOfOrNull { it.lastModified() }
        ?: 0L

    private fun readDir(dir: File): Map<String, String> =
        dir.listFiles { f -> f.extension == "xml" }.orEmpty().fold(emptyMap()) { acc, f -> acc + runCatching { AndroidResources.parseValues(f.readText()) }.getOrDefault(emptyMap()) }
}
