/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.runtime

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Art eines sichtbaren Vorgangs. App-Meldungen ([isAppMessage]: Installationen, Plugins, Sprachserver) erscheinen in
 * der Meldungsleiste; Indexierung und Gradle-Builds eines Projekts nicht (Build-Ausgabe hat ihr eigenes Panel).
 */
enum class IdeProgressKind {
    INDEXING, GRADLE, INSTALL, PLUGIN, LSP;

    /** Ob Vorgänge dieser Art ins Ausgabeprotokoll ([IdeOutputLog]) und in die Meldungsleiste gehören. */
    val isAppMessage: Boolean get() = this == INSTALL || this == PLUGIN || this == LSP
}

/** Abgeschlossener Vorgang ([failed]: `true` Fehler, `false` Erfolg, `null` unbekannt). */
data class IdeFinished(val kind: IdeProgressKind, val title: String, val failed: Boolean?)

/** Ein laufender Vorgang für die Fortschrittsleiste. */
data class IdeProgress(
    val id: Long,
    val kind: IdeProgressKind,
    /** Was läuft (Projektname, Gradle-Aufruf). */
    val title: String,
    /** Woran gerade gearbeitet wird (Datei, Gradle-Task). */
    val detail: String = "",
    /** Fortschritt in Prozent oder `null`, wenn unbekannt. */
    val percent: Int? = null,
    /** Letzte Detailtexte, älteste zuerst (höchstens [IdeProgressRegistry.HISTORY_SIZE]); für die aufgeklappte Leiste. */
    val history: List<String> = emptyList(),
    /** Startzeit (ms seit Epoche) für die Laufzeitanzeige. */
    val startedAt: Long = 0L,
)

/**
 * Prozessweite Liste sichtbarer Vorgänge (Indexierung, Gradle-Läufe). Die App zeigt sie als Leiste über allen
 * Bildschirmen. Reines Kotlin, damit jedes Modul melden kann.
 */
object IdeProgressRegistry {
    /** Wie viele Detailtexte je Vorgang aufgehoben werden. */
    const val HISTORY_SIZE = 8
    private const val FINISHED_BUFFER = 16

    private const val MILLIS_PER_TENTH = 100.0
    private const val TENTHS_PER_SECOND = 10.0

    private val ids = AtomicLong()
    // Feste, negative IDs für dauerhafte Quellen ohne begin/end (z. B. ein Sprachserver) – je Name eine Gruppe.
    private val sourceIds = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val sourceSeq = AtomicLong()
    private val _items = MutableStateFlow<List<IdeProgress>>(emptyList())
    /** Laufende Vorgänge in Startreihenfolge. */
    val items: StateFlow<List<IdeProgress>> = _items.asStateFlow()
    private val _finished = MutableSharedFlow<IdeFinished>(extraBufferCapacity = FINISHED_BUFFER)

    /** Abschlüsse aller Vorgänge (z. B. Gradle-Build fertig) für Anzeigen wie das Build-Symbol der Editorleiste. */
    val finished: SharedFlow<IdeFinished> = _finished.asSharedFlow()

    /**
     * Meldet einen Vorgang an und liefert seine ID für [update], [log] und [end]. Außer bei der Indexierung
     * erscheint eine Kopfzeile im Ausgabefenster ([IdeOutputLog]).
     */
    fun begin(kind: IdeProgressKind, title: String): Long {
        val id = ids.incrementAndGet()
        _items.update { it + IdeProgress(id, kind, title, startedAt = System.currentTimeMillis()) }
        if (kind.isAppMessage) IdeOutputLog.append(id, title, kind, "▶ $title", OutputLevel.HEADER)
        return id
    }

    /**
     * Einzelmeldung einer dauerhaften Quelle (z. B. Sprachserver „kotlin-language-server“): alle Meldungen derselben
     * [source] landen in einer Gruppe der Meldungsleiste, ohne Fortschrittsanzeige.
     */
    fun note(kind: IdeProgressKind, source: String, text: String, level: OutputLevel? = null) {
        val id = sourceIds.getOrPut("$kind/$source") { -sourceSeq.incrementAndGet() }
        IdeOutputLog.append(id, source, kind, text, level)
    }

    /**
     * Schreibt eine Ausgabezeile des Vorgangs [id] ins Ausgabeprotokoll (ohne [level]: nach Inhalt eingestuft).
     * Zeilen von Indexierung und Gradle werden verworfen – die Build-Ausgabe zeigt das Build-Panel.
     */
    fun log(id: Long, line: String, level: OutputLevel? = null) {
        val item = _items.value.firstOrNull { it.id == id }
        if (item != null && !item.kind.isAppMessage) return
        IdeOutputLog.append(id, item?.title.orEmpty(), item?.kind ?: IdeProgressKind.INSTALL, line, level)
    }

    /**
     * Wie [begin] … [end] für einen Vorgang ohne eigene Fortschrittsanzeige: führt [block] mit der Vorgangs-ID aus
     * (für [log]/[update]) und schließt mit Erfolg oder Fehler ab; eine Ausnahme erscheint als Fehlerzeile.
     */
    inline fun <T> track(kind: IdeProgressKind, title: String, block: (id: Long) -> T): T {
        val id = begin(kind, title)
        val result = runCatching { block(id) }
        result.exceptionOrNull()?.let { log(id, it.message ?: it.toString(), OutputLevel.ERROR) }
        end(id, failed = result.isFailure)
        return result.getOrThrow()
    }

    /** Aktualisiert Detailtext und Fortschritt; `percent = null` lässt den bisherigen Wert stehen. */
    fun update(id: Long, detail: String, percent: Int? = null) {
        _items.update { list ->
            list.map { item ->
                if (item.id != id) return@map item
                val unchanged = detail.isBlank() || item.history.lastOrNull() == detail
                val history = if (unchanged) item.history else (item.history + detail).takeLast(HISTORY_SIZE)
                item.copy(detail = detail, percent = percent?.coerceIn(0, 100) ?: item.percent, history = history)
            }
        }
    }

    /**
     * Meldet den Vorgang ab. [failed]: `true` = Fehler, `false` = Erfolg, `null` = unbekannt; die Schlusszeile im
     * Ausgabefenster zeigt Ergebnis und Laufzeit.
     */
    fun end(id: Long, failed: Boolean? = null) {
        val item = _items.value.firstOrNull { it.id == id }
        _items.update { list -> list.filterNot { it.id == id } }
        if (item != null) _finished.tryEmit(IdeFinished(item.kind, item.title, failed))
        if (item == null || !item.kind.isAppMessage) return
        val seconds = (System.currentTimeMillis() - item.startedAt) / MILLIS_PER_TENTH / TENTHS_PER_SECOND
        val (mark, level) = when (failed) {
            true -> "✖" to OutputLevel.ERROR
            false -> "✔" to OutputLevel.SUCCESS
            null -> "■" to OutputLevel.HEADER
        }
        IdeOutputLog.append(id, item.title, item.kind, "$mark ${item.title} · ${"%.1f".format(seconds)} s", level)
    }
}
