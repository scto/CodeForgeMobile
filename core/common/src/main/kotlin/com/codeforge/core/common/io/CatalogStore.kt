// Modul: :core:common
package com.codeforge.core.common.io

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Wie oft eine Liste (Store, SDK-Manager, Pakete) oder die App-Version online abgeglichen wird. */
enum class CatalogInterval(val code: Int, val millis: Long?) {
    /** Bei jedem Öffnen bzw. App-Start. */
    ON_START(1, 0L),

    /** Höchstens einmal am Tag (Standard). */
    DAILY(2, DAY),

    /** Höchstens einmal pro Woche. */
    WEEKLY(3, 7 * DAY),

    /** Nur über „Aktualisieren“. */
    MANUAL(4, null);

    companion object {
        /** Wert aus den Einstellungen; 0/unbekannt = [DAILY]. */
        fun fromCode(code: Int): CatalogInterval = entries.firstOrNull { it.code == code } ?: DAILY
    }
}

private const val DAY = 24L * 60 * 60 * 1000

/**
 * Gemeinsamer Ordner `files/catalogs/` für die Listen von Store (`store.json`), SDK-Manager (`sdk-manager.json`) und
 * Paketmanager (`packages.json`). Die Dateien zeigt die App sofort; [isDue] sagt, ob ein Online-Abgleich fällig ist.
 * `state.json` merkt sich je Liste den letzten Abgleich und den ETag des Servers (bedingter Abruf).
 */
@Singleton
class CatalogStore internal constructor(
    /** Ordner der Listen. */
    val dir: File,
    private val clock: () -> Long,
) {
    private val stateFile get() = File(dir, STATE)
    private val lock = Any()

    @Inject constructor(@ApplicationContext context: Context) : this(File(context.filesDir, DIR), System::currentTimeMillis)

    /** Datei der Liste [name] (z. B. `sdk-manager.json`). */
    fun file(name: String): File = File(dir.apply { mkdirs() }, name)

    /** Ob seit dem letzten Abgleich von [name] mehr als [interval] vergangen ist ([CatalogInterval.MANUAL]: nie). */
    fun isDue(name: String, interval: CatalogInterval): Boolean {
        val wait = interval.millis ?: return false
        val last = read()[key(name, CHECKED)]?.toLongOrNull() ?: return true
        return clock() - last >= wait
    }

    /** Zeitpunkt des letzten Abgleichs von [name] (Millisekunden) oder `null`. */
    fun lastChecked(name: String): Long? = read()[key(name, CHECKED)]?.toLongOrNull()

    /** ETag der gespeicherten Fassung von [name]. */
    fun etag(name: String): String? = read()[key(name, ETAG)]?.takeIf { it.isNotBlank() }

    /** Vermerkt einen Abgleich von [name] (jetzt) und optional den neuen [etag]. */
    fun markChecked(name: String, etag: String? = etag(name)) = synchronized(lock) {
        val m = read().toMutableMap()
        m[key(name, CHECKED)] = clock().toString()
        if (etag != null) m[key(name, ETAG)] = etag else m.remove(key(name, ETAG))
        write(m)
    }

    /** Macht [name] fällig: der nächste Zugriff gleicht online ab. */
    fun markStale(name: String) = synchronized(lock) {
        write(read() - key(name, CHECKED))
    }

    /** Ersetzt [name] atomar durch [body] (erst temporäre Datei, dann umbenennen). */
    fun save(name: String, body: String) {
        val target = file(name)
        val tmp = File(dir, "$name.tmp")
        tmp.writeText(body)
        if (!tmp.renameTo(target)) {
            target.writeText(body)
            tmp.delete()
        }
    }

    /** Legt [name] aus [source] an, wenn die Datei noch fehlt (eingebaute Fassung beim ersten Start). */
    fun seed(name: String, source: () -> String?) {
        val f = file(name)
        if (f.isFile && f.length() > 0) return
        source()?.takeIf { it.isNotBlank() }?.let { save(name, it) }
    }

    private fun key(name: String, field: String) = "$name|$field"

    // Flaches JSON-Objekt {"<liste>|checked":"…","<liste>|etag":"…"}; nur Zeichenketten, daher ohne Bibliothek.
    private fun read(): Map<String, String> = synchronized(lock) {
        val text = runCatching { stateFile.takeIf { it.isFile }?.readText() }.getOrNull() ?: return emptyMap()
        PAIR.findAll(text).associate { unescape(it.groupValues[1]) to unescape(it.groupValues[2]) }
    }

    private fun write(m: Map<String, String>) {
        val body = m.entries.joinToString(",\n  ", "{\n  ", "\n}\n") { (k, v) -> "$QUOTE${escape(k)}$QUOTE: $QUOTE${escape(v)}$QUOTE" }
        runCatching { save(STATE, body) }
    }

    private fun escape(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun unescape(s: String) = s.replace("\\\"", "\"").replace("\\\\", "\\")

    /** Namen der Listen im Ordner. */
    companion object {
        /** Ordner unter `filesDir`. */
        const val DIR = "catalogs"
        /** Store-Katalog. */
        const val STORE = "store.json"
        /** Einträge des SDK-Managers. */
        const val SDK_MANAGER = "sdk-manager.json"

        /** Werkzeugkatalog (Versionen, Empfehlungen, Größen) für Onboarding und SDK-Manager. */
        const val TOOL_CATALOG = "tool-catalog.json"
        /** Paketliste des Paketmanagers. */
        const val PACKAGES = "packages.json"
        /** App-Version (update.json). */
        const val APP_UPDATE = "update.json"
        private const val STATE = "state.json"
        private const val CHECKED = "checked"
        private const val ETAG = "etag"
        private const val QUOTE = '"'
        private val PAIR = Regex(""""((?:[^"\\]|\\.)*)"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    }
}
