package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.PluginManifestParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die echten Suiten (plugins/tools/suites/manifests) mit Voraussetzungen werden alle zum Nachinstallieren erkannt. */
class SuiteManifestsAutoInstallTest {
    private val dir = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "plugins/tools/suites/manifests") }
        .first { it.isDirectory }

    @Test
    fun alleSuitenMitVoraussetzungen() {
        val files = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }
        val parsed = files.map { PluginManifestParser.parse(it.readText()).getOrThrow() to it.parent }
        val active = ActiveContributions.of(parsed)
        val ids = SuiteRequirementAutoInstaller.autoInstallPluginIds(active).toSet()
        // Suiten mit eigenem, mitgeliefertem Sprachserver haben nichts nachzuinstallieren.
        val withRequires = parsed.map { it.first }.filter { it.contributes.requires.isNotEmpty() }.map { it.id }.toSet()
        assertEquals(withRequires, ids)
        assertTrue(withRequires.size >= 14) // Lua, AIDL, Properties, Log, Smali bringen alles mit
    }
}
