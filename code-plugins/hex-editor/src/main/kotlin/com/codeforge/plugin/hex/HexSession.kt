package com.codeforge.plugin.hex

import androidx.compose.runtime.Immutable
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand der Hex-Ansicht (unveränderlich; [version] ändert sich bei jeder Änderung am Inhalt). */
@Immutable
data class HexUiState(
    val path: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val size: Int = 0,
    val version: Int = 0,
    val cursor: Int = 0,
    val anchor: Int = 0,
    val dirty: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hits: List<Int> = emptyList(),
    val hitIndex: Int = -1,
    val hitLength: Int = 0,
    val message: String? = null,
    val littleEndian: Boolean = true,
    val bytesPerRow: Int = DEFAULT_BYTES_PER_ROW,
    val uppercase: Boolean = true,
) {
    val selectionStart: Int get() = minOf(cursor, anchor)
    val selectionEnd: Int get() = maxOf(cursor, anchor)
    val selectionLength: Int get() = if (size == 0) 0 else selectionEnd - selectionStart + 1
    val fileName: String get() = path?.substringAfterLast('/') ?: ""
    val rows: Int get() = if (size == 0) 0 else (size + bytesPerRow - 1) / bytesPerRow

    companion object {
        const val DEFAULT_BYTES_PER_ROW = 8
    }
}

/** Suchart. */
enum class SearchMode { TEXT, HEX }

/**
 * Sitzung des Hex-Editors: eine geöffnete Datei mit Auswahl, Suche und Änderungen. Datei-IO läuft auf
 * [Dispatchers.IO]; die Oberfläche liest nur [state] und ruft die Aktionen auf.
 */
class HexSession(private val scope: CoroutineScope, private val settings: () -> HexSettings) {

    /** Einstellungen aus `contributes.settings`. */
    data class HexSettings(val bytesPerRow: Int, val uppercase: Boolean, val littleEndian: Boolean, val maxFileMb: Int)

    private val _state = MutableStateFlow(HexUiState())
    val state: StateFlow<HexUiState> = _state.asStateFlow()

    @Volatile
    private var doc: HexDocument? = null

