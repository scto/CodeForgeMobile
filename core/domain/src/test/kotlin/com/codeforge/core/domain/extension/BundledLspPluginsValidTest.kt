// Modul: :core:domain
package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Sprachserver-Plugins mit eingebautem Programm (`tool-plugins/suites/manifests-lsp`, erzeugt von build_spell.py). */
class BundledLspPluginsValidTest {

    private val dir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "tool-plugins/suites/manifests-lsp") }
        .first { it.isDirectory }

    @Test
    fun bundledBinaryManifests() {
        val manifests = dir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
            .map { PluginManifestParser.parse(it.readText()).getOrThrow() }
        assertEquals(listOf("com.codeforge.plugin.harper.lsp", "com.codeforge.plugin.typos.lsp"), manifests.map { it.id })
        manifests.forEach { m ->
            assertEquals(m.id, 6, m.apiVersion)
            assertTrue(m.id, PluginPermissions.NATIVE in m.permissions)
            val server = m.contributes.lspServers.single()
            assertTrue(m.id, "\${pluginDir}/bin/run.sh" in server.command)
            assertTrue(m.id, server.languages.isNotEmpty() && m.contributes.requires.isEmpty())
        }
    }
}
