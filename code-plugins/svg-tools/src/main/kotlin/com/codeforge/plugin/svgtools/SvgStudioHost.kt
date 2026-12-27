/**
 * Plugin: SVG-Studio – Einbindung in die App: Editor der Werkbank für `.svg` (API 9), Bildschirm „SVG-Studio“
 * (aus Befehlen) und Bildschirm „Neue SVG-Datei“ mit Vorlagen.
 */
package com.codeforge.plugin.svgtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.EditorProvider
import com.codeforge.libs.plugin_api.EditorSession
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.TextEdit
import com.codeforge.libs.plugin_ui_api.PluginEditorScope
import com.codeforge.libs.plugin_ui_api.PluginEditorView
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.launch

/** SVG-Studio als Editor der Werkbank; mit [direct] öffnet die App `.svg` gleich im Studio (Vorrang 2). */
class SvgEditorProvider(private val session: SvgSession, private val direct: () -> Boolean) : EditorProvider {
    override val id = "svg-studio"
    override val displayName = "SVG-Studio"
    override val contentId = SvgStudioView.ID

    override fun priority(path: String): Int = when {
        !path.endsWith(".svg", ignoreCase = true) -> 0
        direct() -> PREFERRED
        else -> OFFERED
    }

    override suspend fun open(path: String): EditorSession {
        session.open(path)
        return SvgEditorSession(path, session)
    }

    private companion object {
        const val PREFERRED = 2
        const val OFFERED = 1
    }
}

// Text-Sitzung für andere Plugins (Lesen/Ändern/Speichern über das Studio).
private class SvgEditorSession(override val path: String, private val session: SvgSession) : EditorSession {
    override fun text(): String = session.state.value.text
    override fun selection(): IntRange = IntRange.EMPTY
    override fun apply(edit: TextEdit) = session.transform { it.replaceRange(edit.start, edit.end, edit.newText) }
    override suspend fun save(): Boolean {
        session.save()
        return true
    }
}

/** Gemeinsame Teile der Studio-Oberflächen. */
class SvgStudioParts(val session: SvgSession, val exporter: SvgExporter, val ide: IdeApi, val precision: () -> Int)

/** Editor-Ansicht (Datei aus dem Dateibaum). */
class SvgStudioView(private val parts: SvgStudioParts) : PluginEditorView {
    override val id = ID

    @Composable
    override fun Content(scope: PluginEditorScope, modifier: Modifier) {
        LaunchedEffect(scope.path) { parts.session.open(scope.path) }
        StudioContent(parts, scope, modifier)
    }

    companion object {
        const val ID = "svg-studio"
    }
}

/** Vollbild „SVG-Studio“ für die zuletzt geöffnete Datei. */
class SvgStudioScreen(private val parts: SvgStudioParts) : PluginScreen {
    override val id = ID
    override val title = "SVG-Studio"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) = StudioContent(parts, scope, modifier)

    companion object {
        const val ID = "studio"
    }
}

@Composable
private fun StudioContent(parts: SvgStudioParts, scope: PluginUiScope, modifier: Modifier) {
    val actions = remember(parts, scope) {
        SvgStudioActions(
            openSource = {
                val path = parts.session.state.value.path
                if (parts.session.state.value.dirty) parts.session.save()
                scope.close()
                if (path != null) parts.session.background { parts.ide.editor.open(path) }
            },
            precision = parts.precision,
            ide = parts.ide,
        )
    }
    SvgStudio(parts.session, parts.exporter, actions, modifier)
}

/** Bildschirm „Neue SVG-Datei“: Name, Größe, Vorlage, Vorschau. */
class SvgNewScreen(private val parts: SvgStudioParts, private val targetDir: () -> String?, private val pluginId: String) : PluginScreen {
    override val id = ID
    override val title = "Neue SVG-Datei"

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val coroutines = rememberCoroutineScope()
        var name by remember { mutableStateOf("grafik") }
        var width by remember { mutableStateOf("24") }
        var height by remember { mutableStateOf("24") }
        var template by remember { mutableStateOf(SvgTemplates.ALL[1]) }
        val dir = remember { targetDir() }
        val w = width.toIntOrNull()?.coerceIn(1, MAX_SIZE) ?: DEFAULT_SIZE
        val h = height.toIntOrNull()?.coerceIn(1, MAX_SIZE) ?: DEFAULT_SIZE
        val svg = remember(template, w, h) { template.build(w, h) }
        val state by parts.session.state.collectAsState()
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = CfSpace.Xxl)) {
            SvgPreviewPane(svg, fullscreen = false, modifier = Modifier.fillMaxWidth().height(PREVIEW_DP.dp))
            CfGroup(title = "Datei") {
                Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, suffix = { Text(".svg") }, singleLine = true,
                        shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                        NumberField("Breite", width, { width = it }, Modifier.weight(1f))
                        NumberField("Höhe", height, { height = it }, Modifier.weight(1f))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                        SIZES.forEach { s -> CfChip("$s", selected = w == s && h == s, onClick = { width = "$s"; height = "$s" }) }
                    }
                    Text("Ordner: ${dir ?: "Projekt öffnen"}", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
                }
            }
            CfGroup(title = "Vorlage") {
                FlowRow(Modifier.padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                    SvgTemplates.ALL.forEach { t -> CfChip(t.title, selected = t == template, onClick = { template = t }) }
                }
            }
            CfPrimaryButton(
                "Anlegen und öffnen",
                onClick = {
                    val folder = dir ?: return@CfPrimaryButton parts.session.notify("Kein Projekt geöffnet")
                    val file = uniqueFile(File(folder), name.trim().removeSuffix(".svg").ifEmpty { "grafik" })
                    coroutines.launch {
                        runCatching { parts.session.write(file.absolutePath, svg) }.fold(
                            {
                                parts.session.open(file.absolutePath)
                                parts.ide.navigation.navigate(IdeNavTarget.PluginScreen(pluginId, SvgStudioScreen.ID))
                            },
                            { parts.session.notify("Anlegen fehlgeschlagen: ${it.message}") },
                        )
                    }
                },
                enabled = dir != null && !state.loading,
                modifier = Modifier.padding(CfSpace.L),
            )
        }
    }

    @Composable
    private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
        OutlinedTextField(value, onChange, label = { Text("$label (px)") }, singleLine = true, shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
    }

    private fun uniqueFile(dir: File, base: String): File =
        generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "$base.svg" else "$base-$it.svg") }.first { !it.exists() }

    companion object {
        const val ID = "new"
        private val SIZES = listOf(24, 48, 108, 512, 1024)
        private const val DEFAULT_SIZE = 24
        private const val MAX_SIZE = 8192
        private const val PREVIEW_DP = 200
    }
}
