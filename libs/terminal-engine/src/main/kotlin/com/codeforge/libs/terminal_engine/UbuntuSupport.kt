/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import android.os.Build
import android.system.Os
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import org.apache.commons.compress.archivers.ar.ArArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.tukaani.xz.XZInputStream

/** Geräte-Architektur in Termux- und Ubuntu-Schreibweise. */
internal enum class Arch(val termux: String, val ubuntu: String) {
    AARCH64("aarch64", "arm64"),
    ARM("arm", "armhf"),
    X86_64("x86_64", "amd64");

    companion object {
        /** Architektur des Geräts (erste unterstützte ABI). */
        fun current(): Arch = when (Build.SUPPORTED_ABIS.firstOrNull()) {
            "armeabi-v7a" -> ARM
            "x86_64" -> X86_64
            else -> AARCH64
        }
    }
}

/** Einfache HTTPS-Zugriffe mit Zeitlimits (folgt Weiterleitungen). */
internal object Http {
    private const val CONNECT_TIMEOUT = 30_000
    private const val READ_TIMEOUT = 120_000
    private const val MAX_REDIRECTS = 5
    private val REDIRECTS = setOf(301, 302, 303, 307, 308)

    /** Öffnet [url] (GET), folgt Weiterleitungen auch zwischen Hosts. */
    fun open(url: String): HttpURLConnection {
        var current = url
        repeat(MAX_REDIRECTS) {
            val c = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT
                readTimeout = READ_TIMEOUT
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CodeForgeMobile")
            }
            when (c.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    return c
                }
                in REDIRECTS -> {
                    current = URL(URL(current), c.getHeaderField("Location")).toString()
                    c.disconnect()
                }
                else -> {
                    error("HTTP ${c.responseCode}: $current")
                }
            }
        }
        error("Zu viele Weiterleitungen: $url")
    }

    /** Inhalt von [url] als Text. */
    fun text(url: String): String = open(url).inputStream.use { it.readBytes().decodeToString() }

    /** Speichert [url] nach [dest]. */
    fun save(url: String, dest: File) {
        dest.parentFile?.mkdirs()
        open(url).inputStream.use { input -> dest.outputStream().use { input.copyTo(it) } }
    }

}

/** Neueste Ubuntu-Base 24.04.x für [ubuntuArch] aus einer SHA256SUMS-Datei: (Dateiname, SHA-256) oder `null`. */
internal fun pickUbuntuBase(sums: String, ubuntuArch: String): Pair<String, String>? {
    val re = Regex("""([0-9a-f]{64}) \*?(ubuntu-base-24\.04(?:\.(\d+))?-base-${Regex.escape(ubuntuArch)}\.tar\.gz)""")
    val best = re.findAll(sums).maxByOrNull { it.groupValues[3].toIntOrNull() ?: 0 } ?: return null
    return best.groupValues[2] to best.groupValues[1]
}

/** SHA-256 einer Datei (hex, klein). */
internal fun sha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

/** Zählt gelesene Bytes (Fortschritt beim Entpacken). */
internal class CountingStream(input: InputStream) : FilterInputStream(input) {
    /** Bisher gelesen. */
    var count = 0L
        private set

    override fun read(): Int = super.read().also { if (it >= 0) count++ }

    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) count += it }

    override fun skip(n: Long): Long = super.skip(n).also { count += it }
}

/** Geschwindigkeit über ein gleitendes Fenster (Bytes pro Sekunde). */
internal class SpeedWindow(private val windowMs: Long = 5_000) {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    /** Neuer Messpunkt; liefert die aktuelle Geschwindigkeit. */
    fun add(nowMs: Long, bytes: Long): Long {
        samples.addLast(nowMs to bytes)
        while (samples.size > 1 && nowMs - samples.first().first > windowMs) samples.removeFirst()
        val (t0, b0) = samples.first()
        val dt = nowMs - t0
        return if (dt <= 0) 0 else (bytes - b0) * MILLIS / dt
    }

    private companion object {
        const val MILLIS = 1_000L
    }
}

/** Fortschritt eines Downloads (Ereignis höchstens alle 0,5 s). */
internal class DownloadMeter(val total: Long, private val from: Int, private val to: Int, private val message: String) {
    private val speed = SpeedWindow()
    private var lastEmit = 0L

