/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.model.SdkInstallEvent
import kotlinx.coroutines.flow.Flow

/**
 * Installiert Store-Plugins samt ihren Voraussetzungen (Sprachserver, Formatierer) ohne Store-Oberfläche –
 * z. B. die Sprach-Suiten im Onboarding. Fortschritt wie bei SDK-Installationen.
 */
interface StorePluginSetup {
    /** IDs der installierten Plugins. */
    suspend fun installedPluginIds(): Set<String>

    /** Lädt [pluginId] aus dem Store (SHA-256 geprüft), installiert es und danach seine fehlenden Programme. */
    fun install(pluginId: String): Flow<SdkInstallEvent>
}
