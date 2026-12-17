// Modul: :feature:settings
package com.codeforge.feature.settings.store

import android.content.Context
import com.codeforge.core.common.io.FileDownloader
import com.codeforge.core.common.io.HttpFileDownloader
import com.codeforge.core.common.io.Sha256Utils
import com.codeforge.core.domain.model.PluginInstallEvent
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.security.VirusTotalDecision
import com.codeforge.core.domain.security.VirusTotalRepository
import com.codeforge.core.domain.security.VirusTotalResult
import com.codeforge.core.domain.security.checkDownload
import com.codeforge.core.domain.security.reportUrl
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

/** Ergebnis der Installation eines Store-Plugins. */
sealed interface StoreInstallResult {
    /** Installiert; [warning] ist ein VirusTotal-Fund im Modus „Warnen“. */
    data class Installed(val name: String, val warning: VirusTotalResult.Found? = null) : StoreInstallResult
    /** SHA-256 stimmt nicht überein. */
    data object HashMismatch : StoreInstallResult
    /** Fehlgeschlagen. */
    data class Failed(val message: String) : StoreInstallResult
    /** Von der VirusTotal-Prüfung abgelehnt. */
    data class Blocked(val result: VirusTotalResult) : StoreInstallResult
}

/**
 * Lädt ein Plugin-Archiv, prüft die SHA-256 aus dem Katalog und übergibt es an das Plugin-System.
 * Ohne passende Prüfsumme wird nichts installiert. Die temporäre Datei wird immer gelöscht.
 */
