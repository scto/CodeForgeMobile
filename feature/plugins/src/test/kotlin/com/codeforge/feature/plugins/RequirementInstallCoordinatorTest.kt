package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.extension.RequirementContribution
import com.codeforge.core.domain.extension.RequirementManager
import com.codeforge.core.domain.extension.ToolRunEvent
import java.util.Collections
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class RequirementInstallCoordinatorTest {

    private class FakeRunner : PluginToolRunner {
        val missing: MutableList<RequirementContribution> = Collections.synchronizedList(mutableListOf())
        val installed: MutableList<List<String>> = Collections.synchronizedList(mutableListOf())
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()

        override suspend fun missingRequirements(pluginId: String) = missing.toList()

        override fun install(requirements: List<RequirementContribution>, ownerId: String?): Flow<ToolRunEvent> = flow {
            if (installed.isEmpty()) {
                firstStarted.complete(Unit)
                releaseFirst.await()
            }
            installed += requirements.map { it.name }
            missing.removeAll(requirements)
            emit(ToolRunEvent.Finished(0))
        }

        override fun run(pluginId: String, toolId: String, projectDir: String, input: String): Flow<ToolRunEvent> = emptyFlow()
    }

    private fun req(name: String) = RequirementContribution(RequirementManager.PKG, name)

    // Store installiert den Formatierer, währenddessen bestätigt der Nutzer den Sprachserver: der zweite Lauf darf
    // nicht wegfallen, sondern folgt nach dem ersten.
    @Test
    fun queuedWhileRunning() = runBlocking {
        val runner = FakeRunner()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val coordinator = RequirementInstallCoordinator(runner, scope)
        runner.missing += req("ktfmt")
        coordinator.installAll(listOf("kotlin" to "Kotlin"))
        withTimeout(TIMEOUT) { runner.firstStarted.await() }

        runner.missing += req("kmp-lsp")
        coordinator.installAll(listOf("kotlin" to "Kotlin"))
        runner.releaseFirst.complete(Unit)

        withTimeout(TIMEOUT) { coordinator.outcomes.first() }
        withTimeout(TIMEOUT) { while (runner.installed.size < 2) kotlinx.coroutines.delay(10) }
        assertEquals(listOf(listOf("ktfmt"), listOf("kmp-lsp")), runner.installed.toList())
        scope.cancel()
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
