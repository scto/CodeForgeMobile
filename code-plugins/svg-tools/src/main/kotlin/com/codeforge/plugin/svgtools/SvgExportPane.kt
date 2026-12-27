/**
 * Plugin: SVG-Studio – Reiter Export: Android Vector Drawable, Compose-ImageVector, PNG (Größe frei oder je Dichte),
 * Data-URI für Web und Optimieren. Exporte laufen in Coroutinen; Fehler erscheinen als Meldung.
 */
package com.codeforge.plugin.svgtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Export-Reiter. */
@Composable
fun SvgExportPane(state: SvgState, session: SvgSession, exporter: SvgExporter, actions: SvgStudioActions, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val path = state.path ?: return
    val image = remember(state.text) { SvgVector.convert(state.text) }
    val size = remember(state.text) { SvgEdits.size(state.text) }
    var resName by remember(path) { mutableStateOf(SvgExport.resourceName(File(path).name)) }
    var ktName by remember(path) { mutableStateOf(SvgExport.kotlinName(File(path).name)) }
    var vectorDp by remember(path) { mutableStateOf(defaultDp(size)) }
    var pngScale by remember { mutableIntStateOf(1) }
    var pngWidth by remember(path) { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    fun run(label: String, work: suspend () -> String) {
        if (busy != null) return
        busy = label
        scope.launch {
            val message = runCatching { work() }.getOrElse { "Fehler: ${it.message}" }
            busy = null
            session.notify(message)
        }
    }
    fun copy(text: String, what: String) {
        clipboard.setText(AnnotatedString(text))
        session.notify("$what kopiert")
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = CfSpace.Xxl)) {
        busy?.let {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(it, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.L))
        }
        CfGroup(title = "Android Vector Drawable") {
            Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    Field("Name", resName, { resName = it }, Modifier.weight(2f))
                    Field("Breite (dp)", vectorDp, { vectorDp = it }, Modifier.weight(1f), number = true)
                }
                Warnings(image)
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfPrimaryButton("Nach res/drawable", onClick = {
                        val vector = image ?: return@CfPrimaryButton session.notify("Kein gültiges SVG")
                        run("Vector Drawable wird geschrieben …") {
                            val file = exporter.saveVectorDrawable(path, SvgExport.vectorDrawable(vector, vectorDp.toFloatOrNull()), resName)
                            "Gespeichert: ${shortPath(file)}"
                        }
                    }, enabled = image != null)
                    CfSecondaryButton("Kopieren", onClick = {
                        image?.let { copy(SvgExport.vectorDrawable(it, vectorDp.toFloatOrNull()), "Vector Drawable") }
                    }, enabled = image != null)
                }
            }
        }
        CfGroup(title = "Compose ImageVector") {
            Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Field("Name (Kotlin)", ktName, { ktName = it })
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfPrimaryButton("Als .kt speichern", onClick = {
                        val vector = image ?: return@CfPrimaryButton session.notify("Kein gültiges SVG")
                        run("Kotlin-Datei wird geschrieben …") {
                            val file = exporter.saveImageVector(path, SvgExport.imageVector(vector, ktName, sizeDp = vectorDp.toFloatOrNull()), ktName)
                            "Gespeichert: ${shortPath(file)}"
                        }
                    }, enabled = image != null)
                    CfSecondaryButton("Kopieren", onClick = {
                        image?.let { copy(SvgExport.imageVector(it, ktName, sizeDp = vectorDp.toFloatOrNull()), "ImageVector") }
                    }, enabled = image != null)
                }
            }
        }
        CfGroup(title = "PNG") {
            Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                val base = size ?: SvgSize(DEFAULT_PX, DEFAULT_PX)
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                    SCALES.forEach { s -> CfChip("$s×", selected = pngWidth.isBlank() && pngScale == s, onClick = { pngScale = s; pngWidth = "" }) }
                }
                Field("Eigene Breite (px)", pngWidth, { pngWidth = it }, number = true)
                val w = pngWidth.toIntOrNull()?.coerceIn(1, MAX_PX) ?: (base.width * pngScale).roundToInt().coerceIn(1, MAX_PX)
                val h = (w * base.height / base.width).roundToInt().coerceIn(1, MAX_PX)
                Text("$w × $h px", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfPrimaryButton("PNG speichern", onClick = {
                        val suffix = if (pngWidth.isBlank() && pngScale > 1) "@${pngScale}x" else if (pngWidth.isNotBlank()) "_$w" else ""
                        run("PNG wird gerendert …") { "Gespeichert: ${shortPath(exporter.savePng(context, path, state.text, w to h, suffix))}" }
                    })
                    CfSecondaryButton("Alle Dichten", onClick = {
                        val dp = vectorDp.toFloatOrNull() ?: DEFAULT_PX
                        run("PNG je Dichte (mdpi–xxxhdpi) …") {
                            "${exporter.saveDensities(context, path, state.text, dp, resName)} Dateien nach res/drawable-* geschrieben"
                        }
                    })
                }
                Text("„Alle Dichten“ nutzt Name und Breite (dp) vom Vector Drawable.", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            }
        }
        CfGroup(title = "Web") {
            Row(Modifier.padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfSecondaryButton("Data-URI", onClick = { copy(SvgExport.dataUri(state.text), "Data-URI") })
                CfSecondaryButton("CSS", onClick = { copy("background-image: url(\"${SvgExport.dataUri(state.text)}\");", "CSS") })
                CfSecondaryButton("<img>", onClick = { copy("<img src=\"${SvgExport.dataUri(state.text)}\" alt=\"\">", "HTML") })
            }
        }
        CfGroup(title = "Optimieren") {
            Row(Modifier.padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfSecondaryButton("Verkleinern", onClick = {
                    val precision = actions.precision()
                    session.transform(::savings) { Svg.minify(it, precision) }
                })
                CfSecondaryButton("Formatieren", onClick = { session.transform(change = Svg::pretty) })
            }
        }
    }
}

@Composable
private fun Warnings(image: VectorImage?) {
    val lines = when {
        image == null -> listOf("Kein gültiges SVG – Export nicht möglich.")
        else -> image.warnings
    }
    lines.forEach { Text("⚠ $it", style = MaterialTheme.typography.labelSmall, color = CfColors.rating) }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, number: Boolean = false) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth(),
    )
}

private fun defaultDp(size: SvgSize?): String = SvgNumbers.fmt(size?.width?.takeIf { it <= MAX_DEFAULT_DP } ?: ICON_DP)

private fun shortPath(path: String): String = path.split('/').takeLast(SHORT_SEGMENTS).joinToString("/")

private val SCALES = listOf(1, 2, 3, 4)
private const val DEFAULT_PX = 24f
private const val MAX_PX = 8192
private const val MAX_DEFAULT_DP = 512f
private const val ICON_DP = 24f
private const val SHORT_SEGMENTS = 3
