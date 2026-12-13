// Modul: :core:data
package com.codeforge.core.data.security

import com.codeforge.core.domain.security.SecretStorage
import com.codeforge.core.domain.security.VirusTotalMode
import com.codeforge.core.domain.security.VirusTotalReportParser
import com.codeforge.core.domain.security.VirusTotalRepository
import com.codeforge.core.domain.security.VirusTotalResult
import com.codeforge.core.domain.security.VirusTotalSettings
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * VirusTotal über die API v3 (`GET /api/v3/files/{sha256}`, Kopfzeile `x-apikey`). Es wird nur die Prüfsumme
 * gesendet, nie die Datei. Schlüssel und Einstellungen liegen im [SecretStorage] (Android-Keystore).
 */
@Singleton
class VirusTotalRepositoryImpl @Inject constructor(
    private val secrets: SecretStorage,
) : VirusTotalRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _settings = MutableStateFlow(VirusTotalSettings())
    override val settings: StateFlow<VirusTotalSettings> = _settings.asStateFlow()

    init {
        scope.launch { _settings.value = load() }
    }

    override suspend fun update(settings: VirusTotalSettings) {
        _settings.value = settings
        withContext(Dispatchers.IO) {
            secrets.storeSecret(KEY_MODE, settings.mode.name)
            secrets.storeSecret(KEY_UNKNOWN, settings.blockUnknown.toString())
            if (settings.apiKey.isBlank()) secrets.removeSecret(KEY_API) else secrets.storeSecret(KEY_API, settings.apiKey.trim())
        }
    }

    override suspend fun lookup(sha256: String, apiKey: String?): VirusTotalResult = withContext(Dispatchers.IO) {
        val key = (apiKey ?: settings.value.apiKey).trim()
        if (key.isEmpty()) return@withContext VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.UNAUTHORIZED)
        try {
            val connection = (URI.create("$BASE/$sha256").toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("x-apikey", key)
                setRequestProperty("Accept", "application/json")
            }
            try {
                val status = connection.responseCode
                val stream = if (status in HTTP_OK_RANGE) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status in HTTP_OK_RANGE) VirusTotalReportParser.parse(sha256, body) else VirusTotalReportParser.forStatus(sha256, status, body)
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.NETWORK, e.message.orEmpty())
        }
    }

    private suspend fun load(): VirusTotalSettings = VirusTotalSettings(
        mode = secrets.getSecret(KEY_MODE)?.let { m -> VirusTotalMode.entries.firstOrNull { it.name == m } } ?: VirusTotalMode.OFF,
        apiKey = secrets.getSecret(KEY_API).orEmpty(),
        blockUnknown = secrets.getSecret(KEY_UNKNOWN) == "true",
    )

    private companion object {
        const val BASE = "https://www.virustotal.com/api/v3/files"
        const val KEY_API = "virustotal.apiKey"
        const val KEY_MODE = "virustotal.mode"
        const val KEY_UNKNOWN = "virustotal.blockUnknown"
        const val TIMEOUT_MS = 15_000
        val HTTP_OK_RANGE = 200..299
    }
}
