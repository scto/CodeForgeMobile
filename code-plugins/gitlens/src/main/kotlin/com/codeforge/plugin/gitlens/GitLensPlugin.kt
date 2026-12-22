/**
 * Plugin: GitLens (API 8, App-Prozess)
 *
 * Nach dem Vorbild von GitLens (eamodio.gitlens): Blame der Cursorzeile am Zeilenende („Autor, vor 3 Tagen • Nachricht“),
 * Commit-Details als Hover, geänderte Zeilen gegenüber HEAD farbig hinterlegt (auch ungespeichert) und eine
 * Seitenleiste mit Commit der Zeile, Zeilenverlauf (`git log -L`), Dateiverlauf und Diffs je Commit.
 */
package com.codeforge.plugin.gitlens

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.HoverProvider
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_api.PluginLanguagePoints
import com.codeforge.libs.plugin_api.TextDecoration
import com.codeforge.libs.plugin_api.TextDecorationProvider
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class GitLensPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null
    private var state: GitLensState? = null
    private val changesCache = Lru<String, List<Change>>(CHANGES_CACHE)

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val shell = GitShell(context)
        val lens = GitLensState(s, context, shell).also { state = it }
        context.register(
            PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
            LineAnnotationProvider { editor, _ -> annotate(context, lens, editor) },
        )
        context.register(
            PluginAnnotationPoints.TEXT_DECORATION_PROVIDER,
            TextDecorationProvider { editor -> changes(context, shell, editor) },
        )
        context.register(PluginLanguagePoints.HOVER_PROVIDER, HoverProvider { editor -> hover(context, lens, editor) })
        context.register(PluginUiPoints.SIDEBAR, GitLensSidebar(lens))
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.EditorActivated -> lens.fileActivated(event.path)
                is PluginEvent.GitCommitted -> {
                    changesCache.clear()
                    lens.invalidate()
                }
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        state?.clear()
        changesCache.clear()
        scope?.cancel()
        scope = null
        state = null
    }

    private suspend fun annotate(context: PluginContext, lens: GitLensState, editor: EditorContext): List<LineAnnotation> {
        val settings = settings(context)
        if (!settings.currentLine) return emptyList()
        val line = editor.cursorLine
        val blame = lens.blame(editor.filePath, line, editor.text) ?: return emptyList()
        val dir = File(editor.filePath).parentFile ?: return emptyList()
        val text = GitLens.format(blame, settings.lens, nowSeconds(), lens.me(dir)) ?: return emptyList()
        return listOf(LineAnnotation(line, text, LineAnnotation.KIND_MUTED))
    }

    private suspend fun changes(context: PluginContext, shell: GitShell, editor: EditorContext): List<TextDecoration> {
        if (!settings(context).lens.changes) return emptyList()
        val file = File(editor.filePath)
        val dir = file.parentFile?.takeIf { it.isDirectory } ?: return emptyList()
        val changes = changesCache.getOrPut("${editor.filePath}:${editor.text.hashCode()}") {
            val r = shell.run(GitLens.changesCommand(file.name), dir, editor.text)
            if (r.ok) GitLens.parseChanges(r.out) else emptyList()
        }
        return GitLens.decorations(editor.text, changes)
    }

    private suspend fun hover(context: PluginContext, lens: GitLensState, editor: EditorContext): String? {
        if (!settings(context).hover) return null
        val dir = File(editor.filePath).parentFile ?: return null
        val blame = lens.blame(editor.filePath, editor.cursorLine, editor.text) ?: return null
        val message = if (blame.uncommitted) "" else lens.message(blame, dir)
        return GitLens.hoverText(blame, message, nowSeconds())
    }

    private companion object {
        const val CHANGES_CACHE = 32
    }
}

/** Gelesene Einstellungen der Plugin-Seite. */
private data class PluginSettingsValues(val lens: GitLensSettings, val currentLine: Boolean, val hover: Boolean)

private fun settings(context: PluginContext): PluginSettingsValues {
    val s = context.settings()
    fun flag(key: String) = s.getString(key).toBooleanStrictOrNull() ?: true
    return PluginSettingsValues(
        lens = GitLensSettings(
            format = s.getString("format"),
            relativeDate = flag("relativeDate"),
            showUncommitted = flag("showUncommitted"),
            changes = flag("changes"),
        ),
        currentLine = flag("currentLine"),
        hover = flag("hover"),
    )
}

private fun nowSeconds(): Long = System.currentTimeMillis() / MILLIS_PER_SECOND

private const val MILLIS_PER_SECOND = 1_000L
