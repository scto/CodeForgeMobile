/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.runtime

import java.io.File

/**
 * Prozessstart in der aktiven Linux-Umgebung. Jede Stelle, die ein Werkzeug der Umgebung startet (Sprachserver,
 * Gradle, kotlinc, keytool, Plugin-Programme …), baut ihren `ProcessBuilder` über [builder] bzw. [prepare]. Ist
 * Ubuntu (PRoot) aktiv, setzt die App einen [Wrapper], der den Befehl in PRoot einwickelt; sonst bleibt alles gleich.
 * Android-Systemprogramme (`/system/…`, `/apex/…`) laufen immer direkt.
 */
object LinuxProcess {

    /** Vorbereiteter Start: Befehl, zusätzliche Umgebung, Arbeitsverzeichnis. */
    data class Prepared(val command: List<String>, val environment: Map<String, String>, val workingDirectory: File?)

    /** Wickelt einen Befehl ein oder liefert `null` (unverändert starten). */
    fun interface Wrapper {
        /** Eingewickelter Start für [command] oder `null`. */
        fun wrap(command: List<String>, environment: Map<String, String>, workingDirectory: File?): Prepared?

        /** Host-Pfad der Gast-Wurzel (`/`), solange eingewickelt wird; sonst `null`. */
        fun guestRoot(): String? = null
    }

    /** Aktiver Wrapper (von der App gesetzt, solange Ubuntu aktiv ist). */
    @Volatile
    var wrapper: Wrapper? = null

    /** Ob Befehle derzeit in einer anderen Umgebung laufen (Ubuntu). */
    val isWrapped: Boolean get() = wrapper != null

    /** Standard-`PATH` im Gast (Linux-Verzeichnisse). */
    val GUEST_PATH: List<String> = listOf("/usr/local/sbin", "/usr/local/bin", "/usr/sbin", "/usr/bin", "/sbin", "/bin")

    /** Host-Pfad der Gast-Wurzel, solange Befehle eingewickelt werden; sonst `null`. */
    fun guestRoot(): String? = wrapper?.guestRoot()

    /**
     * Sucht [program] wie eine Shell: absolute Pfade direkt, sonst in [path] und – in Ubuntu – in den
     * Linux-Verzeichnissen des Gasts (als Host-Pfade im Rootfs). Liefert den Host-Pfad oder `null`.
     */
    fun which(program: String, path: List<String>): String? {
        val root = guestRoot()
        val dirs = if (root == null) path else path + GUEST_PATH
        fun host(p: String) = if (root == null || p.startsWith(root)) p else root + p
        return if (program.startsWith("/")) {
            listOf(host(program), program).firstOrNull { File(it).let { f -> f.isFile && f.canExecute() } }
        } else {
            dirs.filter { it.isNotEmpty() }.map { File(host(it), program) }.firstOrNull { it.isFile && it.canExecute() }?.path
        }
    }

    /** Bereitet [command] für die aktive Umgebung vor. */
    fun prepare(command: List<String>, environment: Map<String, String> = emptyMap(), workingDirectory: File? = null): Prepared {
        val program = command.firstOrNull().orEmpty()
        if (program.startsWith("/system/") || program.startsWith("/apex/")) return Prepared(command, environment, workingDirectory)
        return wrapper?.wrap(command, environment, workingDirectory) ?: Prepared(command, environment, workingDirectory)
    }

    /**
     * `ProcessBuilder` für [command] mit zusätzlicher Umgebung [environment] (über die App-Umgebung gelegt bzw. bei
     * [clearEnvironment] allein) und [workingDirectory].
     */
    fun builder(
        command: List<String>,
        environment: Map<String, String> = emptyMap(),
        workingDirectory: File? = null,
        clearEnvironment: Boolean = false,
    ): ProcessBuilder {
        val p = prepare(command, environment, workingDirectory)
        return ProcessBuilder(p.command).apply {
            p.workingDirectory?.let { directory(it) }
            if (clearEnvironment) environment().clear()
            environment().putAll(p.environment)
        }
    }
}
