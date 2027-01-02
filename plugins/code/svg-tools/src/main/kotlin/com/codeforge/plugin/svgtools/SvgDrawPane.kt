/**
 * Plugin: SVG-Studio – Reiter „Zeichnen“: grafischer Editor. Oben Werkzeuge und Zoom, in der Mitte die Zeichenfläche
 * (WebView mit [SvgEditorScript]), unten die Eigenschaften der Auswahl (oder die Vorgaben für neue Formen): Füllung,
 * Kontur, Dicke, Deckkraft, Verlauf, Radius, Text, Reihenfolge, Duplizieren, Gruppieren, Löschen. Jede Änderung landet
 * als neuer Text in der Sitzung (Rückgängig/Wiederholen inklusive).
 */
package com.codeforge.plugin.svgtools

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace
import org.json.JSONObject

/** Auswahl in der Zeichenfläche (aus JavaScript). */
@Immutable
data class DrawSelection(
    val tag: String,
    val id: String,
    val fill: String,
    val stroke: String,
    val strokeWidth: String,
    val opacity: String,
    val rx: String,
    val fontSize: String,
    val text: String,
    val gradient: DrawGradient?,
    val canParent: Boolean,
    val frame: String = "",
    val box: DrawBox? = null,
) {
    companion object {
        /** Liest die JSON-Meldung der Zeichenfläche; leer = keine Auswahl. */
        fun parse(json: String): DrawSelection? = if (json.isBlank()) null else runCatching {
            val o = JSONObject(json)
            DrawSelection(
                tag = o.optString("tag"), id = o.optString("id"), fill = o.optString("fill"), stroke = o.optString("stroke"),
                strokeWidth = o.optString("strokeWidth"), opacity = o.optString("opacity"), rx = o.optString("rx"),
                fontSize = o.optString("fontSize"), text = o.optString("text"),
                gradient = o.optJSONObject("gradient")?.let { g ->
                    DrawGradient(g.optString("type", "linear"), g.optString("c1"), g.optString("c2"), g.optInt("angle"))
                },
                canParent = o.optBoolean("canParent"),
                frame = o.optString("frame"),
                box = o.optJSONObject("box")?.let { b ->
                    DrawBox(b.optDouble("x").toFloat(), b.optDouble("y").toFloat(), b.optDouble("w").toFloat(), b.optDouble("h").toFloat())
                },
            )
        }.getOrNull()
    }
}

/** Lage und Größe der Auswahl (Einheiten des SVG bzw. des Frames). */
@Immutable
data class DrawBox(val x: Float, val y: Float, val w: Float, val h: Float)

/** Steuerung der Zeichenfläche von außen (Design-Studio: Frames, Bilder, SVG einfügen). */
class DrawCanvas internal constructor(private val bridge: DrawBridge) {
    /** Führt einen Befehl der Zeichenfläche aus, z. B. `cf.addFrame(…)`. */
    fun run(js: String) = bridge.call(js)

    /** Fügt ein Bild (Data-URI) in den gewählten Frame ein. */
    fun insertImage(dataUri: String, width: Int, height: Int) = run("cf.insertImage(${SvgRaster.jsString(dataUri)},$width,$height)")

    /** Fügt ein SVG als neuen Frame ein. */
    fun insertSvg(svg: String, name: String) = run("cf.insertSvg(${SvgRaster.jsString(svg)},${SvgRaster.jsString(name)})")

    /** Legt einen leeren Frame rechts neben den vorhandenen an. */
    fun addFrame(name: String, width: Int, height: Int, fill: String = "#FFFFFF") =
        run("cf.addFrame(${SvgRaster.jsString(name)},$width,$height,${SvgRaster.jsString(fill)})")

    /** Wählt den Frame mit [index] und rückt ihn in die Mitte. */
    fun selectFrame(index: Int) = run("cf.selectFrame($index)")
}

/** Zwei-Farben-Verlauf. */
@Immutable
data class DrawGradient(val type: String, val c1: String, val c2: String, val angle: Int)

