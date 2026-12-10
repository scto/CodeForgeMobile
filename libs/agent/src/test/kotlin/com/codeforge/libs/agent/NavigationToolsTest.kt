package com.codeforge.libs.agent

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NL = "\n"
private const val ACTIVITY = "app/src/main/java/com/example/MainActivity.kt"
private const val VIEW_MODEL = "app/src/main/java/com/example/MainViewModel.kt"

class NavigationToolsTest {
    private val ws = FakeWorkspace(
        mapOf(
            ACTIVITY to listOf("class MainActivity {", "    fun onCreate() = Unit", "}", "").joinToString(NL),
            VIEW_MODEL to listOf("class MainViewModel", """val TAG = "vm"""", "").joinToString(NL),
            "app/src/main/res/layout/activity_main.xml" to "<LinearLayout/>$NL",
            "app/build.gradle.kts" to """plugins { id("com.android.application") }""",
            "README.md" to listOf("# Titel", "TODO: mehr", "").joinToString(NL),
        ),
    )

    private class RecordingEditor : AgentEditor {
        var opened: Pair<String, Int?>? = null
        override suspend fun open(path: String, line: Int?) { opened = path to line }
    }

    private class FakeGit(private val repo: Boolean) : AgentGit {
        var lastDiff: Pair<String?, Boolean>? = null
        override suspend fun status(): String? = if (repo) "Branch: main" else null
        override suspend fun diff(path: String?, staged: Boolean): Result<String> {
            lastDiff = path to staged
            return Result.success(if (path == "README.md") "" else listOf("@@ -1 +1 @@", "-a", "+b").joinToString(NL))
        }
    }

    private val editor = RecordingEditor()
    private val git = FakeGit(repo = true)
    private val tools = NavigationTools.create(ws, git, editor).associateBy { it.name }
    private suspend fun run(name: String, vararg a: Pair<String, String>) = tools.getValue(name).execute(args(*a))
    private fun lines(vararg l: String) = l.joinToString(NL)

    @Test
    fun `alle Werkzeuge sind lesend`() {
        assertEquals(
            setOf("list_files", "search_files", "glob", "grep", "git_status", "git_diff", "open_in_editor"),
            tools.keys,
        )
        assertTrue(tools.values.all { it.kind == ToolKind.READ })
        assertEquals(setOf("list_files", "search_files", "glob", "grep"), NavigationTools.create(ws).map { it.name }.toSet())
    }

    @Test
    fun `list_files zeigt den Baum`() = runTest {
        val tree = tools.getValue("list_files").execute(buildJsonObject { put("path", "app"); put("max_depth", 2) }).content
        assertEquals(lines("app/", "  src/", "    main/", "  build.gradle.kts"), tree)
        val full = run("list_files").content
        assertTrue(full.startsWith(lines("./", "  app/", "")))
        assertTrue(full.contains("  README.md"))
        assertTrue(run("list_files", "path" to "fehlt").isError)
    }

    @Test
    fun `search_files sucht unscharf`() = runTest {
        assertEquals(VIEW_MODEL, run("search_files", "query" to "mainvm").content.lines().first())
        assertTrue(run("search_files", "query" to "layout").content.lines().contains("app/src/main/res/layout/"))
        assertEquals("Keine Treffer", run("search_files", "query" to "zzzqqq").content)
    }

    @Test
    fun `glob mit Doppelstern`() = runTest {
        assertEquals(setOf(ACTIVITY, VIEW_MODEL), run("glob", "pattern" to "**/*.kt").content.lines().toSet())
        assertEquals("app/build.gradle.kts", run("glob", "pattern" to "*.kts").content)
        assertEquals(
            setOf("app/src/main/res/layout/activity_main.xml", "README.md"),
            run("glob", "pattern" to "**/*.{xml,md}").content.lines().toSet(),
        )
        assertEquals(ACTIVITY, run("glob", "pattern" to "java/**/Main?ctivity.kt", "path" to "app/src/main").content)
        assertTrue(run("glob", "pattern" to "*.rs").content.startsWith("Keine Dateien"))
    }

    @Test
    fun `GlobPattern Sonderfaelle`() {
        val r = GlobPattern.toRegex("src/**/[!_]*.kt")
        assertTrue(r.matches("src/A.kt"))
        assertTrue(r.matches("src/a/b/A.kt"))
        assertFalse(r.matches("src/_A.kt"))
        assertFalse(r.matches("other/A.kt"))
        assertTrue(GlobPattern.toRegex("a+b(1).txt").matches("x/a+b(1).txt"))
    }

    @Test
    fun `grep mit Regex und include`() = runTest {
        assertEquals("$ACTIVITY:2: fun onCreate() = Unit", run("grep", "pattern" to """fun \w+\(""").content)
        val viaInclude = tools.getValue("grep").execute(
            buildJsonObject { put("pattern", "todo"); put("ignore_case", true); put("include", "*.md") },
        ).content
        assertEquals("README.md:2: TODO: mehr", viaInclude)
        assertEquals("Keine Treffer", run("grep", "pattern" to "class", "include" to "**/*.xml").content)
        assertTrue(runCatching { run("grep", "pattern" to "(") }.exceptionOrNull() is ToolArgumentException)
    }

    @Test
    fun `git_status und git_diff`() = runTest {
        assertEquals("Branch: main", run("git_status").content)
        assertTrue(run("git_diff").content.contains("+b"))
        assertEquals("Keine Änderungen", run("git_diff", "path" to "README.md").content)
        tools.getValue("git_diff").execute(buildJsonObject { put("path", "./app/"); put("staged", true) })
        assertEquals("app" to true, git.lastDiff)
        val noRepo = NavigationTools.create(ws, FakeGit(repo = false)).first { it.name == "git_status" }
        assertTrue(noRepo.execute(args()).isError)
    }

    @Test
    fun `open_in_editor oeffnet Datei`() = runTest {
        val ok = tools.getValue("open_in_editor").execute(buildJsonObject { put("path", "README.md"); put("line", 2) })
        assertEquals("Im Editor geöffnet: README.md:2", ok.content)
        assertEquals("README.md" to 2, editor.opened)
        assertTrue(run("open_in_editor", "path" to "fehlt.kt").isError)
        assertTrue(runCatching { run("open_in_editor", "path" to "app") }.exceptionOrNull() is ToolArgumentException)
    }

    @Test
    fun `Dateisystem liefert Metadaten`() = runTest {
        val root = Files.createTempDirectory("nav").toFile()
        try {
            File(root, "a/Old.kt").apply { parentFile.mkdirs(); writeText("val x = 1"); setLastModified(1_000_000L) }
            File(root, "a/New.kt").apply { writeText("val y = 2"); setLastModified(2_000_000L) }
            File(root, "build/Gen.kt").apply { parentFile.mkdirs(); writeText("val z = 3") }
            val fws = FileAgentWorkspace(root)
            val files = fws.listFiles("", 100)!!
            assertEquals(setOf("a/New.kt", "a/Old.kt"), files.map { it.path }.toSet())
            assertTrue(files.all { it.size > 0 })
            val glob = NavigationTools.create(fws).first { it.name == "glob" }
            assertEquals(lines("a/New.kt", "a/Old.kt"), glob.execute(args("pattern" to "**/*.kt")).content)
            val hits = fws.searchRegex(Regex("val [xy]"), "", GlobPattern.toRegex("**/New.kt"), 10)
            assertEquals(listOf("a/New.kt"), hits.map { it.path })
            assertNull(fws.listFiles("fehlt", 10))
        } finally {
            root.deleteRecursively()
        }
    }
}
