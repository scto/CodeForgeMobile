package com.codeforge.core.domain.extension.ide

import com.codeforge.core.domain.extension.PluginManifestParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandContributionTest {

    private fun manifest(commands: String) =
        """{"id":"p","name":"P","version":"1","contributes":{"commands":$commands}}"""

    @Test
    fun parsesKeywordsAndConditions() {
        val cmd = PluginManifestParser.parse(
            manifest("""[{"id":"b64.encode","title":"Kodieren","keywords":["Base64"," encode ","base64"],"requiresSelection":true}]""")
        ).getOrThrow().contributes.commands.single()
        assertEquals(listOf("base64", "encode"), cmd.keywords)
        assertTrue(cmd.requiresSelection)
        assertFalse(cmd.requiresActiveFile)
        assertFalse(cmd.availableIn(hasActiveFile = true, hasSelection = false))
        assertTrue(cmd.availableIn(hasActiveFile = true, hasSelection = true))
    }

    @Test
    fun rejectsBadKeywords() {
        val many = (1..11).joinToString(",") { "\"k$it\"" }
        assertTrue(PluginManifestParser.parse(manifest("""[{"id":"a","title":"A","keywords":[$many]}]""")).isFailure)
        val long = "x".repeat(31)
        assertTrue(PluginManifestParser.parse(manifest("""[{"id":"a","title":"A","keywords":["$long"]}]""")).isFailure)
    }

    private fun runManifest(command: String, api: Int = 6, permissions: String = "") =
        """{"id":"p","name":"P","version":"1","apiVersion":$api,"permissions":[$permissions],""" +
            """"contributes":{"commands":[{"id":"a","title":"A","run":$command}]}}"""

    @Test
    fun parsesRunTarget() {
        val m = runManifest("""{"command":"cfm.build.run","args":{"task":"ktfmt","file":"${'$'}{file}"}}""")
        val run = PluginManifestParser.parse(m).getOrThrow().contributes.commands.single().run
        assertEquals("cfm.build.run", run?.command)
        val args = run?.resolveArgs(mapOf("path" to "/p/A.kt")).orEmpty()
        assertEquals("/p/A.kt", args["file"])
        assertEquals("ktfmt", args["task"])
    }

    @Test
    fun rejectsUnsafeRunTargets() {
        assertTrue(PluginManifestParser.parse(runManifest("""{"command":"other.plugin.cmd"}""")).isFailure)
        val terminal = """{"command":"cfm.terminal.run","args":{"command":"ls"}}"""
        assertTrue(PluginManifestParser.parse(runManifest(terminal)).isFailure)
        assertTrue(PluginManifestParser.parse(runManifest(terminal, permissions = """"shell"""")).isSuccess)
        assertTrue(PluginManifestParser.parse(runManifest("""{"command":"cfm.git.pull"}""", api = 5)).isFailure)
    }
}
