package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigMigrationTest {
    @Test
    fun lspMovesIntoSettings() {
        val settings = """
            {
              // Editor
              "editor": { "tabSize": 2 },
              "lsp": { "jdtls": { "enabled": false }, "pyright": {} }
            }
        """.trimIndent()
        val lsp = """
            {
              // Rust
              "rust-analyzer": { "args": ["--x"] },
              "jdtls": { "enabled": true }
            }
        """.trimIndent()
        val out = ConfigMigration.mergeLsp(settings, lsp)!!
        assertTrue("// Rust" in out && "// Editor" in out)
        val parsed = IdeConfigParser.parseSettings(out, "t")
        assertEquals(setOf("rust-analyzer", "jdtls", "pyright"), parsed.lsp.keys)
        assertEquals(true, parsed.lsp["jdtls"]!!.enabled)
        assertEquals(listOf("--x"), parsed.lsp["rust-analyzer"]!!.args)
        assertEquals("2", parsed.editor["tabSize"])
    }

    @Test
    fun zedSettingsAndEmptyTarget() {
        val out = ConfigMigration.mergeLsp("", """{ "languages": {}, "lsp": { "clangd": {} } }""")!!
        assertEquals(setOf("clangd"), IdeConfigParser.parseSettings(out, "t").lsp.keys)
        assertNull(ConfigMigration.mergeLsp("{}", "{ kaputt"))
    }

    @Test
    fun workspaceMergesPerEntry() {
        val settings = """{ "editor": { "tabSize": 2, "wordWrap": true }, "folders": ["a"] }"""
        val ws = """{ "editor": { "tabSize": 4 }, "folders": ["b"], "lsp": { "dart": {} } }"""
        val out = ConfigMigration.mergeWorkspace(settings, ws)
        assertNotNull(out)
        val parsed = IdeConfigParser.parseSettings(out!!, "t")
        assertEquals("4", parsed.editor["tabSize"])
        assertEquals("true", parsed.editor["wordWrap"])
        assertEquals(listOf("b"), parsed.folders)
        assertEquals(setOf("dart"), parsed.lsp.keys)
    }
}
