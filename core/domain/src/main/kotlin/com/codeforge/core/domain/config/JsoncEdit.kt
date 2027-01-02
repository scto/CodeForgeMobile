/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Änderungen an JSONC-Dateien (settings.json, lsp.json, workspace.json), die Kommentare, Reihenfolge und Einrückung
 * erhalten: Werte setzen und entfernen, Mitglieder einfügen und markierte Blöcke einer Erweiterung verwalten.
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** Mitglied als fertiger JSONC-Text: [value] darf Kommentare enthalten, [comment] steht als Zeile darüber. */
data class RawMember(val key: String, val value: String, val comment: String? = null)

/** Bearbeitet JSONC-Text an Ort und Stelle; ungültiger Text bleibt unverändert (Rückgabe `null`). */
@Suppress("TooManyFunctions")
object JsoncEdit {

    /** Ein Objekt im Text: Position der Klammern und seine Mitglieder in Reihenfolge. */
    class Obj internal constructor(val open: Int, val close: Int, val members: List<Member>) {
        /** Mitglied mit dem Schlüssel [key] (das letzte bei doppelten Schlüsseln, wie beim Lesen). */
        fun member(key: String): Member? = members.lastOrNull { it.key == key }
    }

    /** Ein Mitglied `"key": wert`; [start] = Anführungszeichen des Schlüssels, [valueEnd] = erste Stelle hinter dem Wert. */
    class Member internal constructor(
        val key: String,
        val start: Int,
        val valueStart: Int,
        val valueEnd: Int,
        val value: Obj?,
    )

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val PRETTY = Json { prettyPrint = true; prettyPrintIndent = "  " }
    private const val OPEN_MARK = "// >>> "
    private const val CLOSE_MARK = "// <<< "
    private const val INDENT = "  "
    private const val EMPTY_PATH = "path leer"

    /** Liest die Struktur von [text]; `null`, wenn der Text kein JSONC-Objekt ist. */
    fun parse(text: String): Obj? = runCatching {
        val lexer = Lexer(text)
        lexer.skip()
        if (text.getOrNull(lexer.i) == '{') lexer.obj() else null
    }.getOrNull()

    /** Objekt unter [path] (leer = Wurzel) oder `null`. */
    fun objectAt(text: String, path: List<String>): Obj? =
        path.fold(parse(text)) { cur, key -> cur?.member(key)?.value }

    /** JSON-Text des Werts unter [path] (ohne Kommentare drumherum) oder `null`. */
    fun valueText(text: String, path: List<String>): String? {
        require(path.isNotEmpty()) { EMPTY_PATH }
        val member = objectAt(text, path.dropLast(1))?.member(path.last()) ?: return null
        return text.substring(member.valueStart, member.valueEnd)
    }

    /**
     * Setzt den Wert unter [path] auf [value]: Ein vorhandener Wert wird ersetzt, fehlende Objekte auf dem Weg werden
     * angelegt. `null` bei ungültigem Text.
     */
    fun set(text: String, path: List<String>, value: JsonElement): String? {
        require(path.isNotEmpty()) { EMPTY_PATH }
        val prepared = ensureObject(text, path.dropLast(1)) ?: return null
        val parent = objectAt(prepared, path.dropLast(1))
        val member = parent?.member(path.last())
        return when {
            parent == null -> null
            member != null ->
                prepared.substring(0, member.valueStart) + render(value, lineIndent(prepared, member.start)) +
                    prepared.substring(member.valueEnd)
            else -> insertMembers(prepared, parent, listOf(memberText(path.last(), value)), header = null, footer = null)
        }
    }

    /**
     * Fügt fertigen JSONC-Text [raw] (Mitglieder samt Kommentaren, je mit Komma) am Ende des Objekts unter [path] ein;
     * fehlende Objekte werden angelegt. Leerer Text ändert nichts. `null` bei ungültigem Text.
     */
    fun insertRaw(text: String, path: List<String>, raw: String): String? {
        val prepared = ensureObject(text, path) ?: return null
        val obj = objectAt(prepared, path) ?: return null
        val lines = raw.trim('\n').lines()
        if (lines.all { it.isBlank() }) return prepared
        val cut = lines.filter { it.isNotBlank() }.minOf { l -> l.length - l.trimStart().length }
        val body = lines.joinToString("\n") { if (it.isBlank()) "" else it.substring(cut) }.trimEnd()
        val withComma = if (body.endsWith(",") || body.lines().last().trimStart().startsWith("//")) body else "$body,"
        return insertMembers(prepared, obj, listOf(withComma), header = null, footer = null)
    }

    /** Entfernt das Mitglied unter [path] samt Komma; fehlt es, bleibt der Text gleich. `null` bei ungültigem Text. */
    fun remove(text: String, path: List<String>): String? {
        require(path.isNotEmpty()) { EMPTY_PATH }
        val member = objectAt(text, path.dropLast(1))?.member(path.last())
        return when {
            parse(text) == null -> null
            member == null -> text
            else -> removeMember(text, member)
        }
    }

