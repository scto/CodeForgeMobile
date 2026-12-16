package com.codeforge.feature.settings.lsp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class LspCommandPathTest {
    private val prefixBin = "/data/app/usr/bin"

    @Test
    fun `bare program found in path`() {
        val cmd = LspCommandPath.resolve(listOf("clangd", "--log=error"), mapOf("PATH" to "/x:$prefixBin")) {
            it.path == "$prefixBin/clangd"
        }
        assertEquals(listOf("$prefixBin/clangd", "--log=error"), cmd)
    }

    @Test
    fun `java falls back to java home`() {
        val env = mapOf("PATH" to prefixBin, "JAVA_HOME" to "/data/app/jdk-21")
        val cmd = LspCommandPath.resolve(listOf("java", "-jar", "x.jar"), env) { it == File("/data/app/jdk-21/bin/java") }
        assertEquals(listOf("/data/app/jdk-21/bin/java", "-jar", "x.jar"), cmd)
    }

    @Test
    fun `absolute or unknown stays`() {
        assertEquals(listOf("/opt/ls"), LspCommandPath.resolve(listOf("/opt/ls"), mapOf("PATH" to prefixBin)) { true })
        assertEquals(listOf("nope"), LspCommandPath.resolve(listOf("nope"), mapOf("PATH" to prefixBin)) { false })
    }
}
