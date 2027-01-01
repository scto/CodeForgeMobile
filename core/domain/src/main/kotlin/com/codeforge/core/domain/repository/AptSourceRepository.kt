/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.AptSource

/**
 * Paketquellen der Termux-Umgebung: `$PREFIX/etc/apt/sources.list` (Haupt-Repo) und `sources.list.d/<id>.list`.
 * Nach Änderungen lädt [PackageRepository.refreshIndex] die Paketlisten neu.
 * Implementiert in :libs:terminal-engine, konsumiert von :feature:settings.
 */
interface AptSourceRepository {
    /** Ob Quellen bearbeitet werden können (Termux installiert und gewählt; im Ubuntu-Rootfs nicht). */
    val isEditable: Boolean

    /** Alle Quellen, Haupt-Repo zuerst. */
    suspend fun list(): Result<List<AptSource>>

    /** Legt eine Quelle an oder ersetzt sie; [previousId] ist die alte Kennung, wenn sich die Datei umbenennt. */
    suspend fun save(source: AptSource, previousId: String? = null): Result<Unit>

    /** Löscht eine Quelle (nicht das Haupt-Repo). */
    suspend fun delete(id: String): Result<Unit>
}