/** Vorgaben für neue Formen. */
@Immutable
data class DrawDefaults(val fill: String = "#4285F4", val stroke: String = "none", val strokeWidth: Float = 2f, val fontSize: Float = 32f) {
    /** Als JSON für die Zeichenfläche. */
    fun json(): String = JSONObject().put("fill", fill).put("stroke", stroke).put("strokeWidth", strokeWidth.toDouble())
        .put("fontSize", fontSize.toDouble()).toString()
}

private enum class DrawTool(val id: String, val label: String, val design: Boolean = false) {
    SELECT("select", "Auswahl"), FRAME("frame", "Frame", design = true), RECT("rect", "Rechteck"), ELLIPSE("ellipse", "Ellipse/Kreis"), LINE("line", "Linie"),
    PEN("pen", "Stift"), TEXT("text", "Text"),
}

// Verbindung zur WebView: Befehle nach JavaScript, Meldungen zurück (auf dem Hauptthread).
internal class DrawBridge {
    var view: WebView? = null
    var ready = false
    var lastText: String? = null
    var onChanged: (String) -> Unit = {}
    var onSelected: (DrawSelection?) -> Unit = {}
    var onTool: (String) -> Unit = {}
    var onZoom: (String) -> Unit = {}
    var onError: (String) -> Unit = {}
    var onReady: () -> Unit = {}

    fun call(js: String) {
        view?.evaluateJavascript("window.cf && $js", null)
    }

    fun load(text: String) {
        lastText = text
        call("cf.load(${SvgRaster.jsString(text)})")
    }

    @JavascriptInterface fun changed(text: String) = post { lastText = text; onChanged(text) }
    @JavascriptInterface fun selected(json: String) = post { onSelected(DrawSelection.parse(json)) }
    @JavascriptInterface fun tool(id: String) = post { onTool(id) }
    @JavascriptInterface fun zoom(percent: String) = post { onZoom(percent) }
    @JavascriptInterface fun error(message: String) = post { onError(message) }
    @JavascriptInterface fun ready(value: String) = post { ready = value.isNotEmpty(); onReady() }

    private fun post(block: () -> Unit) {
        view?.post(block)
    }
}

/**
 * Grafischer Editor für den Text der [session]. Mit [design] gibt es das Werkzeug „Frame“ und Felder für Lage und Größe;
 * [onCanvas] erhält die Steuerung der Zeichenfläche.
 */
