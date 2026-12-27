/**
 * Plugin: Composable Map – Zustand der Seitenleiste, Scan und Export (Dateizugriffe auf Dispatchers.IO).
 */
package com.codeforge.plugin.composablemap

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Einstellungen des Plugins. */
data class MapSettings(
    val scan: ScanOptions = ScanOptions(),
    val includePreviews: Boolean = false,
    val includePrivate: Boolean = true,
    val includeValueFunctions: Boolean = false,
    val theme: MapTheme = MapTheme.LIGHT,
    val outputDir: String = DEFAULT_OUTPUT,
) {
    companion object {
        /** Standard-Zielordner relativ zum Projekt. */
        const val DEFAULT_OUTPUT = "docs/composables"
    }
}

/** Ergebnis von Scan und Export. */
data class MapResult(
    val root: String? = null,
    val graph: ComposableGraph? = null,
    val scanning: Boolean = false,
    val exporting: Boolean = false,
    val lastExport: List<String> = emptyList(),
    val error: String? = null,
)

/** Zustand des Plugins. */
class ComposableMapState(
    private val scope: CoroutineScope,
    private val ide: IdeApi,
    private val message: (String) -> Unit,
    private val settings: () -> MapSettings,
) {
    private val _result = MutableStateFlow(MapResult())

    /** Aktueller Stand. */
    val result: StateFlow<MapResult> = _result.asStateFlow()
    private var job: Job? = null

    /** Liest das Projekt [root] (`null` = aktuelles Projekt) neu ein. */
    fun scan(root: String? = ide.files.projectRoot()) {
        val dir = root?.let(::File)?.takeIf { it.isDirectory } ?: return
        job?.cancel()
        val s = settings()
        _result.update { it.copy(root = dir.absolutePath, scanning = true, error = null) }
        job = scope.launch {
            val graph = runCatching { withContext(Dispatchers.IO) { ComposableScanner.scan(dir, s.scan) { !isActive } } }
            _result.update {
                it.copy(graph = graph.getOrNull(), scanning = false, error = graph.exceptionOrNull()?.message)
            }
        }
    }

    /** Bei gespeicherten `.kt`-Dateien neu einlesen (nur wenn schon ein Ergebnis da ist). */
    fun onFileSaved(path: String) {
        val root = _result.value.root ?: return
        if (path.endsWith(".kt") && path.startsWith(root) && !_result.value.scanning) scan(root)
    }

    /** Öffnet die Definition im Editor. */
    fun open(node: ComposableNode) {
        scope.launch { ide.editor.open(node.path, node.line - 1, 0) }
    }

    /** Exportiert SVG und PNG; scannt vorher, falls noch kein Ergebnis da ist. */
    fun export(module: String? = null) {
        val root = _result.value.root ?: ide.files.projectRoot() ?: return
        val s = settings()
        _result.update { it.copy(exporting = true, error = null) }
        scope.launch {
            val written = runCatching {
                withContext(Dispatchers.IO) {
                    val graph = _result.value.graph?.takeIf { it.root == File(root).absolutePath }
                        ?: ComposableScanner.scan(File(root), s.scan)
                    write(File(root), graph, s, module)
                }
            }
            _result.update { it.copy(exporting = false, lastExport = written.getOrDefault(emptyList()), error = written.exceptionOrNull()?.message) }
            written.onSuccess { message("Composable-Übersicht gespeichert: ${it.joinToString()}") }
                .onFailure { message("Export fehlgeschlagen: ${it.message}") }
        }
    }

    private fun write(root: File, graph: ComposableGraph, s: MapSettings, module: String?): List<String> {
        val options = LayoutOptions(
            includePreviews = s.includePreviews,
            includePrivate = s.includePrivate,
            includeValueFunctions = s.includeValueFunctions,
            module = module,
            theme = s.theme,
            title = "Composables – ${root.name}" + (module?.let { " · $it" } ?: ""),
        )
        val scene = ComposableLayout.scene(ComposableLayout.filter(graph, options), options)
        val dir = File(root, s.outputDir.trim().trim('/').ifEmpty { MapSettings.DEFAULT_OUTPUT })
        dir.mkdirs()
        val base = if (module == null) "composables" else "composables-" + module.replace('/', '-')
        val svg = File(dir, "$base.svg").apply { writeText(SvgRenderer.render(scene)) }
        val png = File(dir, "$base.png")
        PngRenderer.render(scene, png)
        return listOf(svg, png).map { it.relativeTo(root).invariantSeparatorsPath }
    }
}
