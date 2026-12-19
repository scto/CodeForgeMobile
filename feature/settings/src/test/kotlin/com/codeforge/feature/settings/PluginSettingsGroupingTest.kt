package com.codeforge.feature.settings

import com.codeforge.feature.settings.store.StoreCategory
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

    @Test
    fun groupsByStoreCategory() {
        val links = listOf(
            PluginSettingsLink("gradle", "Gradle", null, categories = listOf("tools/build/gradle")),
            PluginSettingsLink("json", "JSON", null, categories = listOf("languages/data/json", "tools/import")),
            PluginSettingsLink("misc", "Misc", null)
        )
        val sections = groupByStoreCategory(
            links,
            listOf(StoreCategory("tools", "Werkzeuge"), StoreCategory("languages", "Sprachen"))
        )
        assertEquals(listOf("tools", "languages", null), sections.map { it.category?.id })
        assertEquals(listOf("gradle", "json"), sections[0].links.map { it.pluginId })
        assertEquals(listOf("json"), sections[1].links.map { it.pluginId })
        assertEquals(listOf("misc"), sections.last().links.map { it.pluginId })
    }
}
