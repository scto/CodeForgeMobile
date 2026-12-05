// Modul: :app
package com.codeforge.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.domain.runtime.IdeOutputLog
import com.codeforge.core.domain.runtime.IdeProgress
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputLine
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputLinks
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import kotlin.math.roundToInt
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch

/**
 * Ausgabefenster über allen Bildschirmen: laufende Vorgänge mit Fortschritt und darunter jede Ausgabezeile von
 * Installationen, Deinstallationen, Updates (Plugins, Pakete, SDK) und Gradle-Builds ([IdeOutputLog]).
 *
 * - verschiebbar (am Griff ziehen), Ausgangsposition oben/Mitte/unten aus den Einstellungen,
 * - minimierbar zu einem kleinen Knopf (Tipp stellt es wieder her), schließbar bis zur nächsten Ausgabe,
 * - Text markierbar (lang drücken), Kopieren, Teilen, Leeren,
 * - Tipp auf eine Zeile mit Datei/Zeile (Compiler-Fehler, Stacktrace) springt in den Editor ([onOpenLink]).
 */
@OptIn(FlowPreview::class)
@Composable
fun OutputWindow(
    enabled: Boolean,
    position: OutputWindowPosition,
    onOpenLink: suspend (OutputLink) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val progress by IdeProgressRegistry.items.collectAsStateWithLifecycle()
    var lines by remember { mutableStateOf(IdeOutputLog.snapshot()) }
    LaunchedEffect(Unit) {
        IdeOutputLog.version.sample(REFRESH_MS).collect { lines = IdeOutputLog.snapshot() }
    }
    var visible by rememberSaveable { mutableStateOf(false) }
    var minimized by rememberSaveable { mutableStateOf(false) }
    var dragX by rememberSaveable(position) { mutableFloatStateOf(0f) }
    var dragY by rememberSaveable(position) { mutableFloatStateOf(0f) }
    // Neue Ausgabe blendet das Fenster ein (auch nach „Schließen“); minimiert bleibt minimiert.
    LaunchedEffect(enabled) {
        if (enabled) IdeOutputLog.appended.collect { if (it.level == OutputLevel.HEADER) visible = true }
    }
    if (!enabled) return

    val alignment = when (position) {
        OutputWindowPosition.TOP -> Alignment.TopCenter
        OutputWindowPosition.MIDDLE -> Alignment.Center
        OutputWindowPosition.BOTTOM -> Alignment.BottomCenter
    }
    BoxWithConstraints(modifier.statusBarsPadding().navigationBarsPadding()) {
        val maxX = constraints.maxWidth / 2f
        val maxY = constraints.maxHeight / 2f
        val drag = Modifier
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .pointerInput(position) {
                detectDragGestures { change, amount ->
                    change.consume()
                    dragX = (dragX + amount.x).coerceIn(-maxX, maxX)
                    dragY = (dragY + amount.y).coerceIn(-maxY * 2, maxY * 2)
                }
            }
        AnimatedVisibility(
            visible = visible && minimized,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(alignment).then(drag).padding(12.dp),
        ) {
            MinimizedBubble(progress, lines) { minimized = false }
        }
        AnimatedVisibility(
            visible = visible && !minimized,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(alignment).then(drag).padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            WindowContent(
                progress = progress,
                lines = lines,
                onMinimize = { minimized = true },
                onClose = { visible = false },
                onOpenLink = onOpenLink,
            )
        }
    }
}

@Composable
private fun WindowContent(
    progress: List<IdeProgress>,
    lines: List<OutputLine>,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
    onOpenLink: suspend (OutputLink) -> Boolean,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(CfColors.panel)
            .border(1.dp, CfColors.border, RoundedCornerShape(12.dp))
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Header(
            progress = progress,
            onCopy = { copy(context, IdeOutputLog.asText(lines)) },
            onShare = { share(context, IdeOutputLog.asText(lines)) },
            onClear = { IdeOutputLog.clear() },
            onMinimize = onMinimize,
            onClose = onClose,
        )
        progress.forEach { ProgressRow(it) }
        OutputLines(lines, onOpenLink)
    }
}

@Composable
private fun Header(
    progress: List<IdeProgress>,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onClear: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
) {
    val dragLabel = stringRes(R.string.output_window_drag)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().background(CfColors.elevated).padding(start = 6.dp, end = 2.dp),
    ) {
        Icon(
            Icons.Filled.DragIndicator,
            contentDescription = dragLabel,
            tint = CfColors.textSecondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = progress.lastOrNull()?.let { stringRes(kindLabel(it.kind), it.title) } ?: stringRes(R.string.output_window_title),
            style = MaterialTheme.typography.titleSmall,
            color = CfColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
        )
        CfIconButton(Icons.Filled.ContentCopy, stringRes(R.string.output_window_copy), onCopy)
        CfIconButton(Icons.Filled.Share, stringRes(R.string.output_window_share), onShare)
        CfIconButton(Icons.Filled.DeleteSweep, stringRes(R.string.output_window_clear), onClear)
        CfIconButton(Icons.Filled.Minimize, stringRes(R.string.output_window_minimize), onMinimize)
        CfIconButton(Icons.Filled.Close, stringRes(R.string.output_window_close), onClose)
    }
}

