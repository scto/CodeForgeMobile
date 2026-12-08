package com.codeforge.core.domain.extension

import com.codeforge.core.domain.extension.ide.CommandRun
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die Sprach-Suiten (`tool-plugins/suites/manifests`, erzeugt von build_suites.py) müssen mit dem Parser gültig sein. */
class SuitePluginsValidTest {
    private val dir: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "tool-plugins/suites/manifests") }
        .first { it.isDirectory }

    private val suites: List<PluginManifest> = dir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        .map { PluginManifestParser.parse(it.readText()).getOrThrow() }

    @Test
    fun allSuitesComplete() {
        assertEquals(listOf("dart", "java", "json", "kotlin", "xml"), suites.map { it.id.removePrefix("com.codeforge.plugin.").removeSuffix("-suite") })
        suites.forEach { m ->
            val c = m.contributes
            assertEquals(m.id, 6, m.apiVersion)
            assertTrue(m.id, PluginPermissions.NATIVE in m.permissions)
            assertEquals(m.id, 1, c.lspServers.size)
            assertEquals(m.id, 1, c.treeSitterGrammars.size)
            assertEquals(m.id, TreeSitterRules.ABIS, c.treeSitterGrammars.single().libraries.keys)
            assertEquals(m.id, 1, c.grammars.size)
            assertTrue(m.id, c.grammars.single().scopeName.endsWith(".suite"))
            assertEquals(m.id, 1, c.snippets.size)
            assertEquals(m.id, 1, c.formatters.size)
            assertTrue(m.id, c.commands.size >= 3 && c.commands.all { it.run != null && it.keywords.isNotEmpty() })
            assertEquals(m.id, PluginSettingsGroup.LANGUAGES, c.settings?.group)
            assertTrue(m.id, c.requires.isNotEmpty())
            val layout = m.hasSettings
            assertEquals(m.id, SettingsLayoutType.LANGUAGE_SUITE, layout?.type)
            assertEquals(m.id, c.lspServers.single().id, layout?.lsp?.server)
            assertEquals(m.id, c.formatters.single().id, layout?.formatter?.id)
            assertEquals(m.id, c.settings?.items.orEmpty().map { it.key }.toSet(), layout?.assignedSettings)
        }
    }

    @Test
    fun terminalCommandsNeedShell() {
        suites.forEach { m ->
            val usesTerminal = m.contributes.commands.any { it.run?.command == CommandRun.TERMINAL }
            if (usesTerminal) assertTrue(m.id, PluginPermissions.SHELL in m.permissions)
        }
        assertNotNull(suites.firstOrNull { it.id.contains("dart") }?.contributes?.commands?.firstOrNull { it.run?.command == CommandRun.TERMINAL })
    }
}
