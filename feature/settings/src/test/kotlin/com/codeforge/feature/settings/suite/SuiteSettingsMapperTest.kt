package com.codeforge.feature.settings.suite

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.PluginManifestParser
import com.codeforge.core.domain.model.LspFeature
import com.codeforge.core.domain.model.LspServerSettings
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class SuiteSettingsMapperTest {

    private val manifestFile: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/suites/manifests/com.codeforge.plugin.xml-suite.json") }
        .first { it.isFile }

    @Test
    fun splitsSettingsIntoSections() {
        val m = PluginManifestParser.parse(manifestFile.readText()).getOrThrow()
        val active = ActiveContributions.of(listOf(m to "/plugins/${m.id}"))
        val layout = active.settingsLayouts.single().item
        val lsp = mapOf("lemminx" to LspServerSettings(disabledFeatures = setOf(LspFeature.RENAME)))
        val parts = SuiteSettingsMapper.sections(m.id, layout, active, lsp)
        assertEquals(listOf("heapMb"), parts.lsp?.settings?.map { it.key })
        assertEquals(setOf(LspFeature.RENAME), parts.lsp?.disabled)
        assertEquals(listOf("noBlanks"), parts.formatter?.settings?.map { it.key })
        assertEquals(emptyList<String>(), parts.general.map { it.key })
        assertEquals(m.contributes.commands.size, parts.commands.size)
        // Jede Suite meldet alle Fähigkeiten; was der Server kann, entscheidet er in `initialize`.
        // Semantische Tokens tragen die Suite-Manifeste noch nicht ein (kommt mit dem nächsten Suite-Neubau).
        assertEquals(LspFeature.entries.toSet() - LspFeature.SEMANTIC_TOKENS, parts.lsp?.features.orEmpty().toSet())
    }
}
