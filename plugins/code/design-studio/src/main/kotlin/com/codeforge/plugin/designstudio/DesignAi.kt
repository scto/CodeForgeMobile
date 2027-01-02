/**
 * Plugin: Design-Studio – KI je Frame. Ein Auftrag („Neu erstellen“ oder „Ändern“) läuft nacheinander für jeden
 * gewählten Frame: beim Erstellen mit dessen Größe und Format, beim Ändern mit dem vorhandenen Frame-Inhalt, den die
 * KI analysiert und anpasst. Für ein einheitliches Design bekommt jeder weitere Frame das erste Ergebnis als
 * Stilvorlage. Der Auftrag wird im Design gespeichert (`data-ai-prompt`) und bei Änderungen mitgegeben. Übernommen
 * wird in einem Schritt (ein Rückgängig).
 */
package com.codeforge.plugin.designstudio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.plugin.svgtools.SvgAiPrompt
import com.codeforge.plugin.svgtools.SvgPreviewPane
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Aufträge an die KI für Frames (rein, testbar). */
object DesignAiPrompt {
    /** Systemanweisung: ein SVG genau in Frame-Größe. */
    const val SYSTEM = SvgAiPrompt.SYSTEM + " Das SVG füllt genau den angegebenen Frame (width, height und viewBox wie " +
        "vorgegeben); Text bleibt innerhalb des Frames und gut lesbar."

    private const val MAX_REFERENCE = 6_000

    /** Format in Worten (Hoch-, Querformat, quadratisch) für [frame]. */
    fun format(frame: DesignFrame): String = when {
        frame.width > frame.height * SQUARE_TOLERANCE -> "Querformat"
        frame.height > frame.width * SQUARE_TOLERANCE -> "Hochformat"
        else -> "quadratisch"
    }

    /**
     * Neues SVG für [frame]. [reference] = erstes Ergebnis dieses Laufs (Stilvorlage für ein einheitliches Design),
     * [others] = Namen aller Frames des Auftrags.
     */
    fun create(request: String, frame: DesignFrame, others: List<String>, reference: String?): String = buildString {
        val w = frame.width.toInt()
        val h = frame.height.toInt()
        append("Gestalte den Frame „${frame.name}“ eines Designs: $w×$h px, ${format(frame)} (viewBox 0 0 $w $h).\n")
        if (others.size > 1) {
            append("Dasselbe Motiv wird auch für diese Formate erstellt: ${others.joinToString(", ")}. ")
            append("Ordne die Inhalte passend zu diesem Format neu an (nicht nur skalieren).\n")
        }
        if (reference != null) {
            append("Übernimm Farben, Schriften, Formen und Motiv dieser Vorlage aus einem anderen Format:\n")
            append(reference.take(MAX_REFERENCE)).append('\n')
        }
        append("Auftrag: ").append(request.trim())
    }

    /** Vorhandenen Frame-Inhalt [svg] nach [request] ändern; [original] = gespeicherter Erstellungsauftrag. */
    fun modify(request: String, frame: DesignFrame, svg: String, original: String): String = buildString {
        val w = frame.width.toInt()
        val h = frame.height.toInt()
        append("Analysiere das SVG des Frames „${frame.name}“ ($w×$h px, ${format(frame)}) und ändere es wie beschrieben. ")
        append("Behalte Größe und viewBox 0 0 $w $h sowie alles Nicht-Genannte bei und gib das vollständige neue SVG zurück.\n")
        if (original.isNotBlank()) append("Ursprünglicher Auftrag des Designs: ").append(original).append('\n')
        append("Änderung: ").append(request.trim()).append("\n\nSVG:\n").append(svg)
    }

    private const val SQUARE_TOLERANCE = 1.15f
}

/** Ergebnis eines Frames. */
private sealed interface FrameResult {
    data object Running : FrameResult
    data class Done(val svg: String) : FrameResult
    data class Failed(val message: String) : FrameResult
}

/**
 * Dialog „KI für Frames“: Modus, Frames (Mehrfachauswahl, Standard alle), Auftrag; läuft Frame für Frame und zeigt
 * die Ergebnisse, „Übernehmen“ setzt alle erfolgreichen in einem Schritt ein.
 */
