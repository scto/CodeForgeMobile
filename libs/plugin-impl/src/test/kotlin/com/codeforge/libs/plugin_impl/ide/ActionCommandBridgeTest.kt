package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.ide.IdeCommandRegistryImpl
import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.context.ActionValue
import com.codeforge.libs.actions.execution.ActionExecutionDispatchers
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.handler.ActionHandler
import com.codeforge.libs.actions.model.ActionDefinition
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionParameterField
import com.codeforge.libs.actions.model.ActionParameterSchema
import com.codeforge.libs.actions.model.ActionParameterType
import com.codeforge.libs.actions.model.ActionProviderId
import com.codeforge.libs.actions.provider.ActionProvider
import com.codeforge.libs.actions.result.ActionResult
import com.codeforge.libs.actions.runtime.ActionRuntime
import com.codeforge.libs.actions.state.ActionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCommandBridgeTest {

    private class EchoProvider : ActionProvider {
        override val id = ActionProviderId("test.echo")
        override fun actions(): Collection<ActionHandler> = listOf(
            object : ActionHandler {
                override val definition = ActionDefinition(
                    id = ActionId("test.echo"),
                    providerId = id,
                    title = "Echo",
                    parameterSchema = ActionParameterSchema(
                        "test.echo.args",
                        1,
                        listOf(ActionParameterField("text", ActionParameterType.TEXT), ActionParameterField("n", ActionParameterType.INTEGER)),
                    ),
                )
                override suspend fun evaluate(context: ActionContext) = ActionState(revision = context.revision)
                override suspend fun execute(request: ActionExecutionRequest): ActionResult {
                    val text = (request.parameters.values["text"] as? ActionValue.Text)?.value.orEmpty()
                    return ActionResult.Success(ActionValue.Text("${request.context.currentFileUri?.path}:$text"))
                }
            },
        )
    }

    @Test
    fun mirrorsActionsAsCommands() = runBlocking {
        val runtime = ActionRuntime(ActionExecutionDispatchers(main = Dispatchers.Unconfined))
        val commands = IdeCommandRegistryImpl()
        val bridge = ActionCommandBridge(runtime, commands) {
            com.codeforge.core.domain.extension.ide.IdeEditorSnapshot(path = "/p/a.kt")
        }
        bridge.start()
        val registration = runtime.registerProvider(EchoProvider())
        withTimeout(5_000) { while (commands.commands.value.none { it.id == "action.test.echo" }) delay(10) }
        assertEquals("/p/a.kt:hi", commands.execute("action.test.echo", mapOf("text" to "hi", "x" to "ignored")).getOrThrow())
        assertEquals(mapOf("text" to "text", "n" to "integer"), commands.commands.value.single().args)
        registration.close()
        withTimeout(5_000) { while (commands.commands.value.any { it.id == "action.test.echo" }) delay(10) }
        assertTrue(commands.commands.value.isEmpty())
        bridge.close()
        runtime.close()
    }

    @Test
    fun convertsArgumentsBySchema() {
        val schema = ActionParameterSchema("s", 1, listOf(ActionParameterField("n", ActionParameterType.INTEGER), ActionParameterField("b", ActionParameterType.BOOLEAN)))
        val p = ActionCommandBridge.parameters(schema, mapOf("n" to "42", "b" to "true", "z" to "x"))
        assertEquals(mapOf("n" to ActionValue.Integer(42), "b" to ActionValue.Flag(true)), p.values)
        assertTrue(ActionCommandBridge.parameters(null, mapOf("a" to "b")).values.isEmpty())
    }
}
