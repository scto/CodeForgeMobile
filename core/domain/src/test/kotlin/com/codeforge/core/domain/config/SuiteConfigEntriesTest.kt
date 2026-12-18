package com.codeforge.core.domain.config

import com.codeforge.core.domain.extension.LspServerContribution
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingType
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuiteConfigEntriesTest {

    private val java = SuiteConfigSource(
        pluginId = "com.codeforge.plugin.java-suite",
        name = "Java Suite",
        settings = listOf(PluginSettingItem("style", PluginSettingType.CHOICE, "Stil", default = "google")),
        lspServers = listOf(LspServerContribution("jdtls", "JDT LS", listOf("java"), listOf("jdtls"))),
    )

    @Test
    fun `lsp json gets server entry`() {
        val out = SuiteConfigEntries.sync("{}\n", IdeConfigFileKind.LSP, listOf(java), setOf(java.pluginId))!!
        val jdtls = IdeConfigParser.parseObject(out)!!["jdtls"] as JsonObject
        val settings = jdtls["settings"] as JsonObject
        assertTrue("java" in settings)
        assertTrue(IdeConfigParser.parseLsp(out, "lsp.json").lsp.containsKey("jdtls"))
    }

    @Test
    fun `settings gets template only`() {
        val out = SuiteConfigEntries.sync("""{ "plugins": {} }""", IdeConfigFileKind.SETTINGS, listOf(java), setOf(java.pluginId))!!
        assertTrue(out.contains("// \"com.codeforge.plugin.java-suite\""))
        assertTrue(IdeConfigParser.parseSettings(out, "s").plugins.isEmpty())
    }

    @Test
    fun `uninstall removes block`() {
        val installed = SuiteConfigEntries.sync("{}", IdeConfigFileKind.WORKSPACE, listOf(java), setOf(java.pluginId))!!
        assertTrue(JsoncEdit.hasBlock(installed, java.pluginId))
        val removed = SuiteConfigEntries.sync(installed, IdeConfigFileKind.WORKSPACE, emptyList(), emptySet())!!
        assertFalse(JsoncEdit.hasBlock(removed, java.pluginId))
        assertFalse(removed.contains("jdtls"))
    }

    @Test
    fun `sync is idempotent`() {
        val once = SuiteConfigEntries.sync("{}", IdeConfigFileKind.LSP, listOf(java), setOf(java.pluginId))!!
        val twice = SuiteConfigEntries.sync(once, IdeConfigFileKind.LSP, listOf(java), setOf(java.pluginId))!!
        assertEquals(once, twice)
    }

    @Test
    fun `user entry is kept`() {
        val text = """{ "jdtls": { "enabled": false } }"""
        val out = SuiteConfigEntries.sync(text, IdeConfigFileKind.LSP, listOf(java), setOf(java.pluginId))!!
        assertEquals(text, out)
        assertNull(SuiteConfigEntries.sync("{ kaputt", IdeConfigFileKind.LSP, listOf(java), emptySet()))
    }

    @Test
    fun `old block is replaced`() {
        val old = listOf(
            "{",
            "  // >>> com.codeforge.plugin.java-suite · von der Suite eingetragen, wird beim Deinstallieren entfernt",
            """  "jdtls": { "settings": {} },""",
            "  // <<< com.codeforge.plugin.java-suite",
            "}",
        ).joinToString("\n")
        val out = SuiteConfigEntries.sync(old, IdeConfigFileKind.LSP, listOf(java), setOf(java.pluginId))!!
        assertTrue(out.contains("· v${SuiteConfigEntries.VERSION} ·"))
        assertTrue(out.contains("referencesCodeLens"))
        assertEquals(1, Regex("\"jdtls\"").findAll(out).count())
    }

    @Test
    fun `all templates are valid`() {
        LspServerTemplates.servers.forEach { id ->
            val text = "{ \"x\": ${LspServerTemplates.forServer(id)!!.value} }"
            assertTrue(id, IdeConfigParser.parseObject(text) != null)
        }
        assertTrue("intellij" in LspServerTemplates.settingsOf("kotlin-lsp")!!)
    }

    @Test
    fun `plugin template has comments`() {
        val out = SuiteConfigEntries.sync("{}", IdeConfigFileKind.SETTINGS, listOf(java), setOf(java.pluginId))!!
        assertTrue(out.contains("// Stil"))
    }
}
