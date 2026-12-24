/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.runtime.LinuxProcess
import java.io.File

/** Wickelt Prozessstarts in PRoot ein, solange Ubuntu aktiv ist ([LinuxProcess.wrapper]). */
object UbuntuProcessWrapper : LinuxProcess.Wrapper {

    /** Beim App-Start registrieren. */
    fun install() {
        LinuxProcess.wrapper = this
    }

    override fun guestRoot(): String? = if (UbuntuEnvironment.isActive) UbuntuEnvironment.rootfs.path else null

    override fun wrap(command: List<String>, environment: Map<String, String>, workingDirectory: File?): LinuxProcess.Prepared? {
        if (!UbuntuEnvironment.isActive || command.isEmpty()) return null
        if (command.first() == UbuntuEnvironment.prootBin.path) return null // bereits eingewickelt
        // Aufrufer ohne eigene Umgebung bekommen die der Ubuntu-Umgebung (JAVA_HOME, ANDROID_HOME …).
        val env = TermuxEnvironment.environment() + environment
        val spec = UbuntuEnvironment.wrap(command, env, workingDirectory?.path)
        return LinuxProcess.Prepared(spec.command, spec.processEnv, File(spec.workingDirectory))
    }
}
