// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.provider

import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.execution.ActionConcurrencyPolicy
import com.codeforge.libs.actions.execution.ActionDispatcher
import com.codeforge.libs.actions.execution.ActionExecutionDispatchers
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.execution.ActionSource
import com.codeforge.libs.actions.handler.ActionHandler
import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionDefinition
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionProviderId
import com.codeforge.libs.actions.model.ActionRevision
import com.codeforge.libs.actions.model.ActionTaskId
import com.codeforge.libs.actions.registry.DefaultActionRegistry
import com.codeforge.libs.actions.result.ActionResult
import com.codeforge.libs.actions.state.ActionState
import com.codeforge.libs.actions.task.ActionTaskOwner
import com.codeforge.libs.actions.task.ActionTaskRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class ActionProviderRegistryTest {
  @Test
  fun providerRegistrationInstallsAllActionsAndCloseRemovesOnlyItsActions() {
    val actions = DefaultActionRegistry()
    val providers = ActionProviderRegistry(actions, ActionTaskRegistry())
    val editorProvider = provider("editor.core", "editor.undo", "editor.redo")
    val fileProvider = provider("file.core", "file.open")

    val editorRegistration = providers.register(editorProvider)
    val fileRegistration = providers.register(fileProvider)

    assertTrue(providers.contains(ActionProviderId("editor.core")))
    assertEquals(3, actions.snapshots.value.entries.size)
    editorRegistration.close()
    editorRegistration.close()

    assertFalse(providers.contains(ActionProviderId("editor.core")))
    assertTrue(editorRegistration.isClosed)
    assertEquals(1, actions.snapshots.value.entries.size)
    assertFalse(fileRegistration.isClosed)
    assertTrue(actions.find(ActionId("file.open")) != null)
  }

  @Test
  fun unloadingProviderCancelsItsActiveTasks() = runBlocking {
    val actions = DefaultActionRegistry()
    val tasks = ActionTaskRegistry()
    val providers = ActionProviderRegistry(actions, tasks)
    val providerId = ActionProviderId("editor.core")
    val actionId = ActionId("editor.longOperation")
    val started = CompletableDeferred<Unit>()
    val definition = ActionDefinition(
      id = actionId,
      providerId = providerId,
      title = "Long operation",
    )
    val longRunningHandler = object : ActionHandler {
      override val definition = definition
      override suspend fun evaluate(context: ActionContext) = ActionState()
      override suspend fun execute(request: ActionExecutionRequest): ActionResult {
        started.complete(Unit)
        awaitCancellation()
      }
    }
    val provider = object : ActionProvider {
      override val id = providerId
      override fun actions(): Collection<ActionHandler> = listOf(longRunningHandler)
    }
    val registration = providers.register(provider)
    val dispatcher = ActionDispatcher(
      registry = actions,
      dispatchers = ActionExecutionDispatchers(
        main = Dispatchers.Unconfined,
        cpu = Dispatchers.Unconfined,
        io = Dispatchers.Unconfined,
        inherit = Dispatchers.Unconfined,
      ),
      taskRegistry = tasks,
    )
    val owner = ActionTaskOwner("owner.provider-unload", dispatcher = Dispatchers.Unconfined)
    val request = ActionExecutionRequest(
      actionId = actionId,
      taskId = ActionTaskId("task.provider-unload"),
      context = ActionContext(
        id = ActionContextId("editor.session"),
        revision = ActionRevision(1L),
      ),
      source = ActionSource.PROGRAMMATIC,
    )
    val task = (dispatcher.dispatch(request, owner) as
      com.codeforge.libs.actions.execution.ActionDispatchResult.Started).task

    started.await()
    registration.close()

    assertEquals(
      ActionResult.Cancelled(com.codeforge.libs.actions.result.ActionCancellation.PROVIDER_UNREGISTERED),
      task.await(),
    )
    assertTrue(registration.isClosed)
    owner.close()
  }

  @Test
  fun duplicateProviderRegistrationDoesNotChangeActionRegistry() {
    val actions = DefaultActionRegistry()
    val providers = ActionProviderRegistry(actions, ActionTaskRegistry())
    providers.register(provider("editor.core", "editor.undo"))
    val before = actions.snapshots.value

    assertThrows(IllegalStateException::class.java) {
      providers.register(provider("editor.core", "editor.redo"))
    }

    assertEquals(before.version, actions.snapshots.value.version)
    assertEquals(before.entries.keys, actions.snapshots.value.entries.keys)
  }

  @Test
  fun providerCannotRegisterActionsOwnedByAnotherProvider() {
    val actions = DefaultActionRegistry()
    val providers = ActionProviderRegistry(actions, ActionTaskRegistry())
    val invalid = object : ActionProvider {
      override val id = ActionProviderId("editor.core")
      override fun actions() = listOf(handler("file.open", "file.core"))
    }

    assertThrows(IllegalArgumentException::class.java) { providers.register(invalid) }
    assertTrue(actions.snapshots.value.entries.isEmpty())
  }

  private fun provider(id: String, vararg actionIds: String) = object : ActionProvider {
    override val id = ActionProviderId(id)
    override fun actions(): Collection<ActionHandler> =
      actionIds.map { handler(it, id) }
  }

  private fun handler(id: String, provider: String): ActionHandler {
    val definition = ActionDefinition(
      id = ActionId(id),
      providerId = ActionProviderId(provider),
      title = id,
    )
    return object : ActionHandler {
      override val definition = definition
      override suspend fun evaluate(context: ActionContext) = ActionState()
      override suspend fun execute(request: ActionExecutionRequest) = ActionResult.Success()
    }
  }
}
