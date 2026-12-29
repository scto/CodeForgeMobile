// Modul: :core:domain
package com.codeforge.core.domain.extension.security

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Aufruf einer Methode ([target], z. B. `java.net.URL#openConnection`) aus [caller] (z. B. `com.x.Api#fetch`). */
data class DexCall(val caller: String, val target: String)

/**
 * Liest aus einer DEX-Datei alle Methodenaufrufe (`invoke-*`) mit aufrufender Methode – ohne Bibliothek, nur nach dem
 * DEX-Format (Header, string_ids, type_ids, method_ids, class_defs, class_data, code_item). Defekte Dateien liefern
 * eine leere Liste statt einer Ausnahme.
 */
object DexReferences {

    // Breite (in 16-Bit-Einheiten) je Opcode; Pseudo-Befehle (Switch-/Array-Daten) berechnet [width].
    private val WIDTHS = IntArray(256) { 1 }.also { w ->
        fun set(range: IntRange, v: Int) = range.forEach { w[it] = v }
        set(0x02..0x02, 2); set(0x03..0x03, 3); set(0x05..0x05, 2); set(0x06..0x06, 3); set(0x08..0x08, 2)
        set(0x09..0x09, 3); set(0x13..0x13, 2); set(0x14..0x14, 3); set(0x15..0x16, 2); set(0x17..0x17, 3)
        set(0x18..0x18, 5); set(0x19..0x1a, 2); set(0x1b..0x1b, 3); set(0x1c..0x1c, 2); set(0x1f..0x20, 2)
        set(0x22..0x23, 2); set(0x24..0x26, 3); set(0x29..0x29, 2); set(0x2a..0x2c, 3); set(0x2d..0x3d, 2)
        set(0x44..0x6d, 2); set(0x6e..0x72, 3); set(0x74..0x78, 3); set(0x90..0xaf, 2); set(0xd0..0xe2, 2)
        set(0xfa..0xfb, 4); set(0xfc..0xfd, 3); set(0xfe..0xff, 2)
    }
    private val INVOKES = (0x6e..0x72).toSet() + (0x74..0x78) + 0xfa + 0xfb
    private const val DEX_MAGIC = "dex\n"
    private const val CLASS_DEF_SIZE = 32
    private const val CODE_HEADER = 16

    /** Alle Aufrufe in [dex]; Doppelte entfernt. */
    fun calls(dex: ByteArray): List<DexCall> = runCatching { read(dex) }.getOrDefault(emptyList())

    private fun read(dex: ByteArray): List<DexCall> {
        if (dex.size < 0x70 || String(dex, 0, 4, Charsets.ISO_8859_1) != DEX_MAGIC) return emptyList()
        val b = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val table = Tables(b)
        val result = LinkedHashSet<DexCall>()
        val classDefsSize = b.getInt(0x60)
        val classDefsOff = b.getInt(0x64)
        for (i in 0 until classDefsSize) {
            val dataOff = b.getInt(classDefsOff + i * CLASS_DEF_SIZE + 24)
            if (dataOff != 0) readClassData(b, dataOff, table, result)
        }
        return result.toList()
    }

    private fun readClassData(b: ByteBuffer, offset: Int, t: Tables, out: MutableSet<DexCall>) {
        val r = Uleb(b, offset)
        val staticFields = r.next()
        val instanceFields = r.next()
        val direct = r.next()
        val virtual = r.next()
        repeat((staticFields + instanceFields) * 2) { r.next() }
        for (count in intArrayOf(direct, virtual)) {
            var methodIdx = 0
            repeat(count) {
                methodIdx += r.next()
                r.next() // access_flags
                val codeOff = r.next()
                if (codeOff != 0) readCode(b, codeOff, t.method(methodIdx), t, out)
            }
        }
    }

    private fun readCode(b: ByteBuffer, codeOff: Int, caller: String, t: Tables, out: MutableSet<DexCall>) {
        val units = b.getInt(codeOff + 12)
        val start = codeOff + CODE_HEADER
        var pc = 0
        while (pc < units) {
            val unit = b.getShort(start + pc * 2).toInt() and 0xffff
            val op = unit and 0xff
            if (op in INVOKES && pc + 1 < units) {
                val idx = b.getShort(start + (pc + 1) * 2).toInt() and 0xffff
                out += DexCall(caller, t.method(idx))
            }
            pc += width(b, start, pc, unit).coerceAtLeast(1)
        }
    }

    private fun width(b: ByteBuffer, start: Int, pc: Int, unit: Int): Int {
        fun u(n: Int) = b.getShort(start + (pc + n) * 2).toInt() and 0xffff
        return when (unit) {
            0x0100 -> {
                u(1) * 2 + 4
            }
            0x0200 -> {
                u(1) * 4 + 2
            }
            0x0300 -> {
                val size = u(2) or (u(3) shl 16)
                (size * u(1) + 1) / 2 + 4
            }
            else -> {
                WIDTHS[unit and 0xff]
            }
        }
    }

    // Lookup-Tabellen der DEX-Datei (Strings werden erst bei Bedarf gelesen).
    private class Tables(private val b: ByteBuffer) {
        private val stringIdsOff = b.getInt(0x3C)
        private val typeIdsOff = b.getInt(0x44)
        private val methodIdsSize = b.getInt(0x58)
        private val methodIdsOff = b.getInt(0x5C)
        private val strings = HashMap<Int, String>()
        private val methods = HashMap<Int, String>()

        fun method(idx: Int): String {
            if (idx !in 0 until methodIdsSize) return "?"
            return methods.getOrPut(idx) {
                val off = methodIdsOff + idx * 8
                val cls = type(b.getShort(off).toInt() and 0xffff)
                "$cls#${string(b.getInt(off + 4))}"
            }
        }

        private fun type(idx: Int): String {
            val desc = string(b.getInt(typeIdsOff + idx * 4))
            return if (desc.startsWith("L") && desc.endsWith(";")) desc.substring(1, desc.length - 1).replace('/', '.') else desc
        }

        private fun string(idx: Int): String = strings.getOrPut(idx) {
            val dataOff = b.getInt(stringIdsOff + idx * 4)
            val r = Uleb(b, dataOff)
            r.next() // utf16_size
            var end = r.pos
            while (end < b.limit() && b.get(end).toInt() != 0) end++
            val bytes = ByteArray(end - r.pos)
            for (i in bytes.indices) bytes[i] = b.get(r.pos + i)
            String(bytes, Charsets.UTF_8)
        }
    }

    // ULEB128-Leser ab [pos].
    private class Uleb(private val b: ByteBuffer, var pos: Int) {
        fun next(): Int {
            var result = 0
            var shift = 0
            while (true) {
                val byte = b.get(pos++).toInt() and 0xff
                result = result or ((byte and 0x7f) shl shift)
                if (byte and 0x80 == 0) return result
                shift += 7
            }
        }
    }
}
