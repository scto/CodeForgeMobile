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
}
