/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.AptPackage
import com.codeforge.core.domain.model.PackageEvent
import kotlinx.coroutines.flow.Flow

/**
 * Paketverwaltung des CodeForge-APT-Repos (Aufsatz auf das Termux-Skript `codeforge-env`):
 * Paketliste samt Installationsstatus, Installieren/Aktualisieren/Entfernen, Paketlisten neu laden.
 * Große Pakete (> 30 MiB, `large-packages.txt`) behandelt das Skript transparent.
 * Implementiert in :libs:terminal-engine, konsumiert von :feature:settings.
 */
interface PackageRepository {
    /** Umgebung, deren Pakete verwaltet werden (Ubuntu, sobald es eingerichtet ist; sonst Termux). */
    val distro: LinuxDistro get() = LinuxDistro.TERMUX

    /** Alle Pakete des Repos mit lokalem Status. */
    suspend fun listPackages(): Result<List<AptPackage>>

    /**
     * Sofortansicht ohne Skriptlauf: letzte Liste, ergänzt um die Paketliste aus `files/catalogs/packages.json`
     * (beim ersten Start die eingebaute Fassung); `null`, wenn nichts da ist.
     */
    suspend fun cachedPackages(): List<AptPackage>? = null

    /** Installiert oder aktualisiert ein Paket (installiert immer die neueste Version). */
    fun install(name: String): Flow<PackageEvent>

    /** Entfernt ein Paket. */
    fun remove(name: String): Flow<PackageEvent>

    /** Lädt die Paketlisten neu (`apt update`). */
    fun refreshIndex(): Flow<PackageEvent>

    /** Aktualisiert alle installierten Pakete (`apt upgrade`). */
    fun upgradeAll(): Flow<PackageEvent>
}
