// Plugin: Medien-Viewer – Formate und Anzeige-Texte (reine Logik – MediaTest).
package com.codeforge.plugin.mediaviewer

import java.util.Locale

object Media {
    val AUDIO = setOf("mp3", "wav", "ogg", "oga", "m4a", "aac", "flac", "opus", "amr", "mid", "midi")
    val VIDEO = setOf("mp4", "m4v", "webm", "mkv", "3gp", "mov")
    private const val SEC = 1000L
    private const val MIN = 60L
    private const val KBIT = 1000

    fun isAudio(name: String) = name.substringAfterLast('.').lowercase() in AUDIO
    fun isVideo(name: String) = name.substringAfterLast('.').lowercase() in VIDEO
    fun isMedia(name: String) = isAudio(name) || isVideo(name)

    /** „3:07“ oder „1:02:03“. */
    fun duration(ms: Long): String {
        val s = (ms / SEC).coerceAtLeast(0)
        val h = s / (MIN * MIN)
        val m = (s / MIN) % MIN
        val sec = s % MIN
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) else String.format(Locale.ROOT, "%d:%02d", m, sec)
    }

    /** „320 kbit/s“. */
    fun bitrate(bps: Long): String = "${bps / KBIT} kbit/s"
}
