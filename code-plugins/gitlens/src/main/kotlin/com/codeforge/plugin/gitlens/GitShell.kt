// Plugin: GitLens – Git über die Shell der App (Termux-Umgebung), mit Zeitlimit
package com.codeforge.plugin.gitlens

import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

/** Ergebnis eines Shell-Aufrufs. */
data class ShellResult(val code: Int, val out: String) {
    /** Exit-Code 0. */
    val ok: Boolean get() = code == 0
}

/** Führt Shell-Skripte im Ordner einer Datei aus; [stdin] wird vor dem Lesen geschrieben. */
class GitShell(private val context: PluginContext) {

    /** Führt [script] in [dir] aus; bei Zeitüberschreitung Exit-Code -2. */
    suspend fun run(script: String, dir: File, stdin: String? = null, timeoutMs: Long = DEFAULT_TIMEOUT_MS): ShellResult =
        withTimeoutOrNull(timeoutMs) {
            runInterruptible(Dispatchers.IO) {
                runCatching {
                    val spec = context.hostServices.buildShellCommand(script, dir.absolutePath)
                    val process = ProcessBuilder(spec.command).directory(File(spec.workingDirectory))
                        .redirectErrorStream(true)
                        .also { it.environment().putAll(spec.processEnv) }
                        .start()
                    try {
                        process.outputStream.bufferedWriter().use { w -> stdin?.let(w::write) }
                        val out = process.inputStream.bufferedReader().readText()
                        ShellResult(process.waitFor(), out)
                    } finally {
                        process.destroy()
                    }
                }.getOrElse { ShellResult(-1, it.message.orEmpty()) }
            }
        } ?: ShellResult(TIMEOUT_CODE, "Zeitüberschreitung")

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8_000L
        const val TIMEOUT_CODE = -2
    }
}
