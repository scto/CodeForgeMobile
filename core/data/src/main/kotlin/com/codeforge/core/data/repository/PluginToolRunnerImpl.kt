package com.codeforge.core.data.repository

import com.codeforge.core.domain.runtime.LinuxProcess
import com.codeforge.core.domain.extension.expand
import com.codeforge.core.common.io.ArchiveUtils
import com.codeforge.core.common.io.FileDownloader
import com.codeforge.core.common.io.HttpFileDownloader
import com.codeforge.core.common.io.Sha256Utils
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.DownloadArchive
import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.extension.RequirementContribution
import com.codeforge.core.domain.extension.RequirementManager
import com.codeforge.core.domain.extension.RequirementPolicy
import com.codeforge.core.domain.extension.ToolRunEvent
import com.codeforge.core.domain.extension.appliesTo
import com.codeforge.core.domain.extension.ToolchainRules
import com.codeforge.core.domain.extension.expandCommand
import com.codeforge.core.domain.extension.resolveToolchains
import com.codeforge.core.domain.extension.withSettings
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Startet Plugin-Werkzeuge und Installationen ohne Shell (Argumentliste) mit dem Termux-Environment.
 * Ausgabe (stdout+stderr) wird zeilenweise gestreamt; Abbruch des Flows beendet den Prozess.
 */
