// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.StorePluginSetup
import com.codeforge.core.domain.model.DownloadStats
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.core.domain.runtime.IdeActivityRegistry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Stand der Installation; [finished] = Warteschlange abgearbeitet (auch mit Fehlern). */
@Immutable
data class InstallRun(
    val queue: List<QueueItem> = emptyList(),
    val log: List<String> = emptyList(),
    val running: Boolean = false,
    val finished: Boolean = false,
)

/**
 * Arbeitet die Installations-Warteschlange unabhängig vom Bildschirm ab: eigener Prozess-Scope (überlebt das Verlassen
 * des Onboardings), angemeldet bei [IdeActivityRegistry] – der Vordergrunddienst der App hält den Prozess damit auch im
 * Hintergrund am Leben und zeigt Fortschritt, Geschwindigkeit und Restzeit in seiner Benachrichtigung.
 */
@Singleton
class SetupInstaller @Inject constructor(
    private val sdkRepository: SdkRepository,
    private val storePlugins: StorePluginSetup,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _run = MutableStateFlow(InstallRun())
    private var job: Job? = null

    /** Aktueller Stand (für Oberfläche und Benachrichtigung). */
    val run: StateFlow<InstallRun> = _run.asStateFlow()

    /** Startet [queue]; eine laufende Installation wird nicht ersetzt. */
    fun start(queue: List<QueueItem>) {
        if (job?.isActive == true) return
        _run.value = InstallRun(queue = queue)
        launch()
    }

    /** Fehlgeschlagene Einträge erneut einreihen und starten. */
    fun retryFailed() {
        if (job?.isActive == true) return
        _run.update { r ->
            r.copy(
                finished = false,
                queue = r.queue.map { if (it.state == QueueState.FAILED) it.copy(state = QueueState.PENDING, percent = 0, message = "") else it },
            )
        }
        launch()
    }

    /** Bricht ab; offene Einträge bleiben wartend. */
    fun cancel() {
        job?.cancel()
        job = null
        _run.update { r ->
            r.copy(
                running = false,
                queue = r.queue.map {
                    if (it.state == QueueState.RUNNING) it.copy(state = QueueState.PENDING, percent = 0, download = null) else it
                },
            )
        }
    }

    /** Vergisst eine beendete Installation (nach „Loslegen“). */
    fun clear() {
        if (job?.isActive != true) _run.value = InstallRun()
    }

    private fun launch() {
        job = scope.launch {
            val activity = IdeActivityRegistry.begin(Res.string(R.string.ob_install_preparing))
            _run.update { it.copy(running = true) }
            try {
                while (true) {
                    val item = _run.value.queue.firstOrNull { it.state == QueueState.PENDING } ?: break
                    install(item, activity)
                }
                _run.update { it.copy(finished = true) }
            } finally {
                _run.update { it.copy(running = false) }
                IdeActivityRegistry.end(activity)
            }
        }
    }

    private suspend fun install(item: QueueItem, activity: Long) {
        setItem(item.id) { it.copy(state = QueueState.RUNNING, percent = 0, message = "", download = null) }
        log("== ${Res.string(item.key.title)} ${item.version} ==")
        notify(activity, item, null)
        var failed: String? = null
        try {
            // Sprach-Suiten kommen aus dem Store (samt Sprachserver), alles andere über codeforge-env.
            val events = if (item.key.plugin != null) storePlugins.install(item.id) else sdkRepository.installSdkTool(item.id)
            events.collect { ev ->
                when (ev) {
                    is SdkInstallEvent.Progress -> {
                        setItem(item.id) { it.copy(percent = ev.percent.coerceIn(0, FULL), message = ev.message, download = ev.download) }
                        if (ev.message.isNotBlank() && ev.download == null) log(ev.message)
                        notify(activity, item, ev.download)
                    }
                    is SdkInstallEvent.Success -> {
                        Unit
                    }
                    is SdkInstallEvent.Error -> {
                        failed = ev.exception.message ?: Res.string(R.string.ob_install_failed)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            failed = e.message ?: Res.string(R.string.ob_install_failed)
        }
        val error = failed
        setItem(item.id) {
            if (error == null) {
                it.copy(state = QueueState.DONE, percent = FULL, message = "", download = null)
            } else {
                it.copy(state = QueueState.FAILED, message = error, download = null)
            }
        }
        if (error != null) log("! $error")
    }

    // Text der Benachrichtigung: „Einrichtung 3/9: JDK 21 · 3.2 MB/s · noch 0:23“.
    private fun notify(activity: Long, item: QueueItem, download: DownloadStats?) {
        val queue = _run.value.queue
        val position = queue.indexOfFirst { it.id == item.id } + 1
        val name = Res.string(item.key.title) + if (SetupPlan.showsVersion(item.version)) " ${item.version}" else ""
        val speed = download?.let { DownloadFormat.short(it) }?.let { " · $it" }.orEmpty()
        IdeActivityRegistry.rename(activity, Res.string(R.string.ob_install_notification, position, queue.size, name) + speed)
    }

    private fun setItem(id: String, change: (QueueItem) -> QueueItem) =
        _run.update { r -> r.copy(queue = r.queue.map { if (it.id == id) change(it) else it }) }

    private fun log(line: String) = _run.update { it.copy(log = (it.log + line).takeLast(MAX_LOG)) }

    private companion object {
        const val FULL = 100
        const val MAX_LOG = 400
    }
}

/** Lesbare Download-Angaben (Größe, Geschwindigkeit, Restzeit). */
object DownloadFormat {
    private const val KB = 1_024L
    private const val MB = KB * KB
    private const val GB = MB * KB
    private const val MINUTE = 60L
    private const val HOUR = 3_600L

    /** „850 KB“, „12.3 MB“, „1.2 GB“. */
    fun bytes(b: Long): String = when {
        b >= GB -> String.format(java.util.Locale.ROOT, "%.1f GB", b.toDouble() / GB)
        b >= MB -> String.format(java.util.Locale.ROOT, "%.1f MB", b.toDouble() / MB)
        else -> "${b / KB} KB"
    }

    /** „0:23“, „4:05“, „1:02:10“. */
    fun eta(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return if (s >= HOUR) {
            String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / HOUR, s % HOUR / MINUTE, s % MINUTE)
        } else {
            String.format(java.util.Locale.ROOT, "%d:%02d", s / MINUTE, s % MINUTE)
        }
    }

    /** „12.3 MB / 85.0 MB“ bzw. nur geladen, wenn die Größe unbekannt ist. */
    fun progress(d: DownloadStats): String =
        if (d.totalBytes > 0) "${bytes(d.doneBytes)} / ${bytes(d.totalBytes)}" else bytes(d.doneBytes)

    /** „3.2 MB/s · 0:23“ – leer, solange keine Geschwindigkeit bekannt ist. */
    fun short(d: DownloadStats): String = buildList {
        if (d.bytesPerSecond > 0) add("${bytes(d.bytesPerSecond)}/s")
        if (d.etaSeconds >= 0 && d.bytesPerSecond > 0) add(eta(d.etaSeconds))
    }.joinToString(" · ")
}
