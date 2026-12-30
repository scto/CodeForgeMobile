// Portiert aus ZeroStudio (github.com/scto/ZeroStudio, core/actions bzw. core/shortcuts), AGPL-3.0.
package com.codeforge.libs.actions.feature.editor

import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.execution.ActionSource
import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionRevision
import com.codeforge.libs.actions.model.ActionSurface
import com.codeforge.libs.actions.model.ActionTaskId
import com.codeforge.libs.actions.result.ActionResult
import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTextClipboardActionProviderTest {
  @Test
  fun providerPublishesStableDefinitionsInDeterministicOrder() {
    val provider = EditorTextClipboardActionProvider(FakeGateway())
    val actions = provider.actions().toList()

    assertEquals(
      listOf(
        "ide.editor.code.text.copy",
        "ide.editor.code.text.cut",
        "ide.editor.code.text.paste",
      ),
      actions.map { it.definition.id.value },
    )
    assertTrue(actions.all { it.definition.providerId == provider.id })
    assertTrue(actions.all { ActionSurface.DROPDOWN_MENU in it.definition.surfaces })
    assertTrue(actions.all { it.definition.groupId?.value == "ide.editor.text.clipboard" })
  }

  @Test
  fun copyAvailabilityTracksHostSnapshotAndContextRevision() = runBlocking {
    val gateway = FakeGateway(
      snapshot = EditorTextClipboardSnapshot(
        editorAvailable = true,
        editable = false,
        canCopy = true,
        canCut = false,
        canPaste = false,
      ),
    )
    val provider = EditorTextClipboardActionProvider(gateway)
    val context = context(revision = 7L)

    val copy = handler(provider, "ide.editor.code.text.copy").evaluate(context)
    val cut = handler(provider, "ide.editor.code.text.cut").evaluate(context)
    val paste = handler(provider, "ide.editor.code.text.paste").evaluate(context)

    assertTrue(copy.visible)
    assertTrue(copy.enabled)
    assertEquals(ActionRevision(7L), copy.revision)
    assertFalse(cut.visible)
    assertFalse(cut.enabled)
    assertFalse(paste.visible)
    assertFalse(paste.enabled)
    assertEquals(3, gateway.inspections.size)
    assertTrue(gateway.inspections.all { it == context })
  }

  @Test
  fun editableActionsRemainVisibleButDisabledWhenPreconditionsFail() = runBlocking {
    val gateway = FakeGateway(
      snapshot = EditorTextClipboardSnapshot(
        editorAvailable = true,
        editable = true,
        canCopy = false,
        canCut = false,
        canPaste = false,
      ),
    )
    val provider = EditorTextClipboardActionProvider(gateway)
    val currentContext = context()

    val cut = handler(provider, "ide.editor.code.text.cut").evaluate(currentContext)
    val paste = handler(provider, "ide.editor.code.text.paste").evaluate(currentContext)

    assertTrue(cut.visible)
    assertFalse(cut.enabled)
    assertNotNull(cut.disabledReason)
    assertTrue(paste.visible)
    assertFalse(paste.enabled)
    assertNotNull(paste.disabledReason)
  }

  @Test
  fun missingEditorSessionDoesNotReachHostGateway() = runBlocking {
    val gateway = FakeGateway()
    val provider = EditorTextClipboardActionProvider(gateway)
    val missingSession = context(editorSessionId = null)

    val state = handler(provider, "ide.editor.code.text.copy").evaluate(missingSession)
    val result = handler(provider, "ide.editor.code.text.copy").execute(
      request("ide.editor.code.text.copy", missingSession),
    )

    assertFalse(state.visible)
    assertFalse(state.enabled)
    assertTrue(result is ActionResult.Failure)
    assertTrue(gateway.inspections.isEmpty())
    assertTrue(gateway.executions.isEmpty())
  }

  @Test
  fun executionRejectsActionIdMismatchBeforeCallingGateway() = runBlocking {
    val gateway = FakeGateway()
    val provider = EditorTextClipboardActionProvider(gateway)

    val result = handler(provider, "ide.editor.code.text.copy").execute(
      request("ide.editor.code.text.cut", context()),
    )

    assertTrue(result is ActionResult.Failure)
    assertTrue(gateway.executions.isEmpty())
  }

  @Test
  fun executionDelegatesTypedOperationAndPreservesTypedResult() = runBlocking {
    val gateway = FakeGateway()
    val provider = EditorTextClipboardActionProvider(gateway)
    val currentContext = context()

    val result = handler(provider, "ide.editor.code.text.cut").execute(
      request("ide.editor.code.text.cut", currentContext),
    )

    assertEquals(ActionResult.Success(), result)
    assertEquals(
      listOf(EditorTextClipboardOperation.CUT to currentContext),
      gateway.executions,
    )
  }

  @Test(expected = CancellationException::class)
  fun executionPropagatesCancellationWithoutConvertingItToFailure(): Unit = runBlocking<Unit> {
    val gateway = FakeGateway().apply { cancellationOnExecute = true }
    val provider = EditorTextClipboardActionProvider(gateway)
    val currentContext = context()

    handler(provider, "ide.editor.code.text.copy").execute(
      request("ide.editor.code.text.copy", currentContext),
    )
  }

  private fun request(actionId: String, context: ActionContext) = ActionExecutionRequest(
    actionId = ActionId(actionId),
    taskId = ActionTaskId("clipboard-task"),
    context = context,
    source = ActionSource.CONTEXT_MENU,
  )

  private fun handler(
    provider: EditorTextClipboardActionProvider,
    id: String,
  ) = provider.actions().single { it.definition.id.value == id }

  private fun context(
    revision: Long = 1L,
    editorSessionId: String? = "editor-session-1",
  ) = ActionContext(
    id = ActionContextId("editor-session-1"),
    revision = ActionRevision(revision),
    editorSessionId = editorSessionId,
  )

  private class FakeGateway(
    var snapshot: EditorTextClipboardSnapshot = EditorTextClipboardSnapshot(
      editorAvailable = true,
      editable = true,
      canCopy = true,
      canCut = true,
      canPaste = true,
    ),
  ) : EditorTextClipboardGateway {
    val inspections = mutableListOf<ActionContext>()
    val executions = mutableListOf<Pair<EditorTextClipboardOperation, ActionContext>>()
    var cancellationOnExecute = false

    override suspend fun inspect(context: ActionContext): EditorTextClipboardSnapshot {
      inspections += context
      return snapshot
    }

    override suspend fun execute(
      operation: EditorTextClipboardOperation,
      context: ActionContext,
    ): ActionResult {
      if (cancellationOnExecute) throw CancellationException("cancelled by test")
      executions += operation to context
      return ActionResult.Success()
    }
  }
}
