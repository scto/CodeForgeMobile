/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.shared.termux.TermuxConstants
import com.codeforge.shared.termux.shell.command.environment.CfLinuxEnvironment
import com.codeforge.shared.termux.shell.command.environment.TermuxDevEnvironment
import java.io.File

/**
 * Ubuntu 24.04 per PRoot als zweite Linux-Umgebung neben Termux. Liegt unter `files/ubuntu`:
 * `proot/` (PRoot, talloc, Loader aus Termux-Paketen), `rootfs/` (Ubuntu Base), `tmp/` (PROOT_TMP_DIR).
 *
 * Prozesse laufen als `proot … /usr/bin/env -u … <befehl>`: gemeinsamer Speicher (`/storage`, `/sdcard`) und der
 * App-Ordner sind unter denselben Pfaden eingebunden, Projektpfade gelten also innen wie außen.
 */
object UbuntuEnvironment {
    /** Gast-Pfad des Android-SDK (wie `codeforge-env` im Ubuntu-Modus). */
    const val GUEST_SDK = "/opt/android-sdk"

    /** Gast-Home. */
    const val GUEST_HOME = "/root"

    private const val MARKER = ".cf-installed"
    private const val ACTIVE_FILE = ".cfm-linux"

    private const val BIND = "--bind="
    private val JVM_PATH = Regex("""[^:\s]*/lib/jvm/java-(\d+)-openjdk(?:-[a-z0-9]+)?""")
    private val STRIP_ENV = listOf(
        "LD_LIBRARY_PATH", "LD_PRELOAD", "PROOT_LOADER", "PROOT_LOADER_32", "PROOT_TMP_DIR", "PREFIX",
        "TERMUX_VERSION", "BOOTCLASSPATH", "DEX2OATBOOTCLASSPATH", "SYSTEMSERVERCLASSPATH",
    )

    // Ersatz für /proc-Dateien, die Android Apps nicht lesen lässt (wie proot-distro).
    private val FAKE_PROC = listOf(
        "loadavg" to "0.12 0.07 0.02 2/165 765\n",
        "stat" to """
            cpu  1957 0 2877 93280 262 342 254 87 0 0
            ctxt 140223
            btime 1680020856
            processes 772
            procs_running 2
            procs_blocked 0
        """.trimIndent() + "\n",
        "uptime" to "5400.00 21600.00\n",
        "version" to "Linux version 6.2.1-codeforge (codeforge@localhost) #1 SMP PREEMPT\n",
        "vmstat" to """
            nr_free_pages 136341
            nr_inactive_anon 25463
            nr_active_anon 3044
        """.trimIndent() + "\n",
    )

    @Volatile
    private var cachedActive: LinuxDistro? = null

    /** Wurzel aller Ubuntu-Dateien. */
    val baseDir: File get() = File(TermuxConstants.TERMUX_FILES_DIR_PATH, "ubuntu")

    /** Ubuntu-Rootfs. */
    val rootfs: File get() = File(baseDir, "rootfs")

    /** PRoot mit Bibliotheken und Loader. */
    val prootDir: File get() = File(baseDir, "proot")

    /** Programm `proot`. */
    val prootBin: File get() = File(prootDir, "bin/proot")

    /** Temporärer Ordner für PRoot selbst. */
    val tmpDir: File get() = File(baseDir, "tmp")

    /** Host-Pfad des SDK im Rootfs (für Dateiprüfungen der App). */
    val hostSdkRoot: String get() = File(rootfs, GUEST_SDK.removePrefix("/")).path

    /** Gewählte Umgebung (Datei `files/.cfm-linux`, synchron lesbar für jeden Prozessstart). */
    var active: LinuxDistro
        get() = cachedActive ?: read().also { cachedActive = it }
        set(value) {
            runCatching { File(TermuxConstants.TERMUX_FILES_DIR_PATH, ACTIVE_FILE).writeText(value.name) }
            cachedActive = value
            CfLinuxEnvironment.invalidate()
        }

