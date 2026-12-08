package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.PluginManifestParser
import org.junit.Assert.assertEquals
import org.junit.Test

class SuiteRequirementAutoInstallerTest {

    private fun manifest(id: String, suite: Boolean) =
        """{"id":"$id","name":"N","version":"1","apiVersion":6,""" +
            (if (suite) """"hasSettings":{"type":"languageSuite"},""" else "") +
            """"contributes":{"requires":[{"manager":"pkg","name":"jq"}]}}"""

    @Test
    fun picksSuitesOnly() {
        val active = ActiveContributions.of(
            listOf(
                PluginManifestParser.parse(manifest("suite", true)).getOrThrow() to "/p/suite",
                PluginManifestParser.parse(manifest("plain", false)).getOrThrow() to "/p/plain"
            )
        )
        assertEquals(listOf("suite"), SuiteRequirementAutoInstaller.suitePluginIds(active))
    }
}
