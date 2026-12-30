// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.tree

import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionDefinition
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionNodeId
import com.codeforge.libs.actions.model.ActionRevision
import com.codeforge.libs.actions.model.ActionTreeId
import com.codeforge.libs.actions.state.ActionState
import java.util.Collections

sealed interface ResolvedActionTreeNode {
  val id: ActionNodeId
  val order: Int

  data class Action(
    override val id: ActionNodeId,
    val definition: ActionDefinition,
    val state: ActionState,
    override val order: Int,
  ) : ResolvedActionTreeNode

  class Group(
    override val id: ActionNodeId,
    val title: String?,
    val enabled: Boolean,
    children: Collection<ResolvedActionTreeNode>,
    override val order: Int,
    val continuation: DynamicGroupContinuation? = null,
  ) : ResolvedActionTreeNode {
    val children: List<ResolvedActionTreeNode> = Collections.unmodifiableList(children.toList())
    override fun equals(other: Any?): Boolean =
      other is Group && id == other.id && title == other.title &&
        enabled == other.enabled && children == other.children && order == other.order &&
        continuation == other.continuation
    override fun hashCode(): Int = listOf(id, title, enabled, children, order, continuation).hashCode()
    override fun toString(): String =
      "Group(id=" + id + ", title=" + title + ", enabled=" + enabled +
        ", children=" + children + ", order=" + order +
        ", continuation=" + continuation + ")"
  }

  class Submenu(
    override val id: ActionNodeId,
    val title: String,
    val enabled: Boolean,
    children: Collection<ResolvedActionTreeNode>,
    override val order: Int,
  ) : ResolvedActionTreeNode {
    val children: List<ResolvedActionTreeNode> = Collections.unmodifiableList(children.toList())
    override fun equals(other: Any?): Boolean =
      other is Submenu && id == other.id && title == other.title &&
        enabled == other.enabled && children == other.children && order == other.order
    override fun hashCode(): Int = listOf(id, title, enabled, children, order).hashCode()
    override fun toString(): String =
      "Submenu(id=" + id + ", title=" + title + ", enabled=" + enabled +
        ", children=" + children + ", order=" + order + ")"
  }

  data class Separator(
    override val id: ActionNodeId,
    override val order: Int,
  ) : ResolvedActionTreeNode

  data class Header(
    override val id: ActionNodeId,
    val title: String,
    override val order: Int,
  ) : ResolvedActionTreeNode
}

data class ActionEvaluationFailure(
  val actionId: ActionId,
  val message: String,
)

class ActionTreeSnapshot(
  val treeId: ActionTreeId,
  val contextId: ActionContextId,
  val contextRevision: ActionRevision,
  val registryVersion: Long,
  nodes: Collection<ResolvedActionTreeNode>,
  failures: Collection<ActionEvaluationFailure>,
  val treeRevision: Long = 0L,
  dynamicFailures: Collection<ActionDynamicGroupFailure> = emptyList(),
  val dynamicGroupRegistryVersion: Long = 0L,
  diagnostics: Collection<ActionTreeNodeDiagnostic> = emptyList(),
) {
  val nodes: List<ResolvedActionTreeNode> = Collections.unmodifiableList(nodes.toList())
  val failures: List<ActionEvaluationFailure> = Collections.unmodifiableList(failures.toList())
  val dynamicFailures: List<ActionDynamicGroupFailure> =
    Collections.unmodifiableList(dynamicFailures.toList())
  val diagnostics: List<ActionTreeNodeDiagnostic> =
    Collections.unmodifiableList(diagnostics.toList())
  init {
    require(registryVersion >= 0L)
    require(treeRevision >= 0L)
    require(dynamicGroupRegistryVersion >= 0L)
  }
}
