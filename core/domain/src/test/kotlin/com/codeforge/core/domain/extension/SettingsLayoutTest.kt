package com.codeforge.core.domain.extension

import com.codeforge.core.domain.model.LspFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLayoutTest {

    private fun manifest(hasSettings: String, api: Int = 6) =
        """{"id":"p","name":"P","version":"1","apiVersion":$api,"hasSettings":$hasSettings,""" +
            """"contributes":{"lspServers":[{"id":"kls","languages":["kotlin"],"command":["kls"]}],""" +
            """"formatters":[{"id":"ktfmt","extensions":["kt"],"command":["ktfmt","-"]}],""" +
            """"settings":{"items":[{"key":"heap","type":"number","default":"512"},{"key":"style","type":"text"}]}}}"""

    @Test
    fun parsesSuiteLayout() {
        val layout = PluginManifestParser.parse(
            manifest(
                """{"type":"languageSuite","lsp":{"server":"kls","features":["completion","hover","rename"],""" +
                    """"settings":["heap"]},"formatter":{"id":"ktfmt","settings":["style"]},"languageFiles":true,"commands":true}"""
            )
        ).getOrThrow().hasSettings
        assertEquals(SettingsLayoutType.LANGUAGE_SUITE, layout?.type)
        assertEquals(listOf(LspFeature.COMPLETION, LspFeature.HOVER, LspFeature.RENAME), layout?.lsp?.features)
        assertEquals(setOf("heap", "style"), layout?.assignedSettings)
        assertTrue(layout?.languageFiles == true && layout.commands)
    }

    @Test
    fun rejectsInvalidLayouts() {
        val bad = listOf(
            """{"type":"dashboard"}""",
            """{"type":"languageSuite","lsp":{"server":"other"}}""",
            """{"type":"languageSuite","lsp":{"server":"kls","features":["telepathy"]}}""",
            """{"type":"languageSuite","formatter":{"id":"prettier"}}""",
            """{"type":"languageSuite","formatter":{"id":"ktfmt","settings":["nope"]}}"""
        )
        bad.forEach { assertTrue(it, PluginManifestParser.parse(manifest(it)).isFailure) }
        assertTrue(PluginManifestParser.parse(manifest("""{"type":"languageSuite"}""", api = 5)).isFailure)
    }
}
