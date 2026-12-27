/**
 * Plugin: SVG-Studio – KI-Auftrag (API 11, `ide.ai`): „Erzeuge ein SVG …“ oder „Ändere die Grafik …“. Die Antwort
 * wird live gestreamt; aus ihr wird das `<svg>…</svg>` herausgelöst, geprüft und erst nach „Übernehmen“ eingesetzt.
 */
package com.codeforge.plugin.svgtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Reine Hilfen für den KI-Auftrag (testbar). */
object SvgAiPrompt {
    /** Systemanweisung: genau ein eigenständiges, gültiges SVG. */
    const val SYSTEM = "Du bist ein SVG-Designer. Antworte ausschließlich mit genau einem vollständigen, gültigen SVG-Dokument " +
        "(<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"…\" width=\"…\" height=\"…\">…</svg>), ohne Erklärung und ohne " +
        "Markdown. Keine Skripte, keine Event-Attribute, keine externen Bilder oder Schriften, keine foreignObject. Nutze " +
        "Verläufe in <defs>, sinnvolle ids und kurze Kommentare. Halte Pfade sauber und die Datei kompakt."

    /** Auftrag für eine neue Grafik in [width]×[height]. */
    fun create(request: String, width: Int, height: Int): String =
        "Erstelle dieses SVG in $width×$height px (viewBox 0 0 $width $height):\n$request"

    /** Auftrag, die vorhandene Grafik [svg] nach [request] zu ändern. */
    fun modify(request: String, svg: String): String =
        "Ändere dieses SVG wie beschrieben und gib das vollständige neue SVG zurück.\nÄnderung: $request\n\nSVG:\n$svg"

    /** Das `<svg …>…</svg>` aus einer Antwort (auch in ```-Blöcken); `null`, wenn keines vollständig ist. */
    fun extract(answer: String): String? {
        val start = Regex("<svg[\\s>]", RegexOption.IGNORE_CASE).find(answer)?.range?.first ?: return null
        val end = answer.lastIndexOf("</svg>", ignoreCase = true)
        if (end < start) return null
        return sanitize(answer.substring(start, end + "</svg>".length)).trim() + "\n"
    }

    /** Entfernt Skripte und Event-Attribute (Antworten der KI sind fremder Inhalt). */
    fun sanitize(svg: String): String = svg
        .replace(Regex("<script\\b[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
        .replace(Regex("\\son[a-zA-Z]+\\s*=\\s*(\"[^\"]*\"|'[^']*')"), "")
}

/** Dialog „SVG mit KI“: Beschreibung, Modus (neu/ändern), Größe, Live-Antwort, Übernehmen. */
@Composable
fun SvgAiDialog(ide: IdeApi, current: String, onDismiss: () -> Unit, onApply: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var request by remember { mutableStateOf("") }
    var modify by remember { mutableStateOf(current.contains("<svg") && SvgXml.parse(current)?.children?.isNotEmpty() == true) }
    var size by remember { mutableStateOf("512") }
    var answer by remember { mutableStateOf("") }
    var failure by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val result = remember(answer, job) { if (job?.isActive == true) null else SvgAiPrompt.extract(answer) }
    val running = job?.isActive == true
    CfDialog(
        title = "SVG mit KI",
        confirmLabel = when {
            result != null -> "Übernehmen"
            running -> "Läuft …"
            else -> "Erzeugen"
        },
        onConfirm = {
            when {
                result != null -> onApply(result)
                !running && request.isNotBlank() -> {
                    answer = ""
                    failure = null
                    val px = size.toIntOrNull()?.coerceIn(SIZE_MIN, SIZE_MAX) ?: DEFAULT_SIZE
                    val prompt = if (modify) SvgAiPrompt.modify(request, current) else SvgAiPrompt.create(request, px, px)
                    job = scope.launch {
                        runCatching {
                            if (!ide.ai.isConfigured()) error("Kein KI-Anbieter eingerichtet (Einstellungen → KI)")
                            ide.ai.stream(prompt, SvgAiPrompt.SYSTEM).collect { answer += it }
                        }.onFailure { failure = it.message ?: it.toString() }
                        if (failure == null && SvgAiPrompt.extract(answer) == null) failure = "Die Antwort enthielt kein vollständiges SVG."
                        job = null
                    }
                }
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
                CfChip("Neu erstellen", selected = !modify, onClick = { modify = false })
                CfChip("Grafik ändern", selected = modify, onClick = { modify = true })
            }
            OutlinedTextField(
                value = request,
                onValueChange = { request = it },
                label = { Text(if (modify) "Was soll sich ändern?" else "Was soll das SVG zeigen?") },
                placeholder = { Text(if (modify) "z. B. Farben in Blautönen, Schatten weg" else "z. B. App-Icon: Wolke mit Blitz, flach, Verlauf") },
                minLines = 3,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!modify) {
                OutlinedTextField(size, { size = it }, label = { Text("Größe (px, quadratisch)") }, singleLine = true,
                    shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            }
            if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
            failure?.let { Text(it, color = CfColors.error, style = MaterialTheme.typography.bodySmall) }
            when {
                result != null -> SvgPreviewPane(result, fullscreen = false, modifier = Modifier.fillMaxWidth().height(PREVIEW_DP.dp))
                answer.isNotEmpty() -> Text(
                    answer.takeLast(TAIL),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                    color = CfColors.textSecondary,
                )
            }
            Text("Nutzt die KI aus den App-Einstellungen; jede Anfrage zählt aufs Tageslimit.", style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary)
        }
    }
}

private const val SIZE_MIN = 16
private const val SIZE_MAX = 4096
private const val DEFAULT_SIZE = 512
private const val PREVIEW_DP = 220
private const val TAIL = 600
