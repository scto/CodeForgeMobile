// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.task

import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.execution.ActionConcurrencyPolicy
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.execution.ActionSource
import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionProviderId
import com.codeforge.libs.actions.model.ActionRevision
import com.codeforge.libs.actions.model.ActionTaskId
import com.codeforge.libs.actions.result.ActionCancellation
import com.codeforge.libs.actions.result.ActionResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionTaskRegistryTest {
  private fun task(id: String) = ActionTask(
    request = ActionExecutionRequest(
      actionId = ActionId("editor.capacity"),
      taskId = ActionTaskId(id),
      context = ActionContext(
        id = ActionContextId("editor.capacity"),
        revision = ActionRevision(1L),
      ),
      source = ActionSource.PROGRAMMATIC,
    ),
    providerId = ActionProviderId("editor.capacity"),
    ownerId = "owner.capacity",
  )

  @Test
  fun capacityRejectionDoesNotRetainTaskOrConsumeItsIdentity() {
    val registry = ActionTaskRegistry(maxRetainedTasks = 8, maxActiveTasks = 1)
    val key = ActionExecutionKey(
      ActionId("editor.capacity"),
      ActionContextId("editor.capacity"),
      "owner.capacity",
    )
    val first = task("task.capacity.first")
    val rejected = task("task.capacity.second")

    assertTrue(registry.admit(first, key, ActionConcurrencyPolicy.PARALLEL) is
      ActionTaskAdmission.Start)
    assertTrue(registry.admit(rejected, key, ActionConcurrencyPolicy.PARALLEL) is
      ActionTaskAdmission.Reject)
    assertNull(registry.find(rejected.taskId))
    assertEquals(1, registry.tasks.value.size)
    assertEquals(1, registry.activeCount)

    assertTrue(first.complete(ActionResult.Success()))
    registry.finish(first, key)
    assertEquals(0, registry.activeCount)

    assertTrue(registry.admit(rejected, key, ActionConcurrencyPolicy.PARALLEL) is
      ActionTaskAdmission.Start)
    assertEquals(rejected, registry.find(rejected.taskId))
    assertEquals(1, registry.activeCount)
  }


  @Test
  fun replacementKeepsActiveCountConsistentWhenSupersededTasksFinishLater() {
    val registry = ActionTaskRegistry(maxRetainedTasks = 8, maxActiveTasks = 4)
    val key = ActionExecutionKey(
      ActionId("editor.capacity"),
      ActionContextId("editor.capacity"),
      "owner.capacity",
    )
    val first = task("task.replace.first")
    val second = task("task.replace.second")
    val replacement = task("task.replace.new")

    assertTrue(registry.admit(first, key, ActionConcurrencyPolicy.PARALLEL) is
      ActionTaskAdmission.Start)
    assertTrue(registry.admit(second, key, ActionConcurrencyPolicy.PARALLEL) is
      ActionTaskAdmission.Start)
    assertEquals(2, registry.activeCount)

    val admission = registry.admit(
      replacement,
      key,
      ActionConcurrencyPolicy.REPLACE,
    ) as ActionTaskAdmission.Start

    assertEquals(listOf(first, second), admission.replaced)
    assertEquals(1, registry.activeCount)

    first.complete(ActionResult.Cancelled(ActionCancellation.SUPERSEDED))
    registry.finish(first, key)
    second.complete(ActionResult.Cancelled(ActionCancellation.SUPERSEDED))
    registry.finish(second, key)

    assertEquals(1, registry.activeCount)
    assertEquals(listOf(replacement), registry.active(
      ActionId("editor.capacity"),
      ActionContextId("editor.capacity"),
      "owner.capacity",
    ))

    replacement.complete(ActionResult.Success())
    registry.finish(replacement, key)
    assertEquals(0, registry.activeCount)
  }

  @Test
  fun terminalHistoryIsBoundedWithoutEvictingActiveTasks() {
    val registry = ActionTaskRegistry(maxRetainedTasks = 2, maxActiveTasks = 4)
    val firstKey = ActionExecutionKey(
      ActionId("editor.capacity"),
      ActionContextId("editor.capacity"),
      "owner.capacity",
    )
    val first = task("task.history.first")
    val second = task("task.history.second")
    val third = task("task.history.third")

    registry.admit(first, firstKey, ActionConcurrencyPolicy.PARALLEL)
    registry.admit(second, firstKey, ActionConcurrencyPolicy.PARALLEL)
    first.complete(ActionResult.Success())
    registry.finish(first, firstKey)
    registry.admit(third, firstKey, ActionConcurrencyPolicy.PARALLEL)

    assertEquals(2, registry.tasks.value.size)
    assertNull(registry.find(first.taskId))
    assertTrue(registry.find(second.taskId) != null)
    assertTrue(registry.find(third.taskId) != null)
    assertEquals(2, registry.activeCount)
  }
}
