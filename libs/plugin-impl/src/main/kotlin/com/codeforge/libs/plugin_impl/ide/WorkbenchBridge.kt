/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.ide.IdeCommandInfo
import com.codeforge.core.domain.extension.ide.IdeEvent
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.core.domain.extension.registry.Disposable
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.libs.plugin_api.CommandArgs
import com.codeforge.libs.plugin_api.CommandContribution
import com.codeforge.libs.plugin_api.WorkbenchPoints
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Plugin-Basis-Plan, Phase 1: verbindet die Werkbank-Andockstellen (API 9, Entwurf) mit dem Host. Befehle aus
 * [WorkbenchPoints.COMMAND] erscheinen im Befehlsverzeichnis (Palette, Menüs, Agent) und nur dann, wenn ihr
 * `isAvailable` erfüllt ist; Ereignisse des Busses gehen als `WorkbenchEvent` an [WorkbenchPoints.EVENTS].
 */
@Singleton
class WorkbenchBridge @Inject constructor(private val registry: ExtensionRegistry, private val host: IdeHost) {
    private val started = AtomicBoolean(false)
    private val commandHandles = mutableListOf<Disposable>()
    private var scope: CoroutineScope? = null

    /** Startet die Brücke einmalig in [scope]. */
    fun start(scope: CoroutineScope) {
        if (!started.compareAndSet(false, true)) return
        this.scope = scope
        scope.launch { registry.observe(WorkbenchPoints.COMMAND).collect(::syncCommands) }
        host.bus.subscribe("") { event -> dispatch(event) }
    }

    // Alle Werkbank-Befehle neu anmelden (der Bestand ändert sich nur beim Laden oder Entladen von Plugins).
    private fun syncCommands(list: List<Contribution<CommandContribution>>) = synchronized(commandHandles) {
        commandHandles.forEach { it.dispose() }
        commandHandles.clear()
        list.forEach { c ->
            runCatching { host.commands.register(info(c)) { c.value.run(CommandArgs(host.editor.snapshot.value.path)); null } }
                .onSuccess { commandHandles += it }
        }
    }

    private fun info(c: Contribution<CommandContribution>) = IdeCommandInfo(
        id = c.value.id,
        title = c.value.title,
        category = c.value.category.ifBlank { DEFAULT_CATEGORY },
        pluginId = c.pluginId,
        availability = { scene -> runCatching { c.value.isAvailable(WorkbenchContexts.contextOf(scene)) }.getOrDefault(false) },
    )

    // Ereignisse auf einem Hintergrund-Thread verteilen; ein fehlerhafter Empfänger stört die anderen nicht.
    private fun dispatch(event: IdeEvent) {
        val wb = WorkbenchContexts.event(event) ?: return
        val listeners = registry.contributions(WorkbenchPoints.EVENTS)
        if (listeners.isEmpty()) return
        scope?.launch(Dispatchers.Default) { listeners.forEach { l -> runCatching { l.value.onEvent(wb) } } }
    }

    private companion object {
        const val DEFAULT_CATEGORY = "Plugin"
    }
}
