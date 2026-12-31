package com.codeforge.libs.plugin_impl

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PluginDexPathTest {

    private fun dir() = File.createTempFile("cfdex", "").apply { delete(); mkdirs() }

    @Test
    fun ownDexThenSortedLibs() {
        val d = dir()
        File(d, "classes.dex").writeText("x")
        File(d, "libs").mkdirs()
        File(d, "libs/b.jar").writeText("b")
        File(d, "libs/a.jar").writeText("a")
        File(d, "libs/readme.txt").writeText("-")
        assertEquals(listOf("classes.dex", "a.jar", "b.jar"), PluginDexPath.sources(d).map { it.name })
        assertEquals(3, PluginDexPath.join(PluginDexPath.sources(d)).split(File.pathSeparator).size)
    }

    @Test
    fun legacyJarAndEmpty() {
        val d = dir()
        assertEquals(emptyList<File>(), PluginDexPath.sources(d))
        File(d, "plugin.jar").writeText("j")
        assertEquals(listOf("plugin.jar"), PluginDexPath.sources(d).map { it.name })
    }
}
