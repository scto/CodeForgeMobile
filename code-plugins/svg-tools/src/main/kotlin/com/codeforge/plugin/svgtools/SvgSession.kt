/**
 * Plugin: SVG-Studio – Zustand der geöffneten SVG-Datei (Text, gespeicherter Stand, Rückgängig/Wiederholen).
 *
 * Gelesen wird der Editor-Puffer, wenn die Datei dort offen ist (auch ungespeichert), sonst die Datei. Gespeichert wird
 * über `ide.files.write`, damit der Text-Editor die Änderung übernimmt. Langläufer laufen in [scope], nie in der
 * Komposition.
 */
package com.codeforge.plugin.svgtools

import androidx.compose.runtime.Immutable
import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sichtbarer Zustand des SVG-Studios. */
@Immutable
data class SvgState(
    val path: String? = null,
    val text: String = "",
    val savedText: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
) {
    /** Ob es ungespeicherte Änderungen gibt. */
    val dirty: Boolean get() = text != savedText

    /** Dateiname ohne Ordner. */
    val fileName: String get() = path?.substringAfterLast('/').orEmpty()
}

class SvgSession(private val scope: CoroutineScope, private val ide: IdeApi) {
    private val _state = MutableStateFlow(SvgState())

    /** Aktueller Zustand. */
    val state: StateFlow<SvgState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = MESSAGE_BUFFER)

    /** Kurze Meldungen für die Snackbar. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val undo = ArrayDeque<String>()
    private val redo = ArrayDeque<String>()
    private var lastEdit = 0L

    /** Lädt [path] (Editor-Puffer, sonst Datei); eine bereits geöffnete Datei bleibt unverändert. */
    fun open(path: String) {
        if (_state.value.path == path && !_state.value.loading) return
        undo.clear()
        redo.clear()
        _state.value = SvgState(path = path, loading = true)
        scope.launch {
            val text = runCatching { read(path) }
            _state.value = text.fold(
                { SvgState(path = path, text = it, savedText = it) },
                { SvgState(path = path, error = "Datei nicht lesbar: ${it.message}") },
            )
        }
    }

    /** Setzt [path] mit [text] ohne Lesen (z. B. ein Frame eines Designs für den Export). */
    fun preset(path: String, text: String) {
        val current = _state.value
        if (current.path == path && current.text == text) return
        undo.clear()
        redo.clear()
        _state.value = SvgState(path = path, text = text, savedText = text)
    }

    /** Neuer Text; Tippen innerhalb einer Sekunde bildet einen Rückgängig-Schritt. */
    fun update(text: String, coalesce: Boolean = false) {
        val current = _state.value
        if (text == current.text) return
        val now = System.currentTimeMillis()
        if (!coalesce || now - lastEdit > COALESCE_MS || undo.isEmpty()) {
            undo.addLast(current.text)
            if (undo.size > MAX_UNDO) undo.removeFirst()
        }
        lastEdit = now
        redo.clear()
        _state.update { it.copy(text = text, canUndo = true, canRedo = false) }
    }

    /** Wendet [change] auf den Text an und meldet [message], wenn sich etwas geändert hat. */
    fun transform(message: (before: String, after: String) -> String? = { _, _ -> null }, change: (String) -> String) {
        val before = _state.value.text
        val after = runCatching { change(before) }.getOrElse {
            _messages.tryEmit("Fehler: ${it.message}")
            return
        }
        if (after == before) {
            _messages.tryEmit("Keine Änderung")
            return
        }
        update(after)
        message(before, after)?.let { _messages.tryEmit(it) }
    }

    /** Macht den letzten Schritt rückgängig. */
    fun undo() = step(undo, redo)

    /** Stellt den zuletzt rückgängig gemachten Schritt wieder her. */
    fun redo() = step(redo, undo)

    /** Speichert den Text in die Datei. */
    fun save() {
        val current = _state.value
        val path = current.path ?: return
        scope.launch {
            runCatching { write(path, current.text) }.fold(
                {
                    _state.update { it.copy(savedText = current.text) }
                    _messages.tryEmit("Gespeichert")
                },
                { _messages.tryEmit("Speichern fehlgeschlagen: ${it.message}") },
            )
        }
    }

    /** Startet [block] im Bereich der Sitzung (überlebt das Schließen der Oberfläche). */
    fun background(block: suspend () -> Unit) {
        scope.launch { runCatching { block() } }
    }

    /** Meldung für die Snackbar. */
    fun notify(message: String) {
        _messages.tryEmit(message)
    }

    /** Schreibt Text nach [path] (über die IDE, damit Editor und Dateibaum es sehen). */
    suspend fun write(path: String, text: String) {
        runCatching { ide.files.write(path, text) }.getOrElse {
            withContext(Dispatchers.IO) { File(path).apply { parentFile?.mkdirs() }.writeText(text) }
        }
    }

    private fun step(from: ArrayDeque<String>, to: ArrayDeque<String>) {
        val previous = from.removeLastOrNull() ?: return
        to.addLast(_state.value.text)
        _state.update { it.copy(text = previous, canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
    }

    private suspend fun read(path: String): String {
        val snapshot = runCatching { ide.editor.snapshot() }.getOrNull()
        if (snapshot?.path == path) return snapshot.text
        return withContext(Dispatchers.IO) { File(path).readText() }
    }

    private companion object {
        const val MESSAGE_BUFFER = 8
        const val COALESCE_MS = 1_000L
        const val MAX_UNDO = 100
    }
}
