package com.codeforge.feature.agent

import com.codeforge.libs.agent.AgentContextSettings
import com.codeforge.libs.agent.ToolRule
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class AgentToolRulesTest {
    @Test
    fun `Regeln ueberleben Neustart`() {
        val dir = Files.createTempDirectory("rules").toFile()
        try {
            val store = AgentConnections(dir).toolRules
            assertEquals(emptyMap<String, ToolRule>(), store.load())
            store.save(mapOf("run_command" to ToolRule.ASK, "edit_file" to ToolRule.ALLOW, "delete_path" to ToolRule.DENY))
            assertEquals(
                mapOf("run_command" to ToolRule.ASK, "edit_file" to ToolRule.ALLOW, "delete_path" to ToolRule.DENY),
                AgentConnections(dir).toolRules.load(),
            )
            java.io.File(dir, "tool-rules.json").writeText("""{"a":"ALLOW","b":"UNKNOWN","c":3}""")
            assertEquals(mapOf("a" to ToolRule.ALLOW), store.load())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `Kontext bleibt gespeichert`() {
        val dir = Files.createTempDirectory("ctx").toFile()
        try {
            val store = AgentConnections(dir).contextSettings
            assertEquals(AgentContextSettings(), store.load())
            val custom = AgentContextSettings(currentFile = false, projectFiles = true, gitStatus = true)
            store.save(custom)
            assertEquals(custom, AgentConnections(dir).contextSettings.load())
        } finally {
            dir.deleteRecursively()
        }
    }
}
