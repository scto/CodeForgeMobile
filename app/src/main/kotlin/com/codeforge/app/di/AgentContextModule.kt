// Modul: :app
package com.codeforge.app.di

import com.codeforge.core.domain.agent.TerminalTranscriptSource
import com.codeforge.shared.shell.ShellUtils
import com.codeforge.shared.termux.shell.TermuxShellManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt-Modul für den IDE-Kontext des Agenten. */
@Module
@InstallIn(SingletonComponent::class)
object AgentContextModule {

    /** Ausgabe der zuletzt geöffneten Termux-Sitzung (ohne laufenden Terminaldienst: `null`). */
    @Provides
    @Singleton
    fun provideTerminalTranscript(): TerminalTranscriptSource = TerminalTranscriptSource { maxChars ->
        runCatching {
            val manager = TermuxShellManager.getShellManager() ?: return@runCatching null
            val session = manager.mTermuxSessions.toList().lastOrNull() ?: return@runCatching null
            ShellUtils.getTerminalSessionTranscriptText(session.terminalSession, true, true)?.takeLast(maxChars)
        }.getOrNull()
    }
}
