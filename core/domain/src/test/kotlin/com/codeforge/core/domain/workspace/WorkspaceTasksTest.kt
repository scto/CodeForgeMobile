package com.codeforge.core.domain.workspace

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class WorkspaceTasksTest {
    private val session = WorkspaceSession("/ws/t.cfm-workspace", listOf(WorkspaceFolderRef("/ws/app"), WorkspaceFolderRef("/ws/lib")))

    @Test
    fun tasksFromWorkspaceAndFolders() {
        val ws = """{ "tasks": [ { "label": "Alles bauen", "type": "gradle", "task": "assemble", "group": "build" } ] }"""
        val files = mapOf(
            "/ws/lib/.codeforge/tasks.json" to """{ "tasks": [ { "label": "Lib-Test", "command": "./gradlew test", "cwd": "sub", "env": { "X": "${'$'}{workspaceFolder}" } } ] }""",
        )
        val tasks = WorkspaceTasks.tasks(session, ws, "/ws/t.cfm-workspace") { f -> files[f.path] }
        assertEquals(listOf("Alles bauen", "Lib-Test"), tasks.map { it.label })
        assertEquals(WorkspaceRunType.GRADLE, tasks[0].type)
        assertEquals("/ws/app", tasks[0].cwd)
        assertEquals("/ws/lib/sub", tasks[1].cwd)
        assertEquals("/ws/lib", tasks[1].env["X"])
        assertEquals(WorkspaceRunType.SHELL, tasks[1].type)
    }

    @Test
    fun launchesAndShellLine() {
        val files = mapOf("/ws/app/.codeforge/launch.json" to """{ "configurations": [ { "name": "Start", "type": "gradle", "task": ":app:installDebug", "preLaunchTask": "Alles bauen" } ] }""")
        val launches = WorkspaceTasks.launches(session, null, "") { f: File -> files[f.path] }
        assertEquals("Start", launches.single().name)
        assertEquals("Alles bauen", launches.single().preLaunchTask)
        assertEquals("cd '/a b' && export K='it'\\''s'; ls", WorkspaceTasks.shellLine("/a b", mapOf("K" to "it's"), "ls"))
    }
}
