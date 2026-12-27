package com.codeforge.feature.settings.config

import com.codeforge.core.domain.config.ConfigSchema
import com.codeforge.core.domain.config.ConfigSchemaInput
import com.codeforge.core.domain.config.IdeConfigFileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigEditorRulesTest {

    private val defs = ConfigSchema.build(IdeConfigFileKind.SETTINGS, ConfigSchemaInput())
    private val text = """{ "editor": { "tabSize": 2 } }"""

    @Test
    fun `marks modified rows`() {
        val rows = ConfigEditorRules.sections(defs, text, "", onlyModified = false).flatMap { it.rows }
        assertTrue(rows.first { it.def.id == "editor/tabSize" }.modified)
        assertEquals(1, rows.count { it.modified })
    }

    @Test
    fun `filters by query and modified`() {
        val onlyModified = ConfigEditorRules.sections(defs, text, "", onlyModified = true).flatMap { it.rows }
        assertEquals(listOf("editor/tabSize"), onlyModified.map { it.def.id })
        val search = ConfigEditorRules.sections(defs, text, "wrap", onlyModified = false).flatMap { it.rows }
        assertEquals(listOf("editor/wordWrap", "editor/wordWrapText"), search.map { it.def.id })
    }

    @Test
    fun `title from path`() {
        val def = defs.first { it.id == "editor/stickyScroll" }
        assertEquals("Mitlaufende Kopfzeilen (Klassen, Funktionen)", ConfigEditorRules.title(def))
    }
}
