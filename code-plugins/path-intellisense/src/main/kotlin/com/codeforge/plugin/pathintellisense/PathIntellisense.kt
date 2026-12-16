/**
 * Modul: :code-plugins:path-intellisense
 *
 * Erkennt einen Pfad in einem String vor dem Cursor, löst den Ordner auf und baut Vorschläge. Der Editor fügt
 * `insertText` am Cursor ein, ohne den getippten Teil zu ersetzen – deshalb enthält [PathItem.insertText] nur den Rest
 * des Namens. Reine Logik mit java.io – PathIntellisenseTest.
 */
package com.codeforge.plugin.pathintellisense

import java.io.File

/** Getippter Pfad im String: [typed] vom Anführungszeichen bis zum Cursor, [start] = Offset nach dem Anführungszeichen. */
data class PathContext(val typed: String, val start: Int) {
    /** Ordner-Anteil bis einschließlich des letzten `/`. */
    val directory: String get() = typed.substringBeforeLast('/', "").let { if ('/' in typed) "$it/" else "" }

    /** Angefangener Name nach dem letzten `/`. */
    val segment: String get() = typed.substringAfterLast('/')
}

/** Ein Vorschlag. */
data class PathItem(val label: String, val insertText: String, val detail: String, val isDirectory: Boolean)

/** Einstellungen. */
data class PathSettings(val showHidden: Boolean = false, val stripExtensions: Set<String> = emptySet(), val maxItems: Int = 100)

object PathIntellisense {
    private val QUOTES = charArrayOf('"', '\'', '`')
    private const val KB = 1024L

    /** Pfad im String vor [cursor] oder `null` (kein offener String, kein `/` und kein `.` am Anfang). */
    fun contextAt(text: String, cursor: Int): PathContext? {
        val c = cursor.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', c - 1) + 1
        val before = text.substring(lineStart, c)
        var open = -1
        var quote = ' '
        before.forEachIndexed { i, ch ->
            if (ch in QUOTES && (i == 0 || before[i - 1] != '\\')) {
                when {
                    open < 0 -> { open = i; quote = ch }
                    ch == quote -> open = -1
                }
            }
        }
        if (open < 0) return null
        val typed = before.substring(open + 1)
        val pathLike = '/' in typed || typed.startsWith(".")
        if (!pathLike || typed.contains("://")) return null
        return PathContext(typed, lineStart + open + 1)
    }

    /**
     * Ordner, auf den sich [ctx] bezieht: `/…` ab [projectRoot], `./` und `../` ab dem Ordner der Datei, sonst zuerst
     * ab dem Ordner der Datei und, falls es den nicht gibt, ab der Projektwurzel. `null`, wenn kein Ordner existiert.
     */
    fun resolveDirectory(ctx: PathContext, filePath: String, projectRoot: String?): File? {
        val fileDir = File(filePath).parentFile ?: return null
        val dir = ctx.directory
        val candidates = when {
            dir.startsWith("/") -> listOfNotNull(projectRoot?.let { File(it, dir) }, File(dir))
            dir.startsWith("./") || dir.startsWith("../") || ctx.typed.startsWith(".") -> listOf(File(fileDir, dir))
            else -> listOfNotNull(File(fileDir, dir), projectRoot?.let { File(it, dir) })
        }
        return candidates.map { it.normalize() }.firstOrNull { it.isDirectory }
    }

    /** Vorschläge aus den Einträgen [entries] des Ordners für den angefangenen Namen [segment]. */
    fun items(entries: List<File>, segment: String, settings: PathSettings): List<PathItem> =
        entries.asSequence()
            .filter { it.name.startsWith(segment) }
            .filter { settings.showHidden || !it.name.startsWith(".") || segment.startsWith(".") }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            .take(settings.maxItems)
            .map { f ->
                val name = if (f.isDirectory) f.name else stripExtension(f.name, settings.stripExtensions)
                val full = if (f.isDirectory) "$name/" else name
                PathItem(full, full.removePrefix(segment), if (f.isDirectory) "Ordner" else sizeOf(f.length()), f.isDirectory)
            }
            .toList()

    /** Hover-Text für einen vorhandenen Pfad im String unter dem Cursor (Typ, Größe, Pfad), sonst `null`. */
    fun hover(text: String, cursor: Int, filePath: String, projectRoot: String?): String? {
        val (start, end) = stringBounds(text, cursor) ?: return null
        val value = text.substring(start, end)
        if (!('/' in value || value.startsWith("."))) return null
        val dirPart = if ('/' in value) value.substringBeforeLast('/') + "/" else ""
        val target = resolveDirectory(PathContext(dirPart, start), filePath, projectRoot)
            ?.let { File(it, value.substringAfterLast('/')) }
            ?.takeIf { it.exists() } ?: return null
        val kind = if (target.isDirectory) "Ordner (${target.list()?.size ?: 0} Einträge)" else "Datei, ${sizeOf(target.length())}"
        val shown = projectRoot?.let { root -> target.path.removePrefix(root.trimEnd('/') + "/") } ?: target.path
        return "**$kind**\n\n`$shown`"
    }

    private fun stringBounds(text: String, cursor: Int): Pair<Int, Int>? {
        val ctx = contextAt(text, cursor) ?: return null
        val quote = text[ctx.start - 1]
        val lineEnd = text.indexOf('\n', cursor).let { if (it < 0) text.length else it }
        val end = text.indexOf(quote, cursor).takeIf { it in cursor until lineEnd } ?: return null
        return ctx.start to end
    }

    private fun stripExtension(name: String, extensions: Set<String>): String {
        val ext = name.substringAfterLast('.', "")
        return if (ext.isNotEmpty() && ext in extensions) name.removeSuffix(".$ext") else name
    }

    private fun sizeOf(bytes: Long): String = when {
        bytes < KB -> "$bytes B"
        bytes < KB * KB -> "${bytes / KB} KB"
        else -> "${bytes / (KB * KB)} MB"
    }
}
