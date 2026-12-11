// Modul: :app
package com.codeforge.app.di

import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.agent.AppSettingsSnapshot
import com.codeforge.core.domain.agent.TerminalTranscriptSource
import com.codeforge.shared.termux.shell.TermuxShellManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Hilt-Modul für den IDE-Kontext des Agenten. */
@Module
@InstallIn(SingletonComponent::class)
object AgentContextModule {
    private const val DEFAULT = "default"

    /** Ausgabe der zuletzt geöffneten Termux-Sitzung (ohne laufenden Terminaldienst: `null`). */
    @Provides
    @Singleton
    fun provideTerminalTranscript(): TerminalTranscriptSource = TerminalTranscriptSource { maxChars ->
        runCatching { TermuxShellManager.getLastSessionTranscript(maxChars) }.getOrNull()
    }

    /** Oberflächen- und Editor-Einstellungen für `get_app_settings`; 0/leer = Standard der App. */
    @Provides
    @Singleton
    fun provideAppSettingsSnapshot(settings: SettingsRepository): AppSettingsSnapshot = AppSettingsSnapshot {
        runCatching {
            val app = settings.appSettings.first()
            val theme = app.theme
            val editor = app.editor
            mapOf(
                "theme.mode" to theme.mode.name,
                "theme.colorScheme" to theme.colorSchemeId.ifEmpty { DEFAULT },
                "theme.dynamicColor" to theme.useDynamicColor.toString(),
                "theme.density" to theme.uiDensity.ifEmpty { "compact" },
                "theme.iconTheme" to theme.iconThemeId.ifEmpty { DEFAULT },
                "theme.languagePack" to theme.languagePackId.ifEmpty { "system" },
                "editor.theme" to editor.textmateTheme.ifEmpty { DEFAULT },
                "editor.fontFamily" to editor.fontFamily.ifEmpty { DEFAULT },
                "editor.fontSize" to editor.fontSize.takeIf { it > 0 }?.toString().orEmpty().ifEmpty { DEFAULT },
                "editor.tabSize" to editor.tabSize.takeIf { it > 0 }?.toString().orEmpty().ifEmpty { DEFAULT },
                "editor.wordWrap" to editor.wordWrap.toString(),
                "editor.minimap" to editor.minimapEnabled.toString(),
                "editor.stickyScroll" to editor.stickyScrollEnabled.toString(),
                "editor.treeSitter" to editor.useTreeSitter.toString(),
            )
        }.getOrDefault(emptyMap())
    }

}
