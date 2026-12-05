/**
 * Modul: :libs:indexing-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Projekt-Indexierung: scannt einen Projektordner und liefert Dateien, Gradle-Module (aus
 * settings.gradle[.kts]), Versionskataloge und deklarierte Maven-Repositories. Ergebnisse werden
 * pro Projektwurzel gecacht; [index] mit `forceRefresh = true` scannt neu.
 *
 * Nach dem ersten Scan beobachtet der Indexer das Projekt selbst (Dateisystem-Beobachter und Meldungen aus
 * Editor, Git, Agent, Plugins) und aktualisiert nur die geänderten Dateien/Ordner ([changes]). Solange ein
 * Projekt beobachtet wird, ist der Cache aktuell und [index] ohne `forceRefresh` scannt nicht neu.
 */
interface ProjectIndexer {
    /** Emittiert den jeweils aktuellen Index des Projekts (`null`, solange nicht indexiert). */
    fun observe(rootPath: String): Flow<ProjectIndex?>

    /** Zuletzt gecachter Index oder `null`. */
    fun cached(rootPath: String): ProjectIndex?

    /** Indexiert das Projekt (oder liefert den Cache, wenn [forceRefresh] nicht gesetzt ist). */
    suspend fun index(rootPath: String, forceRefresh: Boolean = false): Result<ProjectIndex>

    /** Verwirft den gecachten Index (z. B. nach Dateisystem-Änderungen). */
    fun invalidate(rootPath: String)

    /** Alle derzeit gecachten Indizes (z. B. um einen Dateinamen aus einem Stacktrace aufzulösen). */
    fun cachedIndexes(): List<ProjectIndex> = emptyList()

    /** Inkrementelle Änderungen des Index (nach dem ersten Scan); Standard: keine (Fakes). */
    fun changes(rootPath: String): Flow<IndexChange> = emptyFlow()

    /**
     * Übernimmt Änderungen an [changedPaths] (Dateien oder Ordner, auch gelöschte) sofort in den Index, ohne
     * das ganze Projekt zu scannen. Liefert den neuen Index oder `null`, wenn noch keiner im Cache ist.
     */
    suspend fun update(rootPath: String, changedPaths: Collection<String>): ProjectIndex? = null
}