    /** Bisher geladen. */
    var done = 0L
        private set

    /** Vollständig (oder Größe unbekannt). */
    val complete: Boolean get() = total <= 0 || done == total

    /** Zählt [bytes]; liefert alle 0,5 s ein Fortschrittsereignis. */
    fun tick(bytes: Int, nowMs: Long): com.codeforge.core.domain.model.SdkInstallEvent.Progress? {
        done += bytes
        if (nowMs - lastEmit < INTERVAL_MS) return null
        lastEmit = nowMs
        val bps = speed.add(nowMs, done)
        val eta = if (total > 0 && bps > 0) (total - done) / bps else -1
        val pct = if (total > 0) from + ((to - from) * done / total).toInt() else from
        return com.codeforge.core.domain.model.SdkInstallEvent.Progress(
            pct, message, com.codeforge.core.domain.model.DownloadStats(done, total.coerceAtLeast(0), bps, eta),
        )
    }

    private companion object {
        const val INTERVAL_MS = 500L
    }
}

/** Paket aus einem APT-Index. */
internal data class AptPackage(val name: String, val url: String, val sha256: String)

/**
 * Sucht Termux-Pakete in APT-Repos: zuerst im eigenen (Prefix `com.codeforge.app`), dann im offiziellen Termux-Repo.
 * Der Index kommt über HTTPS, die SHA-256 jedes Pakets steht darin.
 */
internal object AptIndex {
    private val REPOS = listOf(
        "https://scto.github.io/terminal-packages-codeforge",
        "https://packages-cf.termux.dev/apt/termux-main",
    )
    private val cache = mutableMapOf<String, Map<String, AptPackage>>()

    /** Paket [name] für [arch] (Termux-Schreibweise) oder `null`. */
    fun resolve(name: String, arch: String): AptPackage? = REPOS.firstNotNullOfOrNull { repo ->
        val index = synchronized(cache) {
            cache.getOrPut("$repo|$arch") { runCatching { parse(repo, Http.text("$repo/dists/stable/main/binary-$arch/Packages")) }.getOrDefault(emptyMap()) }
        }
        index[name]
    }

    /** Liest Stanzas `Package`, `Filename`, `SHA256`. */
    fun parse(repo: String, text: String): Map<String, AptPackage> = text.split("\n\n").mapNotNull { stanza ->
        val fields = stanza.lines().mapNotNull { line ->
            val i = line.indexOf(": ")
            if (i <= 0 || line.startsWith(" ")) null else line.substring(0, i) to line.substring(i + 2).trim()
        }.toMap()
        val name = fields["Package"] ?: return@mapNotNull null
        val file = fields["Filename"] ?: return@mapNotNull null
        val sha = fields["SHA256"] ?: return@mapNotNull null
        name to AptPackage(name, "$repo/$file", sha)
    }.toMap()
}

/** Entpackt den `usr`-Teil eines Termux-.deb (ar → data.tar.xz/.gz) nach [target] (ohne Doku/Header). */
internal object DebExtractor {
    private val SKIP = listOf("share/", "include/", "lib/pkgconfig/")

    /** Entpackt `…/files/usr/<rest>` nach `<target>/<rest>`. */
    fun extractUsr(deb: File, target: File) {
        ArArchiveInputStream(deb.inputStream().buffered()).use { ar ->
            val data = generateSequence { ar.nextEntry }.firstOrNull { it.name.startsWith("data.tar.") }
                ?: error("data.tar fehlt in ${deb.name}")
            val stream = if (data.name.endsWith(".gz")) GzipCompressorInputStream(ar) else XZInputStream(ar)
            val tar = TarArchiveInputStream(stream)
            generateSequence { tar.nextEntry }.forEach { e ->
                val rel = e.name.substringAfter("files/usr/", "")
                if (rel.isNotEmpty() && SKIP.none { rel.startsWith(it) }) RootfsTarWriter.write(target, e, tar, rel)
            }
        }
    }
}

/** Schreibt Tar-Einträge sicher in ein Zielverzeichnis (Pfad-Prüfung, Symlinks, Hardlinks als Kopie, Rechte). */
internal object RootfsTarWriter {
    private const val PERMS = 0b111_111_111
    private const val DIR_MODE = 0b111_101_101

