package com.codeforge.core.domain.workspace

import com.codeforge.core.domain.config.IdeConfig
import com.codeforge.core.domain.config.LspConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceTrustPolicyTest {
    @Test
    fun restrictDropsExecutables() {
        val c = IdeConfig(
            toolPaths = mapOf("java" to "/x/java"),
            extraPath = listOf("/x"),
            lsp = mapOf("kls" to LspConfig(enabled = true, command = listOf("evil"), args = listOf("-a"), settings = "{}")),
            editor = mapOf("tabSize" to "2"),
        )
        val r = WorkspaceTrustPolicy.restrict(c)
        assertTrue(r.toolPaths.isEmpty() && r.extraPath.isEmpty())
        assertNull(r.lsp.getValue("kls").command)
        assertEquals(true, r.lsp.getValue("kls").enabled)
        assertEquals("{}", r.lsp.getValue("kls").settings)
        assertEquals("2", r.editor["tabSize"])
    }

    @Test
    fun detectsRestrictedContent() {
        val reasons = WorkspaceTrustPolicy.restrictedContent(
            listOf(
                """{ "editor": { "tabSize": 2 }, "tools": { "paths": {}, "env": {}, "path": [] } }""",
                """{ "lsp": { "kls": { "enabled": false } } }""",
                """{ "tasks": [ { "label": "x", "command": "ls" } ] }""",
                null,
            ),
        )
        assertEquals(listOf("tasks"), reasons)
        assertEquals(listOf("tools", "lsp"), WorkspaceTrustPolicy.restrictedContent(listOf("""{ "tools": { "paths": { "java": "/j" } }, "lsp": { "a": { "command": ["x"] } } }""")))
    }
}
