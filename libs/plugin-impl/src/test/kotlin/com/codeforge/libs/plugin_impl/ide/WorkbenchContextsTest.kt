/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.ide.CommandScene
import com.codeforge.core.domain.extension.ide.IdeEvent
import com.codeforge.core.domain.extension.ide.IdeTopics
import com.codeforge.core.domain.extension.ide.MenuPlaces
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.libs.plugin_api.ActionContribution
import com.codeforge.libs.plugin_api.WorkbenchActionLocation
import com.codeforge.libs.plugin_api.WorkbenchEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkbenchContextsTest {
    @Test
    fun mapsScene() {
        val ctx = WorkbenchContexts.contextOf(CommandScene(filePath = "/p/app/Main.KT", projectRoot = "/p"))
        assertEquals("/p", ctx.workspaceRoot)
        assertEquals("kotlin", ctx.languageId)
        assertNull(WorkbenchContexts.contextOf(CommandScene()).languageId)
        assertEquals("zig", WorkbenchContexts.languageOf("zig"))
    }

    @Test
    fun mapsActionsToMenus() {
        val menus = WorkbenchContexts.menus(
            listOf(
                Contribution("p", ActionContribution("p.b", WorkbenchActionLocation.EDITOR_CONTEXT, order = 2)),
                Contribution("p", ActionContribution("p.a", WorkbenchActionLocation.EDITOR_CONTEXT, order = 1)),
                Contribution("p", ActionContribution("p.s", WorkbenchActionLocation.STATUS_BAR)),
                Contribution("p", ActionContribution("p.f", WorkbenchActionLocation.FILE_CONTEXT)),
            ),
        )
        assertEquals(listOf("p.f", "p.a", "p.b"), menus.map { it.item.command })
        assertEquals(MenuPlaces.FILE_TREE_CONTEXT, menus.first().item.place)
    }

    @Test
    fun mapsEvents() {
        assertEquals(WorkbenchEvent.FileSaved("/a.kt"), WorkbenchContexts.event(IdeEvent(IdeTopics.FILE_SAVED, mapOf("path" to "/a.kt"))))
        assertEquals(
            WorkbenchEvent.BuildFinished("assembleDebug", true),
            WorkbenchContexts.event(IdeEvent(IdeTopics.BUILD_FINISHED, mapOf("task" to "assembleDebug", "success" to "true"))),
        )
        assertEquals(WorkbenchEvent.ActiveEditorChanged(null), WorkbenchContexts.event(IdeEvent(IdeTopics.EDITOR_ACTIVATED)))
        assertNull(WorkbenchContexts.event(IdeEvent(IdeTopics.SETTINGS_CHANGED)))
    }
}