    /** Ubuntu ist gewählt und eingerichtet – nur dann laufen Prozesse in Ubuntu. */
    val isActive: Boolean get() = CfLinuxEnvironment.isUbuntu() && prootBin.isFile

    /** Ob PRoot und das Rootfs vollständig eingerichtet sind. */
    fun isInstalled(): Boolean = File(rootfs, MARKER).isFile && prootBin.isFile

    /** Markiert die Einrichtung als abgeschlossen. */
    internal fun markInstalled(version: String) {
        File(rootfs, MARKER).writeText(version)
        CfLinuxEnvironment.invalidate()
    }

    private fun read(): LinuxDistro = runCatching {
        LinuxDistro.valueOf(File(TermuxConstants.TERMUX_FILES_DIR_PATH, ACTIVE_FILE).readText().trim())
    }.getOrDefault(LinuxDistro.TERMUX)

    /** PATH im Gast (SDK-Werkzeuge nach den Systempfaden). */
    fun guestPath(extraPath: List<String> = emptyList()): String = (
        extraPath + listOf(
            "/usr/local/sbin", "/usr/local/bin", "/usr/sbin", "/usr/bin", "/sbin", "/bin",
            "$GUEST_SDK/cmdline-tools/latest/bin", "$GUEST_SDK/platform-tools",
        )
        ).joinToString(":")

    /**
     * Startbeschreibung für [command] in Ubuntu mit der Umgebung [env] der Aufrufer (JAVA_HOME, GRADLE_OPTS … gehen
     * in den Gast). [workingDirectory] ist innen und außen gleich (eingebunden); das Termux-Home wird zu `/root`.
     * Programme im Rootfs (Host-Pfad) werden zu Gast-Pfaden.
     */
    fun wrap(command: List<String>, callerEnv: Map<String, String>, workingDirectory: String?): ShellLaunchSpec {
        val env = fixJvmPaths(callerEnv)
        val cwd = workingDirectory?.takeIf { it.isNotBlank() && it != TermuxConstants.TERMUX_HOME_DIR_PATH && File(it).isDirectory }
            ?: GUEST_HOME
        val program = command.firstOrNull()?.let(::guestProgram)
        val full = prootArgs(cwd) + guestEnvArgs(env) + listOfNotNull(program) + command.drop(1)
        baseDir.mkdirs()
        return ShellLaunchSpec(full, env + prootProcessEnv(), baseDir.path)
    }

    /**
     * Plugins und Einstellungen nennen oft den Termux-Pfad eines JDK (`$PREFIX/lib/jvm/java-21-openjdk`, auch als
     * `~/../usr/…`). In Ubuntu heißt er `/usr/lib/jvm/java-21-openjdk-<arch>`: nicht vorhandene JDK-Pfade in Werten
     * werden durch das JDK derselben Version der aktiven Umgebung ersetzt.
     */
    fun fixJvmPaths(env: Map<String, String>): Map<String, String> = env.mapValues { (_, value) ->
        if ("/lib/jvm/java-" !in value) {
            value
        } else {
            JVM_PATH.replace(value) { m ->
                val path = File(m.value).normalize()
                if (path.isDirectory) m.value else TermuxDevEnvironment.getJdkHome(m.groupValues[1])
            }
        }
    }

    /** Wie [wrap] mit Standard-Umgebung (Installer, Terminal). */
    fun launchSpec(command: List<String>, workingDirectory: String, extraPath: List<String> = emptyList()): ShellLaunchSpec =
        wrap(command, mapOf("PATH" to guestPath(extraPath)), workingDirectory)

