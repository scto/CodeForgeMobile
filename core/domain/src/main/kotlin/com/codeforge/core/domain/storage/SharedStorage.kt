package com.codeforge.core.domain.storage

/**
 * Gemeinsamer Speicher von Android (`/storage/emulated/…`, `/sdcard`, SD-Karten).
 *
 * Er ist ein FUSE-Dateisystem ohne symbolische Links und ohne Ausführrechte. Git (Links im Repo), Gradle-Caches,
 * `node_modules` oder native Werkzeuge funktionieren dort nur eingeschränkt; Projekte gehören in den App-Speicher.
 */
object SharedStorage {

    private val PREFIXES = listOf("/storage/", "/sdcard", "/mnt/media_rw/", "/mnt/user/")

    /** `true`, wenn [path] im gemeinsamen Speicher liegt. */
    fun contains(path: String): Boolean {
        val normalized = path.trim().replace('\\', '/')
        return PREFIXES.any { normalized == it.trimEnd('/') || normalized.startsWith(it) }
    }
}
