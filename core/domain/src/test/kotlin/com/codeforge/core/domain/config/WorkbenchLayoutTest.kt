/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkbenchLayoutTest {
    private val all = listOf("files", "search", "agent", "git", "assets", "plugins", "p.x/view")

    @Test
    fun keepsDefaultWithoutConfig() {
        assertEquals(all, WorkbenchLayout.arrange(all, WorkbenchLayoutConfig()))
    }

    @Test
    fun ordersAndHides() {
        val cfg = WorkbenchLayoutConfig(rail = listOf("git", "p.x/view", "gone"), hidden = setOf("assets", "files"))
        assertEquals(listOf("git", "p.x/view", "files", "search", "agent", "plugins"), WorkbenchLayout.arrange(all, cfg))
    }

    @Test
    fun projectOverridesAndPreset() {
        val user = WorkbenchLayoutConfig(layout = "min", hidden = setOf("agent"))
        val project = WorkbenchLayoutConfig(rail = listOf("search"))
        val merged = user.mergedWith(project)
        val preset = WorkbenchLayoutPreset("min", rail = listOf("git"), hidden = setOf("search"))
        assertEquals(listOf("search", "files", "git", "assets", "plugins", "p.x/view"), WorkbenchLayout.arrange(all, merged, listOf(preset)))
    }

    @Test
    fun parsesSection() {
        val cfg = IdeConfigParser.parseSettings("""{ "workbench": { "layout": "min", "rail": ["git"], "hidden": ["assets"] } }""", "t")
        assertEquals(WorkbenchLayoutConfig("min", listOf("git"), setOf("assets")), cfg.workbench)
    }
}
