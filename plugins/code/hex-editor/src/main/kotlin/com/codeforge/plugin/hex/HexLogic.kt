package com.codeforge.plugin.hex

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Darstellung von Offsets, Bytes und Zeichen. */
object HexFormat {
    private const val PRINTABLE_FIRST = 0x20
    private const val PRINTABLE_LAST = 0x7E

    /** Offset als Hex mit mindestens 8 Stellen (bzw. mehr bei großen Dateien). */
    fun offset(value: Long, uppercase: Boolean = true): String {
        val hex = java.lang.Long.toHexString(value).padStart(OFFSET_DIGITS, '0')
        return if (uppercase) hex.uppercase(Locale.ROOT) else hex
    }

    fun byte(value: Int, uppercase: Boolean = true): String {
        val hex = Integer.toHexString(value and BYTE_MASK).padStart(2, '0')
        return if (uppercase) hex.uppercase(Locale.ROOT) else hex
    }

    /** Druckbares ASCII-Zeichen oder `·`. */
    fun ascii(value: Int): Char = if (value in PRINTABLE_FIRST..PRINTABLE_LAST) value.toChar() else '·'

    /** Bytes als „4F 6B 0A“. */
    fun bytes(bytes: ByteArray, uppercase: Boolean = true): String =
        bytes.joinToString(" ") { byte(it.toInt(), uppercase) }

    private const val OFFSET_DIGITS = 8
    private const val BYTE_MASK = 0xFF
}

/** Eingaben des Nutzers: Offsets und Byte-Folgen. */
object HexInput {
    private val HEX_BYTE = Regex("^[0-9a-fA-F]{1,2}$")

    /**
     * Offset aus „0x1F“, „1Fh“, „#1F“ (hex), „31“ (dezimal) oder Hex mit Buchstaben ohne Präfix („1f“).
     * Relativ mit „+10“/„-0x10“ bezogen auf [current]. `null` bei ungültiger Eingabe.
     */
    fun parseOffset(text: String, current: Long = 0): Long? {
        var t = text.trim().replace("_", "").replace(" ", "")
        if (t.isEmpty()) return null
        val sign = when (t.first()) {
            '+' -> 1
            '-' -> -1
            else -> 0
        }
        if (sign != 0) t = t.drop(1)
        val value = when {
            t.startsWith("0x", ignoreCase = true) -> t.drop(2).toLongOrNull(HEX)
            t.startsWith("#") -> t.drop(1).toLongOrNull(HEX)
            t.endsWith("h", ignoreCase = true) -> t.dropLast(1).toLongOrNull(HEX)
            t.all { it.isDigit() } -> t.toLongOrNull()
            else -> t.toLongOrNull(HEX)
        } ?: return null
        val result = if (sign == 0) value else current + sign * value
        return result.takeIf { it >= 0 }
    }

    /**
     * Byte-Folge aus Hex („4F 6B 0a“, „4F6B0A“, „0x4F,0x6B“). `null` bei ungültiger Eingabe oder ungerader Ziffernzahl
     * ohne Trenner.
     */
    fun parseBytes(text: String): ByteArray? {
        val cleaned = text.trim().replace("0x", " ", ignoreCase = true).replace(',', ' ').replace(';', ' ')
        if (cleaned.isBlank()) return null
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val parts = if (tokens.size == 1 && tokens[0].length > 2) {
            val t = tokens[0]
            if (t.length % 2 != 0) return null
            t.chunked(2)
        } else {
            tokens
        }
        if (parts.any { !HEX_BYTE.matches(it) }) return null
        return ByteArray(parts.size) { parts[it].toInt(HEX).toByte() }
    }

    private const val HEX = 16
}

/** Suchmuster: Byte oder Platzhalter (`null` = beliebiges Byte). */
class HexPattern private constructor(private val items: Array<Int?>, private val ignoreCase: Boolean) {
    val length: Int get() = items.size

