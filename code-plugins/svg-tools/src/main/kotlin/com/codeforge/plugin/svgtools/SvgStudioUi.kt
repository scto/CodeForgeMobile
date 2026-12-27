/**
 * Plugin: SVG-Studio – Oberfläche (UI3-Bausteine, App-Theme): Kopf mit Datei, Rückgängig/Wiederholen und Speichern,
 * Reiter Vorschau · Code · Farben · Struktur · Export. Die Komposition rechnet nichts Teures; IO läuft in der Sitzung
 * oder in Coroutinen.
 */
package com.codeforge.plugin.svgtools

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import com.codeforge.ui3.CfToolbar
import java.util.Locale
import kotlinx.coroutines.delay

/** Aktionen des Studios, die der Host bereitstellt. */
class SvgStudioActions(
    /** Öffnet die Datei im Text-Editor der App (und schließt das Studio). */
    val openSource: () -> Unit,
    /** Nachkommastellen beim Verkleinern (Plugin-Einstellung). */
    val precision: () -> Int,
    /** IDE-Zugriff für den KI-Auftrag (`null` = ohne KI). */
    val ide: com.codeforge.libs.plugin_api.IdeApi? = null,
)

/** Das SVG-Studio für die Datei in [session]. */
@Composable
fun SvgStudio(session: SvgSession, exporter: SvgExporter, actions: SvgStudioActions, modifier: Modifier = Modifier) {
    val state by session.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(session) { session.messages.collect { snackbar.showSnackbar(it) } }
    val colorCount = remember(state.text) { SvgColors.list(state.text).size }
    val nodes = remember(state.text) { SvgXml.parse(state.text)?.let(SvgXml::flatten).orEmpty() }

    Box(modifier.fillMaxSize().background(CfColors.canvas)) {
        Column(Modifier.fillMaxSize()) {
            if (!fullscreen) {
                StudioToolbar(state, session, actions)
                CfTabs(
                    tabs = listOf(
                        CfTab("Vorschau"), CfTab("Zeichnen"), CfTab("Code"), CfTab("Farben", colorCount), CfTab("Struktur", nodes.size),
                        CfTab("Export"),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> CfEmptyState(title = "Lade …", modifier = Modifier.align(Alignment.Center))
                    state.error != null -> CfEmptyState(title = state.error.orEmpty(), modifier = Modifier.align(Alignment.Center))
                    tab == 0 -> SvgPreviewPane(state.text, fullscreen, onFullscreen = { fullscreen = it })
                    tab == 1 -> SvgDrawPane(state.text, session)
                    tab == 2 -> SvgCodePane(state.text, session, actions)
                    tab == 3 -> SvgColorsPane(state.text, session)
                    tab == 4 -> SvgStructurePane(state.text, nodes, session)
                    else -> SvgExportPane(state, session, exporter, actions)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp))
    }
}

@Composable
private fun StudioToolbar(state: SvgState, session: SvgSession, actions: SvgStudioActions) {
    var menu by remember { mutableStateOf(false) }
    var ai by remember { mutableStateOf(false) }
    if (ai && actions.ide != null) {
        SvgAiDialog(actions.ide, state.text, onDismiss = { ai = false }) { result ->
            ai = false
            session.transform({ _, _ -> "SVG von der KI übernommen" }) { result }
        }
    }
    CfToolbar(
        trailing = {
            if (actions.ide != null) CfIconButton(Icons.Filled.AutoAwesome, "SVG mit KI", onClick = { ai = true })
            CfIconButton(Icons.AutoMirrored.Filled.Undo, "Rückgängig", onClick = session::undo, enabled = state.canUndo)
            CfIconButton(Icons.AutoMirrored.Filled.Redo, "Wiederholen", onClick = session::redo, enabled = state.canRedo)
            CfIconButton(Icons.Filled.Save, "Speichern", onClick = session::save, enabled = state.dirty)
            Box {
                CfIconButton(Icons.Filled.MoreVert, "Mehr", onClick = { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Verkleinern") }, onClick = {
                        menu = false
                        val precision = actions.precision()
                        session.transform(::savings) { Svg.minify(it, precision) }
                    })
                    DropdownMenuItem(text = { Text("Formatieren") }, onClick = {
                        menu = false
                        session.transform(change = Svg::pretty)
                    })
                    DropdownMenuItem(
                        text = { Text("Im Text-Editor öffnen") },
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Filled.Code, contentDescription = null) },
                        onClick = {
                            menu = false
                            actions.openSource()
                        },
                    )
                }
            }
        },
    ) {
        Row(
            Modifier.padding(start = CfSpace.S).background(CfColors.elevated, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.dirty) Box(Modifier.size(7.dp).background(CfColors.rating, CircleShape))
            Text(
                state.fileName.ifEmpty { "SVG" },
                style = MaterialTheme.typography.labelLarge,
                color = CfColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = if (state.dirty) 6.dp else 0.dp),
            )
        }
    }
}

