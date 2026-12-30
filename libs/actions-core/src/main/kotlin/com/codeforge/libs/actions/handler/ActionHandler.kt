// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.handler

import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.execution.ActionExecutionContext
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.model.ActionDefinition
import com.codeforge.libs.actions.result.ActionResult
import com.codeforge.libs.actions.state.ActionState

/**
 * Immutable action metadata plus a handler whose methods are safe to invoke concurrently.
 *
 * evaluate() must be observational: it derives state from the supplied context and services
 * without mutating the ActionDefinition or retaining UI state. It may suspend, and must propagate
 * CancellationException. Implementations must not retain Activity, Fragment, View or Compose hosts.
 */
enum class ActionEvaluationCachePolicy {
  /** Default: evaluate on every resolution because state may depend on external mutable systems. */
  NEVER,
  /** Safe only when all evaluate() dependencies are represented by ActionContext.revision. */
  CONTEXT_REVISION,
}

interface ActionHandler {
  val definition: ActionDefinition

  val evaluationCachePolicy: ActionEvaluationCachePolicy
    get() = ActionEvaluationCachePolicy.NEVER
  suspend fun evaluate(context: ActionContext): ActionState
  suspend fun execute(request: ActionExecutionRequest): ActionResult

  /**
   * Progress-aware execution entry point. Existing handlers remain source-compatible; handlers
   * that report progress override this overload and must not retain the supplied execution context.
   */
  suspend fun execute(
    request: ActionExecutionRequest,
    execution: ActionExecutionContext,
  ): ActionResult = execute(request)
}
