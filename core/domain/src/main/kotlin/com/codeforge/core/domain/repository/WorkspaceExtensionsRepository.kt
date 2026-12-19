/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.config.WorkspaceExtensions

/** Plugin-Empfehlungen des offenen Workspace (`.codeforge/extensions.json`). */
interface WorkspaceExtensionsRepository {
    /** Empfehlungen des offenen Workspace; `null` = kein Projekt offen. */
    suspend fun load(): WorkspaceExtensions.Recommendations?

    /** Empfiehlt [pluginId] für das offene Projekt bzw. nimmt die Empfehlung zurück; `false` ohne Projekt oder bei Fehler. */
    suspend fun setRecommended(pluginId: String, recommend: Boolean): Boolean
}
