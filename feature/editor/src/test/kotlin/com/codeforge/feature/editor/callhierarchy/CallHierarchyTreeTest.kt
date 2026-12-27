package com.codeforge.feature.editor.callhierarchy

import com.codeforge.core.domain.model.LspCallHierarchyCall
import com.codeforge.core.domain.model.LspCallHierarchyItem
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallHierarchyTreeTest {
    private fun item(name: String, line: Int) = LspCallHierarchyItem(
        name, null, "/p/$name.kt", LspRange(LspPosition(line, 0), LspPosition(line + 2, 1)),
        LspRange(LspPosition(line, 4), LspPosition(line, 4 + name.length)), "{}",
    )

    @Test
    fun rowsFollowExpandedNodes() {
        val root = item("load", 1)
        val a = item("a", 5)
        val b = item("b", 9)
        val aKey = CallHierarchyTree.childKey(CallHierarchyTree.ROOT, a)
        val calls = listOf(LspCallHierarchyCall(a, emptyList()), LspCallHierarchyCall(b, emptyList()))
        val state = CallHierarchyState(
            root = root,
            children = mapOf(
                CallHierarchyTree.ROOT to CallHierarchyChildren(false, calls),
                aKey to CallHierarchyChildren(false, emptyList()),
            ),
            expanded = setOf(CallHierarchyTree.ROOT, aKey),
        )
        val rows = CallHierarchyTree.rows(state)
        assertEquals(listOf("load" to 0, "a" to 1, "b" to 1), rows.map { it.item.name to it.depth })
        assertTrue("a ist aufgeklappt und leer", rows[1].expanded && rows[1].empty)
    }

    @Test
    fun collapsedRootShowsOnlyRoot() {
        val state = CallHierarchyState(item("load", 1), expanded = emptySet())
        assertEquals(1, CallHierarchyTree.rows(state).size)
    }
}
