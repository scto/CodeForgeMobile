/**
 * Plugin: Design-Studio – Reiter Frames, Vorschau, Code, Export und Import sowie der Frame-Dialog (Name, Größe,
 * Vorgaben).
 */
package com.codeforge.plugin.designstudio

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.codeforge.plugin.svgtools.SvgCodePane
import com.codeforge.plugin.svgtools.SvgExport
import com.codeforge.plugin.svgtools.SvgExportPane
import com.codeforge.plugin.svgtools.SvgExporter
import com.codeforge.plugin.svgtools.SvgPreviewPane
import com.codeforge.plugin.svgtools.SvgState
import com.codeforge.plugin.svgtools.SvgStudioActions
import com.codeforge.plugin.svgtools.SvgVector
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.launch

/** Liste der Frames mit Bearbeiten/Löschen. */
@Composable
fun FramesPane(
    frames: List<DesignFrame>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onEdit: (DesignFrame) -> Unit,
    onRemove: (DesignFrame) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize()) {
        items(frames, key = { it.index }) { f ->
            CfListRow(
                title = (if (f.index == selected) "● " else "") + f.name,
                subtitle = "${size(f)} · x ${f.x.toInt()}, y ${f.y.toInt()}",
                onClick = { onSelect(f.index) },
            ) {
                CfIconButton(Icons.Filled.Edit, "Name und Größe", onClick = { onEdit(f) })
                CfIconButton(Icons.Filled.Delete, "Löschen", onClick = { onRemove(f) })
            }
        }
        item { CfPrimaryButton("Frame hinzufügen", onClick = onAdd, modifier = Modifier.padding(CfSpace.L)) }
    }
}

/** Name, Breite und Höhe eines Frames (neu oder bestehend). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FrameDialog(frame: DesignFrame?, initialName: String, onDismiss: () -> Unit, onApply: (String, Int, Int) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var width by remember { mutableStateOf("${frame?.width?.toInt() ?: DesignDoc.PRESETS[0].width}") }
    var height by remember { mutableStateOf("${frame?.height?.toInt() ?: DesignDoc.PRESETS[0].height}") }
    val w = width.toIntOrNull()?.coerceIn(1, MAX_PX)
    val h = height.toIntOrNull()?.coerceIn(1, MAX_PX)
    CfDialog(
        title = if (frame == null) "Neuer Frame" else "Frame bearbeiten",
        confirmLabel = if (frame == null) "Anlegen" else "Übernehmen",
        onConfirm = { if (w != null && h != null && name.isNotBlank()) onApply(name.trim(), w, h) },
        onDismiss = onDismiss,
        dismissLabel = "Abbrechen",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                NumberField("Breite", width, { width = it }, Modifier.weight(1f))
                NumberField("Höhe", height, { height = it }, Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                DesignDoc.PRESETS.forEach { p ->
                    CfChip("${p.label} ${p.width}×${p.height}", selected = w == p.width && h == p.height, onClick = {
                        width = "${p.width}"
                        height = "${p.height}"
                    })
                }
                CfChip("Drehen", selected = false, onClick = {
                    val old = width
                    width = height
                    height = old
                })
            }
        }
    }
}

/** Vorschau des gewählten Frames. */
@Composable
fun FramePreviewPane(text: String, frame: DesignFrame, modifier: Modifier = Modifier) {
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    val svg = remember(text, frame.index) { DesignDoc.frameSvg(text, frame.index).orEmpty() }
    Column(modifier.fillMaxSize()) {
        Text("${frame.name} · ${size(frame)}", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary,
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S))
        SvgPreviewPane(svg, fullscreen, modifier = Modifier.weight(1f), onFullscreen = { fullscreen = it })
    }
}

private enum class CodeView(val label: String) { DESIGN("Design-SVG"), FRAME("Frame-SVG"), VECTOR("Vector Drawable"), COMPOSE("Compose"), HTML("HTML") }

