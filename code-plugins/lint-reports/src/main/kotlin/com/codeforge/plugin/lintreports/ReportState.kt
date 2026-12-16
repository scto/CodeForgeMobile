package com.codeforge.plugin.lintreports

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Gelesene Berichte eines Projekts. */
@Immutable
data class ReportUi(
    val root: String? = null,
    val findings: List<Finding> = emptyList(),
    val reports: Int = 0,
    val tool: String? = null,
    val loading: Boolean = false,
    val loadedAt: Long = 0L,
)

/** Lädt Berichte im Hintergrund neu (nach Builds, beim Öffnen, auf Wunsch). */
class ReportState(private val scope: CoroutineScope) {
    private val _ui = MutableStateFlow(ReportUi())
    val ui: StateFlow<ReportUi> = _ui.asStateFlow()

    fun filter(tool: String?) = _ui.update { it.copy(tool = tool) }

    fun reload(root: String?) {
        val dir = root?.let(::File)?.takeIf { it.isDirectory } ?: return
        _ui.update { it.copy(loading = true, root = dir.path) }
        scope.launch {
            val (files, findings) = withContext(Dispatchers.IO) {
                val files = Reports.find(dir)
                files to files.flatMap { Reports.parse(it, dir) }.distinct()
                    .sortedWith(compareBy({ it.severity }, { it.path }, { it.line }))
            }
            _ui.update { it.copy(findings = findings, reports = files.size, loading = false, loadedAt = System.currentTimeMillis()) }
        }
    }

    /** Funde der Datei [path]. */
    fun forFile(path: String): List<Finding> {
        val norm = File(path).normalize().path
        return _ui.value.findings.filter { it.path == norm }
    }
}
