/**
 * Plugin: Error Lens (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Error Lens (usernamehw.errorlens): Meldungen der Sprachserver erscheinen als Hinweis am Ende
 * der betroffenen Zeile, die Zeile (oder nur der Bereich) wird in der Farbe des Schweregrads hinterlegt. Dazu:
 * Statusleiste mit Zählern und Meldung, Befehle zum Umschalten (gesamt und je Schweregrad), Springen zum
 * nächsten/vorherigen Problem, Meldung anzeigen, Zeile per Kommentar ignorieren, Dateien ausnehmen.
 */
package com.codeforge.plugin.errorlens

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginDiagnostic
import com.codeforge.libs.plugin_api.TextDecorationProvider

class ErrorLensPlugin : CodeForgePlugin {

    // Letzte Diagnosen je Datei: Hinterlegungen und Befehle bekommen keine Diagnosen, die App liefert sie nur dem Hinweis-Anbieter.
    @Volatile
    private var lastDiagnostics: Pair<String, List<PluginDiagnostic>> = "" to emptyList()

    override fun onLoad(context: PluginContext) {
        context.register(
            PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
            LineAnnotationProvider { editor, diagnostics ->
                lastDiagnostics = editor.filePath to diagnostics
                val s = settings(context)
                updateStatus(context, s, editor.text, diagnostics, editor.cursorOffset)
                if (ErrorLens.excluded(editor.filePath, s)) {
                    emptyList()
                } else {
                    ErrorLens.annotations(editor.text, diagnostics, s, editor.cursorOffset)
                }
            }
        )
        context.register(
            PluginAnnotationPoints.TEXT_DECORATION_PROVIDER,
            TextDecorationProvider { editor ->
                val (path, diagnostics) = lastDiagnostics
                val s = settings(context)
                if (path != editor.filePath || ErrorLens.excluded(path, s)) {
                    emptyList()
                } else {
                    ErrorLens.decorations(editor.text, diagnostics, s, editor.cursorOffset)
                }
            }
        )
        registerCommands(context)
    }

    private fun registerCommands(context: PluginContext) {
        val ide = context.ide()
        val cmd = { id: String, title: String, run: suspend (Map<String, String>) -> String? ->
            ide.commands.register(id, title, IdeCommandHandler { args -> run(args) }, CATEGORY)
        }
        cmd("toggle", "Error Lens ein/aus") {
            val on = !settings(context).enabled
            context.settings().set("enabled", on.toString())
            if (on) "Error Lens an" else "Error Lens aus"
        }
        listOf(
            Triple("toggleError", "Fehler ein/aus", ErrorLensSettings.ERROR),
            Triple("toggleWarning", "Warnungen ein/aus", ErrorLensSettings.WARNING),
            Triple("toggleInfo", "Informationen ein/aus", ErrorLensSettings.INFO),
            Triple("toggleHint", "Hinweise ein/aus", ErrorLensSettings.HINT),
        ).forEach { (id, title, level) ->
            cmd(id, "Error Lens: $title") {
                val levels = settings(context).disabledLevels.toMutableSet()
                val nowOff = levels.add(level) || run { levels.remove(level); false }
                context.settings().set("disabledLevels", levels.sorted().joinToString(",") { ErrorLensSettings.levelName(it) })
                ErrorLens.severityName(level) + if (nowOff) " ausgeblendet" else " eingeblendet"
            }
        }
        cmd("nextProblem", "Error Lens: nächstes Problem") { jump(context, forward = true) }
        cmd("previousProblem", "Error Lens: vorheriges Problem") { jump(context, forward = false) }
        cmd("showProblem", "Error Lens: Meldung anzeigen") {
            val (snap, items) = current(context) ?: return@cmd NO_PROBLEMS
            val d = ErrorLensActions.closest(items, snap.caret) ?: return@cmd NO_PROBLEMS
            listOfNotNull(d.source, d.code).joinToString(" ").let { if (it.isEmpty()) d.message else "$it: ${d.message}" }
        }
        cmd("disableLine", "Error Lens: Problem in dieser Zeile ignorieren") {
            val (snap, items) = current(context) ?: return@cmd NO_PROBLEMS
            val d = ErrorLensActions.closest(items, snap.caret) ?: return@cmd NO_PROBLEMS
            val edit = ErrorLensActions.ignoreEdit(snap.text, d) ?: return@cmd "Keine Vorlage für ${d.source ?: "diese Quelle"}"
            if (ide.editor.applyEdits(snap.path, listOf(edit))) null else "Einfügen fehlgeschlagen"
        }
    }

