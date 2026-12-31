package com.codeforge.plugin.decompiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Beispielklasse (oberste Ebene: CFR überspringt verschachtelte Klassen ohne äußere Klasse). */
class DecompileSample {
    fun greet(name: String): String = "Hallo $name"
}

/** Echte Engines gegen eine kompilierte Testklasse (JVM-Bytecode). */
class DecompilerTest {

    private fun tmp() = File.createTempFile("cfdec", "").apply { delete(); mkdirs() }

    private fun sampleClass(dir: File): File {
        val res = DecompileSample::class.java.getResource("DecompileSample.class")!!
        return File(dir, "Sample.class").apply { writeBytes(res.readBytes()) }
    }

    private fun sampleJar(dir: File): File {
        val bytes = DecompileSample::class.java.getResource("DecompileSample.class")!!.readBytes()
        return File(dir, "sample.jar").apply {
            ZipOutputStream(outputStream()).use { z ->
                z.putNextEntry(ZipEntry("com/codeforge/plugin/decompiler/DecompileSample.class"))
                z.write(bytes)
                z.closeEntry()
            }
        }
    }

    @Test
    fun detectsKinds() {
        val d = tmp()
        assertEquals(InputKind.CLASS, Decompiler.kindOf(sampleClass(d)))
        assertEquals(InputKind.JAR, Decompiler.kindOf(sampleJar(d)))
        assertEquals(InputKind.DEX, Decompiler.kindOf(File(d, "c.dex").apply { writeBytes("dex\n035\u0000".toByteArray()) }))
        assertNull(Decompiler.kindOf(File(d, "a.txt").apply { writeText("hallo") }))
        val apk = File(d, "a.apk").apply {
            ZipOutputStream(outputStream()).use { z -> z.putNextEntry(ZipEntry("classes.dex")); z.write(1); z.closeEntry() }
        }
        assertEquals(InputKind.APK, Decompiler.kindOf(apk))
    }

    @Test
    fun defaultEngineAndOutDir() {
        val dec = Decompiler()
        assertEquals("cfr", dec.defaultFor(InputKind.JAR).id)
        assertEquals("jadx", dec.defaultFor(InputKind.APK).id)
        val d = tmp()
        val f = File(d, "app.apk")
        assertEquals("app-quellen", Decompiler.outDirFor(f).name)
        File(d, "app-quellen").mkdirs()
        assertEquals("app-quellen-2", Decompiler.outDirFor(f).name)
    }

    @Test
    fun cfrDecompilesJar() {
        val d = tmp()
        val r = Decompiler().decompile(sampleJar(d), File(d, "out"))
        assertEquals("cfr", r.engine)
        val src = r.files.single { it.endsWith(".java") }
        assertTrue(File(r.outDir, src).readText().contains("greet"))
    }

    @Test
    fun jadxDecompilesJar() {
        val d = tmp()
        val r = Decompiler().decompile(sampleJar(d), File(d, "out"), engineId = "jadx")
        val src = r.files.first { it.endsWith(".java") }
        assertTrue(File(r.outDir, src).readText().contains("greet"))
    }

    @Test
    fun rejectsWrongEngine() {
        val d = tmp()
        val dex = File(d, "c.dex").apply { writeBytes("dex\n035\u0000".toByteArray()) }
        assertTrue(runCatching { Decompiler().decompile(dex, File(d, "o"), engineId = "cfr") }.isFailure)
    }
}