@Composable
fun SvgDrawPane(
    text: String,
    session: SvgSession,
    modifier: Modifier = Modifier,
    design: Boolean = false,
    onCanvas: (DrawCanvas) -> Unit = {},
    onSelection: (DrawSelection?) -> Unit = {},
) {
    val bridge = remember { DrawBridge() }
    LaunchedEffect(bridge) { onCanvas(DrawCanvas(bridge)) }
    var tool by remember { mutableStateOf("select") }
    var zoom by remember { mutableStateOf("100") }
    var selection by remember { mutableStateOf<DrawSelection?>(null) }
    var defaults by remember { mutableStateOf(DrawDefaults()) }
    var background by remember { mutableStateOf(PreviewBackground.CHECKER) }
    bridge.onChanged = { session.update(it) }
    bridge.onSelected = { selection = it; onSelection(it) }
    bridge.onTool = { tool = it }
    bridge.onZoom = { zoom = it }
    bridge.onError = { session.notify(it) }
    bridge.onReady = {
        bridge.call("cf.defaults(${SvgRaster.jsString(defaults.json())})")
        bridge.load(text)
    }
    // Änderungen von außen (Code, Rückgängig, Farben) in die Zeichenfläche übernehmen.
    LaunchedEffect(text) { if (bridge.ready && text != bridge.lastText) bridge.load(text) }
    LaunchedEffect(defaults) { if (bridge.ready) bridge.call("cf.defaults(${SvgRaster.jsString(defaults.json())})") }
    Column(modifier.fillMaxSize()) {
        DrawToolbar(tool, zoom, design, onTool = { bridge.call("cf.tool('${it.id}')"); tool = it.id }, bridge = bridge, onBackground = {
            background = PreviewBackground.entries[(background.ordinal + 1) % PreviewBackground.entries.size]
        })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            DrawWebView(bridge, background, Modifier.fillMaxSize())
        }
        DrawProperties(selection, defaults, bridge, design, onDefaults = { defaults = it })
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun DrawWebView(bridge: DrawBridge, background: PreviewBackground, modifier: Modifier = Modifier) {
    val page = remember(background) { SvgEditorScript.page(background.css) }
    DisposableEffect(bridge) { onDispose { bridge.view = null; bridge.ready = false } }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                // MATCH_PARENT: Mit WRAP_CONTENT (Standard von AndroidView) misst die WebView ihr Fenster an der
                // Inhaltshöhe – die Zeichenfläche liegt absolut und hätte 0 px Höhe (leere Fläche, Zoom 2 %).
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                )
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowFileAccess = false
                settings.setSupportZoom(false)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean = true
                }
                addJavascriptInterface(bridge, "cfm")
                bridge.view = this
            }
        },
        update = { view ->
            if (view.tag != page) {
                view.tag = page
                bridge.ready = false
                view.loadDataWithBaseURL("https://svg.codeforge.local/", page, "text/html", "utf-8", null)
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun DrawToolbar(tool: String, zoom: String, design: Boolean, onTool: (DrawTool) -> Unit, bridge: DrawBridge, onBackground: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(CfColors.panel).horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.S, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DrawTool.entries.filter { design || !it.design }.forEach { t -> CfChip(t.label, selected = tool == t.id, onClick = { onTool(t) }) }
        CfIconButton(Icons.Filled.Remove, "Verkleinern", onClick = { bridge.call("cf.zoomBy(0.8)") })
        Text("$zoom %", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        CfIconButton(Icons.Filled.Add, "Vergrößern", onClick = { bridge.call("cf.zoomBy(1.25)") })
        CfIconButton(Icons.Filled.CenterFocusStrong, "Einpassen", onClick = { bridge.call("cf.fit()") })
        CfIconButton(Icons.Filled.Wallpaper, "Hintergrund", onClick = onBackground)
    }
}

@Composable
private fun DrawProperties(selection: DrawSelection?, defaults: DrawDefaults, bridge: DrawBridge, design: Boolean, onDefaults: (DrawDefaults) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    var gradientOpen by remember { mutableStateOf(false) }
    val fill = selection?.fill ?: defaults.fill
    val stroke = selection?.stroke?.ifEmpty { "none" } ?: defaults.stroke
    val width = selection?.strokeWidth?.toFloatOrNull() ?: if (selection == null) defaults.strokeWidth else 1f
    Column(Modifier.fillMaxWidth().background(CfColors.panel).padding(horizontal = CfSpace.M, vertical = CfSpace.S)) {
        Text(
            selection?.let { sel ->
                if (sel.frame.isNotEmpty()) "Frame „${sel.frame}“" else "<${sel.tag}>" + if (sel.id.isNotEmpty()) " #${sel.id}" else ""
            } ?: "Vorgaben für neue Formen",
            style = MaterialTheme.typography.labelMedium,
            color = CfColors.textSecondary,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColorChip("Füllung", fill, selection?.gradient) { picking = "fill" }
            ColorChip("Kontur", stroke, null) { picking = "stroke" }
            if (selection != null) {
                CfChip("Verlauf", selected = selection.gradient != null, onClick = { gradientOpen = true })
                CfIconButton(Icons.Filled.ContentCopy, "Duplizieren", onClick = { bridge.call("cf.duplicate()") })
                CfIconButton(Icons.Filled.FlipToFront, "Nach vorn", onClick = { bridge.call("cf.order('front')") })
                CfIconButton(Icons.Filled.FlipToBack, "Nach hinten", onClick = { bridge.call("cf.order('back')") })
                CfChip("Gruppieren", selected = false, onClick = { bridge.call("cf.group()") })
                if (selection.canParent) CfChip("Übergeordnet", selected = false, onClick = { bridge.call("cf.parent()") })
                CfIconButton(Icons.Filled.Delete, "Löschen", onClick = { bridge.call("cf.remove()") })
            }
        }
        if (design) selection?.box?.let { GeometryRow(it, bridge) }
        LabeledSlider("Dicke", width, 0f..MAX_STROKE) { v ->
            val value = SvgNumbers.fmt(v)
            if (selection != null) bridge.call("cf.prop('stroke-width','$value')") else onDefaults(defaults.copy(strokeWidth = v))
        }
        if (selection != null) {
            LabeledSlider("Deckkraft", selection.opacity.toFloatOrNull() ?: 1f, 0f..1f) { v ->
                bridge.call("cf.prop('opacity','${if (v >= 1f) "" else SvgNumbers.fmt(v)}')")
            }
            if (selection.tag == "rect") {
                LabeledSlider("Eckenradius", selection.rx.toFloatOrNull() ?: 0f, 0f..MAX_RADIUS) { v ->
                    bridge.call("cf.prop('rx','${if (v <= 0f) "" else SvgNumbers.fmt(v)}')")
                }
            }
            if (selection.tag == "text") TextProps(selection, bridge)
        }
    }
    picking?.let { target ->
        val initial = SvgColors.parse(if (target == "fill") fill else stroke) ?: OPAQUE_BLACK
        ColorDialog(
            initial = initial,
            onDismiss = { picking = null },
            title = if (target == "fill") "Füllung" else "Kontur",
            confirmLabel = "Übernehmen",
            onNone = {
                picking = null
                applyColor(target, "none", selection, defaults, bridge, onDefaults)
            },
        ) { argb ->
            picking = null
            applyColor(target, SvgColors.toHex(argb), selection, defaults, bridge, onDefaults)
        }
    }
    if (gradientOpen && selection != null) {
        GradientDialog(selection.gradient, onDismiss = { gradientOpen = false }) { g ->
            gradientOpen = false
            bridge.call("cf.gradient('${g.type}',${SvgRaster.jsString(g.c1)},${SvgRaster.jsString(g.c2)},${g.angle})")
        }
    }
}

private fun applyColor(target: String, value: String, selection: DrawSelection?, defaults: DrawDefaults, bridge: DrawBridge, onDefaults: (DrawDefaults) -> Unit) {
    if (selection != null) {
        bridge.call("cf.prop('$target',${SvgRaster.jsString(value)})")
        if (target == "stroke" && value != "none" && selection.strokeWidth.isEmpty()) bridge.call("cf.prop('stroke-width','2')")
    } else {
        onDefaults(if (target == "fill") defaults.copy(fill = value) else defaults.copy(stroke = value))
    }
}

@Composable
private fun TextProps(selection: DrawSelection, bridge: DrawBridge) {
    var text by remember(selection.text) { mutableStateOf(selection.text) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; bridge.call("cf.prop('text',${SvgRaster.jsString(it)})") },
            label = { Text("Text") },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.weight(1f),
        )
    }
    LabeledSlider("Schriftgröße", selection.fontSize.toFloatOrNull() ?: DEFAULT_FONT, MIN_FONT..MAX_FONT) { v ->
        bridge.call("cf.prop('font-size','${SvgNumbers.fmt(v)}')")
    }
}

