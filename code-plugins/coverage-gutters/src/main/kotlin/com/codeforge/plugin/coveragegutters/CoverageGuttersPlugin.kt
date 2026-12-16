/**
 * Plugin: Coverage Gutters (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Coverage Gutters (ryanluker.vscode-coverage-gutters, MIT): färbt nach einem Testlauf jede Zeile
 * nach ihrer Abdeckung – grün getestet, gelb teilweise (nicht alle Zweige), rot nicht getestet. Quellen: Kover und
 * JaCoCo (XML unter build/reports), LCOV (`lcov.info`, z. B. `flutter test --coverage`, Jest, cargo-llvm-cov). An der
 * Cursorzeile steht die Abdeckung der Datei. Lädt nach jedem Build neu.
 */
package com.codeforge.plugin.coveragegutters

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_api.TextDecoration
import com.codeforge.libs.plugin_api.TextDecorationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

class CoverageGuttersPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null
    @Volatile private var data = CoverageData()
    @Volatile private var visible = true
    private lateinit var context: PluginContext

    override fun onLoad(context: PluginContext) {
        this.context = context
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }
        val ide = context.ide()
        visible = context.settings().getString("visible").toBooleanStrictOrNull() ?: true
        fun reload(root: String?) {
            val dir = root?.let(::File)?.takeIf { it.isDirectory } ?: return
            s.launch { data = Coverage.load(dir) }
        }
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { decorate(it) })
        context.register(PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER, LineAnnotationProvider { editor, _ -> summary(editor) })
        ide.commands.register("toggle", "Abdeckung ein-/ausblenden", IdeCommandHandler {
            visible = !visible
            null
        }, "Coverage")
        ide.commands.register("reload", "Abdeckung neu laden", IdeCommandHandler {
            reload(ide.files.projectRoot())
            null
        }, "Coverage")
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> reload(event.rootPath)
                is PluginEvent.BuildFinished -> reload(ide.files.projectRoot())
                else -> Unit
            }
        })
        reload(ide.files.projectRoot())
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
        data = CoverageData()
    }

    private fun decorate(editor: EditorContext): List<TextDecoration> {
        if (!visible) return emptyList()
        val cov = data.forFile(editor.filePath, editor.text) ?: return emptyList()
        val showCovered = context.settings().getString("showCovered").toBooleanStrictOrNull() ?: true
        val alpha = (context.settings().getString("opacity").toIntOrNull()?.coerceIn(MIN_OPACITY, MAX_OPACITY) ?: DEFAULT_OPACITY) * 255 / 100
        val out = ArrayList<TextDecoration>()
        var lineNo = 1
        var start = 0
        val text = editor.text
        while (start <= text.length) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            val state = cov.lines[lineNo]
            if (state != null && end > start && (showCovered || state != LineState.COVERED)) {
                out += TextDecoration(start, end, color(state, alpha))
            }
            lineNo++
            start = end + 1
        }
        return out
    }

    private fun summary(editor: EditorContext): List<LineAnnotation> {
        if (!visible) return emptyList()
        val cov = data.forFile(editor.filePath, editor.text) ?: return emptyList()
        val text = "Abdeckung ${cov.percent} % (${cov.covered}/${cov.total} Zeilen)"
        return listOf(LineAnnotation(editor.cursorLine, text, LineAnnotation.KIND_MUTED))
    }

    private fun color(state: LineState, alpha: Int): Int {
        val rgb = when (state) {
            LineState.COVERED -> GREEN
            LineState.PARTIAL -> YELLOW
            LineState.MISSED -> RED
        }
        return (alpha shl 24) or rgb
    }

    private companion object {
        const val GREEN = 0x43A047
        const val YELLOW = 0xFBC02D
        const val RED = 0xE53935
        const val DEFAULT_OPACITY = 14
        const val MIN_OPACITY = 4
        const val MAX_OPACITY = 50
    }
}
