package com.codeforge.core.domain.extension

import com.codeforge.core.domain.config.IdeConfigParser
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Werkbank-Stile (Phase 3b): Manifest, Auflösung, settings.json und die mitgelieferten Stil-Plugins. */
class WorkbenchStylesTest {
    private val src: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/styles/src") }
        .first { it.isDirectory }

    @Test
    fun parsesStyleEntry() {
        val obj = Json.parseToJsonElement(
            """{"id":"as","label":"AS","settings":{"editor.fontSize":13,"theme.colorScheme":"dark"},"workbench":{"rail":["git"]}}""",
        ).jsonObject
        val style = WorkbenchStyles.parse(obj)
        assertEquals("13", style.settings["editor.fontSize"])
        assertEquals(listOf("git"), style.rail)
        assertNull(style.hidden)
    }

    @Test
    fun resolvesOwnThemeKeys() {
        val item = WorkbenchStyleContribution("s", "S", settings = mapOf("theme.colorScheme" to "dark", "editor.tabSize" to "4"))
        val style = WorkbenchStyles.resolve("p", item)
        assertEquals("ext:p/dark", style.settings["theme.colorScheme"])
        assertEquals("4", style.settings["editor.tabSize"])
        assertEquals("ext:p/s", style.key)
    }

    @Test
    fun writesWorkbenchSection() {
        val text = """
            {
              // Kommentar
              "workbench": { "hidden": ["agent"] }
            }
        """.trimIndent()
        val style = ExtensionWorkbenchStyle("p", "s", "S", rail = listOf("files", "git"))
        val updated = WorkbenchStyles.settingsText(text, style).orEmpty()
        val cfg = IdeConfigParser.parseSettings(updated, "t").workbench
        assertEquals("ext:p/s", cfg.style)
        assertEquals(listOf("files", "git"), cfg.rail)
        assertNull(cfg.hidden)
        assertTrue(updated.contains("// Kommentar"))
    }

    @Test
    fun bundledStylePluginsAreValid() {
        val folders = src.listFiles { f -> f.isDirectory }.orEmpty()
        assertEquals(2, folders.size)
        folders.forEach { dir ->
            val m = PluginManifestParser.parse(File(dir, "plugin.json").readText()).getOrThrow()
            assertEquals(dir.name, m.id)
            assertEquals(2, m.contributes.workbenchStyles.size)
            val themeIds = m.contributes.colorThemes.map { it.id }.toSet()
            m.contributes.workbenchStyles.forEach { assertTrue(it.settings[WorkbenchStyles.COLOR_SCHEME] in themeIds) }
            m.contributes.colorThemes.forEach {
                val t = ColorThemeFileParser.parse(File(dir, it.path).readText()).getOrThrow()
                assertTrue(t.colors.size > 20)
                assertTrue(File(dir, t.textMateTheme.orEmpty()).isFile)
            }
            val files = dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).path }.toList()
            assertNull(DeclarativeOnly.violation(files, m))
        }
    }
}
