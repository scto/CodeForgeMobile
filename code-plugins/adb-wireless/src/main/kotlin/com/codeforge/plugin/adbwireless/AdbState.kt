// Plugin: ADB über WLAN
package com.codeforge.plugin.adbwireless

import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand des Bildschirms. */
data class AdbUiState(
    val devices: List<AdbDevice> = emptyList(),
    val services: List<MdnsService> = emptyList(),
    val apks: List<ApkFile> = emptyList(),
    val selectedSerial: String? = null,
    val busy: Boolean = false,
    val log: List<String> = emptyList(),
    val error: String? = null,
    val filters: List<LogcatFilter> = emptyList(),
)

/** Führt adb-Befehle in der Termux-Umgebung aus (Dispatchers.IO) und hält das Ergebnis. */
class AdbState(
    private val scope: CoroutineScope,
    private val context: PluginContext,
    private val projectRoot: () -> String?
) {
    private val _ui = MutableStateFlow(AdbUiState())
    /** Aktueller Zustand. */
    val ui: StateFlow<AdbUiState> = _ui.asStateFlow()

    private val filterFile = java.io.File(context.hostServices.homeDir, ".local/share/codeforge/logcat-filters.tsv")

    init {
        scope.launch {
            val list = withContext(Dispatchers.IO) { runCatching { Logcat.decode(filterFile.readText()) }.getOrDefault(emptyList()) }
            _ui.update { it.copy(filters = list) }
        }
    }

    /** Filter speichern (gleicher Name ersetzt). */
    fun saveFilter(filter: LogcatFilter) = storeFilters(_ui.value.filters.filterNot { it.name == filter.name } + filter)

    /** Filter löschen. */
    fun removeFilter(filter: LogcatFilter) = storeFilters(_ui.value.filters - filter)

    private fun storeFilters(list: List<LogcatFilter>) {
        _ui.update { it.copy(filters = list) }
        scope.launch(Dispatchers.IO) {
            runCatching { filterFile.apply { parentFile?.mkdirs() }.writeText(Logcat.encode(list)) }
        }
    }

    /** Host für Kopplung/Verbindung (Einstellung, Standard 127.0.0.1). */
    val host: String get() = context.settings().getString("host").trim().ifEmpty { DEFAULT_HOST }

    /** Geräte, mDNS-Dienste und APKs neu laden. */
    fun refresh() = work {
        val devices = Adb.parseDevices(run("adb devices -l").second)
        val services = Adb.parseMdns(run("adb mdns services").second)
        val apks = projectRoot()?.let { File(it) }?.takeIf { it.isDirectory }?.let { Adb.findApks(it) }.orEmpty()
        _ui.update { s ->
            s.copy(
                devices = devices, services = services, apks = apks,
                selectedSerial = s.selectedSerial?.takeIf { sel -> devices.any { it.serial == sel } }
                    ?: devices.firstOrNull { it.online }?.serial
            )
        }
    }

    /** Koppeln mit Port und 6-stelligem Code aus „Gerät mit Kopplungscode koppeln“. */
    fun pair(port: String, code: String) {
        Adb.validatePair(port, code)?.let { msg -> _ui.update { it.copy(error = msg) }; return }
        work {
            val (_, out) = run(Adb.pairCommand(host, port.trim().toInt(), code))
            if (!Adb.succeeded(out)) _ui.update { it.copy(error = "Kopplung fehlgeschlagen – Code und Port prüfen") }
        }
    }

    /** Verbinden mit dem Port aus „Kabelloses Debugging“ (IP-Adresse und Port). */
    fun connect(port: String) {
        val p = port.trim().toIntOrNull() ?: run { _ui.update { it.copy(error = "Port fehlt") }; return }
        work {
            val (_, out) = run(Adb.connectCommand(host, p))
            if (!Adb.succeeded(out)) _ui.update { it.copy(error = "Verbinden fehlgeschlagen – ist kabelloses Debugging an?") }
            refreshDevices()
        }
    }

    /** Alle WLAN-Verbindungen trennen. */
    fun disconnectAll() = work {
        run("adb disconnect")
        refreshDevices()
    }

    /** Gerät für Installieren und Logcat wählen. */
    fun select(serial: String) = _ui.update { it.copy(selectedSerial = serial) }

    /** Installiert [apk] auf dem gewählten Gerät und startet die App, wenn der Paketname bekannt ist. */
    fun install(apk: ApkFile, launch: Boolean = true) {
        val serial = _ui.value.selectedSerial ?: run { _ui.update { it.copy(error = "Kein Gerät verbunden") }; return }
        work {
            val keep = context.settings().getString("reinstall").toBooleanStrictOrNull() ?: true
            val (code, _) = run(Adb.installCommand(serial, apk.path, keep), INSTALL_TIMEOUT_S)
            val pkg = Adb.applicationIdFor(File(apk.path))
            if (code == 0 && launch && pkg != null) run(Adb.launchCommand(serial, pkg))
            if (code != 0) _ui.update { it.copy(error = "Installation fehlgeschlagen (Exit $code)") }
        }
    }

    /** Neueste APK des Projekts installieren und starten. */
    fun installLatest() = scope.launch {
        if (_ui.value.devices.isEmpty()) refresh().join()
        _ui.value.apks.firstOrNull()?.let { install(it) }
            ?: _ui.update { it.copy(error = "Keine APK gefunden – zuerst bauen (build/outputs/apk)") }
    }

    /** Fehlermeldung schließen. */
    fun dismissError() = _ui.update { it.copy(error = null) }

    private suspend fun refreshDevices() {
        val devices = Adb.parseDevices(run("adb devices -l").second)
        _ui.update { s -> s.copy(devices = devices, selectedSerial = s.selectedSerial ?: devices.firstOrNull { it.online }?.serial) }
    }

    private fun work(block: suspend () -> Unit) = scope.launch {
        _ui.update { it.copy(busy = true, error = null) }
        try {
            block()
        } finally {
            _ui.update { it.copy(busy = false) }
        }
    }

    // Führt [command] aus, schreibt Befehl und Ausgabe ins Protokoll; Rückgabe Exit-Code und Ausgabe.
    private suspend fun run(command: String, timeoutS: Long = TIMEOUT_S): Pair<Int, String> = withContext(Dispatchers.IO) {
        appendLog("$ $command")
        val result = runCatching {
            val spec = context.hostServices.buildShellCommand(command, projectRoot() ?: context.hostServices.homeDir)
            val process = ProcessBuilder(spec.command).directory(File(spec.workingDirectory)).redirectErrorStream(true)
                .also { it.environment().putAll(spec.processEnv) }.start()
            val out = StringBuilder()
            val reader = Thread { process.inputStream.bufferedReader().forEachLine { out.appendLine(it) } }.apply { start() }
            val finished = process.waitFor(timeoutS, TimeUnit.SECONDS)
            if (!finished) process.destroyForcibly()
            reader.join(JOIN_MS)
            (if (finished) process.exitValue() else TIMEOUT_EXIT) to out.toString()
        }.getOrElse { e -> FAILED_EXIT to "adb nicht ausführbar: ${e.message} (Paket android-tools installieren)" }
        result.second.lineSequence().filter { it.isNotBlank() }.forEach(::appendLog)
        result
    }

    private fun appendLog(line: String) = _ui.update { it.copy(log = (it.log + line).takeLast(MAX_LOG)) }

    private companion object {
        const val DEFAULT_HOST = "127.0.0.1"
        const val TIMEOUT_S = 20L
        const val INSTALL_TIMEOUT_S = 300L
        const val JOIN_MS = 2_000L
        const val TIMEOUT_EXIT = 124
        const val FAILED_EXIT = 127
        const val MAX_LOG = 300
    }
}
