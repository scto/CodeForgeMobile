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
    fun picksPluginsWithRequires() {
        val active = ActiveContributions.of(
            listOf(
                PluginManifestParser.parse(manifest("suite", true)).getOrThrow() to "/p/suite",
                PluginManifestParser.parse(manifest("plain", false)).getOrThrow() to "/p/plain"
            )
        )
        assertEquals(listOf("suite", "plain"), SuiteRequirementAutoInstaller.autoInstallPluginIds(active))
    }

    @Test
    fun retryOnlyAfterPause() {
        val failed = mapOf("a" to 0L, "b" to 9 * 60_000L)
        assertEquals(listOf("a"), SuiteRequirementAutoInstaller.retryDue(failed, SuiteRequirementAutoInstaller.RETRY_AFTER_MILLIS))
        assertEquals(emptyList<String>(), SuiteRequirementAutoInstaller.retryDue(failed, 60_000L))
    }
}