    // Mitglied samt folgendem Komma entfernen; steht es allein auf seiner Zeile, die ganze Zeile.
    private fun removeMember(text: String, member: Member): String {
        var end = member.valueEnd
        val lexer = Lexer(text).also { it.i = end }
        lexer.skipInline()
        if (text.getOrNull(lexer.i) == ',') end = lexer.i + 1
        val lineStart = text.lastIndexOf('\n', member.start - 1) + 1
        val lineEnd = text.indexOf('\n', end).let { if (it < 0) text.length else it }
        val wholeLine = text.substring(lineStart, member.start).isBlank() && text.substring(end, lineEnd).isBlank()
        return if (wholeLine) {
            text.substring(0, lineStart) + text.substring(minOf(lineEnd + 1, text.length))
        } else {
            text.substring(0, member.start) + text.substring(end).trimStart(' ')
        }
    }

    /** Besitzer (Plugin-IDs) aller markierten Blöcke in [text]. */
    fun blockOwners(text: String): Set<String> = text.lineSequence()
        .map { it.trim() }
        .filter { it.startsWith(OPEN_MARK) }
        .map { it.removePrefix(OPEN_MARK).substringBefore(' ') }
        .toSet()

    /** Ob [text] einen Block von [owner] enthält. */
    fun hasBlock(text: String, owner: String): Boolean = owner in blockOwners(text)

    /** Entfernt alle Blöcke von [owner] (Marken eingeschlossen). */
    fun removeBlock(text: String, owner: String): String {
        val lines = text.split('\n')
        val out = ArrayList<String>(lines.size)
        var inside = false
        for (line in lines) {
            val t = line.trim()
            when {
                !inside && t.startsWith(OPEN_MARK) && t.removePrefix(OPEN_MARK).substringBefore(' ') == owner -> inside = true
                inside && t.startsWith(CLOSE_MARK) && t.removePrefix(CLOSE_MARK).substringBefore(' ') == owner -> inside = false
                !inside -> out += line
            }
        }
        return out.joinToString("\n")
    }

    /**
     * Fügt einen markierten Block von [owner] in das Objekt unter [path] ein (fehlende Objekte werden angelegt).
     * [members] = Schlüssel → Wert; Schlüssel, die es dort schon gibt, werden übersprungen. [commented] schreibt die
     * Mitglieder als Kommentar (Vorlage ohne Wirkung). Ohne neue Mitglieder oder bei vorhandenem Block bleibt der Text
     * gleich. `null` bei ungültigem Text.
     */
    fun insertBlock(
        text: String,
        path: List<String>,
        owner: String,
        note: String,
        members: List<Pair<String, JsonElement>>,
        commented: Boolean,
    ): String? = insertRawBlock(text, path, owner, note, members.map { (k, v) -> RawMember(k, render(v, "")) }, commented)

    /** Wie [insertBlock], aber mit fertigem JSONC-Text je Wert (Kommentare erlaubt, letzte Zeile ohne Kommentar). */
    fun insertRawBlock(
        text: String,
        path: List<String>,
        owner: String,
        note: String,
        members: List<RawMember>,
        commented: Boolean,
    ): String? {
        val withPath = parse(text)?.let { ensureObject(text, path) }
        val target = withPath?.let { objectAt(it, path) } ?: return null
        val fresh = members.filter { target.member(it.key) == null }
        val lines = fresh.map { m ->
            val member = "\"${escape(m.key)}\": ${m.value},"
            val body = if (commented) member.lines().joinToString("\n") { "// $it" } else member
            (m.comment?.let { "// $it\n" } ?: "") + body
        }
        return if (fresh.isEmpty() || hasBlockIn(withPath, target, owner)) {
            withPath
        } else {
            insertMembers(withPath, target, lines, header = "$OPEN_MARK$owner · $note", footer = "$CLOSE_MARK$owner")
        }
    }

    /** Kopfzeile des Blocks von [owner] (ohne Marke) oder `null`. */
    fun blockHeader(text: String, owner: String): String? = text.lineSequence()
        .map { it.trim() }
        .firstOrNull { it.startsWith(OPEN_MARK) && it.removePrefix(OPEN_MARK).substringBefore(' ') == owner }
        ?.removePrefix(OPEN_MARK)

    // Ob im Objekt [obj] schon ein Block von [owner] steht.
    private fun hasBlockIn(text: String, obj: Obj, owner: String): Boolean =
        blockOwners(text.substring(obj.open, obj.close + 1)).contains(owner)

    // Legt die Objekte unter [path] an, wo sie fehlen; `null`, wenn unterwegs ein Wert kein Objekt ist.
    private fun ensureObject(text: String, path: List<String>): String? {
        var current: String? = text
        for (depth in path.indices) {
            val doc = current ?: break
            val parent = objectAt(doc, path.take(depth))
            val member = parent?.member(path[depth])
            current = when {
                parent == null || (member != null && member.value == null) -> null
                member == null -> insertMembers(doc, parent, listOf("\"${escape(path[depth])}\": {},"), null, null)
                else -> doc
            }
        }
        return current
    }

