package com.codeforge.core.domain.config

import com.codeforge.core.domain.extension.LspServerContribution
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingType
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigSchemaTest {

    private val input = ConfigSchemaInput(
        plugins = listOf(
            SuiteConfigSource("p.java", "Java", listOf(PluginSettingItem("style", PluginSettingType.CHOICE, "Stil", default = "google")), emptyList()),
        ),
        servers = listOf(LspServerContribution("lemminx", "LemMinX", listOf("xml"), listOf("lemminx"))),
    )

    @Test
    fun `settings has editor plugins`() {
        val ids = ConfigSchema.build(IdeConfigFileKind.SETTINGS, input).map { it.id }
        assertTrue("editor/tabSize" in ids)
        assertTrue("plugins/p.java/style" in ids)
    }

    @Test
    fun `lsp schema has server leaves`() {
        val defs = ConfigSchema.build(IdeConfigFileKind.SETTINGS, input)
        val format = defs.first { it.id == "lsp/lemminx/settings/xml/format/enabled" }
        assertEquals(ConfigValueType.BOOLEAN, format.type)
        assertEquals("xml.format.enabled", format.localKey)
        assertTrue(defs.any { it.id == "lsp/lemminx/enabled" })
    }

    @Test
    fun `workspace prefixes lsp`() {
        assertTrue(ConfigSchema.build(IdeConfigFileKind.WORKSPACE, input).any { it.id == "lsp/lemminx/enabled" })
    }

    @Test
    fun `read and parse values`() {
        val def = ConfigSchema.build(IdeConfigFileKind.SETTINGS, input).first { it.id == "editor/tabSize" }
        assertEquals(JsonPrimitive(2), ConfigSchema.read("{ // c\n" + """ "editor": { "tabSize": 2 } }""", def))
        assertNull(ConfigSchema.read("{}", def))
        assertNull(ConfigSchema.parseInput(ConfigValueType.NUMBER, "zwei"))
        assertNull(ConfigSchema.parseInput(ConfigValueType.JSON, "{ kaputt"))
        assertEquals("{\"a\":1}", ConfigSchema.parseInput(ConfigValueType.JSON, """{ "a": 1, }""").toString())
    }
}
