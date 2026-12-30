// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.state

import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Thread-safe copy-on-write state store keyed by both ActionId and ActionContextId. */
class DefaultActionStateStore : ActionStateStore {
  private val lock = Any()
  private val entries = LinkedHashMap<ActionStateKey, ActionState>()
  private val mutableSnapshots = MutableStateFlow(ActionStateSnapshot.empty())
  private var closed = false

  override val snapshots: StateFlow<ActionStateSnapshot> = mutableSnapshots.asStateFlow()

  override fun get(key: ActionStateKey): ActionState? = mutableSnapshots.value[key]

  override fun put(key: ActionStateKey, state: ActionState): ActionState? = synchronized(lock) {
    check(!closed) { "ActionStateStore is closed" }
    val previous = entries[key]
    if (previous == state) return@synchronized previous
    // A delayed evaluation for an older context revision must never overwrite newer state.
    if (previous != null && state.revision.value < previous.revision.value) {
      return@synchronized previous
    }
    entries[key] = state
    publishSnapshot()
    previous
  }

  override fun remove(key: ActionStateKey): Boolean = synchronized(lock) {
    check(!closed) { "ActionStateStore is closed" }
    if (entries.remove(key) == null) return@synchronized false
    publishSnapshot()
    true
  }

  override fun removeContext(contextId: ActionContextId): Int = synchronized(lock) {
    check(!closed) { "ActionStateStore is closed" }
    val keys = entries.keys.filter { it.contextId == contextId }
    if (keys.isEmpty()) return@synchronized 0
    keys.forEach { entries.remove(it) }
    publishSnapshot()
    keys.size
  }

  override fun removeAction(actionId: ActionId): Int = synchronized(lock) {
    check(!closed) { "ActionStateStore is closed" }
    val keys = entries.keys.filter { it.actionId == actionId }
    if (keys.isEmpty()) return@synchronized 0
    keys.forEach { entries.remove(it) }
    publishSnapshot()
    keys.size
  }

  override fun clear() {
    synchronized(lock) {
      if (closed || entries.isEmpty()) return
      entries.clear()
      publishSnapshot()
    }
  }

  override fun close() {
    synchronized(lock) {
      if (closed) return
      closed = true
      entries.clear()
      publishSnapshot()
    }
  }

  private fun publishSnapshot() {
    mutableSnapshots.value =
      ActionStateSnapshot(Math.incrementExact(mutableSnapshots.value.version), entries)
  }
}
