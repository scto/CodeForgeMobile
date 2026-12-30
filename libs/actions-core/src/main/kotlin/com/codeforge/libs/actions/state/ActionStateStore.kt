// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.state

import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import kotlinx.coroutines.flow.StateFlow

interface ActionStateStore : AutoCloseable {
  val snapshots: StateFlow<ActionStateSnapshot>
  fun get(key: ActionStateKey): ActionState?
  fun put(key: ActionStateKey, state: ActionState): ActionState?
  fun remove(key: ActionStateKey): Boolean
  fun removeContext(contextId: ActionContextId): Int
  fun removeAction(actionId: ActionId): Int
  fun clear()
  override fun close()
}
