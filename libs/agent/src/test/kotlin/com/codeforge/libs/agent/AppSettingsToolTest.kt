package com.codeforge.libs.agent

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsToolTest {
    @Test
    fun `Einstellungen sortiert`() = runTest {
        val tool = AppSettingsTool { mapOf("theme.mode" to "DARK", "editor.fontSize" to "14") }
        assertEquals(ToolKind.READ, tool.kind)
        assertEquals("editor.fontSize: 14\ntheme.mode: DARK", tool.execute(JsonObject(emptyMap())).content)
    }

    @Test
    fun `leer ist ein Fehler`() = runTest {
        assertTrue(AppSettingsTool { emptyMap() }.execute(JsonObject(emptyMap())).isError)
    }

    @Test
    fun `wirksame Regel je Modus`() {
        assertEquals(ToolRule.ALLOW, effectiveToolRule(ToolKind.READ, PermissionMode.ASK_EACH, null))
        assertEquals(ToolRule.ASK, effectiveToolRule(ToolKind.WRITE, PermissionMode.ASK_EACH, null))
        assertEquals(ToolRule.ALLOW, effectiveToolRule(ToolKind.WRITE, PermissionMode.AUTO_ACCEPT, null))
        assertEquals(ToolRule.DENY, effectiveToolRule(ToolKind.WRITE, PermissionMode.PLAN_ONLY, ToolRule.ALLOW))
        assertEquals(ToolRule.ASK, effectiveToolRule(ToolKind.READ, PermissionMode.PLAN_ONLY, ToolRule.ASK))
        assertEquals(ToolRule.DENY, effectiveToolRule(ToolKind.READ, PermissionMode.AUTO_ACCEPT, ToolRule.DENY))
    }
}