@Composable
private fun GeometryRow(box: DrawBox, bridge: DrawBridge) {
    var x by remember(box) { mutableStateOf(SvgNumbers.fmt(box.x)) }
    var y by remember(box) { mutableStateOf(SvgNumbers.fmt(box.y)) }
    var w by remember(box) { mutableStateOf(SvgNumbers.fmt(box.w)) }
    var h by remember(box) { mutableStateOf(SvgNumbers.fmt(box.h)) }
    val apply = {
        val nx = x.toFloatOrNull() ?: box.x
        val ny = y.toFloatOrNull() ?: box.y
        val nw = w.toFloatOrNull() ?: box.w
        val nh = h.toFloatOrNull() ?: box.h
        if (DrawBox(nx, ny, nw, nh) != box) bridge.call("cf.geom($nx,$ny,$nw,$nh)")
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        GeometryField("X", x, { x = it }, apply, Modifier.weight(1f))
        GeometryField("Y", y, { y = it }, apply, Modifier.weight(1f))
        GeometryField("B", w, { w = it }, apply, Modifier.weight(1f))
        GeometryField("H", h, { h = it }, apply, Modifier.weight(1f))
    }
}

@Composable
private fun GeometryField(label: String, value: String, onChange: (String) -> Unit, onDone: () -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}

