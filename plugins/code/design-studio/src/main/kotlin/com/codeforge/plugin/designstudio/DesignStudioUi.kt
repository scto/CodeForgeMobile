/**
 * Plugin: Design-Studio – Oberfläche: Werkzeugleiste (Rückgängig, Wiederholen, Speichern, Frame hinzufügen, KI) und
 * Reiter Design · Frames · Vorschau · Code · Export · Import. Der gewählte Frame gilt für Vorschau, Code und Export.
 */
package com.codeforge.plugin.designstudio

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.plugin.svgtools.SvgAiDialog
import com.codeforge.plugin.svgtools.SvgDrawPane
import com.codeforge.plugin.svgtools.SvgState
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import java.io.File

/** Das Design-Studio für das Design in `parts.session`. */
@Composable
fun DesignStudio(parts: DesignParts, modifier: Modifier = Modifier) {
    val session = parts.session
    val state by session.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var frameIndex by rememberSaveable { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<DesignDialog?>(null) }
    LaunchedEffect(session) { session.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(parts.frameSession) { parts.frameSession.messages.collect { snackbar.showSnackbar(it) } }
    val frames = remember(state.text) { DesignDoc.frames(state.text) }
    val current = frames.getOrNull(frameIndex.coerceAtMost(frames.lastIndex).coerceAtLeast(0))
    // Ein einfaches SVG ohne Frames wird beim ersten Öffnen zu einem Design mit einem Frame.
    LaunchedEffect(state.path, state.loading) {
        if (!state.loading && state.error == null && state.text.isNotBlank() && !DesignDoc.isDesign(state.text)) {
            session.update(DesignDoc.wrap(state.text, File(state.path.orEmpty()).nameWithoutExtension.ifEmpty { "Frame" }))
        }
    }
    Box(modifier.fillMaxSize().background(CfColors.canvas)) {
        Column(Modifier.fillMaxSize()) {
            DesignToolbar(state, parts, onAddFrame = { dialog = DesignDialog.AddFrame }, onAi = { dialog = DesignDialog.Ai })
            CfTabs(
                tabs = listOf(CfTab("Design"), CfTab("Frames", frames.size), CfTab("Vorschau"), CfTab("Code"), CfTab("Export"), CfTab("Import")),
                selected = tab,
                onSelect = { tab = it },
            )
            if (tab in FRAME_TABS && frames.size > 1) {
                FrameChips(frames, current?.index ?: 0) { frameIndex = it }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val center = Modifier.align(Alignment.Center)
                when {
                    state.path == null -> CfEmptyState(title = "Kein Design geöffnet", message = "Befehl „Neues Design“ oder eine .cfdesign-Datei öffnen", modifier = center)
                    state.loading -> CfEmptyState(title = "Lade …", modifier = center)
                    state.error != null -> CfEmptyState(title = state.error.orEmpty(), modifier = center)
                    tab == 0 -> SvgDrawPane(state.text, session, design = true, onSelection = { sel ->
                        sel?.frame?.takeIf { it.isNotEmpty() }?.let { name -> frames.firstOrNull { it.name == name }?.let { frameIndex = it.index } }
                    })
                    tab == 1 -> FramesPane(frames, current?.index ?: 0, onSelect = { frameIndex = it }, onEdit = { dialog = DesignDialog.EditFrame(it) },
                        onRemove = { dialog = DesignDialog.RemoveFrame(it) }, onAdd = { dialog = DesignDialog.AddFrame })
                    current == null -> CfEmptyState(title = "Keine Frames", message = "Mit „+“ einen Frame anlegen", modifier = center)
                    tab == 2 -> FramePreviewPane(state.text, current)
                    tab == CODE_TAB -> DesignCodePane(state.text, current, parts)
                    tab == EXPORT_TAB -> DesignExportPane(state, current, parts)
                    else -> DesignImportPane(parts, current, onImported = { tab = 0 })
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = SNACK_DP.dp))
    }
    DesignDialogs(dialog, state.text, frames, current?.index ?: 0, parts, onDone = { dialog = null }, onFrameAdded = { frameIndex = it })
}

/** Offener Dialog. */
sealed interface DesignDialog {
    /** Neuer Frame. */
    data object AddFrame : DesignDialog

    /** KI je Frame (neu erstellen oder ändern). */
    data object Ai : DesignDialog

    /** Frame umbenennen / Größe ändern. */
    data class EditFrame(val frame: DesignFrame) : DesignDialog

    /** Frame löschen (Rückfrage). */
    data class RemoveFrame(val frame: DesignFrame) : DesignDialog
}

@Composable
private fun DesignDialogs(
    dialog: DesignDialog?,
    text: String,
    frames: List<DesignFrame>,
    selected: Int,
    parts: DesignParts,
    onDone: () -> Unit,
    onFrameAdded: (Int) -> Unit,
) {
    val session = parts.session
    when (dialog) {
        null -> Unit
        DesignDialog.AddFrame -> FrameDialog(null, "Frame ${frames.size + 1}", onDismiss = onDone) { name, w, h ->
            session.update(DesignDoc.addFrame(text, name, w, h))
            onFrameAdded(frames.size)
            onDone()
        }
        // Je Frame ein Bild in dessen Größe (bzw. Änderung des vorhandenen Inhalts); ohne Frames ein neuer Frame.
        DesignDialog.Ai -> if (frames.isNotEmpty()) {
            DesignAiDialog(parts.ide, text, frames, selected, onDismiss = onDone) { updated ->
                session.update(updated)
                onDone()
            }
        } else {
            SvgAiDialog(parts.ide, current = "", onDismiss = onDone) { svg ->
                session.update(DesignDoc.addSvgFrame(text, svg, "KI-Entwurf"))
                onFrameAdded(frames.size)
                onDone()
            }
        }
        is DesignDialog.EditFrame -> FrameDialog(dialog.frame, dialog.frame.name, onDismiss = onDone) { name, w, h ->
            session.update(DesignDoc.updateFrame(text, dialog.frame.index, name, w, h))
            onDone()
        }
        is DesignDialog.RemoveFrame -> com.codeforge.ui3.CfDialog(
            title = "Frame „${dialog.frame.name}“ löschen?",
            confirmLabel = "Löschen",
            onConfirm = {
                session.update(DesignDoc.removeFrame(text, dialog.frame.index))
                onDone()
            },
            onDismiss = onDone,
            dismissLabel = "Abbrechen",
            destructive = true,
        )
    }
}

@Composable
private fun DesignToolbar(state: SvgState, parts: DesignParts, onAddFrame: () -> Unit, onAi: () -> Unit) {
    val session = parts.session
    Row(
        Modifier.fillMaxWidth().background(CfColors.panel).padding(start = CfSpace.L, end = CfSpace.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            (if (state.dirty) "● " else "") + state.fileName.ifEmpty { "Design-Studio" },
            style = MaterialTheme.typography.titleSmall,
            color = CfColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        CfIconButton(Icons.AutoMirrored.Filled.Undo, "Rückgängig", onClick = session::undo, enabled = state.canUndo)
        CfIconButton(Icons.AutoMirrored.Filled.Redo, "Wiederholen", onClick = session::redo, enabled = state.canRedo)
        CfIconButton(Icons.Filled.AddBox, "Frame hinzufügen", onClick = onAddFrame, enabled = state.path != null)
        CfIconButton(Icons.Filled.AutoAwesome, "KI für Frames", onClick = onAi, enabled = state.path != null)
        CfIconButton(Icons.Filled.Save, "Speichern", onClick = session::save, enabled = state.dirty)
    }
}

@Composable
private fun FrameChips(frames: List<DesignFrame>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(CfColors.panel).horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.S, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
    ) {
        frames.forEach { f -> CfChip(f.name, selected = f.index == selected, onClick = { onSelect(f.index) }) }
    }
}

private val FRAME_TABS = setOf(2, 3, 4, 5)
private const val CODE_TAB = 3
private const val EXPORT_TAB = 4
private const val SNACK_DP = 24