class StoreInstaller internal constructor(
    private val downloader: FileDownloader,
    private val plugins: PluginRepository,
    private val tempDir: File,
    private val virusTotal: VirusTotalRepository? = null,
) {
    @Inject constructor(
        downloader: HttpFileDownloader,
        plugins: PluginRepository,
        @ApplicationContext context: Context,
        virusTotal: VirusTotalRepository,
    ) : this(downloader as FileDownloader, plugins, File(context.cacheDir, "store"), virusTotal)

    /**
     * Lädt den Eintrag, prüft SHA-256 und installiert ihn als Plugin. [chosen] sind die im Bundle-Dialog gewählten
     * Plugins ([StoreItem.packChoices]); sie werden nach den festen Bundle-Mitgliedern installiert.
     */
    suspend fun install(
        item: StoreItem,
        onDownloadProgress: (Float) -> Unit = {},
        onInstallProgress: (Int) -> Unit = {},
        catalog: List<StoreItem> = emptyList(),
        installedIds: Set<String> = emptySet(),
        chosen: List<String> = emptyList(),
    ): StoreInstallResult {
        val done = HashSet<String>().apply { addAll(installedIds) }
        return installRecursive(item, onDownloadProgress, onInstallProgress, catalog, done, depth = 1, chosen)
    }

    /** Installiert [item] und danach fehlende Bundle-Mitglieder, die im Katalog stehen (Tiefe ≤ 4, ohne Zyklen). */
    private suspend fun installRecursive(
        item: StoreItem,
        onDownloadProgress: (Float) -> Unit,
        onInstallProgress: (Int) -> Unit,
        catalog: List<StoreItem>,
        done: MutableSet<String>,
        depth: Int,
        chosen: List<String> = emptyList(),
    ): StoreInstallResult {
        val url = item.downloadUrl
        val expected = item.sha256
        if (!item.isInstallablePlugin || url == null || expected == null) {
            return StoreInstallResult.Failed("nicht installierbar")
        }
        val target = File(tempDir, "${item.id.filter { it.isLetterOrDigit() || it in "._-" }}.zip")
        try {
            downloadVerified(item, url, expected, target, onDownloadProgress)?.let { return it }
            val warning = when (val decision = scan(item, target)) {
                is VirusTotalDecision.Block -> return StoreInstallResult.Blocked(decision.result)
                is VirusTotalDecision.Warn -> decision.result as? VirusTotalResult.Found
                is VirusTotalDecision.Allow -> null
            }

            var result: StoreInstallResult = StoreInstallResult.Failed("keine Rückmeldung")
            var members: List<String> = emptyList()
            // Code-Plugins (nur mit der Debug-Einstellung) wie beim Sideload installieren; alles andere nur deklarativ/Sandbox.
            plugins.installFromFile(
                target.absolutePath,
                declarativeOnly = !item.isStoreCodePlugin,
                allowTools = item.categoryId == StoreItem.TOOL_CATEGORY,
            ).collect { event ->
                when (event) {
                    is PluginInstallEvent.Progress -> onInstallProgress(event.percent)
                    is PluginInstallEvent.Success -> {
                        result = StoreInstallResult.Installed(event.plugin.name, warning)
                        done.add(event.plugin.id)
                        members = event.plugin.packMembers + chosen
                    }
                    is PluginInstallEvent.Failed -> result = StoreInstallResult.Failed(event.message)
                }
            }
            if (result is StoreInstallResult.Installed && depth < MAX_PACK_DEPTH) {
                for (id in members.distinct()) {
                    if (id in done) continue
                    val member = catalog.firstOrNull { it.id == id && it.isInstallablePlugin } ?: continue
                    done.add(id)
                    val r = installRecursive(member, {}, {}, catalog, done, depth + 1)
                    if (r !is StoreInstallResult.Installed) {
                        return StoreInstallResult.Failed("Bundle-Mitglied ${member.name}: " + ((r as? StoreInstallResult.Failed)?.message ?: "Prüfsumme falsch"))
                    }
                }
            }
            return result
        } finally {
            runCatching { target.delete() }
        }
    }

    // Download mit Ausgabefenster: URL, Fortschritt in 10-%-Schritten, Spiegel-Versuch, Prüfsumme.
    // Liefert null bei Erfolg, sonst das Fehlerergebnis.
    private suspend fun downloadVerified(item: StoreItem, url: String, expected: String, target: File, onProgress: (Float) -> Unit): StoreInstallResult? {
        val id = IdeProgressRegistry.begin(IdeProgressKind.PLUGIN, "Download ${item.name} ${item.version}")
        var ok = false
        try {
            val progress = DownloadProgressLog(id, onProgress)
            IdeProgressRegistry.log(id, "GET $url")
            var download = downloader.download(url, target, progress::report)
            // Release nicht erreichbar (z. B. Upload noch nicht fertig): Spiegel auf GitHub Pages versuchen.
            val mirror = item.mirrorUrl
            if (download.isFailure && mirror != null && mirror != url) {
                IdeProgressRegistry.log(id, download.exceptionOrNull()?.message.orEmpty(), OutputLevel.WARNING)
                IdeProgressRegistry.log(id, "GET $mirror")
                progress.reset()
                download = downloader.download(mirror, target, progress::report)
            }
            val error = download.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
            if (error != null) {
                IdeProgressRegistry.log(id, error, OutputLevel.ERROR)
            } else {
                ok = Sha256Utils.verifySha256(target, expected)
                IdeProgressRegistry.log(id, "SHA-256 ${if (ok) "OK" else "stimmt nicht"}: $expected", if (ok) OutputLevel.INFO else OutputLevel.ERROR)
            }
            return when {
                error != null -> StoreInstallResult.Failed(error)
                ok -> null
                else -> StoreInstallResult.HashMismatch
            }
        } finally {
            IdeProgressRegistry.end(id, failed = !ok)
        }
    }

    // VirusTotal (falls eingeschaltet): Ergebnis ins Ausgabefenster, Entscheidung nach den Einstellungen.
    private suspend fun scan(item: StoreItem, file: File): VirusTotalDecision {
        val vt = virusTotal ?: return VirusTotalDecision.Allow()
        if (!vt.settings.value.active) return VirusTotalDecision.Allow()
        val id = IdeProgressRegistry.begin(IdeProgressKind.PLUGIN, "VirusTotal ${item.name}")
        val decision = vt.checkDownload(file)
        val result = when (decision) {
            is VirusTotalDecision.Allow -> decision.result
            is VirusTotalDecision.Warn -> decision.result
            is VirusTotalDecision.Block -> decision.result
        }
        val level = when (decision) {
            is VirusTotalDecision.Block -> OutputLevel.ERROR
            is VirusTotalDecision.Warn -> OutputLevel.WARNING
            is VirusTotalDecision.Allow -> OutputLevel.INFO
        }
        if (result != null) IdeProgressRegistry.log(id, "${result.logLine()} – ${result.reportUrl}", level)
        IdeProgressRegistry.end(id, failed = decision is VirusTotalDecision.Block)
        return decision
    }

    // Fortschritt eines Downloads: Leiste laufend, Ausgabefenster in 10-%-Schritten.
    private class DownloadProgressLog(private val id: Long, private val onProgress: (Float) -> Unit) {
        private var lastStep = -1

        fun reset() {
            lastStep = -1
        }

        fun report(done: Long, total: Long) {
            if (total <= 0) return
            onProgress(done.toFloat() / total)
            val percent = (done * PERCENT_MAX / total).toInt()
            IdeProgressRegistry.update(id, "$done / $total Bytes", percent)
            if (percent / PROGRESS_STEP > lastStep) {
                lastStep = percent / PROGRESS_STEP
                IdeProgressRegistry.log(id, "$percent % ($done / $total Bytes)")
            }
        }
    }

    private companion object {
        const val MAX_PACK_DEPTH = 4
        const val PERCENT_MAX = 100L
        const val PROGRESS_STEP = 10
    }
}

/** Kurzbeschreibung eines VirusTotal-Ergebnisses für das Ausgabefenster. */
internal fun VirusTotalResult.logLine(): String = when (this) {
    is VirusTotalResult.Found -> "VirusTotal: ${stats.detections} von ${stats.engines} Scannern melden die Datei"
    is VirusTotalResult.NotFound -> "VirusTotal: Datei unbekannt (SHA-256 $sha256)"
    is VirusTotalResult.Failed -> "VirusTotal nicht erreichbar ($reason${if (detail.isBlank()) "" else ": $detail"})"
}

/** Meldung, wenn VirusTotal eine Installation ablehnt. */
internal fun virusTotalBlockedText(context: Context, result: VirusTotalResult): String = if (result is VirusTotalResult.Found) {
    context.getString(com.codeforge.core.resources.R.string.virustotal_blocked, result.stats.detections, result.stats.engines)
} else {
    context.getString(com.codeforge.core.resources.R.string.virustotal_blocked_unknown)
}
