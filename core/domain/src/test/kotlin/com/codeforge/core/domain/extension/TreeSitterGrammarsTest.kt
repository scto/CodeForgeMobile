package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeSitterGrammarsTest {

    private fun manifest(api: Int = 6, permissions: String = """"native"""", grammar: String = GRAMMAR) =
        """{"id":"dev.zig","name":"Zig","version":"1","apiVersion":$api,"permissions":[$permissions],""" +
            """"contributes":{"treeSitterGrammars":[$grammar]}}"""

    @Test
    fun parsesAndMatchesByExtension() {
        val m = PluginManifestParser.parse(manifest()).getOrThrow()
        val g = m.contributes.treeSitterGrammars.single()
        assertEquals("zig", g.name)
        assertEquals("native/arm64-v8a/libtree-sitter-zig.so", TreeSitterRules.libraryFor(g, listOf("arm64-v8a", "armeabi-v7a")))
        assertNull(TreeSitterRules.libraryFor(g, listOf("x86")))
        val active = ActiveContributions.of(listOf(m to "/plugins/dev.zig"))
        assertEquals("dev.zig", active.treeSitterGrammarForPath("/p/src/main.ZIG")?.pluginId)
        assertNull(active.treeSitterGrammarForPath("/p/a.kt"))
    }

    @Test
    fun needsNativeAndSafePaths() {
        assertTrue(PluginManifestParser.parse(manifest(api = 5)).isFailure)
        assertTrue(PluginManifestParser.parse(manifest(permissions = "")).isFailure)
        val bad = listOf(
            GRAMMAR.replace(""""name":"zig"""", """"name":"Zig-Lang""""),
            GRAMMAR.replace(""""arm64-v8a":""", """"mips":"""),
            GRAMMAR.replace("native/arm64-v8a/libtree-sitter-zig.so", "../../lib.so"),
            GRAMMAR.replace("native/arm64-v8a/libtree-sitter-zig.so", "native/zig.dat"),
            GRAMMAR.replace("queries/highlights.scm", "/etc/passwd")
        )
        bad.forEach { assertTrue(it, PluginManifestParser.parse(manifest(grammar = it)).isFailure) }
    }

    private companion object {
        const val GRAMMAR = """{"languageId":"zig","name":"zig","extensions":["zig"],""" +
            """"libraries":{"arm64-v8a":"native/arm64-v8a/libtree-sitter-zig.so"},"highlights":"queries/highlights.scm"}"""
    }
}
