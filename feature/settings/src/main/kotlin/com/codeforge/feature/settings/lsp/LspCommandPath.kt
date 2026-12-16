package com.codeforge.feature.settings.lsp

import java.io.File

/**
 * Macht das Programm eines Sprachserver-Kommandos absolut. `ProcessBuilder` sucht ein bloßes Programm wie `java` im
 * PATH des App-Prozesses (`/system/bin`), nicht im PATH der Server-Umgebung – dort fehlt es („error=2“).
 * Gesucht wird im PATH von [env]; `java`/`javac` zusätzlich unter `JAVA_HOME/bin`.
 */
internal object LspCommandPath {
    private val JDK_TOOLS = setOf("java", "javac")

    fun resolve(
        command: List<String>,
        env: Map<String, String>,
        isExecutable: (File) -> Boolean = File::canExecute
    ): List<String> {
        val program = command.firstOrNull() ?: return command
        if ('/' in program) return command
        val fromPath = env["PATH"].orEmpty().split(':').filter { it.isNotBlank() }.map { File(it, program) }
        val fromJdk = if (program in JDK_TOOLS) listOfNotNull(env["JAVA_HOME"]?.let { File(it, "bin/$program") }) else emptyList()
        val found = (fromPath + fromJdk).firstOrNull(isExecutable) ?: return command
        return listOf(found.absolutePath) + command.drop(1)
    }
}
