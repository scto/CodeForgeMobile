// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.state

import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import java.util.Collections

class ActionStateSnapshot internal constructor(
  val version: Long,
  states: Map<ActionStateKey, ActionState>,
) {
  val states: Map<ActionStateKey, ActionState> =
    Collections.unmodifiableMap(LinkedHashMap(states))

  init { require(version >= 0L) }

  operator fun get(key: ActionStateKey): ActionState? = states[key]

  fun forContext(contextId: ActionContextId): Map<ActionId, ActionState> =
    Collections.unmodifiableMap(
      states.entries
        .asSequence()
        .filter { it.key.contextId == contextId }
        .associate { it.key.actionId to it.value }
    )

  companion object { fun empty() = ActionStateSnapshot(0L, emptyMap()) }
}
