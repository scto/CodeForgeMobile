package com.codeforge.plugin.pasteimage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime

class ImageRefTest {
    @Test
    fun `name from template`() {
        val now = LocalDateTime.of(2026, 12, 17, 6, 5, 9)
        assertEquals("README-20261217-060509", ImageRef.name("{file}-{date}-{time}", "/p/README.md", now))
        assertEquals("shot-image", ImageRef.name("shot {file}", null, now))
    }

    @Test
    fun `relative path from file`() {
        assertEquals("../docs/images/a.png", ImageRef.relative(File("/p/docs/images/a.png"), File("/p/src/README.md")))
        assertEquals("images/a.png", ImageRef.relative(File("/p/docs/images/a.png"), File("/p/docs/x.md")))
    }

    @Test
    fun `reference per file type`() {
        assertEquals("![Logo](a.png)", ImageRef.reference("a.png", "Logo", "x.md"))
        assertEquals("<img src=\"a.png\" alt=\"Logo\">", ImageRef.reference("a.png", "Logo", "x.html"))
        assertEquals("image::a.png[Logo]", ImageRef.reference("a.png", "Logo", "x.adoc"))
    }

    @Test
    fun `unique file name`() {
        val dir = Files.createTempDirectory("img").toFile()
        File(dir, "a.png").writeText("x")
        assertEquals("a-2.png", ImageRef.unique(dir, "a", "png").name)
        assertEquals("png", ImageRef.extension(null))
        assertEquals("jpg", ImageRef.extension("image/jpeg"))
    }
}