    fun matchesAt(doc: HexDocument, offset: Int): Boolean {
        if (offset + items.size > doc.size) return false
        for (i in items.indices) {
            val want = items[i] ?: continue
            var have = doc[offset + i]
            var w = want
            if (ignoreCase) {
                have = lowerAscii(have)
                w = lowerAscii(w)
            }
            if (have != w) return false
        }
        return true
    }

    companion object {
        private const val UPPER_A = 'A'.code
        private const val UPPER_Z = 'Z'.code
        private const val CASE_OFFSET = 32
        private const val HEX = 16

        private fun lowerAscii(b: Int): Int = if (b in UPPER_A..UPPER_Z) b + CASE_OFFSET else b

        /** Hex-Muster wie „4F ?? 0A“ oder „4F??0A“; `??` ist ein Platzhalter. */
        fun hex(text: String): HexPattern? {
            val compact = text.replace(Regex("[\\s,]"), "").replace("0x", "", ignoreCase = true)
            if (compact.isEmpty() || compact.length % 2 != 0) return null
            val items = compact.chunked(2).map { pair ->
                when {
                    pair == "??" -> null
                    pair.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } -> pair.toInt(HEX)
                    else -> return null
                }
            }
            if (items.all { it == null }) return null
            return HexPattern(items.toTypedArray(), ignoreCase = false)
        }

        /** Text als UTF-8; [ignoreCase] gilt für ASCII-Buchstaben. */
        fun text(text: String, ignoreCase: Boolean): HexPattern? {
            if (text.isEmpty()) return null
            val bytes = text.toByteArray(Charsets.UTF_8)
            return HexPattern(Array(bytes.size) { bytes[it].toInt() and 0xFF }, ignoreCase)
        }
    }
}

/** Suche im Dokument. */
object HexSearch {
    /** Alle Treffer (höchstens [limit]); Treffer überlappen sich nicht. */
    fun findAll(doc: HexDocument, pattern: HexPattern, limit: Int = DEFAULT_LIMIT): List<Int> {
        val out = ArrayList<Int>()
        var i = 0
        val last = doc.size - pattern.length
        while (i <= last && out.size < limit) {
            if (pattern.matchesAt(doc, i)) {
                out += i
                i += pattern.length
            } else {
                i++
            }
        }
        return out
    }

    /** Index des ersten Treffers ab [from] (mit Umlauf); -1 ohne Treffer. */
    fun next(hits: List<Int>, from: Int): Int {
        if (hits.isEmpty()) return -1
        val idx = hits.indexOfFirst { it > from }
        return if (idx >= 0) idx else 0
    }

    /** Index des letzten Treffers vor [from] (mit Umlauf); -1 ohne Treffer. */
    fun previous(hits: List<Int>, from: Int): Int {
        if (hits.isEmpty()) return -1
        val idx = hits.indexOfLast { it < from }
        return if (idx >= 0) idx else hits.lastIndex
    }

    const val DEFAULT_LIMIT = 10_000
}

/** Daten-Inspektor wie im VS-Code-Hex-Editor: deutet die Bytes ab einem Offset als verschiedene Typen. */
object DataInspector {

    data class Row(val label: String, val value: String)