@Composable
private fun ColorChip(label: String, value: String, gradient: DrawGradient?, onClick: () -> Unit) {
    val brush = when {
        gradient != null -> Brush.linearGradient(listOf(colorOf(gradient.c1), colorOf(gradient.c2)))
        value == "none" || value.isEmpty() -> null
        else -> Brush.linearGradient(listOf(colorOf(value), colorOf(value)))
    }
    Row(
        Modifier.background(CfColors.elevated, RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier.size(22.dp).border(1.dp, CfColors.border, shape)
                .then(if (brush != null) Modifier.background(brush, shape) else Modifier),
        ) { if (brush == null) Text("∅", color = CfColors.textSecondary, modifier = Modifier.align(Alignment.Center)) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.text)
    }
}

private fun colorOf(value: String): Color = SvgColors.parse(value)?.let { Color(it) } ?: Color.Transparent

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableStateOf(value.coerceIn(range)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary, modifier = Modifier.width(LABEL_DP.dp))
        Slider(value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local) }, valueRange = range, modifier = Modifier.weight(1f))
        Text(SvgNumbers.fmt((local * ROUND).toInt() / ROUND), style = MaterialTheme.typography.labelSmall, color = CfColors.text,
            modifier = Modifier.width(VALUE_DP.dp))
    }
}

@Composable
private fun GradientDialog(initial: DrawGradient?, onDismiss: () -> Unit, onApply: (DrawGradient) -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: "linear") }
    var c1 by remember { mutableStateOf(initial?.c1?.takeIf { SvgColors.parse(it) != null } ?: "#7C4DFF") }
    var c2 by remember { mutableStateOf(initial?.c2?.takeIf { SvgColors.parse(it) != null } ?: "#00BFA5") }
    var angle by remember { mutableStateOf((initial?.angle ?: 0).toFloat()) }
    var picking by remember { mutableStateOf(0) }
    CfDialog(title = "Verlauf", confirmLabel = "Übernehmen", onConfirm = { onApply(DrawGradient(type, c1, c2, angle.toInt())) },
        onDismiss = onDismiss, dismissLabel = "Abbrechen") {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                CfChip("Linear", selected = type == "linear", onClick = { type = "linear" })
                CfChip("Radial", selected = type == "radial", onClick = { type = "radial" })
            }
            Box(Modifier.fillMaxWidth().height(GRADIENT_DP.dp).background(Brush.horizontalGradient(listOf(colorOf(c1), colorOf(c2))), RoundedCornerShape(8.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                ColorChip("Start", c1, null) { picking = 1 }
                ColorChip("Ende", c2, null) { picking = 2 }
            }
            if (type == "linear") LabeledSlider("Winkel", angle, 0f..FULL_TURN) { angle = it }
        }
    }
    if (picking != 0) {
        ColorDialog(initial = SvgColors.parse(if (picking == 1) c1 else c2) ?: OPAQUE_BLACK, onDismiss = { picking = 0 },
            title = if (picking == 1) "Startfarbe" else "Endfarbe", confirmLabel = "Übernehmen") { argb ->
            if (picking == 1) c1 = SvgColors.toHex(argb) else c2 = SvgColors.toHex(argb)
            picking = 0
        }
    }
}

private const val MAX_STROKE = 64f
private const val MAX_RADIUS = 200f
private const val MIN_FONT = 6f
private const val MAX_FONT = 200f
private const val DEFAULT_FONT = 32f
private const val FULL_TURN = 360f
private const val LABEL_DP = 92
private const val VALUE_DP = 40
private const val ROUND = 10f
private const val OPAQUE_BLACK = -0x1000000
private const val GRADIENT_DP = 48
