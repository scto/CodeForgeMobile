package com.codeforge.plugin.projectmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProjectsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun detectsTypes() {
        assertEquals("Flutter", Projects.type(setOf("pubspec.yaml", ".git")))
        assertEquals("Gradle", Projects.type(setOf("settings.gradle.kts")))
        assertEquals("Git", Projects.type(setOf(".git", "README.md")))
        assertNull(Projects.type(setOf("notes.txt")))
    }

    @Test
    fun scanStopsAtProjects() {
        val root = tmp.newFolder("projects")
        root.resolve("app/sub").mkdirs()
        root.resolve("app/settings.gradle.kts").writeText("")
        root.resolve("app/sub/Cargo.toml").writeText("")
        root.resolve("group/tool").mkdirs()
        root.resolve("group/tool/go.mod").writeText("")
        root.resolve("node_modules/x").mkdirs()
        root.resolve("node_modules/x/package.json").writeText("")
        val found = Projects.scan(listOf(root), depth = 2)
        assertEquals(listOf("app" to "Gradle", "tool" to "Go"), found.map { it.name to it.type })
    }

    @Test
    fun storeRoundTripTouchAndFavorite() {
        var list = Projects.touch(emptyList(), "/p/a", 1)
        list = Projects.touch(list, "/p/b", 2)
        list = Projects.toggleFavorite(list, list.first { it.path == "/p/a" })
        list = Projects.touch(list, "/p/a", 3)
        val parsed = Projects.parse(Projects.serialize(list))
        assertEquals(listOf("/p/a" to true, "/p/b" to false), parsed.map { it.path to it.favorite })
        assertEquals(3L, parsed.first().lastOpened)
        assertEquals(listOf("b"), Projects.filter(parsed, "B").map { it.name })
    }
}
