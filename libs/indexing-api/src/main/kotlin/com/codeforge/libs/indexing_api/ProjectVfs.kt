/**
 * Modul: :libs:indexing-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_api

import kotlinx.coroutines.flow.Flow

/**
 * Virtuelles Dateisystem der IDE: eine gemeinsame, stets aktuelle Sicht auf das Projekt für alle Module.
 *
 *  - **Dateibaum** aus dem [ProjectIndexer] (ein Scan, danach inkrementell über den Beobachter),
 *  - **Inhalts-Cache** für Textdateien (gültig, solange Änderungszeit und Größe gleich sind; begrenzt),
 *  - **Editor-Überlagerung**: ungespeicherte Puffer offener Tabs ([BufferSource]) gehen dem Plattenstand vor,
 *  - **Änderungen** als ein Strom ([changes]).
 *
 * Suche, Agent, Scanner und Projekt-Info lesen darüber, statt jeweils selbst den Ordner zu durchlaufen.
 * Lesen ist blockierend (Aufrufer: IO-Dispatcher); geschrieben wird weiter direkt auf die Platte, der
 * Beobachter übernimmt die Änderung.
 */
interface ProjectVfs {
    /** Alle Dateien des Projekts (baut den Index beim ersten Aufruf). */
    suspend fun files(rootPath: String): List<IndexedFile>

    /** Der aktuelle Index (baut ihn beim ersten Aufruf). */
    suspend fun index(rootPath: String): Result<ProjectIndex>

    /** Gecachte Dateiliste oder `null`, solange das Projekt nicht indexiert ist (blockiert nie). */
    fun cachedFiles(rootPath: String): List<IndexedFile>?

    /**
     * Text der Datei [path]: ungespeicherter Editor-Puffer, sonst Cache, sonst Platte. `null` bei Binärdateien
     * (NUL-Byte), nicht als UTF-8 lesbaren oder größeren Dateien als [maxBytes].
     */
    fun readText(path: String, maxBytes: Long = MAX_TEXT_BYTES): String?

    /** Wie [readText], nutzt aber Größe/Änderungszeit aus dem Index (kein zusätzlicher Dateizugriff). */
    fun readText(file: IndexedFile, maxBytes: Long = MAX_TEXT_BYTES): String?

    /** Ob [path] einen ungespeicherten Editor-Puffer hat. */
    fun hasUnsavedBuffer(path: String): Boolean

    /** Meldet eine Quelle ungespeicherter Puffer an (Editor); [AutoCloseable.close] meldet sie ab. */
    fun registerBufferSource(source: BufferSource): AutoCloseable

    /** Änderungen am Projekt (inkrementell, aus dem Index). */
    fun changes(rootPath: String): Flow<IndexChange>

    companion object {
        /** Standard-Obergrenze für Textdateien (2 MiB). */
        const val MAX_TEXT_BYTES: Long = 2L * 1024 * 1024
    }
}

/** Liefert den ungespeicherten Text einer Datei (oder `null`, wenn sie nicht geändert offen ist). */
fun interface BufferSource {
    /** Ungespeicherter Text für [path] (absoluter Pfad) oder `null`. */
    fun unsavedText(path: String): String?
}
