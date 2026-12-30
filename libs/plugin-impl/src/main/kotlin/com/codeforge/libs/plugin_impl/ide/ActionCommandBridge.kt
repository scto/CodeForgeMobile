// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.registry.Disposable
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeCommandInfo
import com.codeforge.core.domain.extension.ide.IdeCommandRegistry
import com.codeforge.core.domain.extension.ide.IdeEditorSnapshot
import com.codeforge.libs.actions.context.ActionContext
import com.codeforge.libs.actions.context.ActionValue
import com.codeforge.libs.actions.execution.ActionDispatchResult
import com.codeforge.libs.actions.execution.ActionExecutionRequest
import com.codeforge.libs.actions.execution.ActionParameters
import com.codeforge.libs.actions.execution.ActionSource
import com.codeforge.libs.actions.model.ActionContextId
import com.codeforge.libs.actions.model.ActionId
import com.codeforge.libs.actions.model.ActionParameterSchema
import com.codeforge.libs.actions.model.ActionParameterType
import com.codeforge.libs.actions.model.ActionRevision
import com.codeforge.libs.actions.model.ActionTaskId
import com.codeforge.libs.actions.registry.RegistrySnapshot
import com.codeforge.libs.actions.result.ActionResult
import com.codeforge.libs.actions.runtime.ActionRuntime
import com.codeforge.libs.actions.task.ActionTaskOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Spiegelt die Aktionen des [ActionRuntime] (Aktions-System aus `:libs:actions-core`) in das Befehlsverzeichnis der
 * IDE: Jede Aktion mit `supportsCommandPalette` erscheint als Befehl `action.<id>` in Befehlspalette, Menüs,
 * Tastenkürzeln und für Plugins/Agent. Ausführung über den Dispatcher des Runtime (Richtlinien, Timeout, Tasks).
 *
 * @param runtime Quelle der Aktionen und ihr Dispatcher
 * @param commands Befehlsverzeichnis, in das gespiegelt wird
 * @param editor liefert den aktuellen Editor-Zustand für den [ActionContext] (Datei, Auswahl)
 */
class ActionCommandBridge(
    private val runtime: ActionRuntime,
    private val commands: IdeCommandRegistry,
    private val editor: () -> IdeEditorSnapshot = { IdeEditorSnapshot() },
) : AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val owner = ActionTaskOwner(OWNER_ID, parentJob = scope.coroutineContext[Job])
    private val revision = AtomicLong()
    private val registered = HashMap<ActionId, Disposable>()

    /** Beginnt mit dem Spiegeln; neue und entfernte Aktionen werden laufend übernommen. */
    fun start() {
        scope.launch { runtime.actionSnapshots.collect(::sync) }
    }

    @Synchronized
    private fun sync(snapshot: RegistrySnapshot) {
        val wanted = snapshot.actions.map { it.definition }.filter { it.supportsCommandPalette }.associateBy { it.id }
        (registered.keys - wanted.keys).forEach { registered.remove(it)?.dispose() }
        wanted.forEach { (id, def) ->
            registered.remove(id)?.dispose()
            val argDocs = def.parameterSchema?.fields.orEmpty().associate { it.key to it.type.name.lowercase() }
            val info = IdeCommandInfo(id = commandId(id), title = def.title, category = CATEGORY, args = argDocs)
            registered[id] = commands.register(info, IdeCommandHandler { args -> run(id, parameters(def.parameterSchema, args)) })
        }
    }

    private suspend fun run(id: ActionId, parameters: ActionParameters): String? {
        val request = ActionExecutionRequest(
            actionId = id,
            taskId = ActionTaskId(UUID.randomUUID().toString()),
            context = context(editor()),
            parameters = parameters,
            source = ActionSource.COMMAND_PALETTE,
        )
        val task = when (val r = runtime.dispatcher.dispatch(request, owner)) {
            is ActionDispatchResult.Started -> r.task
            is ActionDispatchResult.Joined -> r.task
            is ActionDispatchResult.Replaced -> r.task
            is ActionDispatchResult.Dropped -> r.activeTask
            is ActionDispatchResult.Rejected -> error(r.reason)
        }
        return describe(task.await())
    }

    private fun context(snapshot: IdeEditorSnapshot): ActionContext = ActionContext(
        id = ActionContextId(CONTEXT_ID),
        revision = ActionRevision.of(revision.incrementAndGet()),
        currentFileUri = snapshot.path?.let { File(it).toURI() },
    )

    override fun close() {
        synchronized(this) {
            registered.values.forEach(Disposable::dispose)
            registered.clear()
        }
        owner.close()
    }

    /** Hilfsfunktionen ohne Zustand. */
    companion object {
        /** Präfix der gespiegelten Befehle. */
        const val PREFIX = "action."
        private const val CATEGORY = "Aktionen"
        private const val OWNER_ID = "cfm.commands"
        private const val CONTEXT_ID = "cfm.workspace"

        /** Befehls-ID einer Aktion. */
        fun commandId(id: ActionId): String = PREFIX + id.value

        /**
         * Wandelt Befehls-Argumente (Text) in typisierte Parameter nach [schema]; ohne Schema keine Parameter.
         * Unbekannte Schlüssel entfallen, außer das Schema erlaubt sie (dann als Text).
         */
        fun parameters(schema: ActionParameterSchema?, args: Map<String, String>): ActionParameters {
            if (schema == null) return ActionParameters.Empty
            val fields = schema.fields.associateBy { it.key }
            val values = args.mapNotNull { (key, raw) ->
                val field = fields[key]
                when {
                    field != null -> typed(field.type, raw)?.let { key to it }
                    schema.allowUnknownParameters -> key to ActionValue.Text(raw)
                    else -> null
                }
            }.toMap()
            return ActionParameters(values, schema.id, schema.version)
        }

        private fun typed(type: ActionParameterType, raw: String): ActionValue? = when (type) {
            ActionParameterType.TEXT -> ActionValue.Text(raw)
            ActionParameterType.BOOLEAN -> raw.toBooleanStrictOrNull()?.let(ActionValue::Flag)
            ActionParameterType.INTEGER -> raw.trim().toLongOrNull()?.let(ActionValue::Integer)
            ActionParameterType.DECIMAL -> raw.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.let(ActionValue::Decimal)
            ActionParameterType.TEXT_LIST -> ActionValue.Text(raw)
        }

        /** Ergebnis als Text für den Aufrufer (Palette zeigt es als Meldung); Fehler werfen. */
        fun describe(result: ActionResult): String? = when (result) {
            is ActionResult.Success -> (result.output as? ActionValue.Text)?.value
            is ActionResult.Message -> result.message.text
            is ActionResult.Failure -> throw IllegalStateException(result.failure.message, result.failure.cause)
            else -> null
        }
    }
}
