/**
 * Modul: :code-plugins:arb-editor
 *
 * Kleiner JSON-Leser/-Schreiber, der die Reihenfolge der Schlüssel behält (ARB-Dateien sollen nach dem Speichern
 * wie vorher aussehen) – JsonTest.
 */
package com.codeforge.plugin.arbeditor

object Json {
    /** Liest JSON in LinkedHashMap/List/String/Double/Long/Boolean/null. */
    fun parse(text: String): Any? = Parser(text).run { value().also { ws(); require(pos == text.length) { "Unerwartetes Zeichen bei $pos" } } }

    /** Schreibt mit zwei Leerzeichen Einrückung und Zeilenumbruch am Ende. */
    fun write(value: Any?): String = StringBuilder().also { write(it, value, 0) }.append('\n').toString()

    private fun write(sb: StringBuilder, v: Any?, depth: Int) {
        val pad = "  ".repeat(depth + 1)
        when (v) {
            null -> sb.append("null")
            is String -> quote(sb, v)
            is Boolean, is Long, is Int -> sb.append(v.toString())
            is Double -> sb.append(if (v % 1.0 == 0.0 && v in LONG_RANGE) v.toLong().toString() else v.toString())
            is Map<*, *> -> {
                if (v.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append("{\n")
                v.entries.forEachIndexed { i, (k, value) ->
                    sb.append(pad)
                    quote(sb, k.toString())
                    sb.append(": ")
                    write(sb, value, depth + 1)
                    if (i < v.size - 1) sb.append(',')
                    sb.append('\n')
                }
                sb.append("  ".repeat(depth)).append('}')
            }
            is List<*> -> {
                if (v.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append("[\n")
                v.forEachIndexed { i, item ->
                    sb.append(pad)
                    write(sb, item, depth + 1)
                    if (i < v.size - 1) sb.append(',')
                    sb.append('\n')
                }
                sb.append("  ".repeat(depth)).append(']')
            }
            else -> quote(sb, v.toString())
        }
    }

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        s.forEach { c ->
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ') sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
            }
        }
        sb.append('"')
    }

    private val LONG_RANGE = -9.0E15..9.0E15

    private class Parser(val s: String) {
        var pos = 0

        fun ws() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun value(): Any? {
            ws()
            require(pos < s.length) { "JSON endet unerwartet" }
            return when (s[pos]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> num()
            }
        }

        private fun literal(word: String, v: Any?): Any? {
            require(s.startsWith(word, pos)) { "Ungültiger Wert bei $pos" }
            pos += word.length
            return v
        }

        private fun obj(): LinkedHashMap<String, Any?> {
            val m = LinkedHashMap<String, Any?>()
            pos++
            ws()
            if (s[pos] == '}') return m.also { pos++ }
            while (true) {
                ws()
                val k = str()
                ws()
                require(s[pos] == ':') { "':' erwartet bei $pos" }
                pos++
                m[k] = value()
                ws()
                when (s[pos++]) {
                    ',' -> continue
                    '}' -> return m
                    else -> error("',' oder '}' erwartet bei ${pos - 1}")
                }
            }
        }

        private fun arr(): List<Any?> {
            val l = mutableListOf<Any?>()
            pos++
            ws()
            if (s[pos] == ']') return l.also { pos++ }
            while (true) {
                l += value()
                ws()
                when (s[pos++]) {
                    ',' -> continue
                    ']' -> return l
                    else -> error("',' oder ']' erwartet bei ${pos - 1}")
                }
            }
        }

        fun str(): String {
            require(s[pos] == '"') { "'\"' erwartet bei $pos" }
            pos++
            val sb = StringBuilder()
            while (s[pos] != '"') {
                val c = s[pos++]
                if (c != '\\') {
                    sb.append(c)
                    continue
                }
                when (val e = s[pos++]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    'r' -> sb.append('\r')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000c')
                    'u' -> {
                        sb.append(s.substring(pos, pos + HEX).toInt(HEX_RADIX).toChar())
                        pos += HEX
                    }
                    else -> sb.append(e)
                }
            }
            pos++
            return sb.toString()
        }

        private fun num(): Any {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "+-.eE")) pos++
            val t = s.substring(start, pos)
            return t.toLongOrNull() ?: t.toDouble()
        }

        private companion object {
            const val HEX = 4
            const val HEX_RADIX = 16
        }
    }
}
