// Plugin: Git Graph – Befehle in der Terminal-Umgebung der App ausführen (git aus codeforge-env).
package com.codeforge.plugin.gitgraph

import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

/** Ergebnis eines Befehls. */
data class ShellResult(val exit: Int, val out: String, val err: String) {
    val ok: Boolean get() = exit == 0
}

/** Führt Shell-Befehle im Projektordner aus. */
class Shell(private val context: PluginContext) {
    suspend fun run(script: String, dir: String, timeoutMs: Long = TIMEOUT_MS): ShellResult =
        withTimeoutOrNull(timeoutMs) {
            // Startfehler (Programm fehlt, Umgebung nicht eingerichtet) als Ergebnis melden, nicht als Absturz.
            try {
                exec(script, dir)
            } catch (e: java.io.IOException) {
                ShellResult(-1, "", e.message ?: e.toString())
            } catch (e: IllegalStateException) {
                ShellResult(-1, "", e.message ?: e.toString())
            }
        } ?: ShellResult(-1, "", "Zeitüberschreitung")

    private suspend fun exec(script: String, dir: String): ShellResult =
            runInterruptible(Dispatchers.IO) {
                val spec = context.hostServices.buildShellCommand(script, dir)
                val p = ProcessBuilder(spec.command).directory(File(spec.workingDirectory))
                    .also { it.environment().putAll(spec.processEnv) }
                    .start()
                try {
                    p.outputStream.close()
                    val err = StringBuilder()
                    val errThread = Thread { err.append(p.errorStream.bufferedReader().readText()) }.apply { start() }
                    val out = p.inputStream.bufferedReader().readText()
                    errThread.join()
                    ShellResult(p.waitFor(), out, err.toString())
                } finally {
                    p.destroy()
                }
            }

    companion object {
        const val TIMEOUT_MS = 30_000L

        /** Für die Shell sicher in einfache Anführungszeichen setzen. */
        fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
    }
}
