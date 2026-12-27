package com.codeforge.core.domain.extension

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stellt sicher, dass die Vorlagen unter `plugins/templates/` mit den echten Parsern gültig bleiben. */
class TemplatesValidTest {
    private val dir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/templates") }.first { it.isDirectory }

    private fun manifest(name: String) =
        PluginManifestParser.parse(File(dir, "$name/plugin.json").readText()).getOrThrow()

    private fun file(name: String, rel: String) = File(dir, "$name/$rel")

    @Test
    fun `alle Vorlagen haben gueltige Manifeste`() {
        val folders = dir.listFiles { f -> File(f, "plugin.json").isFile }.orEmpty()
        assertTrue(folders.size >= 9)
        // Deklarative Vorlagen bleiben auf API 2 (läuft auch auf älteren Apps), die Code-Vorlage nutzt API 4.
        folders.forEach { assertEquals(it.name, if (it.name == "code-plugin") 4 else 2, manifest(it.name).apiVersion) }
    }

    @Test
    fun `Farbschema Icons Sprachpaket sind lesbar`() {
        val c = manifest("color-theme").contributes.colorThemes.single()
        assertTrue(ColorThemeFileParser.parse(file("color-theme", c.path).readText()).isSuccess)
        val i = manifest("icon-theme").contributes.iconThemes.single()
        val icons = IconThemeFileParser.parse(file("icon-theme", i.path).readText()).getOrThrow()
        icons.allPaths().forEach { assertTrue(it, File(file("icon-theme", i.path).parentFile, it).isFile) }
        val l = manifest("language-pack").contributes.languagePacks.single()
        assertTrue(LanguagePackFileParser.parse(file("language-pack", l.path).readText()).isSuccess)
    }

    @Test
    fun `deklarative Vorlagen bestehen die Store-Pruefung, Code-Plugin nicht`() {
        val decl = listOf("color-theme", "icon-theme", "language-pack", "grammar", "snippets", "lsp-server", "formatter", "extension-pack", "project-template")
        decl.forEach { n ->
            val files = File(dir, n).walkTopDown().filter { it.isFile }.map { it.relativeTo(File(dir, n)).path }.toList()
            assertEquals(n, null, DeclarativeOnly.violation(files, manifest(n)))
        }
        assertTrue(manifest("code-plugin").entryPointClass != null)
        val toolFiles = File(dir, "tool").walkTopDown().filter { it.isFile }.map { it.relativeTo(File(dir, "tool")).path }.toList()
        assertEquals(null, DeclarativeOnly.violation(toolFiles, manifest("tool"), allowTools = true))
    }

    @Test
    fun `Agent-Vorlage ist gueltig, Skripte existieren und der Store lehnt sie ab`() {
        val m = manifest("agent-tool")
        assertEquals(listOf("count_lines", "find_todos"), m.contributes.agentTools.map { it.id })
        m.contributes.agentTools.flatMap { it.command }.filter { it.startsWith("\${pluginDir}/") }
            .forEach { assertTrue(it, file("agent-tool", it.removePrefix("\${pluginDir}/")).isFile) }
        val files = File(dir, "agent-tool").walkTopDown().filter { it.isFile }.map { it.relativeTo(File(dir, "agent-tool")).path }.toList()
        assertTrue(DeclarativeOnly.violation(files, m) != null)
    }
}