@Composable
fun DesignAiDialog(
    ide: IdeApi,
    text: String,
    frames: List<DesignFrame>,
    selected: Int,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val stored = remember(text) { DesignDoc.aiPrompt(text) }
    val filled = remember(text, frames) { frames.filter { DesignDoc.hasContent(text, it.index) }.map { it.index }.toSet() }
    var modify by remember { mutableStateOf(filled.isNotEmpty()) }
    var request by remember { mutableStateOf(if (filled.isEmpty()) stored else "") }
    var picked by remember { mutableStateOf(frames.map { it.index }.toSet().ifEmpty { setOf(selected) }) }
    val results = remember { mutableStateMapOf<Int, FrameResult>() }
    var job by remember { mutableStateOf<Job?>(null) }
    var live by remember { mutableStateOf("") }
    val running = job?.isActive == true
    val done = results.filterValues { it is FrameResult.Done }.mapValues { (it.value as FrameResult.Done).svg }
    val finished = !running && results.isNotEmpty()

    fun start() {
        results.clear()
        val targets = frames.filter { it.index in picked && (!modify || it.index in filled) }
        job = scope.launch {
            var reference: String? = null
            for (frame in targets) {
                results[frame.index] = FrameResult.Running
                live = ""
                val prompt = if (modify) {
                    DesignAiPrompt.modify(request, frame, DesignDoc.frameSvg(text, frame.index).orEmpty(), stored)
                } else {
                    DesignAiPrompt.create(request, frame, targets.map { it.name }, reference)
                }
                val outcome = runCatching {
                    if (!ide.ai.isConfigured()) error("Kein KI-Anbieter eingerichtet (Einstellungen → KI)")
                    val sb = StringBuilder()
                    ide.ai.stream(prompt, DesignAiPrompt.SYSTEM).collect { sb.append(it); live = sb.takeLast(TAIL).toString() }
                    SvgAiPrompt.extract(sb.toString()) ?: error("Antwort ohne vollständiges SVG")
                }
                results[frame.index] = outcome.fold({ FrameResult.Done(it) }, { FrameResult.Failed(it.message ?: it.toString()) })
                if (reference == null) reference = outcome.getOrNull()
                if (outcome.exceptionOrNull()?.message?.startsWith("Kein KI-Anbieter") == true) break
            }
            job = null
        }
    }

    CfDialog(
        title = "KI für Frames",
        confirmLabel = when {
            running -> "Läuft …"
            finished && done.isNotEmpty() -> "${done.size} übernehmen"
            else -> "Erzeugen"
        },
        onConfirm = {
            when {
                running -> Unit
                finished && done.isNotEmpty() -> {
                    var out = text
                    done.forEach { (index, svg) -> out = DesignDoc.setFrameContent(out, index, svg) }
                    if (!modify) out = DesignDoc.withAiPrompt(out, request)
                    onApply(out)
                }
                request.isNotBlank() && picked.isNotEmpty() -> start()
            }
        },
        onDismiss = {
            job?.cancel()
            onDismiss()
        },
        dismissLabel = "Abbrechen",
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                CfChip("Neu erstellen", selected = !modify, onClick = { if (!running) { modify = false; results.clear() } })
                CfChip("Ändern", selected = modify, onClick = { if (!running && filled.isNotEmpty()) { modify = true; results.clear() } })
            }
            Text(
                if (modify) "Frames mit Inhalt – die KI analysiert jeden und passt ihn an:" else "Für jeden gewählten Frame ein eigenes Bild in dessen Größe:",
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
            )
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                CfChip("Alle", selected = picked.size == frames.size, onClick = { if (!running) picked = frames.map { it.index }.toSet() })
                frames.forEach { f ->
                    val usable = !modify || f.index in filled
                    val mark = when (results[f.index]) {
                        FrameResult.Running -> " …"
                        is FrameResult.Done -> " ✓"
                        is FrameResult.Failed -> " ✕"
                        null -> ""
                    }
                    CfChip(
                        "${f.name} ${f.width.toInt()}×${f.height.toInt()}$mark",
                        selected = usable && f.index in picked,
                        onClick = { if (!running && usable) picked = if (f.index in picked) picked - f.index else picked + f.index },
                    )
                }
            }
            OutlinedTextField(
                value = request,
                onValueChange = { request = it },
                label = { Text(if (modify) "Was soll sich ändern?" else "Was soll das Design zeigen?") },
                placeholder = { Text(if (modify) "z. B. Farben in Blautönen, Logo größer" else "z. B. Start-Screen einer Wetter-App, Verlauf, großes Icon") },
                minLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            if (modify && stored.isNotBlank()) {
                Text("Ursprünglicher Auftrag: $stored", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            }
            if (running) {
                val n = results.size
                val total = picked.count { !modify || it in filled }
                Text("Frame $n von $total", style = MaterialTheme.typography.labelMedium)
                LinearProgressIndicator(progress = { n.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                Text(live, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = CfColors.textSecondary, maxLines = LIVE_LINES)
            }
            results.toSortedMap().forEach { (index, r) ->
                val frame = frames.firstOrNull { it.index == index } ?: return@forEach
                when (r) {
                    is FrameResult.Done -> {
                        Text(frame.name, style = MaterialTheme.typography.titleSmall)
                        SvgPreviewPane(r.svg, fullscreen = false, modifier = Modifier.fillMaxWidth().height(PREVIEW_DP.dp))
                    }
                    is FrameResult.Failed -> Text("${frame.name}: ${r.message}", color = CfColors.error, style = MaterialTheme.typography.bodySmall)
                    FrameResult.Running -> Unit
                }
            }
            Text(
                "Eine Anfrage je Frame an die KI aus den App-Einstellungen; jede zählt aufs Tageslimit. Der Auftrag wird im Design gespeichert.",
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
            )
        }
    }
}

private const val TAIL = 400
private const val LIVE_LINES = 4
private const val PREVIEW_DP = 160
