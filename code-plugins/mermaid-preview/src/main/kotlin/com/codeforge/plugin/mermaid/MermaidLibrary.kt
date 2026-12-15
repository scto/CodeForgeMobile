// Plugin: Mermaid-Vorschau
package com.codeforge.plugin.mermaid

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Zustand der Bibliothek. */
sealed interface LibraryState {
    data object Missing : LibraryState
    data class Loading(val percent: Int) : LibraryState
    data object Ready : LibraryState
    data class Failed(val message: String) : LibraryState
}

/** Lädt mermaid.min.js einmalig nach [dir] und prüft die SHA-256. */
class MermaidLibrary(val dir: File) {
    private val file = File(dir, Mermaid.FILE_NAME)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(if (isValid()) LibraryState.Ready else LibraryState.Missing)
    /** Aktueller Zustand. */
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    /** Pfad der Bibliothek. */
    val path: File get() = file

    /** Lädt herunter, wenn sie fehlt. */
    suspend fun download() = mutex.withLock {
        if (isValid()) {
            _state.value = LibraryState.Ready
            return@withLock
        }
        _state.value = LibraryState.Loading(0)
        val error = withContext(Dispatchers.IO) {
            dir.mkdirs()
            val tmp = File(dir, "${Mermaid.FILE_NAME}.part")
            // Quellen der Reihe nach; die erste vollständige (Prüfsumme stimmt) gewinnt.
            var problem: String? = "Keine Quelle erreichbar"
            for (url in Mermaid.URLS) {
                problem = fetch(url, tmp)
                if (problem == null) break
            }
            if (problem == null) tmp.renameTo(file)
            problem
        }
        _state.value = if (error == null && isValid()) LibraryState.Ready else LibraryState.Failed(error ?: "Download fehlgeschlagen")
    }

    // Lädt [url] nach [target]; `null` = erfolgreich, sonst Fehlertext.
    private fun fetch(url: String, target: File): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = TIMEOUT_MS
        c.readTimeout = TIMEOUT_MS
        c.setRequestProperty("User-Agent", "CodeForgeMobile")
        try {
            if (c.responseCode !in OK) return "HTTP ${c.responseCode} bei $url"
            val total = c.contentLengthLong
            c.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(BUFFER)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) _state.value = LibraryState.Loading((done * PERCENT / total).toInt())
                    }
                }
            }
            if (Mermaid.sha256(target) == Mermaid.SHA256) null else "Prüfsumme stimmt nicht ($url)"
        } finally {
            c.disconnect()
        }
    }.getOrElse { "Netzwerkfehler: ${it.message}" }.also { if (it != null) target.delete() }

    private fun isValid() = file.isFile && file.length() > 0 && runCatching { Mermaid.sha256(file) == Mermaid.SHA256 }.getOrDefault(false)

    private companion object {
        const val TIMEOUT_MS = 30_000
        const val BUFFER = 64 * 1024
        const val PERCENT = 100
        val OK = 200..299
    }
}
