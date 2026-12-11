package com.codeforge.libs.agent

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentIdeContextTest {
    private val ws = FakeWorkspace(
        mapOf(
            "app/ui/LoginScreen.kt" to "@Composable fun LoginScreen() = Unit",
            "app/ui/LoginViewModel.kt" to "class LoginViewModel",
            "app/ui/Theme.kt" to "object Theme",
            "app/test/LoginViewModelTest.kt" to "class LoginViewModelTest",
            "README.md" to "# Titel",
        ),
    )

    private val ide = object : AgentIdeState {
        override suspend fun editor() = AgentEditorState(
            activePath = "app/ui/LoginScreen.kt",
            activeText = "ungespeichert",
            openPaths = listOf("app/ui/LoginScreen.kt", "README.md"),
            selection = AgentSelection("app/ui/LoginScreen.kt", 2, 4, "val x = 1"),
        )

        override suspend fun terminal(maxChars: Int) = "\$ gradle build\nBUILD SUCCESSFUL"
    }

    private val git = object : AgentGit {
        override suspend fun status() = "Branch: main\nM app/ui/LoginScreen.kt"
        override suspend fun diff(path: String?, staged: Boolean) = Result.success("")
    }

    private val sources = AgentContextSources(ws, ide, git) {
        listOf(AgentDiagnostic("app/ui/Theme.kt", 1, DiagnosticSeverity.WARNING, "Unused"))
    }

    @Test
    fun `Standard Datei und Tabs`() = runTest {
        val parts = AgentAutoContext.sections(AgentContextSettings(), sources)
        assertEquals(listOf(AgentContextPart.CURRENT_FILE, AgentContextPart.OPEN_TABS), parts.map { it.part })
        val text = AgentAutoContext.render(parts)
        assertTrue(text.startsWith("<ide-context>"))
        assertTrue(text.contains("ungespeichert"))
        assertTrue(text.contains("README.md"))
        assertEquals("Hallo", AgentAutoContext.strip(text + "\n\nHallo"))
        assertEquals("ohne", AgentAutoContext.strip("ohne"))
    }

    @Test
    fun `alle Teile eingeschaltet`() = runTest {
        val all = AgentContextSettings(true, true, true, true, true, true)
        val parts = AgentAutoContext.sections(all, sources).associateBy { it.part }
        assertEquals(AgentContextPart.entries.toSet(), parts.keys)
        assertTrue(parts.getValue(AgentContextPart.PROBLEMS).body.contains("Theme.kt:1: WARNING Unused"))
        assertTrue(parts.getValue(AgentContextPart.GIT_STATUS).body.contains("Branch: main"))
        assertTrue(parts.getValue(AgentContextPart.PROJECT_FILES).body.contains("README.md"))
    }

    @Test
    fun `erwaehnte Datei nicht doppelt`() = runTest {
        val parts = AgentAutoContext.sections(AgentContextSettings(), sources, skipPaths = setOf("app/ui/LoginScreen.kt"))
        assertEquals(listOf(AgentContextPart.OPEN_TABS), parts.map { it.part })
        assertEquals("", AgentAutoContext.render(emptyList()))
    }

    @Test
    fun `verwandte Dateien nach Stamm`() {
        val files = listOf("app/ui/LoginScreen.kt", "app/ui/LoginViewModel.kt", "app/ui/Theme.kt", "app/test/LoginViewModelTest.kt")
        val related = AgentAutoContext.relatedPaths("app/ui/LoginScreen.kt", files)
        assertEquals(listOf("app/ui/LoginViewModel.kt", "app/test/LoginViewModelTest.kt", "app/ui/Theme.kt"), related)
    }

    @Test
    fun `Auswahl und Terminal erwaehnen`() = runTest {
        val out = AgentMentions.expand("Erkläre @selection und @terminal", ws, null, ide) { emptyList() }
        assertTrue(out.contains("[@selection: app/ui/LoginScreen.kt, Zeile 2-4]"))
        assertTrue(out.contains("val x = 1"))
        assertTrue(out.contains("BUILD SUCCESSFUL"))
        val none = AgentMentions.expand("@selection @terminal", ws, null) { emptyList() }
        assertTrue(none.contains("nichts markiert"))
        assertTrue(none.contains("keine Terminalausgabe"))
        assertEquals(listOf("@selection"), AgentMentions.suggest("@sel", emptyList()))
    }
}
