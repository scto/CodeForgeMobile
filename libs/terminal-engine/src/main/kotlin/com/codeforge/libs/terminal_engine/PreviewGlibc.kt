package com.codeforge.libs.terminal_engine

import java.io.File
import java.net.InetAddress

/**
 * Linux-Laufzeit für die genaue Compose-Vorschau (Prototyp): glibc + Linux-JRE 21 unter `$PREFIX/opt/preview-glibc`,
 * installiert über `codeforge-env install preview-glibc`. Robolectrics native Laufzeit ist für glibc gebaut und lädt
 * nur in dieser Java-Umgebung, nicht im bionic-JDK von Termux.
 */
object PreviewGlibc {
    /** ID für `codeforge-env install`/`uninstall` (über [com.codeforge.core.domain.repository.SdkRepository]). */
    const val INSTALL_ID = "preview-glibc"

    /** Ungefähre Downloadgröße (glibc, gcc-libs, JRE) für die Anzeige. */
    const val DOWNLOAD_MB = 85

    /**
     * Hosts, von denen Robolectric seine `android-all`-JARs lädt (Maven Central, Google Maven). Maven Central leitet
     * große Dateien per 302 auf `gcp.mirrors.maven.org` um – fehlt dieser Name in der Hosts-Datei, scheitert der
     * Download mit `UnknownHostException`.
     */
    val REPOSITORY_HOSTS: List<String> = listOf(
        "repo1.maven.org",
        "repo.maven.apache.org",
        "gcp.mirrors.maven.org",
        "maven.google.com",
        "dl.google.com",
    )

    /** Startskript des Linux-JRE (`bin/java`) unter [prefix]. */
    fun java(prefix: String = TermuxEnvironment.prefix): File = File(prefix, "opt/preview-glibc/bin/java")

    /** Ob die Laufzeit installiert ist; nur auf arm64-Geräten möglich. */
    fun isInstalled(prefix: String = TermuxEnvironment.prefix): Boolean = java(prefix).canExecute()

    /** Ob das Gerät die Laufzeit nutzen kann (Linux-JRE und glibc gibt es hier nur für arm64). */
    fun isSupported(abis: List<String> = android.os.Build.SUPPORTED_64_BIT_ABIS.toList()): Boolean = "arm64-v8a" in abis

    /**
     * Systemeigenschaften für das Linux-JRE. Die glibc von Termux hat feste Termux-Pfade: `user.home` käme aus
     * `/data/data/com.termux/files/home`, `/tmp` aus dem Termux-Präfix, und DNS sucht `resolv.conf` dort (fehlt).
     * Daher: Home und Temp der App setzen und Namen über eine Hosts-Datei ([hostsFile]) auflösen.
     */
    fun systemProperties(home: String, tmpDir: File, hostsFile: File?): Map<String, String> = buildMap {
        put("user.home", home)
        put("java.io.tmpdir", tmpDir.absolutePath)
        hostsFile?.let { put("jdk.net.hosts.file", it.absolutePath) }
    }

    /**
     * Inhalt einer Hosts-Datei für [hosts], aufgelöst mit [resolve] (im App-Prozess, dort funktioniert DNS).
     * `null`, wenn kein Name aufgelöst wurde (offline) – dann helfen nur schon vorhandene JARs in `~/.m2`.
     */
    fun hostsFileContent(
        hosts: List<String> = REPOSITORY_HOSTS,
        resolve: (String) -> List<String> = { name -> InetAddress.getAllByName(name).map { it.hostAddress.orEmpty() } }
    ): String? {
        val lines = hosts.flatMap { host ->
            runCatching { resolve(host) }.getOrDefault(emptyList()).filter { it.isNotBlank() }.map { "$it $host" }
        }
        if (lines.isEmpty()) return null
        return (listOf("127.0.0.1 localhost", "::1 localhost") + lines).joinToString("\n", postfix = "\n")
    }
}