@Singleton
class PluginToolRunnerImpl internal constructor(
    private val contributionRepository: ContributionRepository,
    private val downloader: FileDownloader,
    /** Ordner der Download-Voraussetzungen (`${'$'}{deps}`). */
    private val depsDir: File,
    /** CPU-Architektur für `requires[].arch`; in Tests ersetzbar. */
    private val cpuArch: String = RequirementPolicy.currentArch(),
    /** settings.json/workspace.json: Programmpfade, Umgebung, PATH-Ordner. */
    private val ideConfig: () -> com.codeforge.core.domain.config.IdeConfig = { com.codeforge.core.domain.config.IdeConfig() },
    /** Ordner-Ebene (VS Code): Konfiguration für das Arbeitsverzeichnis eines Werkzeuglaufs. */
    private val ideConfigFor: (String) -> com.codeforge.core.domain.config.IdeConfig = { ideConfig() },
) : PluginToolRunner {

    /** Dispatcher für Ein-/Ausgabe; in Tests ersetzbar. */
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    /** Was die App für welches Plugin installiert hat (`${'$'}{deps}/.installed-by`). */
    internal val installedBy by lazy { InstalledByLedger(File(depsDir, InstalledByLedger.FILE_NAME)) }

    @Inject
    constructor(
        contributionRepository: ContributionRepository,
        downloader: HttpFileDownloader,
        config: com.codeforge.core.domain.config.IdeConfigRepository,
    ) : this(
        contributionRepository,
        downloader,
        File(TERMUX_PREFIX, RequirementPolicy.DEPS_SUBDIR),
        ideConfig = { config.config.value },
        ideConfigFor = { path -> config.configFor(path) },
    )

    override suspend fun missingRequirements(pluginId: String): List<RequirementContribution> =
        withContext(ioDispatcher) {
            contributionRepository.contributions.value.requires
                .filter { it.pluginId == pluginId }
                .map { it.item }
                .filter { it.appliesTo(cpuArch) && !isPresent(it) }
        }

    /** Ob die Voraussetzung erfüllt ist; Downloads zählen nur in der deklarierten Version (SHA-256). */
    internal fun isPresent(r: RequirementContribution): Boolean {
        val jdk = JDK_PACKAGE.matchEntire(r.name)?.groupValues?.get(1)
        val dir = File(depsDir, r.name)
        return when {
            // JDKs liegen parallel unter $PREFIX/lib/jvm; `java` im PATH sagt nichts über die Version (JDT LS braucht 21).
            jdk != null -> jdkInstalled(jdk)
            r.manager != RequirementManager.DOWNLOAD -> isAvailable(r.check)
            else -> (File(dir, r.check).exists() &&
                runCatching { File(dir, RequirementPolicy.SHA_MARKER).readText().trim() }.getOrNull() == r.sha256)
                // ältere Installationen ohne Verweis im PATH nachziehen
                .also { present -> if (present) linkProgram(r) }
        }
    }

    // Termux: $PREFIX/lib/jvm/java-N-openjdk; Ubuntu (PRoot): /usr/lib/jvm/java-N-openjdk-<arch> im Rootfs.
    private fun jdkInstalled(version: String): Boolean {
        if (File("$TERMUX_PREFIX/lib/jvm/java-$version-openjdk/bin/java").canExecute()) return true
        val root = LinuxProcess.guestRoot() ?: return false
        return File(root, "usr/lib/jvm").listFiles().orEmpty()
            .any { it.name.startsWith("java-$version-openjdk") && File(it, "bin/java").canExecute() }
    }

    override suspend fun releaseDownloads(pluginId: String) = withContext(ioDispatcher) { releaseDownloadsNow(pluginId) }

    private fun releaseDownloadsNow(pluginId: String) {
        val downloads = contributionRepository.contributions.value.requires
            .filter { it.item.manager == RequirementManager.DOWNLOAD && it.item.appliesTo(cpuArch) }
        val stillUsed = downloads.filter { it.pluginId != pluginId }.map { it.item.name }.toSet()
        downloads.filter { it.pluginId == pluginId && it.item.name !in stillUsed }
            .forEach { File(depsDir, it.item.name).deleteRecursively() }
        pruneLinks()
    }

    override fun install(requirements: List<RequirementContribution>, ownerId: String?): Flow<ToolRunEvent> = channelFlow {
        // Ein fehlgeschlagenes Programm bricht die übrigen nicht ab (z. B. Download klappt, Paket nicht); am Ende
        // meldet der erste Fehler den Exit-Code, die fehlgeschlagenen Namen stehen in der Ausgabe.
        var firstFailure: StreamResult? = null
        val failed = ArrayList<String>()
        for (r in requirements) {
            send(ToolRunEvent.Line("> ${r.manager.id} ${r.name}"))
            val res = installOne(r)
            if (res.exitCode != 0) {
                failed += r.name
                if (firstFailure == null) firstFailure = res
                continue
            }
            if (ownerId != null) installedBy.add(ownerId, r)
        }
        if (failed.isNotEmpty()) send(ToolRunEvent.Line("Nicht installiert: ${failed.joinToString()}"))
        send(ToolRunEvent.Finished(firstFailure?.exitCode ?: 0, firstFailure?.timedOut ?: false))
    }.reportedAs(IdeProgressKind.INSTALL, requirements.joinToString { it.name }).flowOn(ioDispatcher)

    override fun releaseRequirements(pluginId: String): Flow<ToolRunEvent> = channelFlow {
        val active = contributionRepository.contributions.value.requires
        val neededByOthers = active.filter { it.pluginId != pluginId }.map { InstalledByLedger.key(it.item) }.toSet()
        val removable = installedBy.release(pluginId).filter { it.key !in neededByOthers }
        for (entry in removable) {
            send(ToolRunEvent.Line("> remove ${entry.manager.id} ${entry.name}"))
            if (entry.manager == RequirementManager.DOWNLOAD) {
                File(depsDir, entry.name).deleteRecursively()
            } else {
                // Fehler (z. B. ein anderes Paket hängt davon ab) brechen nicht ab: dann bleibt das Paket einfach.
                stream(uninstallCommand(entry.manager, entry.name), File(TERMUX_HOME), INSTALL_TIMEOUT_SECONDS)
            }
        }
        // Ältere Installationen ohne Vermerk: ungenutzte Downloads wie bisher löschen.
        releaseDownloadsNow(pluginId)
        send(ToolRunEvent.Finished(0))
    }.reportedAs(IdeProgressKind.PLUGIN, "Entferne Voraussetzungen von $pluginId").flowOn(ioDispatcher)

    private suspend fun kotlinx.coroutines.channels.ProducerScope<ToolRunEvent>.installOne(r: RequirementContribution): StreamResult {
        if (r.manager == RequirementManager.DOWNLOAD) return StreamResult(downloadAndExtract(r))
        // npm/pip fehlen in einer frischen Umgebung (Termux wie Ubuntu): zuerst den Paketmanager selbst installieren.
        val prepared = ensureManager(r.manager)
        if (prepared.exitCode != 0) return prepared
        // Flutter/Rust kommen als Toolchain (mehrere hundert MB) – länger warten
        val timeout = if (r.name in TOOLCHAIN_PACKAGES) TOOLCHAIN_TIMEOUT_SECONDS else INSTALL_TIMEOUT_SECONDS
        return stream(installCommand(r), File(TERMUX_HOME), timeout, extraEnv = INSTALL_ENV)
    }

    // Stellt npm bzw. pip bereit (Pakete nodejs/python-pip; codeforge-env übersetzt die Namen für Ubuntu).
    private suspend fun kotlinx.coroutines.channels.ProducerScope<ToolRunEvent>.ensureManager(manager: RequirementManager): StreamResult {
        val missing = when (manager) {
            RequirementManager.NPM -> if (resolve("npm") == null) listOf("nodejs") else emptyList()
            RequirementManager.PIP -> when {
                resolve(PYTHON) == null -> listOf("python", PIP_PACKAGE)
                exitCodeOf(listOf(PYTHON, "-m", "pip", "--version")) != 0 -> listOf(PIP_PACKAGE)
                else -> emptyList()
            }
            else -> emptyList()
        }
        for (pkg in missing) {
            send(ToolRunEvent.Line("${manager.id} fehlt – installiere $pkg"))
            val res = stream(packageInstallCommand(pkg), File(TERMUX_HOME), INSTALL_TIMEOUT_SECONDS, extraEnv = INSTALL_ENV)
            if (res.exitCode != 0) return res
        }
        return StreamResult(0)
    }

    // Exit-Code ohne Ausgabe (Prüfungen wie `python3 -m pip --version`); -1, wenn das Programm fehlt.
    private fun exitCodeOf(command: List<String>): Int {
        val executable = resolve(command.first()) ?: return -1
        return runCatching {
            val process = LinuxProcess.builder(listOf(executable) + command.drop(1), termuxEnvironment(), File(TERMUX_HOME))
                .redirectErrorStream(true)
                .redirectInput(File("/dev/null"))
                .start()
            process.inputStream.bufferedReader().use { it.readText() }
            if (process.waitFor(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS)) process.exitValue() else -1.also { process.destroyForcibly() }
        }.getOrDefault(-1)
    }

    // dpkg -r entfernt nur dieses Paket und scheitert, wenn andere davon abhängen (apt-get remove nähme sie mit).
    private fun uninstallCommand(manager: RequirementManager, name: String): List<String> = when (manager) {
        RequirementManager.PKG -> listOf("dpkg", "-r", name)
        RequirementManager.NPM -> listOf("npm", "uninstall", "-g", name)
        RequirementManager.PIP -> listOf(PYTHON, "-m", "pip", "uninstall", "-y", name)
        RequirementManager.DOWNLOAD -> error("Downloads werden gelöscht, nicht deinstalliert")
    }

    // Ausgabefenster und Fortschrittsleiste: jede Zeile, Prozentangaben („42 %“) als Fortschritt, Ergebnis am Ende.
    private fun Flow<ToolRunEvent>.reportedAs(kind: IdeProgressKind, title: String): Flow<ToolRunEvent> = flow {
        val id = IdeProgressRegistry.begin(kind, title)
        var failed: Boolean? = null
        try {
            collect { event ->
                when (event) {
                    is ToolRunEvent.Line -> {
                        if (event.text.isNotBlank()) {
                            val percent = PERCENT.find(event.text)?.groupValues?.get(1)?.toIntOrNull()
                            IdeProgressRegistry.update(id, event.text, percent)
                            IdeProgressRegistry.log(id, event.text)
                        }
                    }
                    is ToolRunEvent.Finished -> {
                        failed = event.exitCode != 0
                        if (event.timedOut) IdeProgressRegistry.log(id, "Timeout", OutputLevel.ERROR)
                    }
                }
                emit(event)
            }
        } finally {
            IdeProgressRegistry.end(id, failed ?: true)
        }
    }

    override fun run(pluginId: String, toolId: String, projectDir: String, input: String): Flow<ToolRunEvent> = channelFlow {
        val active = contributionRepository.contributions.value
        val hit = active.tools.firstOrNull { it.pluginId == pluginId && it.item.id == toolId }
            ?: active.agentTools.firstOrNull { it.pluginId == pluginId && it.item.id == toolId }
                ?.let { com.codeforge.core.domain.extension.Resolved(it.pluginId, it.pluginDir, it.item.asTool()) }
        if (hit == null) {
            send(ToolRunEvent.Line("Werkzeug nicht gefunden: $pluginId/$toolId"))
            send(ToolRunEvent.Finished(-1))
            return@channelFlow
        }
        val dir = File(projectDir)
        if (!dir.isDirectory) {
            send(ToolRunEvent.Line("Projektverzeichnis nicht gefunden: $projectDir"))
            send(ToolRunEvent.Finished(-1))
            return@channelFlow
        }
        val expanded = hit.item.expandCommand(projectDir, hit.pluginDir, TERMUX_HOME, input)
        // API 6: Toolchains (Feld `toolchains` und `${'$'}{toolchain:<id>}`).
        val toolchains = contributionRepository.contributions.value.resolveToolchains(
            hit.item.toolchains + ToolchainRules.referencedIn(expanded), depsDir.absolutePath
        ) { File(it).exists() }
        if (!toolchains.isComplete) {
            send(ToolRunEvent.Line("Toolchain fehlt: ${toolchains.missing.joinToString()} – Plugin-Voraussetzungen installieren"))
            send(ToolRunEvent.Finished(127))
            return@channelFlow
        }
        val command = contributionRepository.withSettings(hit.pluginId, expanded.map(toolchains::expand))
        send(ToolRunEvent.Line("$ " + command.joinToString(" ")))
        val res = stream(command, dir, hit.item.timeoutSeconds.toLong(), toolchains.env)
        send(ToolRunEvent.Finished(res.exitCode, res.timedOut))
    }.flowOn(ioDispatcher)

    private data class StreamResult(val exitCode: Int, val timedOut: Boolean = false)

    /** Läuft [command] bis zum Ende/Timeout und sendet Zeilen; liefert den Exit-Code (-1 bei Timeout/Startfehler). */
    private suspend fun kotlinx.coroutines.channels.ProducerScope<ToolRunEvent>.stream(
        command: List<String>,
        workDir: File,
        timeoutSeconds: Long,
        extraEnv: Map<String, String> = emptyMap()
    ): StreamResult {
        var timedOut = false
        val program = command.first()
        // settings.json → tools.paths ersetzt das Programm (z. B. eigenes java); Ordner-Einstellungen des Arbeitsordners gehen vor.
        val folderConfig = ideConfigFor(workDir.path)
        val executable = resolve(folderConfig.toolPaths[program] ?: program, extraEnv["PATH"])
        if (executable == null) {
            send(ToolRunEvent.Line("Programm nicht gefunden: $program"))
            return StreamResult(127)
        }
        val process = try {
            // Aktive Linux-Umgebung: in Ubuntu eingewickelt (die Termux-Variablen entfernt der Wrapper im Gast).
            LinuxProcess.builder(listOf(executable) + command.drop(1), withExtraEnv(termuxEnvironment() + folderConfig.toolEnv, extraEnv), workDir)
                .redirectErrorStream(true)
                // stdin bleibt ein gültiger Deskriptor (/dev/null): ein geschlossener fd 0 verschiebt
                // die Nummern der von apt geöffneten Deskriptoren (fdsan-Abbruch, Exit 134).
                .redirectInput(File("/dev/null"))
                .start()
        } catch (e: Exception) {
            send(ToolRunEvent.Line("Start fehlgeschlagen: ${e.message}"))
            return StreamResult(-1)
        }
        val reader = launch {
            val br = process.inputStream.bufferedReader()
            // Abbruch/Timeout zerstört den Prozess und schließt dessen Ausgabe; das blockierte readLine() endet dann mit
            // InterruptedIOException – das ist das normale Ende, kein Fehler (früher: Absturz der App).
            try {
                while (true) {
                    val line = br.readLine() ?: break
                    send(ToolRunEvent.Line(line))
                }
            } catch (_: java.io.IOException) {
                // Ausgabe geschlossen
            }
        }
        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
            while (isActive && process.isAlive && System.nanoTime() < deadline) {
                process.waitFor(200, TimeUnit.MILLISECONDS)
            }
            if (process.isAlive) {
                timedOut = isActive
                process.destroyForcibly()
                process.waitFor(2, TimeUnit.SECONDS)
            }
            reader.join()
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
        return if (timedOut) StreamResult(-1, true) else StreamResult(runCatching { process.exitValue() }.getOrDefault(-1))
    }

    // Lädt, prüft die SHA-256 und entpackt nach ${deps}/<name> – erst in einen Nachbarordner, damit eine funktionierende
    // ältere Version bei Fehlern erhalten bleibt. Liefert den Exit-Code (0 = ok).
    private suspend fun kotlinx.coroutines.channels.ProducerScope<ToolRunEvent>.downloadAndExtract(r: RequirementContribution): Int {
        val url = r.url ?: return 2
        val sha = r.sha256 ?: return 2
        depsDir.mkdirs()
        val archive = File(depsDir, ".${r.name}.download")
        val staging = File(depsDir, ".${r.name}.new")
        val target = File(depsDir, r.name)
        var lastPercent = -1
        send(ToolRunEvent.Line(url))
        val result = runCatching {
            downloader.download(url, archive) { done, total ->
                val percent = if (total > 0) (done * 100 / total).toInt() else -1
                if (percent >= 0 && percent / 10 != lastPercent / 10) {
                    lastPercent = percent
                    trySend(ToolRunEvent.Line("$percent %"))
                }
            }.getOrThrow()
            check(Sha256Utils.verifySha256(archive, sha)) { "SHA-256 stimmt nicht: ${r.name}" }
            staging.deleteRecursively()
            staging.mkdirs()
            when (r.archive ?: DownloadArchive.FILE) {
                DownloadArchive.ZIP -> ArchiveUtils.extractZip(archive, staging).getOrThrow()
                DownloadArchive.TAR_GZ -> ArchiveUtils.extractTarGz(archive, staging).getOrThrow()
                DownloadArchive.TAR_XZ -> ArchiveUtils.extractTarXz(archive, staging).getOrThrow()
                DownloadArchive.FILE -> archive.copyTo(File(staging, r.check), overwrite = true)
            }
            if (r.stripTopDir) stripTopDir(staging)
            val main = File(staging, r.check)
            check(main.exists()) { "Nach dem Entpacken fehlt ${r.check}" }
            main.setExecutable(true, false)
            File(staging, RequirementPolicy.SHA_MARKER).writeText(sha)
            target.deleteRecursively()
            check(staging.renameTo(target)) { "Ordner ${target.name} konnte nicht ersetzt werden" }
            linkProgram(r)
        }
        archive.delete()
        staging.deleteRecursively()
        return result.fold(
            onSuccess = { send(ToolRunEvent.Line("✓ ${r.name}")); 0 },
            onFailure = { send(ToolRunEvent.Line("Download fehlgeschlagen: ${it.message}")); 1 }
        )
    }

    // Programm des Downloads in ${deps}/bin verlinken (PATH des Terminals), z. B. kmp-lsp. Bestehende fremde Dateien
    // bleiben; ein Verweis auf einen anderen Download gleichen Namens wird ersetzt.
    private fun linkProgram(r: RequirementContribution) {
        if (!RequirementPolicy.linksToPath(r.check)) return
        val program = File(File(depsDir, r.name), r.check)
        if (!program.isFile) return
        val bin = File(depsDir, RequirementPolicy.BIN_SUBDIR).apply { mkdirs() }
        val link = File(bin, program.name).toPath()
        if (java.nio.file.Files.isSymbolicLink(link) && runCatching { java.nio.file.Files.readSymbolicLink(link) }.getOrNull() == program.toPath()) return
        runCatching {
            if (java.nio.file.Files.isSymbolicLink(link)) java.nio.file.Files.delete(link)
            if (!java.nio.file.Files.exists(link)) java.nio.file.Files.createSymbolicLink(link, program.toPath())
        }
    }

    // Verweise in ${deps}/bin, deren Ziel fehlt (Download entfernt), löschen.
    private fun pruneLinks() {
        File(depsDir, RequirementPolicy.BIN_SUBDIR).listFiles().orEmpty()
            .filter { java.nio.file.Files.isSymbolicLink(it.toPath()) && !it.exists() }
            .forEach { it.delete() }
    }

    // Archiv mit genau einem obersten Ordner (z. B. kmp-lsp-termux-aarch64/): dessen Inhalt eine Ebene nach oben.
    private fun stripTopDir(dir: File) {
        val top = dir.listFiles().orEmpty().singleOrNull()?.takeIf { it.isDirectory } ?: return
        top.listFiles().orEmpty().forEach { child -> check(child.renameTo(File(dir, child.name))) { "Verschieben fehlgeschlagen: ${child.name}" } }
        top.delete()
    }

    private fun installCommand(r: RequirementContribution): List<String> = when (r.manager) {
        // Wie im Terminal: `codeforge-env pkg` aktualisiert die Paketlisten, kennt die „großen Pakete“ des
        // CodeForge-Repos und nutzt dessen apt-Einstellungen. Ein nackter `apt-get install` kennt das alles nicht.
        RequirementManager.PKG -> packageInstallCommand(r.name)
        RequirementManager.NPM -> listOf("npm", "install", "-g", r.name)
        RequirementManager.PIP -> listOf(PYTHON, "-m", "pip", "install", r.name)
        RequirementManager.DOWNLOAD -> error("Downloads laufen nicht über einen Paketmanager")
    }

    private fun packageInstallCommand(name: String): List<String> =
        if (resolve(ENV_SCRIPT) != null) listOf(ENV_SCRIPT, "pkg", name) else listOf("apt-get", "install", "-y", name)

    // [extraPath]: Suchpfad der Toolchains (API 6), wird zuerst durchsucht.
    // In Ubuntu (PRoot) sucht LinuxProcess zusätzlich in den Linux-Verzeichnissen des Rootfs.
    private fun resolve(program: String, extraPath: String? = null): String? =
        LinuxProcess.which(program, extraPath.orEmpty().split(':') + listOf("$TERMUX_PREFIX/bin") + System.getenv("PATH").orEmpty().split(':'))

    /** Ob das Programm im Termux-`bin` oder im `PATH` ausführbar ist. */
    internal fun isAvailable(program: String): Boolean = resolve(program) != null

    // termux-exec (wie im Terminal): Shebangs `#!/usr/bin/env …`/`#!/bin/sh` aus Fremd-SDKs (flutter, dart) funktionieren.
    private fun termuxEnvironment(): Map<String, String> = termuxExecPreload() + mapOf(
        "PREFIX" to TERMUX_PREFIX,
        "HOME" to TERMUX_HOME,
        "PATH" to (ideConfig().extraPath + listOf("$TERMUX_PREFIX/bin", System.getenv("PATH").orEmpty()))
            .filter { it.isNotEmpty() }
            .joinToString(":"),
        "LD_LIBRARY_PATH" to "$TERMUX_PREFIX/lib",
        "TMPDIR" to "$TERMUX_PREFIX/tmp",
        "LANG" to "en_US.UTF-8"
    ) + ideConfig().toolEnv

    // Zusätzliche Umgebung (z. B. Toolchains): PATH wird vorangestellt, alles andere ersetzt.
    private fun withExtraEnv(base: Map<String, String>, extra: Map<String, String>): Map<String, String> {
        val path = listOfNotNull(extra["PATH"], base["PATH"]).filter { it.isNotEmpty() }.joinToString(":")
        return base + extra + ("PATH" to path)
    }

    private fun termuxExecPreload(): Map<String, String> =
        listOf("libtermux-exec-ld-preload.so", "libtermux-exec.so").map { File("$TERMUX_PREFIX/lib", it) }
            .firstOrNull { it.isFile }
            ?.let { mapOf("LD_PRELOAD" to it.absolutePath) }
            .orEmpty()

    private companion object {
        const val ENV_SCRIPT = "codeforge-env"
        val JDK_PACKAGE = Regex("openjdk-(\\d+)")
        val PERCENT = Regex("(\\d{1,3}) ?%")
        private const val INSTALL_TIMEOUT_SECONDS = 900L
        private const val CHECK_TIMEOUT_SECONDS = 30L
        const val PYTHON = "python3"
        const val PIP_PACKAGE = "python-pip"

        // pip ab 23 verweigert sonst in Ubuntu 23.04+ (PEP 668) globale Installationen; ältere pip ignorieren die Variable.
        val INSTALL_ENV = mapOf("DEBIAN_FRONTEND" to "noninteractive", "PIP_BREAK_SYSTEM_PACKAGES" to "1")
        private const val TOOLCHAIN_TIMEOUT_SECONDS = 3600L
        const val TERMUX_PREFIX = "/data/data/com.codeforge.app/files/usr"
        const val TERMUX_HOME = "/data/data/com.codeforge.app/files/home"
        private val TOOLCHAIN_PACKAGES = setOf("flutter", "rust", "rust-analyzer")
    }
}
