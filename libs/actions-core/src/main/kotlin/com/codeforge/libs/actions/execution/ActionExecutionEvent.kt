// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.execution

import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionTaskId
import com.codeforge.libs.actions.result.ActionResult
import java.time.Instant

/** Best-effort lifecycle notifications; authoritative current state remains on ActionTask.state. */
sealed interface ActionExecutionEvent {
  val taskId: ActionTaskId
  val actionId: ActionId
  val occurredAt: Instant

  data class Queued(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Started(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Rejected(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val reason: String,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Joined(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val existingTaskId: ActionTaskId,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Dropped(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val existingTaskId: ActionTaskId,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Replaced(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val replacedTaskIds: List<ActionTaskId>,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Progress(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val value: Float?,
    val message: String?,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent

  data class Completed(
    override val taskId: ActionTaskId,
    override val actionId: ActionId,
    val result: ActionResult,
    override val occurredAt: Instant = Instant.now(),
  ) : ActionExecutionEvent
}