    /** Zeilen für [bytes] (ab dem ausgewählten Offset, bis zu 8 Bytes). Fehlende Bytes ergeben „–“. */
    fun inspect(bytes: ByteArray, littleEndian: Boolean): List<Row> {
        val order = if (littleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        fun buf(n: Int): ByteBuffer? = if (bytes.size < n) null else ByteBuffer.wrap(bytes, 0, n).order(order)
        val dash = "–"
        val rows = ArrayList<Row>()
        val b0 = bytes.firstOrNull()?.toInt()
        rows += Row("binary", b0?.let { Integer.toBinaryString(it and BYTE_MASK).padStart(BITS, '0') } ?: dash)
        rows += Row("octal", b0?.let { Integer.toOctalString(it and BYTE_MASK).padStart(OCTAL_DIGITS, '0') } ?: dash)
        rows += Row("uint8", b0?.let { (it and BYTE_MASK).toString() } ?: dash)
        rows += Row("int8", b0?.toString() ?: dash)
        rows += Row("uint16", buf(2)?.short?.toInt()?.and(SHORT_MASK)?.toString() ?: dash)
        rows += Row("int16", buf(2)?.short?.toString() ?: dash)
        rows += Row("uint24", uint24(bytes, littleEndian)?.toString() ?: dash)
        rows += Row("uint32", buf(INT_BYTES)?.int?.toLong()?.and(INT_MASK)?.toString() ?: dash)
        rows += Row("int32", buf(INT_BYTES)?.int?.toString() ?: dash)
        rows += Row("uint64", buf(LONG_BYTES)?.long?.toULong()?.toString() ?: dash)
        rows += Row("int64", buf(LONG_BYTES)?.long?.toString() ?: dash)
        rows += Row("float32", buf(INT_BYTES)?.float?.toString() ?: dash)
        rows += Row("float64", buf(LONG_BYTES)?.double?.toString() ?: dash)
        rows += Row("UTF-8", utf8Char(bytes) ?: dash)
        rows += Row("UTF-16", utf16Char(bytes, littleEndian) ?: dash)
        rows += Row("Unix-Zeit (32)", buf(INT_BYTES)?.int?.toLong()?.and(INT_MASK)?.let { unixTime(it) } ?: dash)
        return rows
    }

    private fun uint24(bytes: ByteArray, littleEndian: Boolean): Int? {
        if (bytes.size < UINT24_BYTES) return null
        val a = bytes[0].toInt() and BYTE_MASK
        val b = bytes[1].toInt() and BYTE_MASK
        val c = bytes[2].toInt() and BYTE_MASK
        return if (littleEndian) a or (b shl BYTE_BITS) or (c shl 2 * BYTE_BITS) else (a shl 2 * BYTE_BITS) or (b shl BYTE_BITS) or c
    }

    /** Erstes UTF-8-Zeichen (1–4 Bytes) oder `null` bei ungültiger Folge. */
    fun utf8Char(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val first = bytes[0].toInt() and BYTE_MASK
        val len = when {
            first < 0x80 -> 1
            first shr 5 == 0b110 -> 2
            first shr 4 == 0b1110 -> 3
            first shr 3 == 0b11110 -> 4
            else -> return null
        }
        if (bytes.size < len) return null
        return decodeStrict(bytes.copyOf(len), Charsets.UTF_8)?.let(::visible)
    }

    private fun utf16Char(bytes: ByteArray, littleEndian: Boolean): String? {
        if (bytes.size < 2) return null
        val cs = if (littleEndian) Charsets.UTF_16LE else Charsets.UTF_16BE
        val unit = ByteBuffer.wrap(bytes, 0, 2).order(if (littleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN).short.toInt().toChar()
        val n = if (Character.isHighSurrogate(unit) && bytes.size >= INT_BYTES) INT_BYTES else 2
        return decodeStrict(bytes.copyOf(n), cs)?.let(::visible)
    }

    private fun decodeStrict(bytes: ByteArray, cs: java.nio.charset.Charset): String? = try {
        cs.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        null
    }

    private fun visible(s: String): String {
        val cp = s.codePointAt(0)
        return if (Character.isISOControl(cp)) "U+%04X".format(cp) else "$s  (U+%04X)".format(cp)
    }

    private fun unixTime(seconds: Long): String {
        val f = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.ROOT)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date(seconds * MILLIS))
    }

    private const val BYTE_MASK = 0xFF
    private const val SHORT_MASK = 0xFFFF
    private const val INT_MASK = 0xFFFFFFFFL
    private const val BITS = 8
    private const val BYTE_BITS = 8
    private const val OCTAL_DIGITS = 3
    private const val INT_BYTES = 4
    private const val LONG_BYTES = 8
    private const val UINT24_BYTES = 3
    private const val MILLIS = 1000L
}
