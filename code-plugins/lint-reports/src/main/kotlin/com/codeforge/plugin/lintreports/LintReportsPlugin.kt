/**
 * Plugin: Lint-Berichte (API 7, App-Prozess)
 *
 * Nach dem Vorbild des SARIF Viewer (MS-SarifVSCode.sarif-viewer, MIT): liest nach dem Build die Berichte von Android
 * Lint (`lint-results*.xml`), Detekt und ktlint (Checkstyle-XML) sowie SARIF-Dateien aus `build/reports` aller Module,
 * zeigt die Funde als Zeilenhinweise in der geöffneten Datei und gesammelt in der Seitenleiste „Berichte“.
 */
package com.codeforge.plugin.lintreports

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class LintReportsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = ReportState(s)
        context.register(PluginUiPoints.SIDEBAR, ReportSidebar(state, ide))
        context.register(PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER, LineAnnotationProvider { editor, _ ->
            if (context.settings().getString("inline").toBooleanStrictOrNull() == false) return@LineAnnotationProvider emptyList()
            state.forFile(editor.filePath).filter { it.line > 0 }.groupBy { it.line }.map { (line, list) ->
                val top = list.minBy { it.severity }
                val more = if (list.size > 1) "  (+${list.size - 1})" else ""
                LineAnnotation(line - 1, "${top.tool}: ${top.message}$more", kind(top.severity))
            }
        })
        ide.commands.register("reload", "Berichte neu laden", IdeCommandHandler {
            state.reload(ide.files.projectRoot())
            null
        }, "Lint-Berichte")
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> state.reload(event.rootPath)
                is PluginEvent.BuildFinished -> state.reload(ide.files.projectRoot())
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private fun kind(s: Severity) = when (s) {
        Severity.ERROR -> LineAnnotation.KIND_ERROR
        Severity.WARNING -> LineAnnotation.KIND_WARNING
        Severity.INFO -> LineAnnotation.KIND_HINT
    }
}
