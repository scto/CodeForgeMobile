package com.codeforge.plugin.hex

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HexLogicTest {

    private fun doc(vararg b: Int) = HexDocument(ByteArray(b.size) { b[it].toByte() })

    @Test
    fun replaceInsertDeleteUndoRedo() {
        val d = doc(0x00, 0x11, 0x22, 0x33)
        d.replace(1, byteArrayOf(0x7F, 0x7E))
        assertArrayEquals(byteArrayOf(0x00, 0x7F, 0x7E, 0x33), d.toByteArray())
        d.insert(0, byteArrayOf(0x01))
        d.delete(4, 10)
        assertArrayEquals(byteArrayOf(0x01, 0x00, 0x7F, 0x7E), d.toByteArray())
        assertTrue(d.isDirty)
        d.undo(); d.undo(); d.undo()
        assertArrayEquals(byteArrayOf(0x00, 0x11, 0x22, 0x33), d.toByteArray())
        assertFalse(d.isDirty)
        assertEquals(1, d.redo())
        assertArrayEquals(byteArrayOf(0x00, 0x7F, 0x7E, 0x33), d.toByteArray())
    }

    @Test
    fun replaceAtEndAppends() {
        val d = doc(0xAA)
        d.replace(1, byteArrayOf(0x01, 0x02))
        assertEquals(3, d.size)
        d.replace(0, byteArrayOf(0x55, 0x66, 0x77, 0x08))
        assertArrayEquals(byteArrayOf(0x55, 0x66, 0x77, 0x08), d.toByteArray())
    }

    @Test
    fun savedStateLostAfterBranch() {
        val d = doc(1, 2, 3)
        d.replace(0, byteArrayOf(9))
        d.markSaved()
        d.undo()
        assertTrue(d.isDirty)
        d.replace(1, byteArrayOf(8))
        assertTrue(d.isDirty)
        d.undo()
        assertTrue(d.isDirty)
    }

    @Test
    fun parseOffset() {
        assertEquals(31L, HexInput.parseOffset("0x1F"))
        assertEquals(31L, HexInput.parseOffset("1Fh"))
        assertEquals(31L, HexInput.parseOffset("#1f"))
        assertEquals(31L, HexInput.parseOffset("31"))
        assertEquals(31L, HexInput.parseOffset("1f"))
        assertEquals(26L, HexInput.parseOffset("+0x10", current = 10))
        assertEquals(5L, HexInput.parseOffset("-5", current = 10))
        assertNull(HexInput.parseOffset("-20", current = 10))
        assertNull(HexInput.parseOffset("xyz"))
    }

    @Test
    fun parseBytes() {
        assertArrayEquals(byteArrayOf(0x4F, 0x6B, 0x0A), HexInput.parseBytes("4F 6B 0a"))
        assertArrayEquals(byteArrayOf(0x4F, 0x6B, 0x0A), HexInput.parseBytes("4F6B0A"))
        assertArrayEquals(byteArrayOf(0x4F, 0x0A), HexInput.parseBytes("0x4F,0x0A"))
        assertNull(HexInput.parseBytes("4F6"))
        assertNull(HexInput.parseBytes("ZZ"))
        assertNull(HexInput.parseBytes(" "))
    }

    @Test
    fun searchHexWithWildcardAndText() {
        val d = HexDocument("Hallo Welt, hallo Android".toByteArray())
        val text = HexPattern.text("hallo", ignoreCase = true)!!
        assertEquals(listOf(0, 12), HexSearch.findAll(d, text))
        assertEquals(listOf(12), HexSearch.findAll(d, HexPattern.text("hallo", ignoreCase = false)!!))
        val hex = HexPattern.hex("6C ?? 6F")!!
        assertEquals(listOf(2, 14), HexSearch.findAll(d, hex))
        assertNull(HexPattern.hex("?? ??"))
        assertNull(HexPattern.hex("4"))
        assertEquals(1, HexSearch.next(listOf(0, 12), 0))
        assertEquals(0, HexSearch.next(listOf(0, 12), 20))
        assertEquals(1, HexSearch.previous(listOf(0, 12), 0))
    }

    @Test
    fun inspectorLittleAndBigEndian() {
        val bytes = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0, 0, 0, 0)
        val le = DataInspector.inspect(bytes, littleEndian = true).associate { it.label to it.value }
        val be = DataInspector.inspect(bytes, littleEndian = false).associate { it.label to it.value }
        assertEquals("00000001", le["binary"])
        assertEquals("513", le["uint16"])
        assertEquals("258", be["uint16"])
        assertEquals("67305985", le["int32"])
        assertEquals("16909060", be["int32"])
        assertEquals("197121", le["uint24"])
        val neg = DataInspector.inspect(byteArrayOf(-1, -1, -1, -1, -1, -1, -1, -1), true).associate { it.label to it.value }
        assertEquals("-1", neg["int8"])
        assertEquals("255", neg["uint8"])
        assertEquals("4294967295", neg["uint32"])
        assertEquals("18446744073709551615", neg["uint64"])
        assertEquals("–", DataInspector.inspect(byteArrayOf(1), true).first { it.label == "int32" }.value)
    }

    @Test
    fun utf8Characters() {
        assertTrue(DataInspector.utf8Char("ä".toByteArray())!!.startsWith("ä"))
        assertTrue(DataInspector.utf8Char("😀".toByteArray())!!.startsWith("😀"))
        assertNull(DataInspector.utf8Char(byteArrayOf(0xC3.toByte())))
        assertEquals("U+000A", DataInspector.utf8Char(byteArrayOf(0x0A)))
    }

    @Test
    fun formatting() {
        assertEquals("0000001F", HexFormat.offset(31))
        assertEquals("0a", HexFormat.byte(10, uppercase = false))
        assertEquals('·', HexFormat.ascii(0))
        assertEquals('A', HexFormat.ascii(0x41))
        assertEquals("4F 0A", HexFormat.bytes(byteArrayOf(0x4F, 0x0A)))
    }
}