    /** Host-Pfad im Rootfs → Gast-Pfad; Termux-Programme (`$PREFIX/bin/x`) → `/usr/bin/x`. */
    fun guestProgram(program: String): String {
        val root = rootfs.path
        return when {
            program.startsWith("$root/") -> program.removePrefix(root)
            program.startsWith(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/") ->
                "/usr/bin/" + program.removePrefix(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/")
            else -> program
        }
    }

    /** Umgebung des `proot`-Prozesses selbst (Bibliotheken und Loader aus [prootDir]). */
    fun prootProcessEnv(): Map<String, String> {
        tmpDir.mkdirs()
        val env = linkedMapOf(
            "LD_LIBRARY_PATH" to File(prootDir, "lib").path,
            "PROOT_TMP_DIR" to tmpDir.path,
            "PROOT_LOADER" to File(prootDir, "libexec/proot/loader").path,
        )
        File(prootDir, "libexec/proot/loader32").takeIf { it.isFile }?.let { env["PROOT_LOADER_32"] = it.path }
        return env
    }

    /** Argumente für `proot` bis einschließlich Rootfs und Bindungen (wie proot-distro). */
    fun prootArgs(guestCwd: String): List<String> = buildList {
        fun bind(spec: String) = add(BIND + spec)
        add(prootBin.path)
        add("--kill-on-exit")
        add("--link2symlink")
        add("-0")
        add("--rootfs=${rootfs.path}")
        add("--cwd=$guestCwd")
        listOf(
            "/dev", "/proc", "/sys", "/proc/self/fd:/dev/fd", "/proc/self/fd/0:/dev/stdin",
            "/proc/self/fd/1:/dev/stdout", "/proc/self/fd/2:/dev/stderr", "/dev/urandom:/dev/random",
            "${rootfs.path}/tmp:/dev/shm",
        ).forEach { bind(it) }
        listOf("/storage", "/system", "/apex", TermuxConstants.TERMUX_FILES_DIR_PATH)
            .filter { File(it.substringBefore(':')).exists() }
            .forEach { bind(it) }
        File("/storage/emulated/0").takeIf { it.exists() }?.let { bind("${it.path}:/sdcard") }
        fakeProcBindings().forEach { bind(it) }
    }

    // Android verbietet einigen Apps das Lesen von /proc/stat usw.; wie proot-distro werden Ersatzdateien eingebunden.
    private fun fakeProcBindings(): List<String> = FAKE_PROC.mapNotNull { (name, content) ->
        val real = File("/proc/$name")
        if (runCatching { real.readText().isNotEmpty() }.getOrDefault(false)) return@mapNotNull null
        val fake = File(baseDir, "proc/$name")
        runCatching {
            fake.parentFile?.mkdirs()
            if (!fake.isFile) fake.writeText(content)
        }
        "${fake.path}:/proc/$name"
    }

    // Gast-Umgebung: Host-Variablen, die glibc-Programmen schaden, entfernen; PATH mit Gast-Pfaden zuerst,
    // Linux-Standardwerte nur, wo der Aufrufer nichts setzt.
    private fun guestEnvArgs(env: Map<String, String>): List<String> = buildList {
        add("/usr/bin/env")
        STRIP_ENV.forEach { add("-u"); add(it) }
        val callerPath = env["PATH"].orEmpty().split(':').filter { it.isNotBlank() && !it.startsWith("/system") }
        add("PATH=" + (guestPath() .split(':') + callerPath).distinct().joinToString(":"))
        add("TMPDIR=/tmp")
        if (env["HOME"].isNullOrBlank()) add("HOME=$GUEST_HOME")
        if (env["LANG"].isNullOrBlank()) add("LANG=C.UTF-8")
        if (env["TERM"].isNullOrBlank()) add("TERM=xterm-256color")
        if (env["ANDROID_HOME"].isNullOrBlank()) add("ANDROID_HOME=$GUEST_SDK")
        if (env["ANDROID_SDK_ROOT"].isNullOrBlank()) add("ANDROID_SDK_ROOT=$GUEST_SDK")
        add("USER=root")
        add("CODEFORGE_LINUX=ubuntu")
    }
}
