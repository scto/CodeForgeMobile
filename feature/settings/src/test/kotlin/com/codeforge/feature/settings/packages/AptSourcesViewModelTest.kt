package com.codeforge.feature.settings.packages

import com.codeforge.core.domain.model.AptPackage
import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSourceError
import com.codeforge.core.domain.model.AptSources
import com.codeforge.core.domain.model.PackageEvent
import com.codeforge.core.domain.repository.AptSourceRepository
import com.codeforge.core.domain.repository.PackageRepository
import com.codeforge.core.testing.TestRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AptSourcesViewModelTest {

    private class FakeSources : AptSourceRepository {
        val files = linkedMapOf(AptSources.MAIN_ID to AptSources.main)
        override val isEditable = true
        override suspend fun list() = Result.success(files.values.toList())
        override suspend fun save(source: AptSource, previousId: String?): Result<Unit> {
            if (previousId != null && previousId != source.id) files.remove(previousId)
            files[source.id] = source
            return Result.success(Unit)
        }
        override suspend fun delete(id: String): Result<Unit> {
            files.remove(id)
            return Result.success(Unit)
        }
    }

    private class FakePackages : PackageRepository {
        var refreshed = 0
        override suspend fun listPackages() = Result.success(emptyList<AptPackage>())
        override fun install(name: String): Flow<PackageEvent> = emptyFlow()
        override fun remove(name: String): Flow<PackageEvent> = emptyFlow()
        override fun refreshIndex(): Flow<PackageEvent> {
            refreshed++
            return flowOf(PackageEvent.Progress(50, "x"), PackageEvent.Success(""))
        }
        override fun upgradeAll(): Flow<PackageEvent> = emptyFlow()
    }

    private val sources = FakeSources()
    private val packages = FakePackages()

    @Before fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        TestRes.install()
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `full source lifecycle`() = runTest {
        val vm = AptSourcesViewModel(sources, packages)
        advanceUntilIdle()
        assertEquals(listOf("main"), vm.uiState.value.sources.map { it.id })
        assertEquals(2, vm.uiState.value.availablePresets.size)

        vm.onEvent(AptSourcesEvent.AddPreset(AptSources.presets[0]))
        advanceUntilIdle()
        assertEquals(listOf("main", "codeforge-extras"), vm.uiState.value.sources.map { it.id })
        assertEquals(1, vm.uiState.value.availablePresets.size)
        assertTrue(vm.uiState.value.dirty)

        vm.onEvent(AptSourcesEvent.Toggle("codeforge-extras", false))
        advanceUntilIdle()
        assertFalse(sources.files.getValue("codeforge-extras").enabled)

        vm.onEvent(AptSourcesEvent.Edit("codeforge-extras"))
        val draft = vm.uiState.value.draft!!
        vm.onEvent(AptSourcesEvent.DraftChanged(draft.copy(name = "Meine Extras")))
        vm.onEvent(AptSourcesEvent.SaveDraft)
        advanceUntilIdle()
        assertNull(vm.uiState.value.draft)
        assertEquals("Meine Extras", sources.files.getValue("codeforge-extras").name) // Kennung bleibt

        vm.onEvent(AptSourcesEvent.DeleteRequested("codeforge-extras"))
        vm.onEvent(AptSourcesEvent.DeleteConfirmed)
        advanceUntilIdle()
        assertEquals(listOf("main"), sources.files.keys.toList())

        vm.onEvent(AptSourcesEvent.RefreshIndex)
        advanceUntilIdle()
        assertEquals(1, packages.refreshed)
        assertFalse(vm.uiState.value.dirty)
        assertNull(vm.uiState.value.refreshing)
    }

    @Test
    fun `new source is validated`() = runTest {
        val vm = AptSourcesViewModel(sources, packages)
        advanceUntilIdle()
        vm.onEvent(AptSourcesEvent.Add())
        val empty = vm.uiState.value.draft!!
        vm.onEvent(AptSourcesEvent.DraftChanged(empty.copy(name = "Eigenes Repo", url = "ftp://x")))
        vm.onEvent(AptSourcesEvent.SaveDraft)
        assertEquals(AptSourceError.URL_INVALID, vm.uiState.value.draft!!.error)

        vm.onEvent(
            AptSourcesEvent.DraftChanged(
                vm.uiState.value.draft!!.copy(url = "https://e.org/apt/", flat = false, suite = "stable", components = "main, extras"),
            ),
        )
        vm.onEvent(AptSourcesEvent.SaveDraft)
        advanceUntilIdle()
        val saved = sources.files.getValue("eigenes-repo")
        assertEquals("https://e.org/apt", saved.url)
        assertEquals(listOf("main", "extras"), saved.components)
        assertEquals("deb https://e.org/apt stable main extras", AptSources.debLine(saved))
    }
}
