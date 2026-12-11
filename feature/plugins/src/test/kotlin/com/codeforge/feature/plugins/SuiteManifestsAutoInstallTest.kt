package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.PluginManifestParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Die echten Suiten (tool-plugins/suites/manifests) werden alle als Suiten mit Voraussetzungen erkannt. */
class SuiteManifestsAutoInstallTest {
    private val dir = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "tool-plugins/suites/manifests") }
        .first { it.isDirectory }

    @Test
    fun alleSuitenMitVoraussetzungen() {
        val files = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }
        val parsed = files.map { PluginManifestParser.parse(it.readText()).getOrThrow() to it.parent }
        val active = ActiveContributions.of(parsed)
        val ids = SuiteRequirementAutoInstaller.suitePluginIds(active).toSet()
        assertEquals(parsed.map { it.first.id }.toSet(), ids)
        parsed.forEach { (m, _) -> assertTrue(m.id, active.requires.any { it.pluginId == m.id }) }
    }
}
