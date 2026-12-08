// Modul: :feature:settings
package com.codeforge.feature.settings.pluginsecurity

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.security.VirusTotalRepository
import com.codeforge.core.domain.security.VirusTotalResult
import com.codeforge.core.domain.security.VirusTotalSettings
import com.codeforge.core.domain.security.sha256Hex
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Einstellungen der VirusTotal-Prüfung für Plugin-Downloads und Prüfung einzelner Dateien. */
@HiltViewModel
class PluginSecurityViewModel @Inject constructor(
    private val repository: VirusTotalRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PluginSecurityUiState())

    /** UI-Zustand. */
    val uiState: StateFlow<PluginSecurityUiState> = _uiState.asStateFlow()

    // Bis zur ersten Änderung folgt die Seite dem gespeicherten Stand (er kommt asynchron aus dem Keystore).
    private var edited = false

    init {
        viewModelScope.launch {
            repository.settings.collect { s ->
                if (!edited) _uiState.update { it.copy(mode = s.mode, apiKey = s.apiKey, blockUnknown = s.blockUnknown) }
            }
        }
    }

    /** Verarbeitet [event]. */
    fun onEvent(event: PluginSecurityEvent) {
        when (event) {
            is PluginSecurityEvent.ModeChanged -> change { it.copy(mode = event.mode) }
            is PluginSecurityEvent.ApiKeyChanged -> change { it.copy(apiKey = event.value.trim(), keyTest = VtCheck.Idle) }
            is PluginSecurityEvent.BlockUnknownChanged -> change { it.copy(blockUnknown = event.value) }
            PluginSecurityEvent.ToggleKeyVisible -> _uiState.update { it.copy(keyVisible = !it.keyVisible) }
            PluginSecurityEvent.TestKey -> testKey()
            is PluginSecurityEvent.CheckFile -> checkFile(Uri.parse(event.uri))
        }
    }

    private fun change(block: (PluginSecurityUiState) -> PluginSecurityUiState) {
        edited = true
        val next = block(_uiState.value)
        _uiState.value = next
        viewModelScope.launch {
            repository.update(VirusTotalSettings(mode = next.mode, apiKey = next.apiKey, blockUnknown = next.blockUnknown))
        }
    }

    // Prüft den Schlüssel mit der EICAR-Testdatei: sie ist bei VirusTotal bekannt und wird von vielen Scannern gemeldet.
    private fun testKey() {
        val key = _uiState.value.apiKey
        _uiState.update { it.copy(keyTest = VtCheck.Running) }
        viewModelScope.launch {
            val result = repository.lookup(EICAR_SHA256, apiKey = key)
            _uiState.update { it.copy(keyTest = VtCheck.Done(result)) }
        }
    }

    private fun checkFile(uri: Uri) {
        _uiState.update { it.copy(fileCheck = VtCheck.Running) }
        viewModelScope.launch {
            val (name, sha) = withContext(Dispatchers.IO) { hashOf(uri) } ?: run {
                _uiState.update { it.copy(fileCheck = VtCheck.Done(VirusTotalResult.Failed("", VirusTotalResult.Reason.OTHER, "Datei nicht lesbar"))) }
                return@launch
            }
            val result = repository.lookup(sha, apiKey = _uiState.value.apiKey)
            _uiState.update { it.copy(fileCheck = VtCheck.Done(result, name)) }
        }
    }

    // Kopiert die Datei in den Cache, bildet die SHA-256 und löscht die Kopie wieder; null, wenn nicht lesbar.
    private fun hashOf(uri: Uri): Pair<String, String>? {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment.orEmpty()
        val tmp = File(context.cacheDir, "virustotal-check.tmp")
        val sha = runCatching {
            val copied = resolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            copied?.let { tmp.sha256Hex() }
        }.also { tmp.delete() }.getOrNull()
        return sha?.let { name to it }
    }

    private companion object {
        /** SHA-256 der EICAR-Testdatei (harmloser Standard-Testvirus). */
        const val EICAR_SHA256 = "275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f"
    }
}
