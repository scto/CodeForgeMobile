// Plugin: ADB über WLAN
package com.codeforge.plugin.adbwireless

import java.io.File

/** Gerät aus `adb devices -l`. */
data class AdbDevice(val serial: String, val state: String, val model: String?) {
    /** Bereit für Befehle. */
    val online: Boolean get() = state == "device"
}

/** Dienst aus `adb mdns services` (Kopplung oder Verbindung). */
data class MdnsService(val name: String, val type: String, val host: String, val port: Int) {
    val pairing: Boolean get() = type.startsWith("_adb-tls-pairing")
    val connect: Boolean get() = type.startsWith("_adb-tls-connect")
}

/** Gefundene APK. */
data class ApkFile(val path: String, val label: String, val modified: Long)

/** Reine Logik: Ausgaben von adb lesen, Befehle bauen, APKs und Paketnamen finden. */
object Adb {

    private const val MAX_APKS = 20
    private val SKIP_DIRS = setOf(".git", ".gradle", "node_modules", "intermediates", "tmp", "kotlin")

    private val PORT = 1..65_535
    private val PAIR_CODE = Regex("""\d{6}""")
    private val APPLICATION_ID = Regex("""applicationId\s*=?\s*["']([\w.]+)["']""")

    /** Geräte aus `adb devices -l`. */
    fun parseDevices(output: String): List<AdbDevice> = output.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("List of devices") && !it.startsWith("*") }
        .mapNotNull { line ->
            val parts = line.split(Regex("""\s+"""))
            if (parts.size < 2) return@mapNotNull null
            val model = parts.drop(2).firstOrNull { it.startsWith("model:") }?.removePrefix("model:")?.replace('_', ' ')
            AdbDevice(parts[0], parts[1], model)
        }.toList()

    /** Dienste aus `adb mdns services`. */
    fun parseMdns(output: String): List<MdnsService> = output.lineSequence().mapNotNull { line ->
        val parts = line.trim().split(Regex("""\s+"""))
        val address = parts.lastOrNull() ?: return@mapNotNull null
        val type = parts.firstOrNull { it.startsWith("_adb-tls-") } ?: return@mapNotNull null
        val host = address.substringBeforeLast(':', "")
        val port = address.substringAfterLast(':').toIntOrNull()
        if (host.isEmpty() || port == null || port !in PORT) null else MdnsService(parts.first(), type, host, port)
    }.toList()

    /** Prüft Port und Kopplungscode; `null` = gültig, sonst Fehlertext. */
    fun validatePair(port: String, code: String): String? = when {
        port.toIntOrNull()?.let { it in PORT } != true -> "Port fehlt oder ist ungültig"
        !PAIR_CODE.matches(code.trim()) -> "Der Kopplungscode hat 6 Ziffern"
        else -> null
    }

    /** `adb pair host:port code`. */
    fun pairCommand(host: String, port: Int, code: String) = "adb pair ${q("$host:$port")} ${q(code.trim())}"

    /** `adb connect host:port`. */
    fun connectCommand(host: String, port: Int) = "adb connect ${q("$host:$port")}"

    /** `adb -s serial install …`. */
    fun installCommand(serial: String, apk: String, keepData: Boolean) =
        "adb -s ${q(serial)} install ${if (keepData) "-r " else ""}-t ${q(apk)}"

    /** Startet die Launcher-Activity von [packageName]. */
    fun launchCommand(serial: String, packageName: String) =
        "adb -s ${q(serial)} shell monkey -p ${q(packageName)} -c android.intent.category.LAUNCHER 1"

    /** Erfolgsmeldung von `adb pair`/`adb connect` erkannt. */
    fun succeeded(output: String): Boolean =
        output.contains("Successfully paired", ignoreCase = true) ||
            (output.contains("connected to", ignoreCase = true) && !output.contains("failed", ignoreCase = true))

    /** APKs unter `<modul>/build/outputs/apk/`, neueste zuerst. */
    fun findApks(root: File, limit: Int = MAX_APKS): List<ApkFile> = root.walkTopDown()
        .onEnter { it.name !in SKIP_DIRS }
        .filter { it.isFile && it.extension == "apk" && it.path.contains("${File.separator}outputs${File.separator}apk${File.separator}") }
        .map { ApkFile(it.absolutePath, it.relativeTo(root).path, it.lastModified()) }
        .sortedByDescending { it.modified }
        .take(limit)
        .toList()

    /** `applicationId` aus dem Build-Skript des Moduls, zu dem [apk] gehört. */
    fun applicationIdFor(apk: File): String? {
        val moduleDir = generateSequence(apk.parentFile) { it.parentFile }.firstOrNull { it.name == "build" }?.parentFile ?: return null
        return listOf("build.gradle.kts", "build.gradle").map { File(moduleDir, it) }.firstOrNull { it.isFile }
            ?.let { runCatching { it.readText() }.getOrNull() }
            ?.let { APPLICATION_ID.find(it)?.groupValues?.get(1) }
    }

    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"
}
