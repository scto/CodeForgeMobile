/**
 * Plugin: Error Lens (API 7, App-Prozess)
 *
 * Nach dem Vorbild von Error Lens (usernamehw.errorlens): Meldungen der Sprachserver erscheinen als Hinweis am Ende
 * der betroffenen Zeile. Die App ruft den [LineAnnotationProvider] nach Änderungen am Text und an den Diagnosen.
 */
package com.codeforge.plugin.errorlens

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext

class ErrorLensPlugin : CodeForgePlugin {

    override fun onLoad(context: PluginContext) {
        context.register(
            PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
            LineAnnotationProvider { editor, diagnostics -> ErrorLens.annotations(editor.text, diagnostics, settings(context)) }
        )
    }

    override fun onUnload() = Unit

    private fun settings(context: PluginContext): ErrorLensSettings {
        val s = context.settings()
        return ErrorLensSettings(
            minSeverity = ErrorLensSettings.severityOf(s.getString("minSeverity")),
            showSource = s.getString("showSource").toBooleanStrictOrNull() ?: true,
            showCount = s.getString("showCount").toBooleanStrictOrNull() ?: true,
            maxLength = s.getString("maxLength").toIntOrNull()?.coerceIn(MIN_LENGTH, MAX_LENGTH)
                ?: ErrorLensSettings.DEFAULT_MAX_LENGTH
        )
    }

    private companion object {
        const val MIN_LENGTH = 20
        const val MAX_LENGTH = 160
    }
}
