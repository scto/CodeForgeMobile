package com.codeforge.core.domain.extension

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die eigenen Sprach-Suiten müssen sich aus dem Store installieren lassen – andere native Archive nicht. */
class FirstPartySuitePolicyTest {

    private val manifests: List<PluginManifest> = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/suites/manifests") }
        .first { it.isDirectory }
        .listFiles { f -> f.extension == "json" }
        .orEmpty()
        .sortedBy { it.name }
        .map { PluginManifestParser.parse(it.readText()).getOrThrow() }

    // Dateien, wie sie build_suites.py in das Archiv legt
    private fun filesOf(m: PluginManifest): List<String> {
        val libs = m.contributes.treeSitterGrammars.flatMap { it.libraries.values }
        val launched = m.contributes.lspServers.map { it.command }.filter { cmd -> cmd.any { it.endsWith("/bin/run.sh") } }
        // Letztes Argument ist ein mitgeliefertes Programm (bin/<abi>/<name>) – außer bei Downloads (Kotlin LSP: ${'$'}{deps}/…).
        val servers = launched.map { it.last() }.filterNot { it.contains('/') }
            .flatMap { name -> listOf("arm64-v8a", "armeabi-v7a", "x86_64").map { "bin/$it/$name" } }
        val launcher = if (launched.isNotEmpty() || m.id.endsWith("lua-suite")) listOf("bin/run.sh") else emptyList()
        return listOf("plugin.json", "build-info.json", "licenses/NOTICE.md") + libs + servers + launcher
    }

    @Test
    fun allSuitesPassStorePolicy() {
        assertEquals(32, manifests.size)
        manifests.forEach { m ->
            assertTrue(m.id, FirstPartySuitePolicy.matches(m))
            assertNull(m.id, SandboxPolicy.storeInstallViolation(filesOf(m), m, allowTools = true))
        }
    }

    @Test
    fun onlySuitePathsAreAllowed() {
        val suite = manifests.first()
        val files = filesOf(suite)
        assertNotNull(SandboxPolicy.storeInstallViolation(files + "classes.dex", suite, allowTools = true))
        assertNotNull(SandboxPolicy.storeInstallViolation(files + "lib/evil.so", suite, allowTools = true))
        assertNotNull(SandboxPolicy.storeInstallViolation(files + "bin/arm64-v8a/sub/tool", suite, allowTools = true))
        assertNotNull(SandboxPolicy.storeInstallViolation(files + "scripts/run.sh", suite, allowTools = true))
        val foreign = suite.copy(publisher = "someone")
        assertFalse(FirstPartySuitePolicy.matches(foreign))
        assertNotNull(SandboxPolicy.storeInstallViolation(files, foreign, allowTools = true))
        assertNotNull(SandboxPolicy.storeInstallViolation(files, suite.copy(entryPointClass = "x.Y"), allowTools = true))
    }
}
