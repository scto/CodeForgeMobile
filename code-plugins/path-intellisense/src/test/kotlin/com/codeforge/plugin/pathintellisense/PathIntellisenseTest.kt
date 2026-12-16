package com.codeforge.plugin.pathintellisense

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PathIntellisenseTest {
    private val root = Files.createTempDirectory("pi").toFile().apply {
        File(this, "app/src/main/assets/img").mkdirs()
        File(this, "app/src/main/assets/data.json").writeText("{}")
        File(this, "app/src/main/assets/.hidden").writeText("")
        File(this, "app/src/main/kotlin").mkdirs()
        File(this, "web/util.ts").apply { parentFile.mkdirs(); writeText("x") }
    }
    private val file = File(root, "app/src/main/kotlin/Main.kt").path

    @Test
    fun detectsPathsInStringsOnly() {
        val text = "val a = \"./as"
        assertEquals(PathContext("./as", 9), PathIntellisense.contextAt(text, text.length))
        assertNull(PathIntellisense.contextAt("val a = \"hallo", 14))
        assertNull(PathIntellisense.contextAt("val a = 1 / 2", 13))
        assertNull(PathIntellisense.contextAt("val u = \"https://x/", 19))
        assertNull(PathIntellisense.contextAt("val a = \"x\" + ./", 16))
        assertEquals("../assets/", PathIntellisense.contextAt("f('../assets/da", 15)!!.directory)
        assertEquals("da", PathIntellisense.contextAt("f('../assets/da", 15)!!.segment)
    }

    @Test
    fun resolvesRelativeAndRootPaths() {
        val rel = PathIntellisense.resolveDirectory(PathContext("../assets/", 0), file, root.path)
        assertEquals(File(root, "app/src/main/assets").canonicalPath, rel!!.canonicalPath)
        val abs = PathIntellisense.resolveDirectory(PathContext("/web/", 0), file, root.path)
        assertEquals(File(root, "web").canonicalPath, abs!!.canonicalPath)
        val fromRoot = PathIntellisense.resolveDirectory(PathContext("app/src/", 0), file, root.path)
        assertNotNull(fromRoot)
        assertNull(PathIntellisense.resolveDirectory(PathContext("./gibtsnicht/", 0), file, root.path))
    }

    @Test
    fun itemsCompleteRemainderDirectoriesFirst() {
        val dir = File(root, "app/src/main/assets")
        val items = PathIntellisense.items(dir.listFiles()!!.toList(), "", PathSettings())
        assertEquals(listOf("img/", "data.json"), items.map { it.label })
        val partial = PathIntellisense.items(dir.listFiles()!!.toList(), "da", PathSettings())
        assertEquals("ta.json", partial.single().insertText)
        val hidden = PathIntellisense.items(dir.listFiles()!!.toList(), ".", PathSettings())
        assertEquals(".hidden", hidden.single().label)
        val stripped = PathIntellisense.items(File(root, "web").listFiles()!!.toList(), "", PathSettings(stripExtensions = setOf("ts")))
        assertEquals("util", stripped.single().label)
    }

    @Test
    fun hoverShowsExistingFile() {
        val text = "val p = \"../assets/data.json\""
        val hover = PathIntellisense.hover(text, 20, file, root.path)
        assertTrue(hover!!, hover.contains("Datei, 2 B") && hover.contains("app/src/main/assets/data.json"))
        assertNull(PathIntellisense.hover("val p = \"../nix.txt\"", 14, file, root.path))
    }
}
