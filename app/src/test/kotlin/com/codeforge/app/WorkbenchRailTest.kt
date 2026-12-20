/**
 * Modul: :app
 * @author Thomas Schmid
 */
package com.codeforge.app

import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.libs.plugin_api.ViewContribution
import com.codeforge.libs.plugin_api.WorkbenchViewLocation
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkbenchRailTest {
    private fun view(plugin: String, id: String, content: String, order: Int = 0, location: WorkbenchViewLocation = WorkbenchViewLocation.RAIL) =
        Contribution(plugin, ViewContribution(id, id.uppercase(), "extension", location, content, order))

    @Test
    fun ordersBuiltinsPluginsLegacy() {
        val views = listOf(
            view("p.a", "notes", "notesView", order = 5),
            view("host", "git", "builtin:git", order = 10),
            view("host", "files", "builtin:files", order = 0),
            view("p.b", "missing", "noContent"),
        )
        val entries = WorkbenchRail.entries(views, listOf("p.a/notesView", "p.c/old"))
        assertEquals(listOf("files", "git", "p.a/notesView", "p.c/old"), entries.map { it.id })
        assertEquals("NOTES", entries[2].title)
    }

    @Test
    fun bottomViewsNeedToolWindow() {
        val views = listOf(
            view("p.a", "log", "logWindow", location = WorkbenchViewLocation.BOTTOM_PANEL),
            view("p.a", "gone", "nope", location = WorkbenchViewLocation.BOTTOM_PANEL),
            view("p.a", "rail", "logWindow"),
        )
        assertEquals(listOf("log"), WorkbenchRail.bottomViews(views, setOf("p.a/logWindow")).map { it.id })
    }
}
