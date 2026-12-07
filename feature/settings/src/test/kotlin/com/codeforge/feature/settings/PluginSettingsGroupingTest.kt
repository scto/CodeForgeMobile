package com.codeforge.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PluginSettingsGroupingTest {

    private fun link(id: String, group: String? = null, order: Int = 0, title: String = id) =
        PluginSettingsLink(id, title, null, group, null, order)

    @Test
    fun sortsIntoKnownGroups() {
        val links = listOf(
            link("kotlin", "languages", order = 2),
            link("java", "languages", order = 1),
            link("rust", "languages", order = 2, title = "Arust"),
            link("base64", "tools"),
            link("misc"),
            link("future", "cloud")
        )
        val grouped = groupPluginLinks(links, setOf("appearance", "languages", "build", "tools", "system"))
        assertEquals(listOf("java", "rust", "kotlin"), grouped.byGroup["languages"]?.map { it.pluginId })
        assertEquals(listOf("base64"), grouped.byGroup["tools"]?.map { it.pluginId })
        // Ohne Gruppe oder mit einer Gruppe, die diese App nicht kennt → eigener Abschnitt.
        assertEquals(listOf("future", "misc"), grouped.ungrouped.map { it.pluginId })
    }
}