    // Snapshot des Editors und gefilterte Diagnosen der aktiven Datei.
    private fun current(context: PluginContext): Pair<com.codeforge.core.domain.extension.ide.IdeEditorSnapshot, List<PluginDiagnostic>>? {
        val snap = context.ide().editor.snapshot()
        val (path, diagnostics) = lastDiagnostics
        if (snap.path == null || snap.path != path) return null
        return snap to ErrorLens.filtered(diagnostics, settings(context))
    }

    private suspend fun jump(context: PluginContext, forward: Boolean): String? {
        val (snap, items) = current(context) ?: return NO_PROBLEMS
        val d = (if (forward) ErrorLensActions.next(items, snap.caret) else ErrorLensActions.previous(items, snap.caret)) ?: return NO_PROBLEMS
        context.ide().editor.select(d.startOffset, d.endOffset.coerceAtLeast(d.startOffset))
        return null
    }

    private fun updateStatus(context: PluginContext, s: ErrorLensSettings, text: String, diagnostics: List<PluginDiagnostic>, cursor: Int) {
        val bar = runCatching { context.ide().statusBar }.getOrNull() ?: return
        val shown = if (s.enabled) ErrorLens.filtered(diagnostics, s) else emptyList()
        val status = ErrorLensActions.statusText(text, shown, cursor, s.statusBar, s.maxLength)
        if (status == null) bar.remove(STATUS_ID) else bar.set(STATUS_ID, status, "Error Lens – zum nächsten Problem", "nextProblem")
    }

    override fun onUnload() {
        lastDiagnostics = "" to emptyList()
    }

    private companion object {
        const val CATEGORY = "Error Lens"
        const val STATUS_ID = "problems"
        const val NO_PROBLEMS = "Keine Probleme in dieser Datei"
    }
}

private const val MIN_LENGTH = 20
private const val MAX_LENGTH = 160
private const val MAX_NEARBY = 50

// Einstellungen der Plugin-Seite (Namen wie in VS Code: errorLens.*).
private fun settings(context: PluginContext): ErrorLensSettings {
    val s = context.settings()
    fun flag(key: String, default: Boolean) = s.getString(key).toBooleanStrictOrNull() ?: default
    return ErrorLensSettings(
        minSeverity = ErrorLensSettings.severityOf(s.getString("minSeverity")),
        showSource = flag("showSource", true),
        showCount = flag("showCount", true),
        maxLength = s.getString("maxLength").toIntOrNull()?.coerceIn(MIN_LENGTH, MAX_LENGTH)
            ?: ErrorLensSettings.DEFAULT_MAX_LENGTH,
        followCursor = s.getString("followCursor").ifBlank { ErrorLensSettings.FOLLOW_ALL },
        messageTemplate = s.getString("messageTemplate"),
        excludeMessages = ErrorLensSettings.patternsOf(s.getString("excludeMessages")),
        excludeSources = ErrorLensSettings.sourcesOf(s.getString("excludeSources")),
        background = s.getString("background").ifBlank { ErrorLensSettings.BACKGROUND_LINE },
        enabled = flag("enabled", true),
        disabledLevels = ErrorLensSettings.levelsOf(s.getString("disabledLevels")),
        followCursorMore = s.getString("followCursorMore").toIntOrNull()?.coerceIn(0, MAX_NEARBY) ?: 0,
        messageEnabled = flag("messageEnabled", true),
        replaceLinebreaks = flag("replaceLinebreaks", false),
        excludeFiles = ErrorLensSettings.globsOf(s.getString("excludeFiles")),
        statusBar = s.getString("statusBar").ifBlank { ErrorLensActions.STATUS_CLOSEST },
    )
}
