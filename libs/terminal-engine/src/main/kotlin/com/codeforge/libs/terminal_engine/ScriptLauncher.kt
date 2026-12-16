package com.codeforge.libs.terminal_engine

import java.io.File

/**
 * Startbefehl für Programme, die Skripte sind (z. B. `apksigner`, `d8` in den build-tools: `#!/bin/bash`).
 *
 * Startet die App ein Skript direkt per `ProcessBuilder`, wertet der Kernel die Shebang-Zeile aus – `/bin/bash` oder
 * `/usr/bin/env` gibt es unter Android nicht, der Start scheitert mit `error=2, No such file or directory`.
 * Im Terminal fängt das termux-exec (`LD_PRELOAD`) ab, im App-Prozess nicht. Hier wird der Interpreter daher auf
 * `$PREFIX/bin` umgelenkt und vorangestellt.
 */
object ScriptLauncher {
    private const val MAX_SHEBANG = 256

    /** [program] samt [args]; ist es ein Skript mit fehlendem Interpreter, mit dem Interpreter aus [prefix] davor. */
    fun command(program: File, args: List<String>, prefix: String = TermuxEnvironment.prefix): List<String> {
        val interpreter = interpreterOf(program, prefix) ?: return listOf(program.absolutePath) + args
        return interpreter + program.absolutePath + args
    }

    /** Interpreter-Aufruf für [script] (`null`, wenn es kein Skript ist oder der Interpreter vorhanden ist). */
    fun interpreterOf(script: File, prefix: String): List<String>? {
        val line = runCatching {
            script.inputStream().use { input ->
                val buf = ByteArray(MAX_SHEBANG)
                val n = input.read(buf)
                if (n < 2) "" else String(buf, 0, n, Charsets.UTF_8).lineSequence().first()
            }
        }.getOrDefault("")
        return parse(line, prefix) { File(it).exists() }
    }

    /** Zerlegt die Shebang-Zeile [line]; [exists] prüft Pfade (für Tests ersetzbar). */
    fun parse(line: String, prefix: String, exists: (String) -> Boolean): List<String>? {
        val parts = line.takeIf { it.startsWith("#!") }
            ?.removePrefix("#!")
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }
        val interpreter = parts?.firstOrNull()?.takeUnless(exists) ?: return null
        val name = interpreter.substringAfterLast('/')
        // `#!/usr/bin/env bash` → $PREFIX/bin/bash (env selbst ist dann überflüssig)
        return if (name == "env" && parts.size > 1) {
            listOf("$prefix/bin/${parts[1]}") + parts.drop(2)
        } else {
            listOf("$prefix/bin/$name") + parts.drop(1)
        }
    }
}
