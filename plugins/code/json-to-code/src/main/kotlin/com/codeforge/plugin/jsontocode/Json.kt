package com.codeforge.plugin.jsontocode

/** Kleiner JSON-Parser, der die Reihenfolge der Schlüssel behält (für lesbare Datenklassen). */
object Json {
    /** Zahl mit Kennzeichen, ob sie ganzzahlig ist. */
    data class Num(val text: String) {
        val isInteger: Boolean get() = text.none { it == '.' || it == 'e' || it == 'E' }
    }

    class ParseException(message: String) : IllegalArgumentException(message)

    /** Ergebnis: Map (LinkedHashMap), List, String, Num, Boolean oder null. */
    fun parse(text: String): Any? {
        val p = Parser(text)
        p.ws()
        val v = p.value()
        p.ws()
        if (p.i != text.length) throw ParseException("Unerwartetes Zeichen an Position ${p.i}")
        return v
    }

    private class Parser(val s: String) {
        var i = 0

        fun ws() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(): Any? {
            if (i >= s.length) throw ParseException("Unerwartetes Ende")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw ParseException("Unerwartetes Zeichen '$c' an Position $i")
            }
        }

        fun literal(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) throw ParseException("Erwartet $word an Position $i")
            i += word.length
            return v
        }

        fun num(): Num {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            return Num(s.substring(start, i))
        }

        fun str(): String {
            val sb = StringBuilder()
            i++
            while (i < s.length) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val e = s.getOrNull(i++) ?: throw ParseException("Unerwartetes Ende")
                        when (e) {
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                sb.append(s.substring(i, i + HEX).toInt(HEX_RADIX).toChar())
                                i += HEX
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw ParseException("Zeichenkette nicht geschlossen")
        }

        fun arr(): List<Any?> {
            val out = ArrayList<Any?>()
            i++
            ws()
            if (s.getOrNull(i) == ']') {
                i++
                return out
            }
            while (true) {
                ws()
                out += value()
                ws()
                when (s.getOrNull(i++)) {
                    ',' -> continue
                    ']' -> return out
                    else -> throw ParseException("Erwartet , oder ] an Position ${i - 1}")
                }
            }
        }

        fun obj(): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            i++
            ws()
            if (s.getOrNull(i) == '}') {
                i++
                return out
            }
            while (true) {
                ws()
                if (s.getOrNull(i) != '"') throw ParseException("Erwartet Schlüssel an Position $i")
                val key = str()
                ws()
                if (s.getOrNull(i++) != ':') throw ParseException("Erwartet : an Position ${i - 1}")
                ws()
                out[key] = value()
                ws()
                when (s.getOrNull(i++)) {
                    ',' -> continue
                    '}' -> return out
                    else -> throw ParseException("Erwartet , oder } an Position ${i - 1}")
                }
            }
        }

        private companion object {
            const val HEX = 4
            const val HEX_RADIX = 16
        }
    }
}
