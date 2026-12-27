/**
 * Plugin: Error Lens (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Error Lens (usernamehw.errorlens): Meldungen der Sprachserver erscheinen als Hinweis am Ende
 * der betroffenen Zeile, die Zeile (oder nur der Bereich) wird in der Farbe des Schweregrads hinterlegt. Optional nur
 * an der Cursorzeile bzw. für das nächste Problem, mit eigener Vorlage und Ausschlussfiltern.
 */
package com.codeforge.plugin.errorlens

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginDiagnostic
import com.codeforge.libs.plugin_api.TextDecorationProvider

class ErrorLensPlugin : CodeForgePlugin {

    // Letzte Diagnosen je Datei: Hinterlegungen bekommen keine Diagnosen, die App fragt beide nacheinander ab.
    @Volatile
    private var lastDiagnostics: Pair<String, List<PluginDiagnostic>> = "" to emptyList()

    override fun onLoad(context: PluginContext) {
        context.register(
            PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
            LineAnnotationProvider { editor, diagnostics ->
                lastDiagnostics = editor.filePath to diagnostics
                ErrorLens.annotations(editor.text, diagnostics, settings(context), editor.cursorOffset)
            }
        )
        context.register(
            PluginAnnotationPoints.TEXT_DECORATION_PROVIDER,
            TextDecorationProvider { editor ->
                val (path, diagnostics) = lastDiagnostics
                if (path != editor.filePath) {
                    emptyList()
                } else {
                    ErrorLens.decorations(editor.text, diagnostics, settings(context), editor.cursorOffset)
                }
            }
        )
    }

    override fun onUnload() {
        lastDiagnostics = "" to emptyList()
    }
}

private const val MIN_LENGTH = 20
private const val MAX_LENGTH = 160

// Einstellungen der Plugin-Seite (Namen wie in VS Code: errorLens.*).
private fun settings(context: PluginContext): ErrorLensSettings {
    val s = context.settings()
    return ErrorLensSettings(
        minSeverity = ErrorLensSettings.severityOf(s.getString("minSeverity")),
        showSource = s.getString("showSource").toBooleanStrictOrNull() ?: true,
        showCount = s.getString("showCount").toBooleanStrictOrNull() ?: true,
        maxLength = s.getString("maxLength").toIntOrNull()?.coerceIn(MIN_LENGTH, MAX_LENGTH)
            ?: ErrorLensSettings.DEFAULT_MAX_LENGTH,
        followCursor = s.getString("followCursor").ifBlank { ErrorLensSettings.FOLLOW_ALL },
        messageTemplate = s.getString("messageTemplate"),
        excludeMessages = ErrorLensSettings.patternsOf(s.getString("excludeMessages")),
        excludeSources = ErrorLensSettings.sourcesOf(s.getString("excludeSources")),
        background = s.getString("background").ifBlank { ErrorLensSettings.BACKGROUND_LINE },
    )
}
