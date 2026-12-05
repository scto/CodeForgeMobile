/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.runtime

import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Einstufung einer Ausgabezeile (Farbe in der Meldungsleiste). */
enum class OutputLevel { INFO, WARNING, ERROR, SUCCESS, HEADER }

/** Eine Zeile des Ausgabeprotokolls. */
data class OutputLine(
    /** Laufende Nummer (eindeutig, aufsteigend). */
    val seq: Long,
    /** Vorgang, zu dem die Zeile gehört (ID aus [IdeProgressRegistry]). */
    val sourceId: Long,
    /** Titel des Vorgangs („assembleDebug“, „apt ripgrep“ …). */
    val source: String,
    val kind: IdeProgressKind,
    val text: String,
    val level: OutputLevel,
    val timeMillis: Long,
)

/**
 * Prozessweites Ausgabeprotokoll für die Meldungsleiste: Installationen, Deinstallationen, Updates von Plugins,
 * Paketen, SDK-Werkzeugen sowie Meldungen der Sprachserver – Zeile für Zeile (keine Gradle-Builds). Ringpuffer mit einstellbarer Länge ([capacity],
 * [MIN_LINES]…[MAX_LINES]). Reines Kotlin, damit jedes Modul schreiben kann; die App zeigt es an.
 *
 * Für große Puffer liefert [version] nur einen Zähler (billig zu beobachten); den Inhalt holt [snapshot].
 */
object IdeOutputLog {
    /** Kleinste einstellbare Länge. */
    const val MIN_LINES = 200

    /** Größte einstellbare Länge. */
    const val MAX_LINES = 50_000

    /** Standardlänge. */
    const val DEFAULT_LINES = 2_000

    private val ERROR_PREFIXES = listOf("e: ", "E/", "E: ", "ERROR", "FAILURE")
    private val ERROR_PARTS = listOf("build failed", " error:", "error: ")
    private val WARNING_PREFIXES = listOf("w: ", "W/", "W: ", "WARNING")

    // Sehr lange Zeilen (z. B. minifiziertes JSON) kappen, damit das Fenster bedienbar bleibt.
    private const val MAX_LINE_CHARS = 4_000

    private val lock = Any()
    private val buffer = ArrayDeque<OutputLine>()
    private val seq = AtomicLong()

    @Volatile
    private var limit = DEFAULT_LINES

    private val _version = MutableStateFlow(0L)

    /** Ändert sich bei jeder neuen Zeile und beim Leeren. */
    val version: StateFlow<Long> = _version.asStateFlow()

    private val _appended = MutableSharedFlow<OutputLine>(extraBufferCapacity = 256)

    /** Neue Zeilen (z. B. um das Fenster einzublenden). */
    val appended: SharedFlow<OutputLine> = _appended.asSharedFlow()

    /** Maximale Zeilenzahl; ältere Zeilen fallen heraus. */
    val capacity: Int get() = limit

    /** Setzt die Länge (wird auf [MIN_LINES]…[MAX_LINES] begrenzt) und kürzt sofort. */
    fun setCapacity(lines: Int) {
        limit = lines.coerceIn(MIN_LINES, MAX_LINES)
        synchronized(lock) { trim() }
        _version.value = seq.get() + buffer.size
    }

    /** Hängt eine Zeile an; ohne [level] wird sie anhand des Textes eingestuft ([classify]). */
    fun append(sourceId: Long, source: String, kind: IdeProgressKind, text: String, level: OutputLevel? = null) {
        val clipped = if (text.length > MAX_LINE_CHARS) text.take(MAX_LINE_CHARS) + " …" else text
        val line = OutputLine(seq.incrementAndGet(), sourceId, source, kind, clipped, level ?: classify(clipped), System.currentTimeMillis())
        synchronized(lock) {
            buffer.addLast(line)
            trim()
        }
        _version.value = line.seq
        _appended.tryEmit(line)
    }

    /** Alle Zeilen, älteste zuerst. */
    fun snapshot(): List<OutputLine> = synchronized(lock) { buffer.toList() }

    /** Anzahl der Zeilen. */
    fun size(): Int = synchronized(lock) { buffer.size }

    /** Löscht alle Zeilen. */
    fun clear() {
        synchronized(lock) { buffer.clear() }
        _version.value = -seq.incrementAndGet()
    }

    /** Ganzes Protokoll als Text (Kopieren, Teilen). */
    fun asText(lines: List<OutputLine> = snapshot()): String = lines.joinToString("\n") { it.text }

    /** Einstufung anhand typischer Ausgaben von Gradle, Kotlin, Java, apt und Skripten. */
    fun classify(text: String): OutputLevel {
        val t = text.trimStart()
        val lower = t.lowercase()
        return when {
            ERROR_PREFIXES.any { t.startsWith(it) } || ERROR_PARTS.any { it in lower } ||
                ("exception" in lower && !t.startsWith("at ")) -> OutputLevel.ERROR
            WARNING_PREFIXES.any { t.startsWith(it) } || " warning:" in lower || lower.startsWith("warning:") -> OutputLevel.WARNING
            t.startsWith("BUILD SUCCESSFUL") -> OutputLevel.SUCCESS
            else -> OutputLevel.INFO
        }
    }

    private fun trim() {
        while (buffer.size > limit) buffer.removeFirst()
    }
}
