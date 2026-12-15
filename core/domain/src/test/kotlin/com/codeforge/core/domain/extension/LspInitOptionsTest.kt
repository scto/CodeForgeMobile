package com.codeforge.core.domain.extension

import com.codeforge.core.domain.config.mergeJsonObjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LspInitOptionsTest {

    private fun manifest(lsp: String) = PluginManifestParser.parse(
        """{"id":"a.b","name":"A","version":"1","contributes":{"lspServers":[$lsp]}}"""
    )

    @Test
    fun parsesAndExpandsPlaceholders() {
        val m = manifest(
            """{"id":"vue","languages":["vue"],"command":["vue-language-server","--stdio"],""" +
                """"initializationOptions":{"typescript":{"tsdk":"${'$'}{home}/../usr/lib/node_modules/typescript/lib"},"vue":{"hybridMode":false}}}"""
        ).getOrThrow()
        val lsp = m.contributes.lspServers.single()
        val expanded = lsp.expandInitializationOptions("/p", "/data/home", "/deps")!!
        assertTrue(expanded, expanded.contains(""""tsdk":"/data/home/../usr/lib/node_modules/typescript/lib""""))
        assertTrue(expanded.contains(""""hybridMode":false"""))
    }

    @Test
    fun withoutOptionsIsNull() {
        val lsp = manifest("""{"id":"x","languages":["x"],"command":["x"]}""").getOrThrow().contributes.lspServers.single()
        assertNull(lsp.expandInitializationOptions("/p", "/h", "/d"))
    }

    @Test
    fun rejectsNonObject() {
        assertTrue(manifest("""{"id":"x","languages":["x"],"command":["x"],"initializationOptions":"a"}""").isFailure)
    }

    @Test
    fun userOptionsWin() {
        assertEquals("""{"a":{"b":2,"c":3}}""", mergeJsonObjects("""{"a":{"b":1,"c":3}}""", """{"a":{"b":2}}"""))
        assertEquals("""{"x":1}""", mergeJsonObjects("""{"x":1}""", null))
    }
}
