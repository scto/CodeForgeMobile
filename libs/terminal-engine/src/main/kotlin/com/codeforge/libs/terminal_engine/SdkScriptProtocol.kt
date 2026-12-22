/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 *
 * Parser für die `--machine`-Ausgabe von `codeforge-env` (siehe assets/codeforge-env).
 * Bewusst ohne Android-Abhängigkeiten, damit er auf der JVM testbar ist.
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res

/** Eine Ausgabezeile des SDK-Skripts. */
sealed interface SdkScriptLine {
    /** Ein Werkzeug mit Version, Installationsstatus und Pfad. */
    data class Item(val id: String, val version: String, val installed: Boolean, val path: String?) : SdkScriptLine
    /** Ein Repo-Paket für den Paketmanager (flags: L = groß, U = Update, P = geschützt). */
    data class Pkg(
        val name: String, val installed: String?, val available: String?, val sizeKib: Long,
        val flags: String, val description: String,
    ) : SdkScriptLine
    /** Installationsfortschritt mit Meldung. */
    data class Progress(val percent: Int, val message: String) : SdkScriptLine
    /** Download-Stand: geladen, gesamt (0 = unbekannt), Bytes pro Sekunde, Restzeit in Sekunden (-1 = unbekannt). */
    data class Download(val done: Long, val total: Long, val bytesPerSecond: Long, val etaSeconds: Long) : SdkScriptLine
    /** Installation von [id] erfolgreich. */
    data class Ok(val id: String) : SdkScriptLine
    /** Fehlermeldung des Skripts. */
    data class Error(val message: String) : SdkScriptLine
}

/** Zeilenprotokoll zwischen App und SDK-Skript (Parsen der Ausgabe, Validierung von IDs). */
object SdkScriptProtocol {
    private const val PREFIX = "CFSDK|"
    private const val DL_FIELDS = 4

    /** `null` für Zeilen ohne Protokoll-Präfix (normale Ausgabe) und für fehlerhafte Zeilen. */
    fun parse(line: String): SdkScriptLine? {
        val l = line.trim()
        if (!l.startsWith(PREFIX)) return null
        val parts = l.removePrefix(PREFIX).split('|')
        return when (parts.firstOrNull()) {
            "ITEM" -> if (parts.size >= 5) SdkScriptLine.Item(
                id = parts[1], version = parts[2], installed = parts[3] == "1",
                path = parts.getOrNull(4)?.takeIf { it.isNotBlank() },
            ) else null
            "PKG" -> if (parts.size >= 7 && isSafePackageName(parts[1])) SdkScriptLine.Pkg(
                name = parts[1], installed = parts[2].takeIf { it.isNotBlank() }, available = parts[3].takeIf { it.isNotBlank() },
                sizeKib = parts[4].toLongOrNull() ?: 0L, flags = parts[5], description = parts.drop(6).joinToString("|"),
            ) else null
            "PROGRESS" -> if (parts.size >= 3) SdkScriptLine.Progress(
                (parts[1].toIntOrNull() ?: return null).coerceIn(0, 100), parts.drop(2).joinToString("|"),
            ) else null
            "DL" -> parseDownload(parts)
            "OK" -> parts.getOrNull(1)?.let { SdkScriptLine.Ok(it) }
            "ERR" -> SdkScriptLine.Error(parts.drop(1).joinToString("|").ifBlank { Res.string(R.string.terminal_engine_unbekannter_fehler) })
            else -> null
        }
    }


    /** Paket-ID muss ins Schema passen, bevor sie an die Shell geht. */
    private val SAFE_ID = Regex("^[A-Za-z0-9][A-Za-z0-9._;\\-]{0,63}$")
    /** Debian-Paketname (Kleinbuchstaben, Ziffern, `+ . -`). */
    private val SAFE_PACKAGE = Regex("^[a-z0-9][a-z0-9+.\\-]{0,63}$")
    /** Ob [name] ein gültiger Paketname ist und an die Shell übergeben werden darf. */
    fun isSafePackageName(name: String): Boolean = SAFE_PACKAGE.matches(name)

    /** Ob [id] nur sichere Zeichen enthält und an das Skript übergeben werden darf. */
    fun isSafeId(id: String): Boolean = SAFE_ID.matches(id)

    // CFSDK|DL|geladen|gesamt|bytes/s|rest-s
    private fun parseDownload(parts: List<String>): SdkScriptLine.Download? {
        val n = parts.drop(1).take(DL_FIELDS).map { it.toLongOrNull() }
        if (n.size < DL_FIELDS || n.any { it == null }) return null
        return SdkScriptLine.Download(n[0]!!.coerceAtLeast(0), n[1]!!.coerceAtLeast(0), n[2]!!.coerceAtLeast(0), n[3]!!)
    }
}
