// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.feature.editor

import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionNodeId
import com.codeforge.libs.actions.tree.ActionNode
import com.codeforge.libs.actions.tree.ActionTreeDefinition
import com.codeforge.libs.actions.tree.ActionTreeNode
import com.codeforge.libs.actions.tree.GroupNode
import com.codeforge.libs.actions.tree.SeparatorNode
import com.codeforge.libs.actions.tree.SubmenuNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorActionTreesTest {
  @Test
  fun contextMenuContainsSelectionAndClipboardActionsInStableGroups() {
    val tree = EditorActionTrees.contextMenu

    assertEquals(
      setOf(
        EditorActionIds.UNDO,
        EditorActionIds.REDO,
        EditorActionIds.SELECT_ALL,
        EditorActionIds.CLEAR_SELECTION,
        EditorActionIds.COPY,
        EditorActionIds.CUT,
        EditorActionIds.PASTE,
      ),
      actionIds(tree.children),
    )
    assertEquals(4, tree.children.size)
    assertTrue(tree.children[0] is GroupNode)
    assertTrue(tree.children[1] is GroupNode)
    assertTrue(tree.children[2] is SeparatorNode)
    assertTrue(tree.children[3] is GroupNode)
  }

  @Test
  fun selectionToolbarContainsOnlyClipboardActionsInDisplayOrder() {
    val tree = EditorActionTrees.selectionToolbar

    assertEquals(
      listOf(EditorActionIds.COPY, EditorActionIds.CUT, EditorActionIds.PASTE),
      actionNodes(tree.children).sortedBy { it.order }.map { it.actionId },
    )
    assertEquals(3, tree.children.size)
    assertTrue(tree.children.all { it is ActionNode })
  }

  @Test
  fun commandPaletteContainsAllBuiltInEditorActions() {
    assertEquals(
      setOf(
        EditorActionIds.UNDO,
        EditorActionIds.REDO,
        EditorActionIds.SELECT_ALL,
        EditorActionIds.CLEAR_SELECTION,
        EditorActionIds.COPY,
        EditorActionIds.CUT,
        EditorActionIds.PASTE,
      ),
      actionIds(EditorActionTrees.commandPalette.children),
    )
  }

  @Test
  fun eachTreeHasStableIdentityAndGloballyUniqueNodeIds() {
    val trees = listOf(
      EditorActionTrees.contextMenu,
      EditorActionTrees.selectionToolbar,
      EditorActionTrees.commandPalette,
    )

    assertEquals(3, trees.map { it.id }.toSet().size)
    trees.forEach { tree ->
      val ids = nodeIds(tree.children)
      assertEquals(ids.size, ids.toSet().size)
      assertTrue(tree.revision >= 0L)
    }
    assertNotEquals(
      EditorActionTrees.contextMenu.id,
      EditorActionTrees.selectionToolbar.id,
    )
  }

  private fun actionIds(nodes: List<ActionTreeNode>): Set<ActionId> = buildSet {
    nodes.forEach { node ->
      when (node) {
        is ActionNode -> add(node.actionId)
        is GroupNode -> addAll(actionIds(node.children))
        is SubmenuNode -> addAll(actionIds(node.children))
        is com.codeforge.libs.actions.tree.DynamicGroupNode,
        is SeparatorNode,
        is com.codeforge.libs.actions.tree.HeaderNode -> Unit
      }
    }
  }

  private fun actionNodes(nodes: List<ActionTreeNode>): List<ActionNode> = buildList {
    nodes.forEach { node ->
      when (node) {
        is ActionNode -> add(node)
        is GroupNode -> addAll(actionNodes(node.children))
        is SubmenuNode -> addAll(actionNodes(node.children))
        is com.codeforge.libs.actions.tree.DynamicGroupNode,
        is SeparatorNode,
        is com.codeforge.libs.actions.tree.HeaderNode -> Unit
      }
    }
  }

  private fun nodeIds(nodes: List<ActionTreeNode>): List<ActionNodeId> = buildList {
    nodes.forEach { node ->
      add(node.id)
      when (node) {
        is GroupNode -> addAll(nodeIds(node.children))
        is SubmenuNode -> addAll(nodeIds(node.children))
        is ActionNode,
        is com.codeforge.libs.actions.tree.DynamicGroupNode,
        is SeparatorNode,
        is com.codeforge.libs.actions.tree.HeaderNode -> Unit
      }
    }
  }
}