    /** Lädt [path]; ungespeicherte Änderungen an einer anderen Datei gehen verloren (die Oberfläche fragt vorher). */
    fun open(path: String) {
        val s = settings()
        _state.value = HexUiState(
            path = path, loading = true, littleEndian = s.littleEndian,
            bytesPerRow = s.bytesPerRow.coerceIn(MIN_ROW, MAX_ROW), uppercase = s.uppercase,
        )
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { load(File(path), s.maxFileMb) } }
            result.onSuccess { d ->
                doc = d
                _state.update { it.copy(loading = false, size = d.size, version = it.version + 1, message = null) }
            }.onFailure { e ->
                doc = null
                _state.update { it.copy(loading = false, error = e.message ?: e.toString()) }
            }
        }
    }

    private fun load(file: File, maxMb: Int): HexDocument {
        require(file.isFile) { "Keine Datei: ${file.path}" }
        val limit = maxMb.coerceAtLeast(1).toLong() * BYTES_PER_MB
        require(file.length() <= limit) {
            "Die Datei ist ${file.length() / BYTES_PER_MB} MB groß; erlaubt sind $maxMb MB (Einstellung „Max. Dateigröße“)."
        }
        return HexDocument(file.readBytes())
    }

    /** Bytes für die Anzeige (ab [offset], höchstens [count]). */
    fun bytes(offset: Int, count: Int): ByteArray = doc?.slice(offset, count) ?: ByteArray(0)

    /** Tippt ein Byte an; mit [extend] wird die Auswahl vom Anker bis [offset] erweitert. */
    fun select(offset: Int, extend: Boolean) = _state.update { st ->
        if (st.size == 0) return@update st
        val o = offset.coerceIn(0, st.size - 1)
        if (extend) st.copy(cursor = o) else st.copy(cursor = o, anchor = o)
    }

    /** Springt zu einem eingegebenen Offset; liefert `false` bei ungültiger Eingabe. */
    fun goTo(text: String): Boolean {
        val st = _state.value
        val target = HexInput.parseOffset(text, st.cursor.toLong()) ?: return false
        if (target >= st.size) {
            say("Offset liegt hinter dem Dateiende (${st.size} Bytes)")
            return false
        }
        select(target.toInt(), extend = false)
        return true
    }

    fun search(query: String, mode: SearchMode, ignoreCase: Boolean) {
        val d = doc ?: return
        val pattern = when (mode) {
            SearchMode.TEXT -> HexPattern.text(query, ignoreCase)
            SearchMode.HEX -> HexPattern.hex(query)
        }
        if (pattern == null) {
            _state.update { it.copy(hits = emptyList(), hitIndex = -1, hitLength = 0, message = if (query.isBlank()) null else "Ungültiges Suchmuster") }
            return
        }
        // Momentaufnahme: Änderungen während der Suche dürfen den Hintergrund-Durchlauf nicht stören.
        val snapshot = HexDocument(d.toByteArray())
        scope.launch {
            val hits = withContext(Dispatchers.Default) { HexSearch.findAll(snapshot, pattern) }
            _state.update { st ->
                val idx = HexSearch.next(hits, st.cursor - 1)
                val base = st.copy(hits = hits, hitIndex = idx, hitLength = pattern.length, message = hitMessage(hits))
                if (idx >= 0) base.copy(cursor = hits[idx] + pattern.length - 1, anchor = hits[idx]) else base
            }
        }
    }

    private fun hitMessage(hits: List<Int>): String = when {
        hits.isEmpty() -> "Keine Treffer"
        hits.size >= HexSearch.DEFAULT_LIMIT -> "Mehr als ${HexSearch.DEFAULT_LIMIT} Treffer"
        else -> "${hits.size} Treffer"
    }

    fun nextHit() = moveHit(forward = true)
    fun previousHit() = moveHit(forward = false)

    private fun moveHit(forward: Boolean) = _state.update { st ->
        if (st.hits.isEmpty()) return@update st
        val from = st.selectionStart
        val idx = if (forward) HexSearch.next(st.hits, from) else HexSearch.previous(st.hits, from)
        val start = st.hits[idx]
        st.copy(hitIndex = idx, anchor = start, cursor = start + st.hitLength - 1, message = "Treffer ${idx + 1} von ${st.hits.size}")
    }

    fun clearSearch() = _state.update { it.copy(hits = emptyList(), hitIndex = -1, hitLength = 0, message = null) }

    /** Überschreibt ab dem Auswahlbeginn mit den Hex-Bytes aus [hex]. */
    fun replace(hex: String) = edit(hex) { d, st, bytes -> d.replace(st.selectionStart, bytes); st.selectionStart }

    /** Fügt die Hex-Bytes vor dem Auswahlbeginn ein. */
    fun insert(hex: String) = edit(hex) { d, st, bytes -> d.insert(st.selectionStart, bytes); st.selectionStart }

    /** Hängt die Hex-Bytes ans Dateiende an. */
    fun append(hex: String) = edit(hex) { d, _, bytes -> d.insert(d.size, bytes); d.size - bytes.size }

    fun deleteSelection() {
        val d = doc ?: return
        val st = _state.value
        if (st.size == 0) return
        d.delete(st.selectionStart, st.selectionLength)
        changed(st.selectionStart, "${st.selectionLength} Bytes gelöscht")
    }

    private fun edit(hex: String, op: (HexDocument, HexUiState, ByteArray) -> Int): Boolean {
        val d = doc ?: return false
        val bytes = HexInput.parseBytes(hex)
        if (bytes == null) {
            say("Ungültige Hex-Eingabe – z. B. „4F 6B 0A“")
            return false
        }
        val at = op(d, _state.value, bytes)
        changed(at, "${bytes.size} Bytes geändert")
        return true
    }

    fun undo() {
        val at = doc?.undo() ?: return
        changed(at, "Rückgängig")
    }

    fun redo() {
        val at = doc?.redo() ?: return
        changed(at, "Wiederholt")
    }

    private fun changed(at: Int, msg: String) {
        val d = doc ?: return
        _state.update { st ->
            val pos = if (d.size == 0) 0 else at.coerceIn(0, d.size - 1)
            st.copy(
                size = d.size, version = st.version + 1, cursor = pos, anchor = pos, dirty = d.isDirty,
                canUndo = d.canUndo, canRedo = d.canRedo, hits = emptyList(), hitIndex = -1, message = msg,
            )
        }
    }

    fun toggleEndian() = _state.update { it.copy(littleEndian = !it.littleEndian) }

    /** Schreibt den Puffer in die Datei. */
    fun save() {
        val d = doc ?: return
        val path = _state.value.path ?: return
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { File(path).writeBytes(d.toByteArray()) } }
            r.onSuccess {
                d.markSaved()
                _state.update { it.copy(dirty = false, message = "Gespeichert (${d.size} Bytes)") }
            }.onFailure { e -> say("Speichern fehlgeschlagen: ${e.message}") }
        }
    }

    fun say(text: String?) = _state.update { it.copy(message = text) }

    private companion object {
        const val BYTES_PER_MB = 1024L * 1024L
        const val MIN_ROW = 4
        const val MAX_ROW = 32
    }
}
