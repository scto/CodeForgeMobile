// Modul: :app
package com.codeforge.app

import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.navigation.OpenFileRequestBridge
import com.codeforge.libs.indexing_api.ProjectIndexer
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.File

/** Position des Ausgabefensters (Einstellungen → Darstellung). */
enum class OutputWindowPosition { TOP, MIDDLE, BOTTOM }

/** Abhängigkeiten für Sprünge aus dem Ausgabefenster (ohne Feld-Injektion in der Activity). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface OutputWindowEntryPoint {
    /** Öffnet Dateien im Editor. */
    fun openFileRequestBridge(): OpenFileRequestBridge

    /** Projektindex (Dateinamen aus Stacktraces auflösen). */
    fun projectIndexer(): ProjectIndexer
}

/**
 * Sprung aus dem Ausgabefenster: absolute Pfade direkt, Dateinamen (Stacktrace) über die gecachten Projektindizes.
 * Liefert `false`, wenn die Datei nicht gefunden wurde.
 */
suspend fun OutputWindowEntryPoint.open(link: OutputLink): Boolean {
    val target = when (link) {
        is OutputLink.FilePosition -> Triple(link.path, link.line, link.column).takeIf { File(link.path).isFile }
        is OutputLink.FileName -> projectIndexer().cachedIndexes()
            .firstNotNullOfOrNull { index -> index.findByName(link.name).firstOrNull() }
            ?.let { Triple(it.path, link.line, 1) }
    } ?: return false
    openFileRequestBridge().requestOpenAt(target.first, target.second, target.third)
    return true
}
