package com.codeforge.core.domain.extension

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewPlacementsTest {
    @Test
    fun parsesViews() {
        val m = PluginManifestParser.parse(
            """
                {"id":"a.b","name":"A","version":"1","apiVersion":10,"contributes":{"views":[
                {"id":"graph","container":"git","when":"gitRepository"},{"id":"map"}]}}
            """.trimIndent(),
        ).getOrThrow()
        assertEquals(listOf(ViewPlacement("graph", "git", "gitRepository"), ViewPlacement("map", "tools")), m.contributes.views)
        assertTrue("views" in m.contributes.kinds())
    }

    @Test
    fun rejectsUnknownContainer() {
        assertTrue(
            PluginManifestParser.parse(
                """{"id":"a.b","name":"A","version":"1","apiVersion":10,"contributes":{"views":[{"id":"x","container":"moon"}]}}""",
            ).isFailure,
        )
    }

    @Test
    fun contextChecksProjectFiles() {
        val dir = Files.createTempDirectory("vp").toFile()
        File(dir, "pubspec.yaml").writeText("")
        File(dir, "docs").mkdir()
        val ctx = ViewWhenContext.forProject(dir.absolutePath, listOf("projectHas:docs && !projectHas:missing.txt"))
        assertEquals("true", ctx["flutterProject"])
        assertEquals("false", ctx["gitRepository"])
        assertTrue(ViewWhenContext.visible(ViewPlacement("x", "tools", "projectHas:docs && !projectHas:missing.txt"), ctx))
        assertFalse(ViewWhenContext.visible(ViewPlacement("x", "tools", "gradleProject"), ctx))
        dir.deleteRecursively()
    }

    @Test
    fun layoutSplitsPlacements() {
        val placements = listOf(
            Resolved("p", "/d", ViewPlacement("graph", "git")),
            Resolved("p", "/d", ViewPlacement("todos", "search")),
            Resolved("p", "/d", ViewPlacement("pin", "rail")),
            Resolved("p", "/d", ViewPlacement("flutter", "tools", "flutterProject")),
        )
        val layout = ViewPlacementLayout.compute(placements, mapOf("flutterProject" to "false"))
        assertEquals(mapOf("git" to listOf("p/graph"), "search" to listOf("p/todos")), layout.panels)
        assertEquals(setOf("p/pin"), layout.rail)
        assertEquals(setOf("p/graph", "p/todos", "p/flutter"), layout.excluded)
    }
}
