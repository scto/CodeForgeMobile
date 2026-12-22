/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.model

/** Art eines installierbaren SDK-Werkzeugs. */
enum class ToolType { JDK, CMDLINE_TOOLS, PLATFORM_TOOLS, BUILD_TOOLS, PLATFORM, NDK, CMAKE }

/** Ein Werkzeug mit Version, Installationsstatus und Pfad. */
data class ToolItem(
    val id: String,
    val version: String,
    val isInstalled: Boolean,
    val path: String?
)

/** Ereignis einer SDK-Installation. */
sealed interface SdkInstallEvent {
    /** Fortschritt mit Meldung; [download] ist gesetzt, solange eine Datei geladen wird. */
    data class Progress(val percent: Int, val message: String, val download: DownloadStats? = null) : SdkInstallEvent
    /** Installation erfolgreich; [packagePath] ist der Installationspfad. */
    data class Success(val packagePath: String) : SdkInstallEvent
    /** Installation fehlgeschlagen. */
    data class Error(val exception: Throwable) : SdkInstallEvent
}

/**
 * Stand eines Downloads von `codeforge-env` (Zeile `CFSDK|DL|…`). [totalBytes] = 0, wenn der Server keine Größe meldet;
 * [etaSeconds] = -1, solange keine Restzeit berechenbar ist.
 */
data class DownloadStats(val doneBytes: Long, val totalBytes: Long, val bytesPerSecond: Long, val etaSeconds: Long)
