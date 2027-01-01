/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 *
 * Pfade und Prozessumgebung des Termux-Bootstraps. Ersetzt die frühere PRoot-Rootfs-
 * Umgebung vollständig: Es gibt genau EINEN Prefix (kein Multi-Distro).
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.shared.termux.TermuxConstants
import com.codeforge.shared.termux.shell.command.environment.CfLinuxEnvironment
import com.codeforge.shared.termux.shell.command.environment.TermuxDevEnvironment
import com.codeforge.core.domain.repository.LinuxDistro
import java.io.File

/**
 * [command] an `ProcessBuilder(command)` übergeben, [processEnv] auf dessen `environment()`
 * anwenden, [workingDirectory] als `directory(...)` setzen.
 */
data class ShellLaunchSpec(
    val command: List<String>,
    val processEnv: Map<String, String>,
    val workingDirectory: String,
)

/** Pfade und Umgebungsvariablen der Termux-Umgebung (Prefix, Home, SDK, Shell). */
object TermuxEnvironment {
    const val SDK_SCRIPT_NAME = "codeforge-env"

    /** Termux-`$PREFIX`. */
    val prefix: String get() = CfLinuxEnvironment.prefix()
    /** Termux-`$HOME`. */
    val home: String get() = TermuxConstants.TERMUX_HOME_DIR_PATH

    /** ANDROID_HOME — muss mit `SDK_ROOT` in assets/codeforge-env übereinstimmen. */
    val sdkRoot: String get() = TermuxDevEnvironment.getSdkRoot()
    /** `GRADLE_USER_HOME` (`$HOME/.gradle`). */
    val gradleUserHome: String get() = TermuxDevEnvironment.getGradleUserHome()
    /** Init-Skripte, die Gradle für jeden Build lädt (`$GRADLE_USER_HOME/init.d`). */
    val gradleInitDir: String get() = "$gradleUserHome/init.d"
    /** `ANDROID_USER_HOME` (`$HOME/.android`, u. a. `debug.keystore`). */
    val androidUserHome: String get() = TermuxDevEnvironment.getAndroidUserHome()
    /** aapt2 aus dem Termux-Paket `aapt2` (Rückfall ohne build-tools). */
    /** Kotlin-Compiler-Verzeichnisse der aktiven Umgebung: Termux `$PREFIX/opt/kotlin`, Ubuntu `/opt/codeforge/kotlinc`. */
    val kotlinHome: File get() =
        if (UbuntuEnvironment.isActive) File(UbuntuEnvironment.rootfs, "opt/codeforge/kotlinc") else File(prefix, "opt/kotlin")

    val termuxAapt2: String get() = "$prefix/bin/aapt2"
    /** Pfad des SDK-Skripts `codeforge-env`. */
    val sdkScriptPath: String get() =
        if (UbuntuEnvironment.isActive) "$prefix/local/bin/$SDK_SCRIPT_NAME" else "${TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH}/$SDK_SCRIPT_NAME"
    /** Pfad der Bash. */
    val bashPath: String get() = "$prefix/bin/bash"

    /**
     * Ob die aktive Linux-Umgebung bereit ist: bei Ubuntu (PRoot) das Rootfs, sonst das Termux-Bootstrap.
     * Nur für Termux selbst: [isTermuxInstalled].
     */
    fun isBootstrapInstalled(): Boolean = if (UbuntuEnvironment.active == LinuxDistro.UBUNTU) {
        UbuntuEnvironment.isInstalled()
    } else {
        isTermuxInstalled()
    }