    // Mitglieder (je fertig formatiert, mit Komma am Ende) vor der schließenden Klammer von [obj] einfügen.
    private fun insertMembers(text: String, obj: Obj, members: List<String>, header: String?, footer: String?): String? {
        val objIndent = lineIndent(text, obj.open)
        val indent = obj.members.firstOrNull()?.let { lineIndent(text, it.start) } ?: (objIndent + INDENT)
        val body = buildList {
            header?.let { add(it) }
            members.forEach { m -> add(m.lines().joinToString("\n$indent")) }
            footer?.let { add(it) }
        }.joinToString("") { "$indent$it\n" }
        val closeLineStart = text.lastIndexOf('\n', obj.close - 1) + 1
        val closeOnOwnLine = text.substring(closeLineStart, obj.close).isBlank() && closeLineStart > obj.open
        val inserted = if (closeOnOwnLine) {
            text.substring(0, closeLineStart) + body + text.substring(closeLineStart)
        } else {
            text.substring(0, obj.close).trimEnd() + "\n" + body + objIndent + text.substring(obj.close)
        }
        // Komma hinter dem bisher letzten Mitglied (abschließende Kommas sind in JSONC erlaubt).
        val last = obj.members.lastOrNull() ?: return inserted
        val lexer = Lexer(text).also { it.i = last.valueEnd }
        lexer.skip()
        return if (text.getOrNull(lexer.i) == ',') {
            inserted
        } else {
            inserted.substring(0, last.valueEnd) + "," + inserted.substring(last.valueEnd)
        }
    }

    private fun memberText(key: String, value: JsonElement): String = "\"${escape(key)}\": ${render(value, "")},"

    private fun render(value: JsonElement, indent: String): String =
        PRETTY.encodeToString(JsonElement.serializer(), value).lines().joinToString("\n$indent")

    private fun lineIndent(text: String, pos: Int): String {
        val lineStart = text.lastIndexOf('\n', pos - 1) + 1
        return text.substring(lineStart, pos).takeWhile { it == ' ' || it == '\t' }
    }

    private fun escape(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")

    // Zeichenweiser Leser mit Positionen; Kommentare und Leerraum werden übersprungen.
    private class Lexer(val t: String) {
        var i = 0

        fun skip() {
            while (i < t.length) {
                i = when {
                    t[i].isWhitespace() -> i + 1
                    t.startsWith("//", i) -> t.indexOf('\n', i).let { if (it < 0) t.length else it }
                    t.startsWith("/*", i) -> t.indexOf("*/", i + 2).let { if (it < 0) t.length else it + 2 }
                    else -> return
                }
            }
        }

        // Nur Leerzeichen und Tabs der aktuellen Zeile.
        fun skipInline() {
            while (i < t.length && (t[i] == ' ' || t[i] == '\t')) i++
        }

        fun obj(): Obj {
            val open = i++
            val members = ArrayList<Member>()
            while (true) {
                skip()
                when (val c = t.getOrNull(i) ?: error("} fehlt")) {
                    '}' -> return Obj(open, i++, members)
                    ',' -> i++
                    '"' -> members += member()
                    else -> error("Unerwartet '$c' bei $i")
                }
            }
        }

        private fun member(): Member {
            val start = i
            val key = string()
            skip()
            require(t.getOrNull(i) == ':') { "':' fehlt bei $i" }
            i++
            skip()
            val valueStart = i
            val value = value()
            return Member(key, start, valueStart, i, value)
        }

        private fun value(): Obj? = when (t.getOrNull(i)) {
            '{' -> obj()
            '[' -> array().let { null }
            '"' -> string().let { null }
            null -> error("Wert fehlt")
            else -> scalar().let { null }
        }

        private fun array() {
            i++
            while (true) {
                skip()
                when (t.getOrNull(i) ?: error("] fehlt")) {
                    ']' -> return i++.let { }
                    ',' -> i++
                    else -> value()
                }
            }
        }

        private fun string(): String {
            val sb = StringBuilder()
            i++
            while (i < t.length && t[i] != '"') {
                if (t[i] == '\\' && i + 1 < t.length) {
                    sb.append(t[i + 1])
                    i += 2
                } else {
                    sb.append(t[i++])
                }
            }
            require(i < t.length) { "\" fehlt" }
            i++
            return sb.toString()
        }

        private fun scalar() {
            val start = i
            while (i < t.length && !atScalarEnd()) i++
            require(i > start) { "Wert fehlt bei $start" }
        }

        private fun atScalarEnd(): Boolean = t[i] in SCALAR_END || t.startsWith("//", i) || t.startsWith("/*", i)

        companion object {
            private const val SCALAR_END = ",}] \t\r\n"
        }
    }
}
