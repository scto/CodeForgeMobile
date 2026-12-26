// Modul: :feature:settings
package com.codeforge.feature.settings.store

import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.StorePluginSetup
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.feature.plugins.RequirementInstallCoordinator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Store-Installation ohne Oberfläche: Katalog (Zwischenspeicher, sonst online) → [StoreInstaller] (SHA-256, Bundles)
 * → fehlende Voraussetzungen über [RequirementInstallCoordinator] (gemeinsame Sperre mit Store und Auto-Installation).
 * Fortschritt: 0–45 % Plugin, 45–100 % Programme.
 */
@Singleton
class StorePluginSetupImpl @Inject constructor(
    private val repository: StoreRepository,
    private val installer: StoreInstaller,
    private val plugins: PluginRepository,
    private val contributions: ContributionRepository,
    private val requirements: RequirementInstallCoordinator,
) : StorePluginSetup {

    override suspend fun installedPluginIds(): Set<String> = plugins.installedPlugins.first().map { it.id }.toSet()

    override fun install(pluginId: String): Flow<SdkInstallEvent> = channelFlow {
        send(SdkInstallEvent.Progress(1, "Store-Katalog …"))
        val catalog = loadCatalog()
        val item = catalog?.items?.firstOrNull { it.id == pluginId }
        if (item == null) {
            send(SdkInstallEvent.Error(IllegalStateException("Plugin $pluginId nicht im Store-Katalog")))
            return@channelFlow
        }
        val installed = installedPluginIds()
        if (pluginId !in installed) {
            val result = installer.install(
                item,
                onDownloadProgress = { p -> trySend(SdkInstallEvent.Progress((p * DOWNLOAD_SHARE).toInt(), "Download ${item.name}")) },
                onInstallProgress = { pct -> trySend(SdkInstallEvent.Progress(DOWNLOAD_SHARE + pct * INSTALL_SHARE / FULL, "Installiere ${item.name}")) },
                catalog = catalog.items,
                installedIds = installed,
            )
            if (result !is StoreInstallResult.Installed) {
                send(SdkInstallEvent.Error(IllegalStateException(failureText(result))))
                return@channelFlow
            }
        }
        send(SdkInstallEvent.Progress(PLUGIN_DONE, "Sprachserver und Werkzeuge …"))
        // Die Beiträge des neuen Plugins kommen asynchron an; vorher wären keine Voraussetzungen bekannt.
        withTimeoutOrNull(CONTRIBUTIONS_TIMEOUT_MS) {
            contributions.contributions.first { c -> c.requires.any { it.pluginId == pluginId } || c.lspServers.any { it.pluginId == pluginId } }
        }
        val exitCode = installRequirements(pluginId, item.name) { line, percent ->
            trySend(SdkInstallEvent.Progress(PLUGIN_DONE + (percent ?: 0) * (FULL - PLUGIN_DONE) / FULL, line))
        }
        if (exitCode == 0) {
            send(SdkInstallEvent.Success(pluginId))
        } else {
            send(SdkInstallEvent.Error(IllegalStateException("Programme für ${item.name} nicht installiert (Exit $exitCode)")))
        }
    }

    // Über den Koordinator (eine Sperre für apt/dpkg); läuft schon eine Auto-Installation, wird auf deren Ergebnis gewartet.
    private suspend fun kotlinx.coroutines.channels.ProducerScope<SdkInstallEvent>.installRequirements(
        pluginId: String,
        title: String,
        onLine: (String, Int?) -> Unit,
    ): Int {
        val progress = requirements.active
            .onEach { map -> map[pluginId]?.let { onLine(it.lastLine, it.percent) } }
            .launchIn(this)
        val outcome = async { requirements.outcomes.filter { it.pluginId == pluginId }.first() }
        launch { requirements.install(pluginId, title) }
        val result = outcome.await()
        progress.cancel()
        return result.exitCode
    }

    private suspend fun loadCatalog(): StoreCatalog? {
        val lang = Locale.getDefault().language
        return when (val r = repository.load(lang)) {
            is StoreLoadResult.Online -> r.catalog
            is StoreLoadResult.Cached -> r.catalog
            is StoreLoadResult.Failed -> repository.cached(lang)?.catalog
        }
    }

    private fun failureText(result: StoreInstallResult): String = when (result) {
        is StoreInstallResult.Failed -> result.message
        StoreInstallResult.HashMismatch -> "SHA-256 stimmt nicht"
        is StoreInstallResult.Blocked -> "Von VirusTotal blockiert"
        is StoreInstallResult.Installed -> ""
    }

    private companion object {
        const val FULL = 100
        const val DOWNLOAD_SHARE = 30
        const val INSTALL_SHARE = 15
        const val PLUGIN_DONE = 45
        const val CONTRIBUTIONS_TIMEOUT_MS = 15_000L
    }
}

/** Bindet [StorePluginSetupImpl] an [StorePluginSetup]. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StorePluginSetupModule {
    /** Store-Installation ohne Oberfläche. */
    @Binds
    abstract fun bindStorePluginSetup(impl: StorePluginSetupImpl): StorePluginSetup
}
