// Modul: :core:navigation
package com.codeforge.core.navigation

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Anforderung zum Starten eines Tests (oder einer Test-Suite) aus dem Editor oder anderen Modulen.
 */
data class TestRunRequest(
    val moduleGradlePath: String? = null,
    val testFilter: String? = null,
    /** Fertiger Gradle-Aufruf (z. B. Screenshot-Tests); ersetzt Modul und Filter. */
    val gradleCommand: String? = null
)

/** Ausgang eines angeforderten Laufs; [messages] sind Fehlermeldungen (Testfehler, Fehlerzeilen der Ausgabe). */
data class TestRunOutcome(
    val gradleCommand: String?,
    val status: Status,
    val messages: List<String> = emptyList()
) {
    /** Ausgang eines Laufs. */
    enum class Status {
        /** Nicht gestartet – es läuft schon ein Build oder Test. */
        REJECTED,
        SUCCEEDED,
        FAILED
    }
}

/** Wünsche, Tests zu starten. */
interface TestRunRequestBridge {
    /** Anforderungen zum Testlauf. */
    val runRequests: SharedFlow<TestRunRequest>
    /** Ausgänge der angeforderten Läufe (für Anfragende, die auf das Ergebnis warten). */
    val outcomes: SharedFlow<TestRunOutcome> get() = NoOutcomes.flow
    /** Fordert einen Testlauf an (Modul und Filter optional). */
    suspend fun requestRunTest(moduleGradlePath: String? = null, testFilter: String? = null, gradleCommand: String? = null)
    /** Meldet den Ausgang eines Laufs (vom Build-Panel). */
    fun reportOutcome(outcome: TestRunOutcome) = Unit
}

private object NoOutcomes {
    val flow: SharedFlow<TestRunOutcome> = MutableSharedFlow<TestRunOutcome>().asSharedFlow()
}

/** Standardimplementierung. */
@Singleton
class TestRunRequestBridgeImpl @Inject constructor() : TestRunRequestBridge {
    private val _runRequests = MutableSharedFlow<TestRunRequest>(extraBufferCapacity = 4)
    override val runRequests: SharedFlow<TestRunRequest> = _runRequests.asSharedFlow()
    private val _outcomes = MutableSharedFlow<TestRunOutcome>(extraBufferCapacity = 8)
    override val outcomes: SharedFlow<TestRunOutcome> = _outcomes.asSharedFlow()

    override suspend fun requestRunTest(moduleGradlePath: String?, testFilter: String?, gradleCommand: String?) {
        _runRequests.emit(TestRunRequest(moduleGradlePath, testFilter, gradleCommand))
    }

    override fun reportOutcome(outcome: TestRunOutcome) {
        _outcomes.tryEmit(outcome)
    }
}
