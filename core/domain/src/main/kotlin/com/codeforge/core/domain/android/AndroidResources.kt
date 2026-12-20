/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.android

import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.core.domain.model.LspPosition

/**
 * Ressourcenwerte wie in Android Studio: Verweise auf `string`, `color`, `dimen`, `integer` und `bool` zeigen ihren
 * Wert als Inlay-Hinweis – in XML (`@string/app_name`) und in Kotlin/Java (`R.string.app_name`). Werte kommen aus
 * `res/values*` des Moduls; Verweisketten (`@string/a` → `@string/b`) werden aufgelöst. Reine Logik, testbar.
 */
object AndroidResources {
    /** Ressourcentypen mit einfachem Wert. */
    val TYPES: Set<String> = setOf("string", "color", "dimen", "integer", "bool")

    /** Längste angezeigte Beschriftung. */
    const val MAX_LABEL = 40

    private const val MAX_DEPTH = 5
    private const val ELLIPSIS = "…"
    private val VALUE = Regex("""<(string|color|dimen|integer|bool)\s+[^>]*?name\s*=\s*"([^"]+)"[^>]*?(?:/>|>([\s\S]*?)</\1\s*>)""")
    private val XML_REF = Regex("""@(?:\*?android:)?(string|color|dimen|integer|bool)/([A-Za-z0-9_.]+)""")
    private val CODE_REF = Regex("""(?<![A-Za-z0-9_.])R\.(string|color|dimen|integer|bool)\.([A-Za-z0-9_]+)""")
    private val TAGS = Regex("<[^>]+>")

    // Android-Escapes und XML-Entities; &amp; zuletzt, damit „&amp;lt;“ nicht doppelt ersetzt wird.
    private val ESCAPES = listOf(
        """\'""" to "'", """\"""" to "\"", """\n""" to " ", """\t""" to " ",
        "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&apos;" to "'", "&amp;" to "&",
    )

    /** Verweis im Text: [key] = `typ/name`, [end] = Zeichenposition hinter dem Namen. */
    data class Ref(val key: String, val start: Int, val end: Int)

    /** Werte eines Moduls: Standard ([values], Schlüssel `typ/name`) und je Sprache ([locales], z. B. `de`). */
    data class Index(val values: Map<String, String> = emptyMap(), val locales: Map<String, Map<String, String>> = emptyMap()) {
        /** Ob das Modul keine Werte hat. */
        val isEmpty: Boolean get() = values.isEmpty() && locales.isEmpty()
    }

    /** Liest `<string>`, `<color>`, `<dimen>`, `<integer>`, `<bool>` einer values-Datei (Schlüssel `typ/name`). */
    fun parseValues(xml: String): Map<String, String> = VALUE.findAll(xml).associate { m ->
        "${m.groupValues[1]}/${m.groupValues[2]}" to unescape(m.groupValues[3])
    }

    /** Wert zu [key], Verweisketten (`@color/a`) bis Tiefe 5 aufgelöst; `null`, wenn unbekannt. */
    fun resolve(values: Map<String, String>, key: String): String? {
        var current = values[key] ?: return null
        repeat(MAX_DEPTH) {
            val next = XML_REF.matchEntire(current.trim()) ?: return current
            current = values["${next.groupValues[1]}/${next.groupValues[2]}"] ?: return current
        }
        return current
    }

    /** Verweise in [text]; [isXml] wählt `@typ/name` (XML) bzw. `R.typ.name` (Kotlin/Java). */
    fun references(text: String, isXml: Boolean): List<Ref> =
        (if (isXml) XML_REF else CODE_REF).findAll(text).map { m ->
            Ref("${m.groupValues[1]}/${m.groupValues[2]}", m.range.first, m.range.last + 1)
        }.toList()

    /** Inlay-Hinweise mit dem Wert jedes aufgelösten Verweises (Farben als `#AARRGGBB`; der Editor zeigt ein Farbfeld). */
    fun hints(text: String, isXml: Boolean, index: Index): List<LspInlayHint> {
        if (index.values.isEmpty()) return emptyList()
        val lineStarts = lineStarts(text)
        return references(text, isXml).mapNotNull { ref ->
            val value = resolve(index.values, ref.key)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val shown = if (ref.key.startsWith("color/")) argb(value)?.let { "#%08X".format(it) } ?: return@mapNotNull null else label(ref.key, value)
            LspInlayHint(position(lineStarts, ref.end), shown, LspInlayHintKind.RESOURCE, tooltip = hover(ref.key, index), paddingLeft = true)
        }
    }

    /** Beschriftung: Texte in Anführungszeichen, gekürzt; andere Werte unverändert. */
    fun label(key: String, value: String): String {
        val flat = value.replace(Regex("\\s+"), " ").trim()
        val short = if (flat.length > MAX_LABEL) flat.take(MAX_LABEL - 1) + ELLIPSIS else flat
        return if (key.startsWith("string/")) "\"$short\"" else short
    }

    /** Hover-Text: Wert im Standard und in jeder Sprache, z. B. für `@string/app_name`. */
    fun hover(key: String, index: Index): String? {
        val default = resolve(index.values, key)
        val translations = index.locales.toSortedMap().mapNotNull { (locale, values) ->
            resolve(values + index.values.filterKeys { it !in values }, key)?.takeIf { values.containsKey(key) }?.let { locale to it }
        }
        if (default == null && translations.isEmpty()) return null
        return buildString {
            append("**@").append(key).append("**\n\n")
            default?.let { append("Standard: ").append(it).append('\n') }
            translations.forEach { (locale, value) -> append(locale).append(": ").append(value).append('\n') }
        }.trimEnd()
    }

    /** Art der Quelldatei für Ressourcenverweise: `true` XML, `false` Kotlin/Java, `null` sonst. */
    fun sourceKind(path: String): Boolean? = when (path.substringAfterLast('.', "").lowercase()) {
        "xml" -> true
        "kt", "kts", "java" -> false
        else -> null
    }

    /** Verweis, in dem [offset] liegt; `null`, wenn keiner. */
    fun refAt(text: String, isXml: Boolean, offset: Int): Ref? = references(text, isXml).firstOrNull { offset in it.start..it.end }

    /** `#RGB`, `#ARGB`, `#RRGGBB`, `#AARRGGBB` → ARGB; sonst `null`. */
    fun argb(value: String): Long? {
        val h = value.trim().removePrefix("#").takeIf { value.trim().startsWith("#") } ?: return null
        val full = when (h.length) {
            3 -> "FF" + h.map { "$it$it" }.joinToString("")
            4 -> h.map { "$it$it" }.joinToString("")
            6 -> "FF$h"
            8 -> h
            else -> return null
        }
        return full.toLongOrNull(16)
    }

    // Android-Escapes, Entities und eingebettete Auszeichnung (<b>, <xliff:g>) entfernen.
    private fun unescape(raw: String): String = ESCAPES.fold(raw.trim().removeSurrounding("\"").replace(TAGS, "")) { acc, (from, to) ->
        acc.replace(from, to)
    }

    private fun lineStarts(text: String): IntArray {
        val starts = ArrayList<Int>().apply { add(0) }
        text.forEachIndexed { i, c -> if (c == '\n') starts.add(i + 1) }
        return starts.toIntArray()
    }

    private fun position(lineStarts: IntArray, offset: Int): LspPosition {
        val idx = lineStarts.binarySearch(offset).let { if (it >= 0) it else -it - 2 }
        return LspPosition(idx, offset - lineStarts[idx])
    }
}
