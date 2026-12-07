package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolchainsTest {

    private val jdkPlugin = """
        {"id":"dev.jdk21","name":"JDK 21","version":"1","apiVersion":6,"contributes":{
          "toolchains":[{"id":"jdk-21","label":"JDK 21","path":"${'$'}{deps}/jdk-21","check":"bin/java",
            "env":{"JAVA_HOME":"${'$'}{toolchain}","PATH":"${'$'}{toolchain}/bin"}}]}}
    """.trimIndent()

    private val kotlinPlugin = """
        {"id":"dev.kotlin","name":"Kotlin","version":"1","apiVersion":6,"dependsOn":["dev.jdk21"],"contributes":{
          "lspServers":[{"id":"kls","languages":["kotlin"],"toolchains":["jdk-21"],
            "command":["${'$'}{toolchain:jdk-21}/bin/java","-jar","${'$'}{pluginDir}/kls.jar"],"env":{"PATH":"${'$'}{pluginDir}/bin"}}]}}
    """.trimIndent()

    private fun active(vararg manifests: String) = ActiveContributions.of(
        manifests.map { PluginManifestParser.parse(it).getOrThrow() }.map { it to "/plugins/${it.id}" }
    )

    @Test
    fun resolvesSharedToolchain() {
        val active = active(jdkPlugin, kotlinPlugin)
        val server = active.lspServers.single().item
        val ids = server.toolchains + ToolchainRules.referencedIn(server.command)
        val existing = setOf("/deps/jdk-21", "/deps/jdk-21/bin/java")
        val resolved = active.resolveToolchains(ids, "/deps") { it in existing }
        assertTrue(resolved.isComplete)
        assertEquals("/deps/jdk-21/bin/java", resolved.expand(server.command.first()))
        assertEquals("/deps/jdk-21", resolved.env["JAVA_HOME"])
        val merged = resolved.mergeInto(mapOf("PATH" to "/plugins/dev.kotlin/bin", "JAVA_HOME" to "/own/jdk"))
        assertEquals("/deps/jdk-21/bin:/plugins/dev.kotlin/bin", merged["PATH"])
        // Eigene Angabe des Beitrags gewinnt.
        assertEquals("/own/jdk", merged["JAVA_HOME"])
    }

    @Test
    fun reportsMissingToolchain() {
        val active = active(jdkPlugin, kotlinPlugin)
        val noJava = active.resolveToolchains(listOf("jdk-21"), "/deps") { it == "/deps/jdk-21" }
        assertFalse(noJava.isComplete)
        assertEquals(listOf("jdk-21"), noJava.missing)
        val unknown = active.resolveToolchains(listOf("jdk-17"), "/deps") { true }
        assertEquals(listOf("jdk-17"), unknown.missing)
    }

    @Test
    fun requiresApiSixAndValidFields() {
        val old = jdkPlugin.replace(""""apiVersion":6""", """"apiVersion":5""")
        assertTrue(PluginManifestParser.parse(old).isFailure)
        val bad = listOf(
            """{"id":"Bad ID","path":"${'$'}{deps}/x"}""",
            """{"id":"x","path":"/usr/lib/jvm"}""",
            """{"id":"x","path":"${'$'}{deps}/../etc"}""",
            """{"id":"x","path":"${'$'}{deps}/x","check":"/bin/sh"}""",
            """{"id":"x","path":"${'$'}{deps}/x","env":{"java_home":"a"}}"""
        )
        bad.forEach { t ->
            val manifest = """{"id":"p","name":"P","version":"1","apiVersion":6,"contributes":{"toolchains":[$t]}}"""
            assertTrue(t, PluginManifestParser.parse(manifest).isFailure)
        }
        // Verweis über Platzhalter ohne API 6 wird ebenfalls abgelehnt.
        val ref = kotlinPlugin.replace(""""apiVersion":6""", """"apiVersion":5""").replace(""""toolchains":["jdk-21"],""", "")
        assertTrue(PluginManifestParser.parse(ref).isFailure)
    }
}
