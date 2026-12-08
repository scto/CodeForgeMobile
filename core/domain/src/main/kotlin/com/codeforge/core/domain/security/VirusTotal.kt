// Modul: :core:domain
package com.codeforge.core.domain.security

import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Was bei Plugin-Downloads mit dem Ergebnis von VirusTotal passiert. */
enum class VirusTotalMode {
    /** Keine Prüfung. */
    OFF,

    /** Prüfen; Funde melden, aber installieren. */
    WARN,

    /** Prüfen; bei Funden nicht installieren. */
    BLOCK,
}

/**
 * Einstellungen der VirusTotal-Prüfung. Der API-Schlüssel gehört dem Nutzer und liegt nur verschlüsselt auf dem Gerät.
 *
 * @property mode Verhalten bei Funden.
 * @property apiKey Persönlicher API-Schlüssel (virustotal.com → API Key).
 * @property blockUnknown Dateien, die VirusTotal nicht kennt, ebenfalls ablehnen.
 */
data class VirusTotalSettings(
    val mode: VirusTotalMode = VirusTotalMode.OFF,
    val apiKey: String = "",
    val blockUnknown: Boolean = false,
) {
    /** Ob Downloads geprüft werden (Modus an und Schlüssel vorhanden). */
    val active: Boolean get() = mode != VirusTotalMode.OFF && apiKey.isNotBlank()
}

/** Zählung der Virenscanner aus `last_analysis_stats`. */
data class VirusTotalStats(
    val malicious: Int = 0,
    val suspicious: Int = 0,
    val harmless: Int = 0,
    val undetected: Int = 0,
) {
    /** Anzahl der Scanner, die die Datei als schädlich oder verdächtig melden. */
    val detections: Int get() = malicious + suspicious

    /** Anzahl der Scanner mit Ergebnis. */
    val engines: Int get() = malicious + suspicious + harmless + undetected

    /** Ob mindestens ein Scanner anschlägt. */
    val flagged: Boolean get() = detections > 0
}

/** Antwort von VirusTotal zu einer SHA-256. */
sealed interface VirusTotalResult {
    /** SHA-256 der geprüften Datei. */
    val sha256: String

    /** Bericht vorhanden. */
    data class Found(override val sha256: String, val stats: VirusTotalStats, val name: String? = null) : VirusTotalResult

    /** VirusTotal kennt die Datei nicht (HTTP 404). Hochgeladen wird nichts. */
    data class NotFound(override val sha256: String) : VirusTotalResult

    /** Abfrage nicht möglich (Netz, Schlüssel ungültig, Kontingent erschöpft). */
    data class Failed(override val sha256: String, val reason: Reason, val detail: String = "") : VirusTotalResult

    /** Ursache von [Failed]. */
    enum class Reason { NETWORK, UNAUTHORIZED, QUOTA, OTHER }
}

/** Link auf den öffentlichen Bericht. */
val VirusTotalResult.reportUrl: String get() = "https://www.virustotal.com/gui/file/$sha256"

/** Entscheidung für eine Installation. */
sealed interface VirusTotalDecision {
    /** Installieren; [result] ist null, wenn nicht geprüft wurde. */
    data class Allow(val result: VirusTotalResult? = null) : VirusTotalDecision

    /** Installieren, aber Fund melden. */
    data class Warn(val result: VirusTotalResult) : VirusTotalDecision

    /** Nicht installieren. */
    data class Block(val result: VirusTotalResult) : VirusTotalDecision
}

/**
 * Regeln: Funde führen je nach [VirusTotalMode] zu Warnung oder Sperre. Unbekannte Dateien werden nur mit
 * [VirusTotalSettings.blockUnknown] gesperrt. Ist VirusTotal nicht erreichbar, wird installiert (das Ergebnis bleibt
 * im Protokoll sichtbar) – sonst würde ein Ausfall jede Installation verhindern.
 */
object VirusTotalPolicy {
    /** Entscheidung für [result] unter [settings]. */
    fun decide(settings: VirusTotalSettings, result: VirusTotalResult): VirusTotalDecision {
        if (!settings.active) return VirusTotalDecision.Allow()
        return when {
            result is VirusTotalResult.Found && result.stats.flagged -> if (settings.mode == VirusTotalMode.BLOCK) {
                VirusTotalDecision.Block(result)
            } else {
                VirusTotalDecision.Warn(result)
            }
            result is VirusTotalResult.NotFound && settings.blockUnknown -> VirusTotalDecision.Block(result)
            else -> VirusTotalDecision.Allow(result)
        }
    }
}

/** Liest die Antwort von `GET /api/v3/files/{sha256}`. */
object VirusTotalReportParser {
    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_FORBIDDEN = 403
    private const val HTTP_NOT_FOUND = 404
    private const val HTTP_TOO_MANY = 429
    private const val MAX_DETAIL = 200
    private val json = Json { ignoreUnknownKeys = true }

    /** Bericht aus [body]; unlesbare Antworten ergeben [VirusTotalResult.Failed]. */
    fun parse(sha256: String, body: String): VirusTotalResult = runCatching {
        val attributes = json.parseToJsonElement(body).jsonObject.obj("data")?.obj("attributes")
            ?: return VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.OTHER, "data.attributes fehlt")
        val stats = attributes.obj("last_analysis_stats")
        VirusTotalResult.Found(
            sha256 = sha256,
            stats = VirusTotalStats(
                malicious = stats.int("malicious"),
                suspicious = stats.int("suspicious"),
                harmless = stats.int("harmless"),
                undetected = stats.int("undetected"),
            ),
            name = attributes["meaningful_name"]?.jsonPrimitive?.content,
        )
    }.getOrElse { VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.OTHER, it.message.orEmpty()) }

    /** Ergebnis für einen HTTP-Status ohne Bericht. */
    fun forStatus(sha256: String, status: Int, body: String = ""): VirusTotalResult = when (status) {
        HTTP_NOT_FOUND -> VirusTotalResult.NotFound(sha256)
        HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.UNAUTHORIZED, body.take(MAX_DETAIL))
        HTTP_TOO_MANY -> VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.QUOTA, body.take(MAX_DETAIL))
        else -> VirusTotalResult.Failed(sha256, VirusTotalResult.Reason.OTHER, "HTTP $status")
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject?.int(key: String): Int = this?.get(key)?.jsonPrimitive?.intOrNull ?: 0

}

/** Einstellungen und Abfrage von VirusTotal (nur Hash-Abfrage, es werden keine Dateien hochgeladen). */
interface VirusTotalRepository {
    /** Aktuelle Einstellungen. */
    val settings: StateFlow<VirusTotalSettings>

    /** Speichert [settings] (Schlüssel verschlüsselt). */
    suspend fun update(settings: VirusTotalSettings)

    /** Fragt den Bericht zu [sha256] ab; [apiKey] überschreibt den gespeicherten Schlüssel (Test im Formular). */
    suspend fun lookup(sha256: String, apiKey: String? = null): VirusTotalResult
}

/** SHA-256 einer Datei als Hex (klein). */
fun File.sha256Hex(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(BUFFER)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** Prüft [file] vor der Installation; ohne aktive Prüfung wird die Datei nicht gelesen. */
suspend fun VirusTotalRepository.checkDownload(file: File): VirusTotalDecision {
    val current = settings.value
    if (!current.active) return VirusTotalDecision.Allow()
    val sha = withContext(Dispatchers.IO) { file.sha256Hex() }
    return VirusTotalPolicy.decide(current, lookup(sha))
}

private const val BUFFER = 64 * 1024
