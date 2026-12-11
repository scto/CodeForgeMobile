package com.codeforge.feature.agent

import com.codeforge.core.domain.extension.ide.IdeEditorBridgeImpl
import com.codeforge.core.domain.extension.ide.IdeEditorSnapshot
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IdeAgentStateTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `Pfade relativ und Auswahl`() = runTest {
        val root = tmp.newFolder("p")
        val bridge = IdeEditorBridgeImpl()
        val text = listOf("a", "bc", "de", "").joinToString("\n")
        bridge.publish(
            IdeEditorSnapshot(
                path = File(root, "src/A.kt").path,
                text = text,
                selectionStart = 2,
                selectionEnd = 8,
                openFiles = listOf(File(root, "src/A.kt").path, "/fremd/B.kt"),
            ),
        )
        val state = IdeAgentState(bridge, { "out".takeLast(it) }, root).editor()!!
        assertEquals("src/A.kt", state.activePath)
        assertEquals(listOf("src/A.kt"), state.openPaths)
        assertEquals(2, state.selection?.startLine)
        assertEquals(3, state.selection?.endLine)
        assertEquals("bc\nde\n", state.selection?.text)
        assertEquals("ut", IdeAgentState(null, { "out".takeLast(it) }, root).terminal(2))
    }

    @Test
    fun `ohne Projektdatei kein Zustand`() = runTest {
        val bridge = IdeEditorBridgeImpl()
        bridge.publish(IdeEditorSnapshot(path = "/fremd/B.kt", openFiles = listOf("/fremd/B.kt")))
        assertNull(IdeAgentState(bridge, null, tmp.newFolder("q")).editor())
        assertNull(IdeAgentState(null, null, tmp.newFolder("r")).terminal(10))
    }
}
