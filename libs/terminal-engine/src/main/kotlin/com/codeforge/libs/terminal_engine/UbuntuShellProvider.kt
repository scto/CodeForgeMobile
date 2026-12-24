/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.shared.termux.shell.command.runner.terminal.SessionShellProvider
import com.codeforge.shared.termux.shell.command.runner.terminal.TermuxSession

/** Startet Terminal-Sitzungen in Ubuntu (PRoot), solange Ubuntu aktiv und eingerichtet ist. */
object UbuntuShellProvider : SessionShellProvider {

    /** Beim App-Start registrieren (gilt für das Terminal der Termux-Activity). */
    fun install() {
        TermuxSession.shellProvider = this
    }

    override fun loginShell(workingDirectory: String): SessionShellProvider.Spec? {
        if (!UbuntuEnvironment.isActive) return null
        val spec = UbuntuEnvironment.launchSpec(listOf("/bin/bash", "-l"), workingDirectory)
        return SessionShellProvider.Spec(
            spec.command.first(),
            spec.command.drop(1).toTypedArray(),
            spec.processEnv,
            spec.workingDirectory,
        )
    }
}
