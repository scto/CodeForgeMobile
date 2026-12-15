// Modul: :feature:plugins
package com.codeforge.feature.plugins

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.extension.ToolRunEvent
import com.codeforge.core.domain.runtime.IdeActivityRegistry.trackedAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Laufende Installation der Voraussetzungen eines Plugins; [lastLine] ist die jüngste Ausgabezeile. */
@Immutable
data class RequirementInstall(val pluginId: String, val lastLine: String = "", val percent: Int? = null)

/** Ergebnis einer Installation; [tail] sind die letzten Ausgabezeilen (für Fehlermeldungen). */
@Immutable
data class RequirementInstallOutcome(val pluginId: String, val exitCode: Int, val tail: List<String>) {
    /** Ob alles installiert wurde. */
    val success: Boolean get() = exitCode == 0
}

/**
 * Installiert die fehlenden Voraussetzungen (`contributes.requires`) eines Plugins im App-Bereich: Die Installation
 * läuft weiter, wenn der Bildschirm verlassen wird, hält den Vordergrunddienst ([trackedAs]) und erscheint in der
 * Fortschrittsleiste. Je Plugin läuft höchstens eine Installation.
 */
@Singleton
class RequirementInstallCoordinator internal constructor(
    private val runner: PluginToolRunner,
    private val scope: CoroutineScope
) {
    private val installLock = Mutex()
    private val _active = MutableStateFlow<Map<String, RequirementInstall>>(emptyMap())
    /** Laufende Installationen je Plugin-ID. */
    val active: StateFlow<Map<String, RequirementInstall>> = _active.asStateFlow()

    private val _outcomes = MutableSharedFlow<RequirementInstallOutcome>(extraBufferCapacity = 8)
    /** Abgeschlossene Installationen. */
    val outcomes: SharedFlow<RequirementInstallOutcome> = _outcomes.asSharedFlow()

    @Inject
    constructor(runner: PluginToolRunner) : this(runner, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    /** Startet die Installation für [pluginId] mit dem Titel [title]; ohne fehlende Voraussetzungen sofort erfolgreich. */
    fun install(pluginId: String, title: String) {
        if (pluginId in _active.value) return
        scope.launch { installNow(pluginId, title) }
    }

    /**
     * Nach der Installation von Plugins: deren fehlende Programme nacheinander installieren (Paketverwaltung verträgt
     * keine parallelen Läufe). [plugins] = Plugin-ID → Titel; Plugins ohne Voraussetzungen werden übersprungen.
     */
    fun installAll(plugins: List<Pair<String, String>>) {
        scope.launch {
            // Läuft für ein Plugin schon eine Installation (z. B. Store: Formatierer, während der Nutzer im
            // Auswahldialog den Sprachserver bestätigt), nicht überspringen: Die Sperre reiht den Lauf dahinter ein,
            // und [run] bestimmt die dann noch fehlenden Programme neu.
            plugins.distinctBy { it.first }.forEach { (id, title) ->
                if (runner.missingRequirements(id).isNotEmpty()) installNow(id, title)
            }
        }
    }

    // Paketverwaltung (apt/dpkg) verträgt keine parallelen Läufe: alle Installationen – aus Store-Installationen,
    // Auto-Installation und der Schaltfläche – laufen über diese eine Sperre nacheinander.
    private suspend fun installNow(pluginId: String, title: String) = installLock.withLock { installLocked(pluginId, title) }

    private suspend fun installLocked(pluginId: String, title: String) {
        if (pluginId in _active.value) return
        _active.update { it + (pluginId to RequirementInstall(pluginId)) }
        // Fortschritt und Ausgabefenster übernimmt PluginToolRunner.install selbst.
        val tail = ArrayDeque<String>()
        var exitCode = -1
        try {
            exitCode = runCatching { run(pluginId, title, tail) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrElse {
                    val message = it.message ?: it.javaClass.simpleName
                    tail.addLast(message)
                    -1
                }
        } finally {
            _active.update { it - pluginId }
        }
        _outcomes.emit(RequirementInstallOutcome(pluginId, exitCode, tail.toList()))
    }

    private suspend fun run(pluginId: String, title: String, tail: ArrayDeque<String>): Int {
        val missing = runner.missingRequirements(pluginId)
        if (missing.isEmpty()) return 0
        var exitCode = 0
        runner.install(missing, ownerId = pluginId).trackedAs(title).collect { event ->
            when (event) {
                is ToolRunEvent.Line -> onLine(pluginId, event.text, tail)
                is ToolRunEvent.Finished -> exitCode = event.exitCode
            }
        }
        return exitCode
    }

    private fun onLine(pluginId: String, line: String, tail: ArrayDeque<String>) {
        if (line.isBlank()) return
        tail.addLast(line)
        if (tail.size > TAIL_LINES) tail.removeFirst()
        val percent = PERCENT.matchEntire(line.trim())?.groupValues?.get(1)?.toIntOrNull()
        _active.update { map ->
            map[pluginId]?.let { map + (pluginId to it.copy(lastLine = line, percent = percent ?: it.percent)) } ?: map
        }
    }

    private companion object {
        const val TAIL_LINES = 8
        val PERCENT = Regex("(\\d{1,3}) %")
    }
}
