/**
 * Modul: :feature:sdkmanager
 * @author Thomas Schmid
 */
package com.codeforge.feature.sdkmanager

import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import javax.inject.Inject
import javax.inject.Singleton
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

/**
 * Führt die Installationskette des SDK-Managers aus – unabhängig vom Bildschirm: die Kette läuft weiter, wenn der
 * Nutzer den SDK-Manager verlässt, und ist beim Zurückkehren noch da. Schritte nacheinander (erst Entfernen, dann
 * Installieren); beim ersten Fehler hält sie an, ein erneutes „Los geht's“ macht mit den offenen Schritten weiter.
 */
@Singleton
class SdkQueueRunner @Inject constructor(
    private val sdkRepository: SdkRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _state = MutableStateFlow(SdkQueueState())

    /** Aktuelle Kette. */
    val state: StateFlow<SdkQueueState> = _state.asStateFlow()

    private val _finished = MutableSharedFlow<SdkQueueResult>(extraBufferCapacity = 1)

    /** Ende eines Durchlaufs (Liste neu laden, Meldung zeigen). */
    val finished: SharedFlow<SdkQueueResult> = _finished.asSharedFlow()

    /** Merkt [item] zum Installieren bzw. Entfernen vor (gleiche Aktion erneut = Vormerkung aufheben). */
    fun toggle(item: ToolItem, action: SdkStepAction) = edit { SdkQueuePlanner.toggle(it, item, action) }

    /** Entfernt den Schritt zu [id]. */
    fun remove(id: String) = edit { steps -> steps.filterNot { it.id == id } }

    /** Nimmt den zuletzt vorgemerkten, noch offenen Schritt zurück. */
    fun undo() = edit { steps ->
        val last = steps.lastOrNull { it.status != SdkStepStatus.DONE } ?: return@edit steps
        steps - last
    }

    /** Leert die Kette (neu beginnen). */
    fun reset() = edit { emptyList() }

    /** Ersetzt die Kette (z. B. „Android-Version wechseln“). */
    fun replace(steps: List<SdkQueueStep>) = edit { steps }

    /** Startet die Kette („Los geht's“). */
    fun start() {
        val order = SdkQueuePlanner.executionOrder(_state.value.steps)
        if (_state.value.running || order.isEmpty()) return
        _state.update { it.copy(running = true) }
        scope.launch {
            var failed = 0
            for (step in order) {
                mark(step.id) { it.copy(status = SdkStepStatus.RUNNING, percent = null, message = null) }
                val error = execute(step)
                mark(step.id) {
                    it.copy(status = if (error == null) SdkStepStatus.DONE else SdkStepStatus.FAILED, percent = null, message = error)
                }
                if (error != null) {
                    failed++
                    break
                }
            }
            _state.update { it.copy(running = false) }
            _finished.tryEmit(SdkQueueResult(done = _state.value.done, failed = failed))
        }
    }

    // Liefert die Fehlermeldung oder null bei Erfolg.
    private suspend fun execute(step: SdkQueueStep): String? = when (step.action) {
        SdkStepAction.UNINSTALL -> sdkRepository.uninstallSdkTool(step.id).exceptionOrNull()?.let { it.message ?: it.toString() }
        SdkStepAction.INSTALL -> install(step.id)
    }

    private suspend fun install(id: String): String? {
        var result: String? = Res.string(R.string.sdkmanager_queue_incomplete)
        sdkRepository.installSdkTool(id).collect { event ->
            when (event) {
                is SdkInstallEvent.Progress -> mark(id) { it.copy(percent = event.percent) }
                is SdkInstallEvent.Success -> result = null
                is SdkInstallEvent.Error -> result = event.exception.message ?: event.exception.toString()
            }
        }
        return result
    }

    private fun mark(id: String, transform: (SdkQueueStep) -> SdkQueueStep) =
        _state.update { s -> s.copy(steps = s.steps.map { if (it.id == id) transform(it) else it }) }

    // Änderungen nur, solange die Kette nicht läuft.
    private fun edit(transform: (List<SdkQueueStep>) -> List<SdkQueueStep>) =
        _state.update { s -> if (s.running) s else s.copy(steps = transform(s.steps)) }
}
