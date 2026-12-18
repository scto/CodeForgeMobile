// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfigFileKind
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.SuiteConfigEntries
import com.codeforge.core.domain.config.SuiteConfigSource
import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.SettingsLayoutType
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.libs.plugin_impl.PluginHooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Hält settings.json, lsp.json und die workspace.json des geöffneten Projekts im Einklang mit den installierten
 * Sprach-Suites: Wird eine Suite installiert (oder ein Projekt geöffnet), bekommen die Dateien ihre markierten Einträge
 * (Regeln: [SuiteConfigEntries]); wird sie deinstalliert, verschwinden die Blöcke wieder. Ungültige Dateien bleiben
 * unberührt.
 */
@Singleton
class SuiteConfigSync @Inject constructor(
    private val config: IdeConfigRepository,
    private val hooks: PluginHooks,
    private val contributions: Provider<ContributionRepository>,
    private val plugins: Provider<PluginRepository>,
) {
    private val lock = Mutex()

    // Beim Start melden Plugins und Beiträge kurz „leer“: dann nichts entfernen, erst nach einem echten Stand.
    @Volatile private var seenPlugins = false

    /** Beobachtet Plugins und Projekt in [scope] und gleicht die Dateien bei jeder Änderung ab. */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            val projectRoot = flow {
                while (true) {
                    emit(hooks.activeProjectRoot)
                    delay(PROJECT_POLL_MS)
                }
            }.distinctUntilChanged()
            val installed = plugins.get().installedPlugins.map { list -> list.map { it.id }.toSet() }
            combine(contributions.get().allContributions, installed, projectRoot) { active, ids, root ->
                Triple(sources(active), ids, root)
            }
                .distinctUntilChanged()
                .debounce(DEBOUNCE_MS)
                .collect { (sources, ids, root) ->
                    if (ids.isNotEmpty()) seenPlugins = true
                    if (seenPlugins) runCatching { syncAll(sources, ids, root) }
                }
        }
    }

    /** Gleicht alle drei Dateien sofort ab (z. B. nach einer Installation). */
    suspend fun syncAll(sources: List<SuiteConfigSource>, installed: Set<String>, projectRoot: String?) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                syncFile(config.ensureFile(config.settingsFile), IdeConfigFileKind.SETTINGS, sources, installed)
                syncFile(config.ensureFile(config.lspFile), IdeConfigFileKind.LSP, sources, installed)
                if (projectRoot != null) {
                    config.workspaceFile()?.let { syncFile(config.ensureFile(it), IdeConfigFileKind.WORKSPACE, sources, installed) }
                }
            }
            config.reload()
        }

    private fun syncFile(path: String, kind: IdeConfigFileKind, sources: List<SuiteConfigSource>, installed: Set<String>) {
        val file = File(path)
        val text = file.takeIf { it.isFile }?.readText() ?: return
        val synced = SuiteConfigEntries.sync(text, kind, sources, installed) ?: return
        if (synced != text) file.writeText(synced)
    }

    /** Suites unter den aktiven Beiträgen, mit ihren Einstellungen und Sprachservern. */
    internal fun sources(active: ActiveContributions): List<SuiteConfigSource> =
        active.settingsLayouts.filter { it.item.type == SettingsLayoutType.LANGUAGE_SUITE }.map { layout ->
            val id = layout.pluginId
            SuiteConfigSource(
                pluginId = id,
                name = active.settings.firstOrNull { it.pluginId == id }?.item?.title ?: id,
                settings = active.settings.firstOrNull { it.pluginId == id }?.item?.items.orEmpty(),
                lspServers = active.lspServers.filter { it.pluginId == id }.map { it.item },
            )
        }

    private companion object {
        const val PROJECT_POLL_MS = 2_000L
        const val DEBOUNCE_MS = 500L
    }
}