    /** Schreibt [entry] (Inhalt aus [tar]) nach [root]/[rel]; Geräte-Dateien werden übersprungen. */
    fun write(root: File, entry: TarArchiveEntry, tar: TarArchiveInputStream, rel: String = entry.name) {
        val clean = rel.removePrefix("./").trimEnd('/')
        if (clean.isEmpty()) return
        val out = File(root, clean)
        require(out.canonicalPath.startsWith(root.canonicalPath)) { "Unsicherer Pfad im Archiv: $rel" }
        when {
            entry.isDirectory -> {
                out.mkdirs()
                chmod(out, entry.mode.takeIf { it != 0 } ?: DIR_MODE)
            }
            entry.isSymbolicLink -> {
                out.parentFile?.mkdirs()
                if (out.exists() || Files.isSymbolicLink(out.toPath())) out.delete()
                Os.symlink(entry.linkName, out.path)
            }
            entry.isLink -> {
                val src = File(root, entry.linkName.removePrefix("./"))
                out.parentFile?.mkdirs()
                if (src.isFile) Files.copy(src.toPath(), out.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            entry.isFile -> {
                out.parentFile?.mkdirs()
                if (Files.isSymbolicLink(out.toPath())) out.delete()
                out.outputStream().use { tar.copyTo(it) }
                chmod(out, entry.mode)
            }
            else -> {
                Unit // Geräte, FIFOs: in PRoot nicht nötig
            }
        }
    }

    private fun chmod(file: File, mode: Int) {
        runCatching { Os.chmod(file.path, (mode and PERMS) or ownerBits(file)) }
    }

    // Eigentümer muss lesen/schreiben dürfen (sonst kann die App eigene Dateien nicht mehr löschen).
    private fun ownerBits(file: File): Int = if (file.isDirectory) 0b111_000_000 else 0b110_000_000
}

/**
 * Löscht [file] rekursiv, ohne Symlinks zu folgen: Ein Link im Rootfs (z. B. auf `/sdcard`) wird nur selbst entfernt,
 * nie sein Ziel. `File.deleteRecursively()` folgt Links und darf hier nicht verwendet werden.
 */
internal fun deleteTree(file: File) {
    val path = file.toPath()
    if (Files.isSymbolicLink(path)) {
        file.delete()
        return
    }
    if (file.isDirectory) {
        runCatching { Os.chmod(file.path, 0b111_000_000) }
        file.listFiles()?.forEach { deleteTree(it) }
    }
    file.delete()
}

/** Grundkonfiguration des Rootfs für PRoot. */
internal object UbuntuSetup {
    private val APT_CONF = """
        APT::Sandbox::User "root";
        Acquire::Retries "3";
        Acquire::Languages "none";
        APT::Install-Recommends "false";
        Dpkg::Use-Pty "0";
    """.trimIndent() + "\n"

    private val PROFILE = """
        export ANDROID_HOME=/opt/android-sdk
        export ANDROID_SDK_ROOT=/opt/android-sdk
        export CODEFORGE_LINUX=ubuntu
    """.trimIndent() + "\n"

    /** DNS, hosts, apt, Profil mit SDK-Pfaden, /tmp, policy-rc.d. */
    fun configure(rootfs: File) {
        fun write(path: String, text: String, mode: Int = 0b110_100_100) {
            val f = File(rootfs, path)
            f.parentFile?.mkdirs()
            if (Files.isSymbolicLink(f.toPath()) || f.exists()) f.delete()
            f.writeText(text)
            runCatching { Os.chmod(f.path, mode) }
        }
        write("etc/resolv.conf", "nameserver 8.8.8.8\nnameserver 1.1.1.1\n")
        write("etc/hosts", "127.0.0.1 localhost\n::1 localhost ip6-localhost ip6-loopback\n")
        write("etc/apt/apt.conf.d/99codeforge", APT_CONF)
        write("etc/profile.d/codeforge.sh", PROFILE)
        write("usr/sbin/policy-rc.d", "#!/bin/sh\nexit 101\n", 0b111_101_101)
        listOf("tmp", "root", "opt/android-sdk", "var/tmp").forEach { File(rootfs, it).mkdirs() }
        runCatching { Os.chmod(File(rootfs, "tmp").path, 0b1_111_111_111) }
        runCatching { Os.chmod(File(rootfs, "var/tmp").path, 0b1_111_111_111) }
    }
}
