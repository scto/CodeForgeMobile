/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import android.content.Context
import com.codeforge.core.domain.model.DownloadStats
import com.codeforge.core.domain.model.SdkInstallEvent
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream

/**
 * Richtet Ubuntu 24.04 per PRoot ein (ohne Termux-Bootstrap):
 * 1. PRoot, libtalloc, libandroid-shmem als Termux-Pakete (zuerst aus dem eigenen APT-Repo, sonst aus Termux),
 *    SHA-256 aus dem APT-Index.
 * 2. Ubuntu Base (neueste 24.04.x für die Architektur) von cdimage.ubuntu.com, SHA-256 aus Canonicals SHA256SUMS.
 * 3. Entpacken (Symlinks, Hardlinks als Kopie, Rechte), Konfiguration (DNS, hosts, apt, Profil).
 * 4. Probelauf in PRoot und Basispakete per apt (ca-certificates, curl, xz-utils, unzip, zip, jq, git, file).
 */
internal class UbuntuInstaller(private val context: Context) {

    /** Fortschritt 0–100 mit Download-Stand; Abschluss mit [SdkInstallEvent.Success] oder [SdkInstallEvent.Error]. */
    fun install(): Flow<SdkInstallEvent> = flow {
        try {
            val arch = Arch.current()
            val base = UbuntuEnvironment.baseDir.apply { mkdirs() }
            installProot(arch)
            val tarball = File(base, "ubuntu-base.tar.gz")
            emitProgress(PCT_PROOT, "Suche Ubuntu 24.04 …")
            val (url, sha) = latestUbuntuBase(arch)
            download(url, tarball, PCT_PROOT, PCT_DOWNLOAD, "Ubuntu 24.04")
            emitProgress(PCT_DOWNLOAD, "Prüfe Prüfsumme …")
            check(sha256(tarball) == sha) { "SHA-256 von ${url.substringAfterLast('/')} passt nicht" }
            extractRootfs(tarball)
            tarball.delete()
            emitProgress(PCT_EXTRACT, "Konfiguriere Ubuntu …")
            UbuntuSetup.configure(UbuntuEnvironment.rootfs)
            emitProgress(PCT_CONFIG, "Starte Ubuntu zum Test …")
            smokeTest()
            installBasePackages()
            ScriptInstaller(context).installInto(UbuntuEnvironment.rootfs, guest = true)
            UbuntuEnvironment.markInstalled(url.substringAfterLast('/'))
            emit(SdkInstallEvent.Progress(FULL, "Ubuntu ist bereit"))
            emit(SdkInstallEvent.Success("ubuntu"))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            emit(SdkInstallEvent.Error(e))
        }
    }.flowOn(Dispatchers.IO)

    // ---------- PRoot ----------

    private suspend fun FlowCollector<SdkInstallEvent>.installProot(arch: Arch) {
        val dir = UbuntuEnvironment.prootDir
        if (UbuntuEnvironment.prootBin.isFile && File(dir, "libexec/proot/loader").isFile) return
        deleteTree(dir)
        PROOT_PACKAGES.forEachIndexed { i, name ->
            emitProgress(i * PCT_PROOT / PROOT_PACKAGES.size, "Lade $name …")
            val pkg = AptIndex.resolve(name, arch.termux) ?: error("Paket $name in keinem APT-Repo gefunden")
            val deb = File(UbuntuEnvironment.tmpDir.apply { mkdirs() }, "$name.deb")
            Http.save(pkg.url, deb)
            check(sha256(deb) == pkg.sha256) { "SHA-256 von $name passt nicht" }
            DebExtractor.extractUsr(deb, dir)
            deb.delete()
        }
        listOf("bin/proot", "libexec/proot/loader", "libexec/proot/loader32").map { File(dir, it) }
            .filter { it.isFile }
            .forEach { it.setExecutable(true, true) }
        check(UbuntuEnvironment.prootBin.isFile) { "proot fehlt nach dem Entpacken" }
    }

    // ---------- Ubuntu Base ----------

    private fun latestUbuntuBase(arch: Arch): Pair<String, String> {
        val (file, sha) = pickUbuntuBase(Http.text("$UBUNTU_BASE/SHA256SUMS"), arch.ubuntu)
            ?: error("Kein Ubuntu-Base-Archiv für ${arch.ubuntu} gefunden")
        return "$UBUNTU_BASE/$file" to sha
    }

