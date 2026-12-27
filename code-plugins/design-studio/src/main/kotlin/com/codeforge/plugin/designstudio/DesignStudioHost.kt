/**
 * Plugin: Design-Studio – Einbindung: Editor der Werkbank für `.cfdesign`, Bildschirm „Design-Studio“ und Bildschirm
 * „Neues Design“ (Name, Frame-Größen, Ordner).
 */
package com.codeforge.plugin.designstudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.codeforge.plugin.svgtools.SvgPreviewPane
import com.codeforge.plugin.svgtools.SvgSession
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.launch

/** Gemeinsame Teile: Sitzung des Designs, Sitzung des gewählten Frames (Export), IDE, Plugin-ID. */
class DesignParts(val session: SvgSession, val frameSession: SvgSession, val ide: IdeApi, val pluginId: String)

/** `.cfdesign` öffnet direkt im Design-Studio. */
class DesignEditorProvider(private val session: SvgSession) : EditorProvider {
    override val id = "design-studio"
    override val displayName = "Design-Studio"
    override val contentId = DesignStudioView.ID

    override fun priority(path: String): Int = if (ImportKind.of(path) == ImportKind.DESIGN) PREFERRED else 0

    override suspend fun open(path: String): EditorSession {
        session.open(path)
        return DesignEditorSession(path, session)
    }

    private companion object {
        const val PREFERRED = 2
    }
}

// Text-Sitzung für andere Plugins.
private class DesignEditorSession(override val path: String, private val session: SvgSession) : EditorSession {
    override fun text(): String = session.state.value.text
    override fun selection(): IntRange = IntRange.EMPTY
    override fun apply(edit: TextEdit) = session.transform { it.replaceRange(edit.start, edit.end, edit.newText) }
    override suspend fun save(): Boolean {
        session.save()
        return true
    }
}

/** Editor-Ansicht (Datei aus dem Dateibaum). */
class DesignStudioView(private val parts: DesignParts) : PluginEditorView {
    override val id = ID

    @Composable
    override fun Content(scope: PluginEditorScope, modifier: Modifier) {
        LaunchedEffect(scope.path) { parts.session.open(scope.path) }
        DesignStudio(parts, modifier)
    }

    companion object {
        const val ID = "design-studio"
    }
}

/** Vollbild „Design-Studio“ für das zuletzt geöffnete Design. */
class DesignStudioScreen(private val parts: DesignParts) : PluginScreen {
    override val id = ID
    override val title = "Design-Studio"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) = DesignStudio(parts, modifier)

    companion object {
        const val ID = "studio"
    }
}

/** Bildschirm „Neues Design“. */
class DesignNewScreen(private val parts: DesignParts, private val targetDir: () -> String?) : PluginScreen {
    override val id = ID
    override val title = "Neues Design"

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val coroutines = rememberCoroutineScope()
        var name by remember { mutableStateOf("design") }
        val chosen = remember { mutableStateListOf(DesignDoc.PRESETS[0]) }
        val dir = remember { targetDir()?.let { if (File(it, "src").isDirectory || File(it, "settings.gradle.kts").isFile) "$it/designs" else it } }
        val preview = remember(chosen.toList()) {
            DesignDoc.create(chosen.map { Triple(it.label, it.width, it.height) }.ifEmpty { listOf(Triple("Frame", DEFAULT_PX, DEFAULT_PX)) })
        }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = CfSpace.Xxl)) {
            SvgPreviewPane(preview, fullscreen = false, modifier = Modifier.fillMaxWidth().height(PREVIEW_DP.dp))
            CfGroup(title = "Datei") {
                Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, suffix = { Text(".${DesignDoc.EXTENSION}") },
                        singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
                    Text("Ordner: ${dir ?: "Projekt öffnen"}", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
                }
            }
            CfGroup(title = "Frames (Mehrfachauswahl)") {
                FlowRow(Modifier.padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                    DesignDoc.PRESETS.forEach { p ->
                        CfChip("${p.label} ${p.width}×${p.height}", selected = p in chosen, onClick = { if (p in chosen) chosen.remove(p) else chosen.add(p) })
                    }
                }
            }
            CfPrimaryButton(
                "Anlegen und öffnen",
                onClick = {
                    val folder = dir ?: return@CfPrimaryButton parts.session.notify("Kein Projekt geöffnet")
                    val file = DesignIo.unique(File(folder), DesignDoc.slug(name.trim().removeSuffix(".${DesignDoc.EXTENSION}")), DesignDoc.EXTENSION)
                    coroutines.launch {
                        runCatching { parts.session.write(file.absolutePath, preview) }.fold(
                            {
                                parts.session.open(file.absolutePath)
                                parts.ide.navigation.navigate(IdeNavTarget.PluginScreen(parts.pluginId, DesignStudioScreen.ID))
                            },
                            { parts.session.notify("Anlegen fehlgeschlagen: ${it.message}") },
                        )
                    }
                },
                enabled = dir != null,
                modifier = Modifier.padding(CfSpace.L),
            )
        }
    }

    companion object {
        const val ID = "new"
        private const val PREVIEW_DP = 200
        private const val DEFAULT_PX = 512
    }
}
