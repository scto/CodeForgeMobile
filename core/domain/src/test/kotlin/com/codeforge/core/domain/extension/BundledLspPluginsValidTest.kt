// Modul: :core:domain
package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Plugins mit eingebautem Programm (`plugins/tools/suites/manifests-lsp`, erzeugt von build_spell.py und
 * build_bintools.py): Manifest gültig, Start über `bin/run.sh`, Store-Installation erlaubt.
 */
class BundledLspPluginsValidTest {

    private val dir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/suites/manifests-lsp") }
        .first { it.isDirectory }

    private val manifests = dir.listFiles { f -> f.extension == "json" }.orEmpty()
        .sortedBy { it.name }
        .map { PluginManifestParser.parse(it.readText()).getOrThrow() }

    @Test
    fun bundledBinaryManifests() {
        val ids = listOf("actionlint.tool", "harper.lsp", "typos.lsp").map { "com.codeforge.plugin.$it" }
        assertEquals(ids, manifests.map { it.id })
        manifests.forEach { m ->
            assertEquals(m.id, 6, m.apiVersion)
            assertEquals(m.id, "3.14.1", m.minHostVersion)
            assertTrue(m.id, PluginPermissions.NATIVE in m.permissions && m.contributes.requires.isEmpty())
            val commands = m.contributes.lspServers.map { it.command } + m.contributes.tools.map { it.command }
            assertTrue(m.id, commands.isNotEmpty() && commands.all { "\${pluginDir}/bin/run.sh" in it })
        }
    }

    @Test
    fun storeAcceptsBundledBinary() {
        manifests.forEach { m ->
            val exe = (m.contributes.lspServers.map { it.command } + m.contributes.tools.map { it.command }).first()[2]
            val files = listOf("plugin.json", "build-info.json", "licenses/NOTICE.md", "bin/run.sh") +
                listOf("arm64-v8a", "armeabi-v7a").map { "bin/$it/$exe" }
            assertNull(m.id, SandboxPolicy.storeInstallViolation(files, m, allowTools = m.contributes.tools.isNotEmpty()))
        }
    }
}
