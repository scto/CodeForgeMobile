// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.execution

import com.codeforge.libs.actions.model.ActionTaskId
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Invocation-scoped reporting surface passed to progress-aware handlers.
 * The object is valid only for the duration of execute and must not be retained.
 */
class ActionExecutionContext internal constructor(
  val taskId: ActionTaskId,
  val ownerId: String,
  private val progressReporter: (Float?, String?) -> Unit,
) {
  fun reportProgress(progress: Float? = null, message: String? = null) {
    progressReporter(progress, message)
  }

  suspend fun ensureActive() {
    currentCoroutineContext().ensureActive()
  }
}
