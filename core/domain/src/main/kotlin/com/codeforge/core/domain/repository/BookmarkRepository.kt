package com.codeforge.core.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Lesezeichen im Editor je Projekt und Datei. Gespeichert in `<projekt>/.codeforge/bookmarks.json`
 * (Pfade relativ zum Projekt, Zeilen 0-basiert), damit sie Neustarts überstehen.
 */
interface BookmarkRepository {
    /** Lesezeichen des Projekts [projectRoot]: absoluter Dateipfad → sortierte Zeilen. */
    fun bookmarks(projectRoot: String): Flow<Map<String, List<Int>>>

    /** Ersetzt die Lesezeichen der Datei [path]; eine leere Liste entfernt die Datei aus der Ablage. */
    suspend fun setBookmarks(projectRoot: String, path: String, lines: List<Int>)
}
