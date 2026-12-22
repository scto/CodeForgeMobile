/**
 * Plugin: Hex-Editor – Editor-Beitrag (API 9, Plugin-Basis-Plan Phase 3)
 *
 * Meldet den Hex-Editor als [EditorProvider]: Binärdateien öffnet die App direkt damit (Vorrang 2), alle anderen
 * Dateien lassen sich über „Öffnen mit …“ im Dateibaum im Hex-Editor anzeigen (Vorrang 1).
 */
package com.codeforge.plugin.hex

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.codeforge.libs.plugin_api.EditorProvider
import com.codeforge.libs.plugin_api.EditorSession
import com.codeforge.libs.plugin_api.TextEdit
import com.codeforge.libs.plugin_ui_api.PluginEditorScope
import com.codeforge.libs.plugin_ui_api.PluginEditorView

/** Hex-Editor als Editor der Werkbank. */
class HexEditorProvider(private val session: HexSession) : EditorProvider {
    override val id = "hex"
    override val displayName = "Hex-Editor"
    override val contentId = HexEditorScreen.ID

    override fun priority(path: String): Int = if (HexFiles.isBinary(path)) PREFERRED else OFFERED

    override suspend fun open(path: String): EditorSession {
        session.open(path)
        return HexEditorSession(path, session)
    }

    private companion object {
        const val PREFERRED = 2
        const val OFFERED = 1
    }
}

/** Zeichnet die geöffnete Datei mit der Oberfläche des Hex-Editors. */
class HexEditorView(private val screen: HexEditorScreen, private val session: HexSession) : PluginEditorView {
    override val id = HexEditorScreen.ID

    @Composable
    override fun Content(scope: PluginEditorScope, modifier: Modifier) {
        LaunchedEffect(scope.path) {
            if (session.state.value.path != scope.path) session.open(scope.path)
        }
        screen.Content(scope, modifier)
    }
}

// Bytes statt Text: Änderungen laufen über die Hex-Oberfläche; Text-Änderungen anderer Plugins gibt es hier nicht.
private class HexEditorSession(override val path: String, private val session: HexSession) : EditorSession {
    override fun text(): String = ""
    override fun selection(): IntRange = IntRange.EMPTY
    override fun apply(edit: TextEdit) = Unit
    override suspend fun save(): Boolean {
        session.save()
        return true
    }
}

/** Dateiendungen, die der Hex-Editor direkt übernimmt. */
object HexFiles {
    private val BINARY = setOf("bin", "dat", "dex", "class", "so", "o", "a", "arsc", "img", "raw", "db", "sqlite", "keystore", "jks")

    /** Ob [path] eine Binärdatei laut Endung ist. */
    fun isBinary(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in BINARY
}
