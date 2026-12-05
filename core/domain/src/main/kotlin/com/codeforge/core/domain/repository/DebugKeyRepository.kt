// Modul: :core:domain
package com.codeforge.core.domain.repository

/**
 * Standard-Debug-Schlüssel der App: wird beim ersten Start angelegt (oder ein vorhandenes `~/.android/debug.keystore`
 * übernommen), signiert alle Debug-Builds und – solange der Nutzer keinen eigenen Schlüssel erstellt oder importiert
 * hat – auch Release-Builds. Werte wie bei Android Studio: Alias `androiddebugkey`, Passwörter `android`; der Nutzer
 * muss nie ein Passwort eingeben.
 */
interface DebugKeyRepository {
    /**
     * Legt den Standard-Debug-Key an, falls er fehlt, hinterlegt ihn als `~/.android/debug.keystore` (Debug-Builds im
     * Terminal und in der App) und richtet das Gradle-Init-Skript ein, das `key.properties` eines Projekts für
     * Debug-Builds verwendet. Liefert die ID des Keystores.
     */
    suspend fun ensureDefault(): Result<String>

    /** Erstellt einen Debug-Key im Keystore-Manager (fehlt der Standard-Key, wird er neu angelegt). Liefert die ID. */
    suspend fun createDebugKeystore(): Result<String>

    /**
     * Kopiert den Standard-Debug-Key in das Projekt [projectRoot] (`debug.keystore`), legt `key.properties` mit den
     * Schlüsselangaben an und ergänzt `.gitignore` um auskommentierte Einträge für beide Dateien. Vorhandene Dateien
     * bleiben unverändert.
     */
    suspend fun installInProject(projectRoot: String): Result<Unit>
}