    /** Ob das Termux-Bootstrap installiert ist (Bash vorhanden). */
    fun isTermuxInstalled(): Boolean = File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "bash").isFile

    /** Basis-Umgebung der Termux-Shell; [extraPath] wird dem PATH vorangestellt. */
    fun environment(extraPath: List<String> = emptyList(), systemPath: String = System.getenv("PATH").orEmpty()): Map<String, String> {
        if (UbuntuEnvironment.isActive) return ubuntuEnvironment(extraPath)
        // $PREFIX/tmp fehlt in frischen Bootstraps; Gradle/JVM brechen sonst ab
        // ("java.io.tmpdir is set to a directory that doesn't exist").
        runCatching { File(TermuxConstants.TERMUX_TMP_PREFIX_DIR_PATH).mkdirs() }
        val path = (extraPath + TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + systemPath + TermuxDevEnvironment.getSdkPathEntries())
            .filter { it.isNotEmpty() }.joinToString(":")
        val env = linkedMapOf<String, String>(
            "PREFIX" to prefix,
            "HOME" to home,
            "TMPDIR" to TermuxConstants.TERMUX_TMP_PREFIX_DIR_PATH,
            "PATH" to path,
            "LD_LIBRARY_PATH" to TermuxConstants.TERMUX_LIB_PREFIX_DIR_PATH,
            "LANG" to "en_US.UTF-8",
            "TERM" to "xterm-256color",
        )
        // termux-exec wie in der Terminal-Sitzung (login): leitet Shebangs wie `#!/usr/bin/env bash` und `#!/bin/sh`
        // auf $PREFIX um. Ohne ihn starten Skripte aus Fremd-SDKs (flutter, dart, gradlew von `flutter create`) aus
        // App-Prozessen nicht („Cannot run program … error=2“).
        termuxExecPreload()?.let { env["LD_PRELOAD"] = it }
        // ANDROID_HOME, ANDROID_SDK_ROOT, ANDROID_USER_HOME, GRADLE_USER_HOME, JAVA_HOME, SYSROOT, PROJECTS,
        // TERMUX_PKG_NO_MIRROR_SELECT – dieselbe Quelle wie die Termux-Shell (AndroidIDE Environment.putEnvironment).
        TermuxDevEnvironment.putEnvironment(env, false)
        return env
    }

    // Ubuntu (PRoot): Linux-Pfade im Gast, SDK/JDK als Host-Pfade im Rootfs (innen wie außen gültig).
    private fun ubuntuEnvironment(extraPath: List<String>): Map<String, String> {
        val env = linkedMapOf(
            "HOME" to home.also { runCatching { File(it).mkdirs() } },
            "TMPDIR" to "/tmp",
            "PATH" to UbuntuEnvironment.guestPath(extraPath + TermuxDevEnvironment.getSdkPathEntries()),
            "LANG" to "C.UTF-8",
            "TERM" to "xterm-256color",
            "CODEFORGE_LINUX" to "ubuntu",
        )
        TermuxDevEnvironment.putEnvironment(env, false)
        env.remove("TERMUX_PKG_NO_MIRROR_SELECT")
        return env
    }

    /** Bibliothek von termux-exec (wie `login` sie setzt) oder `null`, wenn das Paket fehlt. */
    fun termuxExecPreload(): String? =
        listOf("libtermux-exec-ld-preload.so", "libtermux-exec.so")
            .map { File(TermuxConstants.TERMUX_LIB_PREFIX_DIR_PATH, it) }
            .firstOrNull { it.isFile }
            ?.absolutePath

    /**
     * Im Editor geöffnetes Projekt (`null` beim Schließen): neue Shells starten dort und bekommen
     * `CODEFORGE_PROJECT` (Terminal, kompaktes Terminal, Skripte über [environment]).
     */
    fun setActiveProject(root: String?) = TermuxDevEnvironment.setActiveProject(root)

    /** `bash -lc "<script>"` — Login-Shell, damit `profile.d/codeforge-android.sh` (JAVA_HOME …) gilt. */
    fun launchSpec(
        command: List<String>,
        workingDirectory: String = home,
        extraPath: List<String> = emptyList(),
    ): ShellLaunchSpec = if (UbuntuEnvironment.isActive) {
        // Ubuntu (PRoot): dieselben Aufrufe laufen im Rootfs.
        UbuntuEnvironment.wrap(command, environment(extraPath), workingDirectory)
    } else {
        ShellLaunchSpec(command, environment(extraPath), workingDirectory)
    }

    /** Startbeschreibung für ein Shell-Skript über `bash -lc`. */
    fun shellScriptSpec(script: String, workingDirectory: String = home): ShellLaunchSpec =
        launchSpec(listOf(bashPath, "-lc", script), workingDirectory)

    /** JDK-Home eines Termux-`openjdk-N`-Pakets. */
    fun jdkHome(version: String): String = TermuxDevEnvironment.getJdkHome(version)
}
