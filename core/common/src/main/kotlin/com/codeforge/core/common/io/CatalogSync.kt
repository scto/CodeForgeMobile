// Modul: :core:common
package com.codeforge.core.common.io

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/** Ergebnis eines Abgleichs einer Liste in [CatalogStore]. */
enum class CatalogSyncResult {
    /** Nicht fällig (Intervall) – nichts geladen. */
    SKIPPED,

    /** Server meldet keine Änderung (HTTP 304). */
    UNCHANGED,

    /** Neue Fassung gespeichert. */
    UPDATED,

    /** Netz- oder Formatfehler; die gespeicherte Fassung bleibt. */
    FAILED,
}

/**
 * Gleicht eine Liste in `files/catalogs/` mit ihrer Fassung auf GitHub ab: nur wenn fällig (Intervall) oder
 * erzwungen, bedingt per ETag (`If-None-Match`), und nur gültige Antworten ([validate]) ersetzen die Datei.
 */
@Singleton
class CatalogSync @Inject constructor(private val store: CatalogStore) {

    /** Lädt [url] nach [name], wenn [force] oder das [interval] abgelaufen ist. */
    suspend fun sync(
        name: String,
        url: String,
        interval: CatalogInterval,
        force: Boolean = false,
        validate: (String) -> Boolean = { it.isNotBlank() },
    ): CatalogSyncResult = withContext(Dispatchers.IO) {
        if (!force && !store.isDue(name, interval)) return@withContext CatalogSyncResult.SKIPPED
        val etag = store.etag(name)?.takeIf { store.file(name).isFile }
        val response = runCatching { get(url, etag) }.getOrNull() ?: return@withContext CatalogSyncResult.FAILED
        val (code, body, newEtag) = response
        when {
            code == HttpURLConnection.HTTP_NOT_MODIFIED -> {
                store.markChecked(name)
                CatalogSyncResult.UNCHANGED
            }
            body != null && validate(body) -> {
                store.save(name, body)
                store.markChecked(name, newEtag)
                CatalogSyncResult.UPDATED
            }
            else -> {
                CatalogSyncResult.FAILED
            }
        }
    }

    private fun get(url: String, etag: String?): Triple<Int, String?, String?> {
        var current = url
        repeat(MAX_REDIRECTS) {
            val conn = URI(current).toURL().openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = TIMEOUT_MS
                conn.readTimeout = TIMEOUT_MS
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "CodeForgeMobile")
                if (etag != null) conn.setRequestProperty("If-None-Match", etag)
                val code = conn.responseCode
                if (code in REDIRECTS) {
                    current = conn.getHeaderField("Location") ?: error("Weiterleitung ohne Ziel")
                } else {
                    val body = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
                    return Triple(code, body, conn.getHeaderField("ETag"))
                }
            } finally {
                conn.disconnect()
            }
        }
        error("zu viele Weiterleitungen")
    }

    private companion object {
        const val MAX_REDIRECTS = 6
        const val TIMEOUT_MS = 20_000
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}