/** Quellcode: Design (bearbeitbar) oder der Frame als SVG, Vector Drawable, Compose oder HTML. */
@Composable
fun DesignCodePane(text: String, frame: DesignFrame, parts: DesignParts, modifier: Modifier = Modifier) {
    var view by rememberSaveable { mutableStateOf(CodeView.DESIGN) }
    val clipboard = LocalClipboardManager.current
    val actions = remember(parts) { SvgStudioActions(openSource = {}, precision = { PRECISION }, ide = parts.ide) }
    val code = remember(text, frame.index, view) { frameCode(text, frame, view) }
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(CfColors.panel).horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.S, vertical = CfSpace.Xs),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
        ) {
            CodeView.entries.forEach { v -> CfChip(v.label, selected = v == view, onClick = { view = v }) }
            if (view != CodeView.DESIGN) {
                CfIconButton(Icons.Filled.ContentCopy, "Kopieren", onClick = {
                    clipboard.setText(AnnotatedString(code))
                    parts.session.notify("${view.label} kopiert")
                })
            }
        }
        if (view == CodeView.DESIGN) {
            SvgCodePane(text, parts.session, actions, Modifier.weight(1f))
        } else {
            SelectionContainer(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                Text(code, fontFamily = FontFamily.Monospace, fontSize = CODE_SP.sp, color = CfColors.text, modifier = Modifier.padding(CfSpace.M))
            }
        }
    }
}

private fun frameCode(text: String, frame: DesignFrame, view: CodeView): String {
    val svg = DesignDoc.frameSvg(text, frame.index).orEmpty()
    val name = DesignDoc.slug(frame.name)
    return when (view) {
        CodeView.DESIGN, CodeView.FRAME -> svg
        CodeView.VECTOR -> SvgVector.convert(svg)?.let { SvgExport.vectorDrawable(it) } ?: NO_VECTOR
        CodeView.COMPOSE -> SvgVector.convert(svg)?.let { SvgExport.imageVector(it, SvgExport.kotlinName("$name.svg")) } ?: NO_VECTOR
        CodeView.HTML -> DesignIo.html(frame.name, svg)
    }
}

