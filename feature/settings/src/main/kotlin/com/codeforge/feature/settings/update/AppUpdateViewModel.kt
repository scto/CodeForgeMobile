// Modul: :feature:settings
package com.codeforge.feature.settings.update

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.common.io.FileDownloader
import com.codeforge.core.common.io.HttpFileDownloader
import com.codeforge.core.common.io.Sha256Utils
import com.codeforge.core.domain.model.ApkInstallStatus
import com.codeforge.core.domain.repository.ApkInstallerRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** Zustand des Update-Dialogs. */
@Immutable
data class AppUpdateState(
    val info: AppUpdateInfo? = null,
    /** Download-Fortschritt 0..1; `null` = kein Download. */
    val progress: Float? = null,
    val error: String? = null,
)

/** Update-Dialog: Prüfung beim Start, Download mit Prüfsumme und Installation über den System-Installer. */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: AppUpdateRepository,
    private val installer: ApkInstallerRepository,
    downloader: HttpFileDownloader,
) : ViewModel() {
    private val download: FileDownloader = downloader
    private val _state = MutableStateFlow(AppUpdateState())
    private val _intents = Channel<Intent>(Channel.BUFFERED)
    private var checkedOnStart = false

    /** Zustand für den Dialog. */
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    /** System-Dialoge (Installation bestätigen, Berechtigung). */
    val intents = _intents.receiveAsFlow()

    init {
        viewModelScope.launch {
            repository.available.collect { info -> _state.update { it.copy(info = info, error = null) } }
        }
    }

    /** Prüfung laut Intervall (einmal je Start). */
    fun checkOnStart() {
        if (checkedOnStart) return
        checkedOnStart = true
        viewModelScope.launch { repository.check(force = false) }
    }

    /** „Später“. */
    fun later() = repository.dismiss()

    /** „Diese Version überspringen“. */
    fun skip() {
        val info = _state.value.info ?: return
        viewModelScope.launch { repository.skip(info) }
    }

    /** „Jetzt aktualisieren“: laden, prüfen, installieren. */
    fun update() {
        val info = _state.value.info ?: return
        _state.update { it.copy(progress = 0f, error = null) }
        viewModelScope.launch {
            val file = File(File(context.cacheDir, "update").apply { mkdirs() }, "CodeForgeMobile-${info.versionName}.apk")
            val result = download.download(info.apkUrl, file) { done, total ->
                if (total > 0) _state.update { it.copy(progress = done.toFloat() / total) }
            }
            val error = result.exceptionOrNull()?.message
                ?: Res.string(R.string.update_pruefsumme_falsch).takeIf { !Sha256Utils.verifySha256(file, info.sha256) }
            if (error != null) {
                file.delete()
                _state.update { it.copy(progress = null, error = error) }
                return@launch
            }
            install(file)
        }
    }

    private suspend fun needsPermission(intent: Intent) {
        _intents.send(intent)
        _state.update { it.copy(progress = null, error = Res.string(R.string.update_berechtigung)) }
    }

    private suspend fun install(file: File) {
        installer.installApk(file).collect { status ->
            when (status) {
                is ApkInstallStatus.NeedsUserAction -> _intents.send(status.confirmationIntent)
                is ApkInstallStatus.NeedsPermission -> needsPermission(status.settingsIntent)
                is ApkInstallStatus.Failed -> _state.update { it.copy(progress = null, error = status.reason) }
                is ApkInstallStatus.Installed -> repository.dismiss()
                else -> Unit
            }
        }
    }
}
