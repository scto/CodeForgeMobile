package com.codeforge.libs.agent

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentMentionsTest {
    private val ws = FakeWorkspace(
        mapOf(
            "app/src/Main.kt" to "fun main() = Unit",
            "app/src/Util.kt" to "object Util",
            "README.md" to "# Titel",
        ),
    )

    private val git = object : AgentGit {
        override suspend fun status(): String = "Branch: main"
        override suspend fun diff(path: String?, staged: Boolean) = Result.success("+neu")
    }

    @Test
    fun `parse erkennt alle Arten`() {
        val m = AgentMentions.parse("Schau @file:app/src/Main.kt, @folder:app und @problems sowie @git. mail@git.com")
        assertEquals(
            listOf(
                AgentMentions.Mention.File("app/src/Main.kt"),
                AgentMentions.Mention.Folder("app"),
                AgentMentions.Mention.Problems,
                AgentMentions.Mention.Git,
            ),
            m,
        )
        assertTrue(AgentMentions.parse("keine Erwähnung, nur foo@bar").isEmpty())
    }

    @Test
    fun `expand haengt Inhalte an`() = runTest {
        val diag = listOf(AgentDiagnostic("app/src/Main.kt", 3, DiagnosticSeverity.ERROR, "Unresolved"))
        val out = AgentMentions.expand("Fix @file:app/src/Main.kt @problems @git @folder:app", ws, git) { diag }
        assertTrue(out.contains("[@file:app/src/Main.kt]"))
        assertTrue(out.contains("fun main() = Unit"))
        assertTrue(out.contains("app/src/Main.kt:3: ERROR Unresolved"))
        assertTrue(out.contains("+neu"))
        assertTrue(out.contains("app/src/Util.kt"))
        assertTrue(out.endsWith("Fix @file:app/src/Main.kt @problems @git @folder:app"))
        assertEquals("ohne", AgentMentions.expand("ohne", ws, git) { emptyList() })
        assertTrue(AgentMentions.expand("@file:fehlt.kt", ws, null) { emptyList() }.contains("nicht gefunden"))
        assertTrue(AgentMentions.expand("@git", ws, null) { emptyList() }.contains("kein Git"))
    }

    @Test
    fun `suggest fuer Woerter und Pfade`() {
        val files = listOf("app/src/Main.kt", "app/src/Util.kt", "README.md")
        assertEquals(listOf("@file:", "@folder:"), AgentMentions.suggest("@f", files))
        assertEquals(listOf("@problems"), AgentMentions.suggest("@pro", files))
        assertEquals("@file:app/src/Util.kt", AgentMentions.suggest("@file:util", files).first())
        assertEquals(listOf("@folder:app", "@folder:app/src"), AgentMentions.suggest("@folder:", files))
        assertEquals("@foo", AgentMentions.currentToken("Hallo @foo"))
        assertEquals(null, AgentMentions.currentToken("Hallo foo"))
    }

    @Test
    fun `Regeln ueberstimmen den Modus`() = runTest {
        val write = object : AgentTool {
            override val name = "edit_file"
            override val description = ""
            override val parameters = objectSchema(emptyList())
            override val kind = ToolKind.WRITE
            override suspend fun execute(arguments: JsonObject) = ToolResult("ok")
        }
        val read = object : AgentTool {
            override val name = "read_file"
            override val description = ""
            override val parameters = objectSchema(emptyList())
            override val kind = ToolKind.READ
            override suspend fun execute(arguments: JsonObject) = ToolResult("ok")
        }
        var asked = 0
        val policy = AgentPermissionPolicy(PermissionMode.AUTO_ACCEPT) { asked++; false }
        val none = JsonObject(emptyMap())
        policy.rules = mapOf("read_file" to ToolRule.DENY, "edit_file" to ToolRule.ASK)
        assertTrue(policy.check(read, none) is PolicyVerdict.Denied)
        assertTrue(policy.check(write, none) is PolicyVerdict.Denied)
        assertEquals(1, asked)
        policy.mode = PermissionMode.ASK_EACH
        policy.rules = mapOf("edit_file" to ToolRule.ALLOW)
        assertEquals(PolicyVerdict.Allowed, policy.check(write, none))
        policy.mode = PermissionMode.PLAN_ONLY
        assertTrue(policy.check(write, none) is PolicyVerdict.Denied)
        assertEquals(1, asked)
    }
}
