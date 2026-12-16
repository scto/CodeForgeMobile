package com.codeforge.plugin.archiveviewer

import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchivesTest {
    private val dir = Files.createTempDirectory("arc").toFile()

    private fun zip(name: String, entries: Map<String, String>): File = File(dir, name).also { f ->
        ZipOutputStream(f.outputStream()).use { z ->
            entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
        }
    }

    // Minimaler TAR-Schreiber für den Test (USTAR-Kopf mit Name, Größe, Typ, Prüfsumme).
    private fun tar(entries: Map<String, String>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        entries.forEach { (n, t) ->
            val h = ByteArray(512)
            n.toByteArray().copyInto(h, 0)
            "0000644\u0000".toByteArray().copyInto(h, 100)
            String.format("%011o\u0000", t.length).toByteArray().copyInto(h, 124)
            String.format("%011o\u0000", 1_700_000_000).toByteArray().copyInto(h, 136)
            h[156] = '0'.code.toByte()
            "ustar\u000000".toByteArray().copyInto(h, 257)
            "        ".toByteArray().copyInto(h, 148)
            val sum = h.sumOf { it.toInt() and 0xFF }
            String.format("%06o\u0000 ", sum).toByteArray().copyInto(h, 148)
            out.write(h)
            out.write(t.toByteArray())
            out.write(ByteArray((512 - t.length % 512) % 512))
        }
        out.write(ByteArray(1024))
        return out.toByteArray()
    }

    @Test
    fun zipListReadExtract() {
        val f = zip("lib.aar", mapOf("AndroidManifest.xml" to "<manifest/>", "res/values/v.xml" to "<r/>", "../evil.txt" to "x"))
        assertEquals(ArchiveKind.ZIP, Archives.kindOf(f.name))
        assertEquals(listOf("../evil.txt", "AndroidManifest.xml", "res/values/v.xml"), Archives.list(f).map { it.name })
        assertEquals("<manifest/>", Archives.read(f, "AndroidManifest.xml").toString(Charsets.UTF_8))
        val target = File(dir, "out")
        assertEquals(2, Archives.extract(f, target))
        assertTrue(File(target, "res/values/v.xml").isFile)
        assertFalse(File(dir, "evil.txt").exists())
    }

    @Test
    fun tarAndTarGz() {
        val data = tar(mapOf("a.txt" to "hallo", "src/b.kt" to "fun b() = 1"))
        val t = File(dir, "x.tar").apply { writeBytes(data) }
        assertEquals(listOf("a.txt", "src/b.kt"), Archives.list(t).map { it.name })
        assertEquals("fun b() = 1", Archives.read(t, "src/b.kt").toString(Charsets.UTF_8))
        val tgz = File(dir, "x.tgz").apply { GZIPOutputStream(outputStream()).use { it.write(data) } }
        assertEquals(5, Archives.list(tgz).first().size)
        assertEquals(2, Archives.extract(tgz, File(dir, "tgz")))
        val gz = File(dir, "log.txt.gz").apply { GZIPOutputStream(outputStream()).use { it.write("zeile".toByteArray()) } }
        assertEquals("zeile", Archives.read(gz, "log.txt").toString(Charsets.UTF_8))
    }

    @Test
    fun textDetection() {
        assertTrue(Archives.looksLikeText("ä ö ü text".toByteArray()))
        assertFalse(Archives.looksLikeText(byteArrayOf(1, 0, 2)))
        assertEquals(null, Archives.kindOf("bild.png"))
    }
}