    private suspend fun FlowCollector<SdkInstallEvent>.extractRootfs(tarball: File) {
        val target = UbuntuEnvironment.rootfs
        val tmp = File(target.parentFile, "rootfs.tmp")
        deleteTree(tmp)
        deleteTree(target)
        tmp.mkdirs()
        val total = tarball.length().coerceAtLeast(1)
        val counter = CountingStream(FileInputStream(tarball))
        var lastReport = 0L
        TarArchiveInputStream(GzipCompressorInputStream(counter.buffered())).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                currentCoroutineContext().ensureActive()
                RootfsTarWriter.write(tmp, entry, tar)
                if (counter.count - lastReport > REPORT_BYTES) {
                    lastReport = counter.count
                    val pct = PCT_DOWNLOAD + ((PCT_EXTRACT - PCT_DOWNLOAD) * counter.count / total).toInt()
                    emitProgress(pct, "Entpacke Ubuntu (${counter.count * FULL / total} %) …")
                }
            }
        }
        check(tmp.renameTo(target)) { "Rootfs konnte nicht verschoben werden" }
    }

    // ---------- Probelauf, Basispakete ----------

    private fun smokeTest() {
        val (code, out) = runGuest("echo cf-ok")
        check(code == 0 && out.contains("cf-ok")) { "PRoot startet nicht (Exit-Code $code): ${out.takeLast(LOG_TAIL)}" }
    }

    private suspend fun FlowCollector<SdkInstallEvent>.installBasePackages() {
        emitProgress(PCT_CONFIG + 1, "apt-get update …")
        val script = "set -e; apt-get update; DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends " +
            BASE_PACKAGES.joinToString(" ")
        val spec = UbuntuEnvironment.launchSpec(listOf("/bin/bash", "-c", script), UbuntuEnvironment.GUEST_HOME)
        val process = ProcessBuilder(spec.command).directory(File(spec.workingDirectory)).redirectErrorStream(true)
            .apply { environment().putAll(spec.processEnv) }
            .start()
        val tail = ArrayDeque<String>()
        var step = 0
        process.inputStream.bufferedReader().useLines { lines ->
            for (line in lines) {
                currentCoroutineContext().ensureActive()
                tail.addLast(line)
                if (tail.size > TAIL_LINES) tail.removeFirst()
                if (line.startsWith("Get:") || line.startsWith("Setting up") || line.startsWith("Unpacking")) step++
                val pct = (PCT_CONFIG + 1 + step / APT_STEPS_PER_PERCENT).coerceAtMost(FULL - 1)
                emit(SdkInstallEvent.Progress(pct, line.take(MESSAGE_MAX)))
            }
        }
        val code = process.waitFor()
        check(code == 0) { "apt-get fehlgeschlagen (Exit-Code $code):\n${tail.joinToString("\n")}" }
    }

    private fun runGuest(script: String): Pair<Int, String> {
        val spec = UbuntuEnvironment.launchSpec(listOf("/bin/sh", "-c", script), UbuntuEnvironment.GUEST_HOME)
        val process = ProcessBuilder(spec.command).directory(File(spec.workingDirectory)).redirectErrorStream(true)
            .apply { environment().putAll(spec.processEnv) }
            .start()
        val out = process.inputStream.bufferedReader().readText()
        return process.waitFor() to out
    }

    // ---------- Download ----------

    // Lädt [url] nach [dest]; Fortschritt [from]–[to] mit Größe, Geschwindigkeit (5-s-Fenster) und Restzeit.
    private suspend fun FlowCollector<SdkInstallEvent>.download(url: String, dest: File, from: Int, to: Int, label: String) {
        val connection = Http.open(url)
        val meter = DownloadMeter(connection.contentLengthLong, from, to, "Lade $label …")
        dest.parentFile?.mkdirs()
        connection.inputStream.use { input -> dest.outputStream().use { out -> copyReporting(input, out, meter) } }
        check(meter.complete) { "Download unvollständig: ${meter.done} von ${meter.total} Bytes" }
    }

    private suspend fun FlowCollector<SdkInstallEvent>.copyReporting(input: java.io.InputStream, out: java.io.OutputStream, meter: DownloadMeter) {
        val buffer = ByteArray(BUFFER)
        var n = input.read(buffer)
        while (n >= 0) {
            out.write(buffer, 0, n)
            meter.tick(n, System.currentTimeMillis())?.let {
                currentCoroutineContext().ensureActive()
                emit(it)
            }
            n = input.read(buffer)
        }
    }

    private suspend fun FlowCollector<SdkInstallEvent>.emitProgress(pct: Int, message: String) =
        emit(SdkInstallEvent.Progress(pct.coerceIn(0, FULL), message))

    companion object {
        private const val UBUNTU_BASE = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release"
        private val PROOT_PACKAGES = listOf("libandroid-shmem", "libtalloc", "proot")
        private val BASE_PACKAGES = listOf("ca-certificates", "curl", "xz-utils", "unzip", "zip", "jq", "git", "file")
        private const val PCT_PROOT = 6
        private const val PCT_DOWNLOAD = 55
        private const val PCT_EXTRACT = 85
        private const val PCT_CONFIG = 88
        private const val FULL = 100
        private const val REPORT_BYTES = 512 * 1024L
        private const val BUFFER = 64 * 1024
        private const val EMIT_INTERVAL_MS = 500L
        private const val LOG_TAIL = 400
        private const val TAIL_LINES = 30
        private const val MESSAGE_MAX = 160
        private const val APT_STEPS_PER_PERCENT = 6
    }
}
