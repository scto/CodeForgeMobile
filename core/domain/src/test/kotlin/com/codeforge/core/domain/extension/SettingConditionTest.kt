package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingConditionTest {
    private val choice = PluginSettingItem(
        key = "lspServer", type = PluginSettingType.CHOICE, title = "Server", default = "kmp-lsp",
        options = listOf(PluginSettingOption("kmp-lsp", "kmp"), PluginSettingOption("kls", "KLS")), askOnInstall = true,
    )
    private val width = PluginSettingItem(key = "width", type = PluginSettingType.NUMBER, title = "Breite", default = "80")

    @Test
    fun parsesConditions() {
        assertEquals(SettingCondition("lspServer", "kls"), SettingCondition.parse("lspServer=kls"))
        assertNull(SettingCondition.parse("ohne-gleich"))
        assertNull(SettingCondition.parse("=wert"))
    }

    @Test
    fun unansweredChoiceDisables() {
        val values = conditionValues(listOf(choice, width), emptyMap())
        assertEquals(mapOf("width" to "80"), values)
        assertEquals(listOf(choice), pendingInstallChoices(listOf(choice, width), emptyMap()))
        assertTrue(pendingInstallChoices(listOf(choice), mapOf("lspServer" to "kls")).isEmpty())
    }

    @Test
    fun onlyChosenServerStaysActive() {
        val active = ActiveContributions(
            lspServers = listOf(
                Resolved("suite", "/p", LspServerContribution("kmp-lsp", "kmp", listOf("kotlin"), listOf("kmp"), whenSetting = "lspServer=kmp-lsp")),
                Resolved("suite", "/p", LspServerContribution("kls", "KLS", listOf("kotlin"), listOf("kls"), whenSetting = "lspServer=kls")),
                Resolved("other", "/o", LspServerContribution("x", "x", listOf("x"), listOf("x"))),
            ),
            requires = listOf(
                Resolved("suite", "/p", RequirementContribution(RequirementManager.PKG, "openjdk-21")),
                Resolved("suite", "/p", RequirementContribution(RequirementManager.PKG, "kls-pkg", whenSetting = "lspServer=kls")),
            ),
        )
        val chosen = active.applySettingConditions { id -> if (id == "suite") mapOf("lspServer" to "kls") else emptyMap() }
        assertEquals(listOf("kls", "x"), chosen.lspServers.map { it.item.id })
        assertEquals(listOf("openjdk-21", "kls-pkg"), chosen.requires.map { it.item.name })
        val none = active.applySettingConditions { emptyMap() }
        assertEquals(listOf("x"), none.lspServers.map { it.item.id })
        assertEquals(setOf("suite"), active.conditionalPluginIds())
    }
}
