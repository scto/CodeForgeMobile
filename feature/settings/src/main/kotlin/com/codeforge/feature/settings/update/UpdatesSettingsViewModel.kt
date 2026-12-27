// Modul: :feature:settings
package com.codeforge.feature.settings.update

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.common.io.CatalogInterval
import com.codeforge.core.common.io.CatalogStore
import com.codeforge.core.common.io.CatalogSync
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.datastore.proto.UpdatesConfig
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.terminal_engine.PackagesCatalog
import com.codeforge.libs.terminal_engine.SdkManagerCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

/** Welche Liste bzw. Prüfung ein Intervall betrifft. */
enum class UpdateTarget { STORE, SDK, PACKAGES, APP }

/** Zustand der Einstellungsseite „Updates und Kataloge“. */
@Immutable
data class UpdatesSettingsState(
    val intervals: Map<UpdateTarget, CatalogInterval> = UpdateTarget.entries.associateWith { CatalogInterval.DAILY },
    val lastChecked: Map<UpdateTarget, String?> = emptyMap(),
    val skippedVersion: Int = 0,
    val includePrereleases: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
)

/** Intervalle für Store, SDK-Manager, Pakete und App-Updates; „Jetzt prüfen“/„Kataloge jetzt aktualisieren“. */
@HiltViewModel
class UpdatesSettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val catalogs: CatalogStore,
    private val sync: CatalogSync,
    private val updates: AppUpdateRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(UpdatesSettingsState())

    /** UI-Zustand. */
    val state: StateFlow<UpdatesSettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settings.appSettings.collect { s ->
                val u = s.updates
                _state.update {
                    it.copy(
                        intervals = mapOf(
                            UpdateTarget.STORE to CatalogInterval.fromCode(u.storeInterval),
                            UpdateTarget.SDK to CatalogInterval.fromCode(u.sdkInterval),
                            UpdateTarget.PACKAGES to CatalogInterval.fromCode(u.packagesInterval),
                            UpdateTarget.APP to CatalogInterval.fromCode(u.appInterval),
                        ),
                        skippedVersion = u.skippedVersionCode,
                        includePrereleases = u.includePrereleases,
                        lastChecked = lastChecked(),
                    )
                }
            }
        }
    }

    /** Setzt das Intervall für [target]. */
    fun setInterval(target: UpdateTarget, interval: CatalogInterval) {
        viewModelScope.launch {
            settings.updateUpdates { it.toBuilder().apply { set(target, interval.code) }.build() }
        }
    }

    /** Store-, SDK- und Paketliste sofort abgleichen. */
    fun refreshCatalogs() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            sync.sync(CatalogStore.SDK_MANAGER, SdkManagerCatalog.URL, CatalogInterval.MANUAL, force = true, validate = SdkManagerCatalog::isValid)
            sync.sync(CatalogStore.PACKAGES, PackagesCatalog.URL, CatalogInterval.MANUAL, force = true, validate = PackagesCatalog::isValid)
            // Store: beim nächsten Öffnen online abgleichen (eigener ETag in store.json.etag)
            catalogs.markStale(CatalogStore.STORE)
            _state.update { it.copy(busy = false, message = Res.string(R.string.updates_refreshed), lastChecked = lastChecked()) }
        }
    }

    /** Sofort nach einer neuen App-Version suchen. */
    fun checkApp() {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val text = when (updates.check(force = true)) {
                AppUpdateCheck.AVAILABLE -> Res.string(R.string.updates_result_available, updates.available.value?.versionName.orEmpty())
                AppUpdateCheck.UP_TO_DATE -> Res.string(R.string.updates_result_current)
                AppUpdateCheck.DEBUG_BUILD -> Res.string(R.string.updates_result_debug)
                AppUpdateCheck.SKIPPED, AppUpdateCheck.FAILED -> Res.string(R.string.updates_result_failed)
            }
            _state.update { it.copy(busy = false, message = text, lastChecked = lastChecked()) }
        }
    }

    /** Vorabversionen (Beta) als App-Update anbieten; danach sofort neu prüfen. */
    fun setIncludePrereleases(enabled: Boolean) {
        viewModelScope.launch {
            settings.updateUpdates { it.toBuilder().setIncludePrereleases(enabled).build() }
            checkApp()
        }
    }

    /** Übersprungene Version vergessen. */
    fun resetSkipped() {
        viewModelScope.launch { settings.updateUpdates { it.toBuilder().setSkippedVersionCode(0).build() } }
    }

    /** Meldung angezeigt. */
    fun messageShown() = _state.update { it.copy(message = null) }

    private fun lastChecked(): Map<UpdateTarget, String?> = mapOf(
        UpdateTarget.STORE to CatalogStore.STORE,
        UpdateTarget.SDK to CatalogStore.SDK_MANAGER,
        UpdateTarget.PACKAGES to CatalogStore.PACKAGES,
        UpdateTarget.APP to CatalogStore.APP_UPDATE,
    ).mapValues { (_, name) -> catalogs.lastChecked(name)?.let { DateFormat.getDateTimeInstance().format(Date(it)) } }

    private fun UpdatesConfig.Builder.set(target: UpdateTarget, code: Int) {
        when (target) {
            UpdateTarget.STORE -> storeInterval = code
            UpdateTarget.SDK -> sdkInterval = code
            UpdateTarget.PACKAGES -> packagesInterval = code
            UpdateTarget.APP -> appInterval = code
        }
    }
}