@Composable
private fun ProgressRow(item: IdeProgress) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(item.id) {
        while (true) {
            delay(TICK_MS)
            now = System.currentTimeMillis()
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(kindIcon(item.kind), contentDescription = null, tint = CfColors.brand, modifier = Modifier.size(14.dp))
            Text(
                item.detail.ifBlank { item.title },
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier.weight(1f),
            )
            Text(formatElapsed(now - item.startedAt), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            item.percent?.let { Text("$it %", style = MaterialTheme.typography.labelSmall, color = CfColors.text) }
        }
        val percent = item.percent
        if (percent != null) {
            LinearProgressIndicator(progress = { percent / PERCENT }, modifier = Modifier.fillMaxWidth().padding(top = 2.dp), color = CfColors.brand)
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), color = CfColors.brand)
        }
    }
}

@Composable
private fun OutputLines(lines: List<OutputLine>, onOpenLink: suspend (OutputLink) -> Boolean) {
    val state = rememberLazyListState()
    // Am Ende kleben, solange der Nutzer nicht nach oben gescrollt hat.
    val atEnd = !state.canScrollForward
    LaunchedEffect(lines.size, lines.lastOrNull()?.seq) {
        if (atEnd && lines.isNotEmpty()) state.scrollToItem(lines.lastIndex)
    }
    if (lines.isEmpty()) {
        Text(
            stringRes(R.string.output_window_empty),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(12.dp),
        )
        return
    }
    val open = rememberLinkOpener(onOpenLink)
    SelectionContainer {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).background(CfColors.canvas).padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            items(lines, key = { it.seq }) { line -> OutputLineText(line, open) }
        }
    }
}

// Tipp auf eine Zeile mit Datei/Zeile: in den Editor springen, sonst kurzer Hinweis.
@Composable
private fun rememberLinkOpener(onOpenLink: suspend (OutputLink) -> Boolean): (OutputLink) -> Unit {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notFound = stringRes(R.string.output_window_not_found, "%s")
    return remember(onOpenLink) {
        { link ->
            scope.launch {
                if (!onOpenLink(link)) {
                    val name = when (link) {
                        is OutputLink.FileName -> link.name
                        is OutputLink.FilePosition -> link.path
                    }
                    Toast.makeText(context, notFound.format(name), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun OutputLineText(line: OutputLine, open: (OutputLink) -> Unit) {
    val link = remember(line.seq) { OutputLinks.parse(line.text) }
    Text(
        text = line.text,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = levelColor(line.level),
        textDecoration = link?.let { TextDecoration.Underline },
        modifier = Modifier.fillMaxWidth().then(link?.let { Modifier.clickable { open(it) } } ?: Modifier),
    )
}

@Composable
private fun MinimizedBubble(progress: List<IdeProgress>, lines: List<OutputLine>, onRestore: () -> Unit) {
    val restore = stringRes(R.string.output_window_restore)
    val errors = remember(lines) { lines.count { it.level == OutputLevel.ERROR } }
    val running = progress.isNotEmpty()
    BadgedBox(badge = { errors.takeIf { it > 0 }?.let { Badge { Text("$it") } } }) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(if (running) CfColors.brand else CfColors.elevated)
                .border(1.dp, CfColors.border, CircleShape)
                .clickable(onClick = onRestore)
                .semantics { contentDescription = restore },
        ) {
            Icon(
                Icons.Filled.Terminal,
                contentDescription = null,
                tint = if (running) Color.White else CfColors.text,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun levelColor(level: OutputLevel): Color = when (level) {
    OutputLevel.ERROR -> CfColors.error
    OutputLevel.WARNING -> CfColors.rating
    OutputLevel.SUCCESS -> CfColors.success
    OutputLevel.HEADER -> CfColors.brand
    OutputLevel.INFO -> CfColors.text
}

private fun copy(context: Context, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("CodeForge", text.takeLast(MAX_TRANSFER_CHARS)))
        Toast.makeText(context, context.getString(R.string.output_window_copied), Toast.LENGTH_SHORT).show()
    }
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text.takeLast(MAX_TRANSFER_CHARS))
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, context.getString(R.string.output_window_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private const val REFRESH_MS = 150L
private const val TICK_MS = 1_000L
private const val PERCENT = 100f
// Zwischenablage/Teilen vertragen keine beliebig großen Texte (Binder-Limit); das Ende ist das Wichtigste.
private const val MAX_TRANSFER_CHARS = 400_000
