// Plugin: Pubspec Assist – Suche auf pub.dev und Eintragen in pubspec.yaml.
package com.codeforge.plugin.pubspecassist

import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PubUi(
    val query: String = "",
    val results: List<PubPackage> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
    val dev: Boolean = false,
)

class PubState(private val scope: CoroutineScope, private val ide: IdeApi) {
    private val _ui = MutableStateFlow(PubUi())
    val ui: StateFlow<PubUi> = _ui.asStateFlow()
    private var job: Job? = null

    fun setDev(dev: Boolean) = _ui.update { it.copy(dev = dev) }

    /** Sucht nach kurzer Pause (Tippen) auf pub.dev; Details der ersten 12 Treffer parallel. */
    fun search(query: String) {
        _ui.update { it.copy(query = query) }
        job?.cancel()
        if (query.isBlank()) return
        job = scope.launch {
            delay(DEBOUNCE_MS)
            _ui.update { it.copy(loading = true, message = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val names = Pubspec.parseSearch(get("$API/search?q=" + URLEncoder.encode(query, "UTF-8"))).take(MAX)
                    names.map { n ->
                        async {
                            runCatching {
                                val p = Pubspec.parsePackage(get("$API/packages/$n"))
                                runCatching { Pubspec.withScore(p, get("$API/packages/$n/score")) }.getOrDefault(p)
                            }.getOrDefault(PubPackage(n))
                        }
                    }.awaitAll()
                }
            }
            _ui.update { it.copy(loading = false, results = result.getOrDefault(emptyList()), message = result.exceptionOrNull()?.message) }
        }
    }

    /** Trägt [p] ein und startet auf Wunsch `pub get`. */
    fun add(p: PubPackage, pubGet: Boolean) {
        val root = ide.files.projectRoot() ?: return
        scope.launch {
            val path = File(root, "pubspec.yaml").absolutePath
            if (!ide.files.exists(path)) {
                _ui.update { it.copy(message = "pubspec.yaml fehlt im Projekt") }
                return@launch
            }
            val yaml = ide.files.read(path)
            val section = if (_ui.value.dev) "dev_dependencies" else "dependencies"
            ide.files.write(path, Pubspec.add(yaml, p.name, p.version, section))
            _ui.update { it.copy(message = "${p.name}: ^${p.version} unter $section eingetragen") }
            if (pubGet) ide.navigation.navigate(IdeNavTarget.Terminal("cd '${root.replace("'", "'\\''")}' && ${if (Pubspec.isFlutter(yaml)) "flutter" else "dart"} pub get"))
        }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = TIMEOUT
            c.readTimeout = TIMEOUT
            c.setRequestProperty("User-Agent", "CodeForgeMobile-PubspecAssist")
            if (c.responseCode !in OK) error("pub.dev: HTTP ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val API = "https://pub.dev/api"
        const val MAX = 12
        const val DEBOUNCE_MS = 400L
        const val TIMEOUT = 20_000
        val OK = 200..299
    }
}
