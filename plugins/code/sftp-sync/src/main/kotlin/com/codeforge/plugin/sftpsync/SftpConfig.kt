package com.codeforge.plugin.sftpsync

import org.json.JSONObject

/** Verbindungs- und Sync-Einstellungen. */
data class SftpConfig(
    val host: String = "",
    val user: String = "",
    val port: Int = DEFAULT_PORT,
    val remotePath: String = "",
    val identity: String = "",
    val exclude: List<String> = emptyList(),
    val deleteRemote: Boolean = false
) {
    /** Konstanten. */
    companion object {
        /** SSH-Standardport. */
        const val DEFAULT_PORT = 22

        /** Pfad der Projekt-Konfiguration. */
        const val PROJECT_FILE = ".codeforge/sftp.json"
    }
}

/** Ziel als `user@host` (oder nur `host`). */
val SftpConfig.target: String get() = if (user.isBlank()) host else "$user@$host"

/** Fehlende Pflichtangaben, leer = vollständig. */
fun SftpConfig.missing(): List<String> = buildList {
    if (host.isBlank()) add("Server")
    if (remotePath.isBlank()) add("Zielordner")
}

/** Einstellungen aus Plugin-Seite und `.codeforge/sftp.json` (die Datei gewinnt). */
object SftpConfigs {
    /** Liest die Plugin-Einstellungen über [get]. */
    fun fromSettings(get: (String) -> String): SftpConfig = SftpConfig(
        host = get("host").trim(),
        user = get("user").trim(),
        port = get("port").trim().toIntOrNull() ?: SftpConfig.DEFAULT_PORT,
        remotePath = get("remotePath").trim().trimEnd('/'),
        identity = get("identity").trim(),
        exclude = get("exclude").split(',').map { it.trim() }.filter { it.isNotEmpty() },
        deleteRemote = get("deleteRemote").toBooleanStrictOrNull() ?: false,
    )

    /** Überschreibt [base] mit den Werten aus [json]. */
    fun merge(base: SftpConfig, json: String?): SftpConfig {
        if (json.isNullOrBlank()) return base
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return base
        fun str(k: String, d: String) = o.optString(k, d).trim()
        return base.copy(
            host = str("host", base.host),
            user = str("user", base.user),
            port = o.optInt("port", base.port),
            remotePath = str("remotePath", base.remotePath).trimEnd('/'),
            identity = str("identity", base.identity),
            exclude = o.optJSONArray("exclude")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: base.exclude,
            deleteRemote = o.optBoolean("deleteRemote", base.deleteRemote),
        )
    }
}
