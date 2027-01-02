package com.codeforge.plugin.imagegallery

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryTest {
    private val root = Files.createTempDirectory("gal").toFile().apply {
        fun put(path: String, text: String = "x") = File(this, path).apply { parentFile.mkdirs(); writeText(text) }
        put("app/src/main/res/drawable/ic_star.xml", "<vector android:width=\"24dp\"/>")
        put("app/src/main/res/drawable/shape_bg.xml", "<shape/>")
        put("app/src/main/res/mipmap-xxhdpi/ic_launcher.png")
        put("app/src/main/assets/img/logo.svg")
        put("app/build/out/cached.png")
        put("web/photo.JPEG")
        put("docs/readme.md")
    }

    @Test
    fun scansImagesSkipsBuildAndNonVectors() {
        val paths = Gallery.scan(root).map { it.relativePath }
        assertEquals(
            listOf(
                "app/src/main/assets/img/logo.svg",
                "app/src/main/res/drawable/ic_star.xml",
                "app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
                "web/photo.JPEG",
            ),
            paths,
        )
        assertEquals("jpeg", Gallery.scan(root).last().format)
    }

    @Test
    fun everywhereIncludesBuildAndLooseVectors() {
        File(root, "lib/icons/loose.xml").apply { parentFile.mkdirs(); writeText("<vector/>") }
        val paths = Gallery.scan(root, everywhere = true).map { it.relativePath }
        assertTrue("app/build/out/cached.png" in paths)
        assertTrue("lib/icons/loose.xml" in paths)
        assertTrue("app/src/main/res/drawable/shape_bg.xml" !in paths)
    }

    @Test
    fun filtersByFormatAndQuery() {
        val all = Gallery.scan(root)
        assertEquals(listOf("svg", "png", "jpg", "xml").sorted(), Gallery.formatsIn(all).sorted())
        assertEquals(1, Gallery.filter(all, setOf("jpg"), "").size)
        assertEquals(listOf("app/src/main/res/drawable/ic_star.xml"), Gallery.filter(all, emptySet(), "drawable star").map { it.relativePath })
        assertTrue(Gallery.filter(all, setOf("gif"), "").isEmpty())
    }

    @Test
    fun referencesDependOnLocationAndLanguage() {
        val all = Gallery.scan(root).associateBy { it.file.name }
        assertEquals("R.mipmap.ic_launcher", Gallery.referenceFor(all.getValue("ic_launcher.png"), "kotlin"))
        assertEquals("@drawable/ic_star", Gallery.referenceFor(all.getValue("ic_star.xml"), "xml"))
        assertEquals("img/logo.svg", Gallery.referenceFor(all.getValue("logo.svg"), "dart"))
        assertEquals("web/photo.JPEG", Gallery.referenceFor(all.getValue("photo.JPEG"), null))
        assertEquals("812 B", Gallery.size(812))
        assertEquals("2 KB", Gallery.size(2_100))
    }
}