/** Export des Designs (SVG, PDF) und des gewählten Frames (SVG, HTML und alles aus dem SVG-Studio). */
@Composable
fun DesignExportPane(state: SvgState, frame: DesignFrame, parts: DesignParts, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val path = state.path ?: return
    val dir = File(path).parentFile ?: return
    val base = File(path).nameWithoutExtension
    val frameBase = "$base-${DesignDoc.slug(frame.name)}"
    val frameSvg = remember(state.text, frame.index) { DesignDoc.frameSvg(state.text, frame.index).orEmpty() }
    LaunchedEffect(frameSvg, frameBase) { parts.frameSession.preset(File(dir, "$frameBase.svg").absolutePath, frameSvg) }
    val exporter = remember(parts) { SvgExporter(parts.frameSession) { parts.ide.files.projectRoot() } }
    val actions = remember(parts) { SvgStudioActions(openSource = {}, precision = { PRECISION }, ide = parts.ide) }
    var busy by remember { mutableStateOf<String?>(null) }
    fun run(label: String, work: suspend () -> String) {
        if (busy != null) return
        busy = label
        scope.launch {
            val message = runCatching { work() }.getOrElse { "Fehler: ${it.message}" }
            busy = null
            parts.session.notify(message)
        }
    }
    Column(modifier.fillMaxSize()) {
        busy?.let { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        ) {
            CfSecondaryButton("Frame als SVG", onClick = {
                run("SVG wird geschrieben …") { saved(parts, DesignIo.unique(dir, frameBase, "svg"), frameSvg) }
            })
            CfSecondaryButton("Frame als HTML", onClick = {
                run("HTML wird geschrieben …") { saved(parts, DesignIo.unique(dir, frameBase, "html"), DesignIo.html(frame.name, frameSvg)) }
            })
            CfSecondaryButton("Design als SVG", onClick = {
                run("SVG wird geschrieben …") { saved(parts, DesignIo.unique(dir, base, "svg"), state.text) }
            })
            CfPrimaryButton("PDF (alle Frames)", onClick = {
                run("PDF wird gerendert …") {
                    val file = DesignIo.unique(dir, base, "pdf")
                    val pages = DesignIo.writePdf(context, state.text, file)
                    "PDF mit $pages Seite(n): ${file.name}"
                }
            })
        }
        Text("Frame „${frame.name}“ (${size(frame)}): Vector Drawable, Compose, PNG und Web", style = MaterialTheme.typography.labelMedium,
            color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
        val frameState by parts.frameSession.state.collectAsState()
        if (frameState.path != null) SvgExportPane(frameState, parts.frameSession, exporter, actions, Modifier.weight(1f))
    }
}

private suspend fun saved(parts: DesignParts, file: File, text: String): String {
    parts.session.write(file.absolutePath, text)
    return "Gespeichert: ${file.name}"
}

/** Import aus dem Projekt: SVG als neuer Frame, Bilder in den gewählten Frame, Designs öffnen. */
@Composable
fun DesignImportPane(parts: DesignParts, frame: DesignFrame?, onImported: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<File>?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    val root = remember { parts.ide.files.projectRoot() }
    LaunchedEffect(root) { files = root?.let { DesignIo.importable(it) }.orEmpty() }
    val shown = remember(files, filter) { files.orEmpty().filter { filter.isBlank() || it.name.contains(filter, ignoreCase = true) } }
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(filter, { filter = it }, label = { Text("Datei suchen (SVG, PNG, JPG, WebP, GIF, .cfdesign)") }, singleLine = true,
            shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().padding(CfSpace.M))
        when {
            root == null -> CfEmptyState(title = "Kein Projekt geöffnet")
            files == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            shown.isEmpty() -> CfEmptyState(title = "Keine passenden Dateien im Projekt")
            else -> LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.path }) { file ->
                    val kind = ImportKind.of(file.name)
                    CfListRow(
                        title = file.name,
                        subtitle = file.parentFile?.path?.removePrefix(root)?.trimStart('/')?.ifEmpty { "/" },
                        leading = {
                            androidx.compose.material3.Icon(
                                when (kind) {
                                    ImportKind.IMAGE -> Icons.Filled.Image
                                    ImportKind.DESIGN -> Icons.Filled.Dashboard
                                    else -> Icons.Filled.Brush
                                },
                                contentDescription = null,
                                tint = CfColors.textSecondary,
                            )
                        },
                        onClick = {
                            scope.launch {
                                val message = runCatching { import(parts, file, kind, frame) }.getOrElse { "Import fehlgeschlagen: ${it.message}" }
                                parts.session.notify(message)
                                if (kind != ImportKind.DESIGN) onImported()
                            }
                        },
                    )
                }
            }
        }
    }
}

private suspend fun import(parts: DesignParts, file: File, kind: ImportKind?, frame: DesignFrame?): String {
    val session = parts.session
    val text = session.state.value.text
    return when (kind) {
        ImportKind.DESIGN -> {
            if (session.state.value.dirty) session.save()
            session.open(file.absolutePath)
            "Geöffnet: ${file.name}"
        }
        ImportKind.SVG -> {
            session.update(DesignDoc.addSvgFrame(text, DesignIo.readText(file.absolutePath), file.nameWithoutExtension))
            "Als Frame eingefügt: ${file.name}"
        }
        ImportKind.IMAGE -> {
            val target = frame ?: return "Zuerst einen Frame anlegen"
            val (uri, w, h) = DesignIo.imageData(file.absolutePath)
            session.update(DesignDoc.insertIntoFrame(text, target.index, DesignDoc.imageMarkup(uri, w, h, target)))
            "In „${target.name}“ eingefügt: ${file.name}"
        }
        null -> "Format nicht unterstützt"
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(value, onChange, label = { Text("$label (px)") }, singleLine = true, shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
}

private fun size(f: DesignFrame) = "${f.width.toInt()} × ${f.height.toInt()} px"

private const val MAX_PX = 16384
private const val PRECISION = 3
private const val CODE_SP = 12
private const val NO_VECTOR = "// Dieser Frame lässt sich nicht als Vektor darstellen (z. B. Bilder oder Text)."
