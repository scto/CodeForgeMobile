package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VsCodeWorkspaceTest {
    @Test
    fun importsFoldersAndSettings() {
        val text = """
            {
              // Kommentar
              "folders": [{ "path": "." }, { "path": "lib" }, { "path": "../shared", "name": "Shared" }],
              "settings": { "editor.tabSize": 2, "rust-analyzer.cargo.features": "all" },
            }
        """.trimIndent()
        val r = VsCodeWorkspace.migrate(text, File("/p"), "/p", """{ "folders": ["tools"] }""")
        assertEquals(listOf("lib", "/shared"), r.folders)
        val cfg = IdeConfigParser.parseSettings(r.workspaceJson, "ws")
        assertEquals(listOf("tools", "lib", "/shared"), cfg.folders)
        assertEquals("2", cfg.editor["tabSize"])
        assertTrue(cfg.lsp.isNotEmpty())
    }
}