/** Vorschau mit Zoom (Pinch), Hintergrundwahl, Vollbild und Infozeile. */
@Composable
fun SvgPreviewPane(text: String, fullscreen: Boolean, modifier: Modifier = Modifier, onFullscreen: (Boolean) -> Unit = {}) {
    var background by rememberSaveable { mutableStateOf(PreviewBackground.CHECKER) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val info = remember(text) { infoLine(text) }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        // Feste Größe in CSS-px (= dp): hängt nicht davon ab, welche Höhe die WebView ihrem Dokument meldet.
        val boxW = if (constraints.hasBoundedWidth) maxWidth.value.toInt() else FALLBACK_DP
        val boxH = if (constraints.hasBoundedHeight) maxHeight.value.toInt() else FALLBACK_DP
        val html = remember(text, background, boxW, boxH) { SvgRaster.previewHtml(text, background, boxW, boxH) }
        SvgWebView(html, onZoom = { zoom = it }, modifier = Modifier.fillMaxSize())
        Row(Modifier.align(Alignment.TopEnd).padding(CfSpace.S), horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
            Box(Modifier.background(CfColors.panel.copy(alpha = OVERLAY_ALPHA), RoundedCornerShape(8.dp))) {
                CfIconButton(Icons.Filled.Wallpaper, "Hintergrund: ${background.label}", onClick = {
                    background = PreviewBackground.entries[(background.ordinal + 1) % PreviewBackground.entries.size]
                })
            }
            Box(Modifier.background(CfColors.panel.copy(alpha = OVERLAY_ALPHA), RoundedCornerShape(8.dp))) {
                CfIconButton(
                    if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    if (fullscreen) "Vollbild beenden" else "Vollbild",
                    onClick = { onFullscreen(!fullscreen) },
                )
            }
        }
        Text(
            "$info · ${(zoom * PERCENT).toInt()} %",
            style = MaterialTheme.typography.labelMedium,
            color = CfColors.text,
            modifier = Modifier.align(Alignment.BottomCenter).padding(CfSpace.M)
                .background(CfColors.panel.copy(alpha = OVERLAY_ALPHA), RoundedCornerShape(12.dp))
                .padding(horizontal = CfSpace.M, vertical = 6.dp),
        )
    }
}

@Composable
private fun SvgWebView(html: String, onZoom: (Float) -> Unit, modifier: Modifier = Modifier) {
    val base = remember { floatArrayOf(0f) }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.blockNetworkLoads = true
                settings.allowFileAccess = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = object : WebViewClient() {
                    // Links in der Grafik öffnen nichts.
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean = true

                    override fun onScaleChanged(view: WebView, oldScale: Float, newScale: Float) {
                        if (base[0] == 0f) base[0] = oldScale
                        onZoom(newScale / base[0])
                    }
                }
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.tag = html
                view.loadDataWithBaseURL("https://svg.codeforge.local/", html, "text/html", "utf-8", null)
            }
        },
        modifier = modifier,
    )
}

/** Code mit XML-Farben, Formen zum Einfügen und optional geteilter Live-Vorschau. */
@Composable
fun SvgCodePane(text: String, session: SvgSession, actions: SvgStudioActions, modifier: Modifier = Modifier) {
    var split by rememberSaveable { mutableStateOf(true) }
    var value by remember { mutableStateOf(TextFieldValue(text)) }
    var previewText by remember { mutableStateOf(text) }
    LaunchedEffect(text) {
        if (text != value.text) value = TextFieldValue(text, value.selection.let { s -> androidx.compose.ui.text.TextRange(s.start.coerceAtMost(text.length)) })
        delay(LIVE_DELAY_MS)
        previewText = text
    }
    val size = remember(text) { SvgEdits.size(text) }
    val colors = XmlColors(CfColors.brand, CfColors.blueprint, CfColors.success, CfColors.textSecondary, CfColors.text)
    Column(modifier.fillMaxSize()) {
        if (split) SvgPreviewPane(previewText, fullscreen = false, modifier = Modifier.fillMaxWidth().weight(SPLIT_WEIGHT))
        Row(
            Modifier.fillMaxWidth().background(CfColors.panel).horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.S),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CfIconButton(Icons.Filled.VerticalSplit, "Geteilte Ansicht", onClick = { split = !split }, active = split)
            SvgTemplates.shapes(size).forEach { (title, snippet) ->
                CfChip(label = "+ $title", selected = false, onClick = { session.transform { SvgEdits.insertIntoRoot(it, snippet) } })
            }
            CfChip(label = "Formatieren", selected = false, onClick = { session.transform(change = Svg::pretty) })
            CfChip(label = "Verkleinern", selected = false, onClick = {
                val precision = actions.precision()
                session.transform(::savings) { Svg.minify(it, precision) }
            })
        }
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
            BasicTextField(
                value = value,
                onValueChange = {
                    value = it
                    session.update(it.text, coalesce = true)
                },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = CODE_SP.sp, color = CfColors.text),
                cursorBrush = SolidColor(CfColors.brand),
                visualTransformation = remember(colors) { XmlHighlight(colors) },
                modifier = Modifier.padding(CfSpace.M),
            )
        }
    }
}

/** „SVG · 48 × 24 · 1,2 KB“. */
internal fun infoLine(text: String): String {
    val size = SvgEdits.size(text)
    val dims = size?.let { "${SvgNumbers.fmt(it.width)} × ${SvgNumbers.fmt(it.height)}" } ?: "ohne Größe"
    return "SVG · $dims · ${bytes(text.toByteArray(Charsets.UTF_8).size.toLong())}"
}

/** Byte-Angabe (B, KB, MB). */
internal fun bytes(count: Long): String = when {
    count < KB -> "$count B"
    count < KB * KB -> String.format(Locale.GERMAN, "%.1f KB", count / KB.toFloat())
    else -> String.format(Locale.GERMAN, "%.1f MB", count / (KB * KB).toFloat())
}

internal fun savings(before: String, after: String): String {
    val pct = if (before.isEmpty()) 0 else ((before.length - after.length) * PERCENT / before.length).toInt()
    return "${bytes(before.length.toLong())} → ${bytes(after.length.toLong())} ($pct % kleiner)"
}

private const val OVERLAY_ALPHA = 0.85f
private const val PERCENT = 100f
private const val KB = 1024L
private const val LIVE_DELAY_MS = 300L
private const val SPLIT_WEIGHT = 0.6f
private const val CODE_SP = 13
private const val FALLBACK_DP = 320
