/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.model.LogEntry
import com.codeforge.core.domain.model.LogLevel
import com.codeforge.core.domain.model.LogcatSource
import com.codeforge.core.domain.model.StackFrame
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputLinePrefix
import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.domain.runtime.OutputPaneSettings
import com.codeforge.core.ui.logTagColor
import com.codeforge.core.ui.outputPaneSettings
import com.codeforge.core.ui.paneColor
import com.codeforge.core.ui.highlightedOutput
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfToolbar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

// UI3-Logcat (docs/design/screens/build-debug.md): CfToolbar, Level-Chips V D I W E, Suchfelder; Zeilen Mono 11 sp mit
// 3-dp-Streifen in Level-Farbe links – kompakt wie in Android Studio, keine Karten je Eintrag.
private val LOG_TEXT = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
private val LEVEL_BAR = 3.dp
private const val CRASH_ALPHA = 0.10f
private val FILTER_LEVELS = listOf(LogLevel.VERBOSE, LogLevel.DEBUG, LogLevel.INFO, LogLevel.WARN, LogLevel.ERROR)

/** Reiter mit Logcat. */
@Composable
fun LogcatTab(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    // Automatisch ans Ende scrollen, solange nicht pausiert und Auto-Scroll aktiv ist.
    LaunchedEffect(state.filteredLogcatEntries.size, state.autoScroll, state.isLogcatPaused) {
        if (state.autoScroll && !state.isLogcatPaused && state.filteredLogcatEntries.isNotEmpty()) {
            listState.scrollToItem(state.filteredLogcatEntries.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LogcatToolbar(state, onIntent)
        LogcatFilters(state, onIntent)
        HorizontalDivider(thickness = 1.dp, color = CfColors.border)

        if (state.filteredLogcatEntries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(CfSpace.L), contentAlignment = Alignment.Center) {
                Text(
                    text = stringRes(R.string.logcat_keine_eintraege),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary
                )
            }
        } else {
            val view = outputPaneSettings(OutputPane.LOGCAT)
            val digits = OutputLinePrefix.digitsFor(state.filteredLogcatEntries.size)
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().background(CfColors.canvas)
                ) {
                    itemsIndexed(items = state.filteredLogcatEntries, key = { _, logEntry -> logEntry.id }) { index, entry ->
                        LogcatLine(
                            view = view,
                            index = index,
                            digits = digits,
                            entry = entry,
                            onCopy = { onIntent(BuildUiIntent.CopyLogcatEntry(entry)) },
                            onStackFrameClick = { onIntent(BuildUiIntent.ClickStackFrame(it)) }
                        )
                    }
                }
            }
        }
    }

    if (state.isLogcatSourceDialogVisible) {
        LogcatSourceDialog(
            state = state,
            onDismiss = { onIntent(BuildUiIntent.ShowLogcatSourceDialog(false)) },
            onSelectSource = { source ->
                onIntent(BuildUiIntent.SelectLogcatSource(source))
                onIntent(BuildUiIntent.ShowLogcatSourceDialog(false))
            }
        )
    }
}

// Werkzeugleiste: Pause/Fortsetzen, Auto-Scroll, Leeren · Anzahl, Alles kopieren, Teilen.
@Composable
private fun LogcatToolbar(state: BuildUiState, onIntent: (BuildUiIntent) -> Unit) {
    CfToolbar(
        trailing = {
            Text(
                text = stringRes(R.string.logcat_eintraege_anzahl, state.filteredLogcatEntries.size),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 1,
                modifier = Modifier.padding(end = CfSpace.Xs)
            )
            CfIconButton(Icons.Default.ContentCopy, stringRes(R.string.logcat_aktion_copy_all), { onIntent(BuildUiIntent.CopyAllLogcat) })
            CfIconButton(Icons.Default.Share, stringRes(R.string.logcat_aktion_share), { onIntent(BuildUiIntent.ShareLogcat) })
        }
    ) {
        CfIconButton(
            icon = if (state.isLogcatPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
            contentDescription = stringRes(if (state.isLogcatPaused) R.string.logcat_aktion_resume else R.string.logcat_aktion_pause),
            onClick = { onIntent(BuildUiIntent.ToggleLogcatPause) },
            active = state.isLogcatPaused
        )
        CfIconButton(
            icon = Icons.Default.VerticalAlignBottom,
            contentDescription = stringRes(R.string.logcat_auto_scroll),
            onClick = { onIntent(BuildUiIntent.ToggleAutoScroll) },
            active = state.autoScroll
        )
        CfIconButton(Icons.Default.Delete, stringRes(R.string.logcat_aktion_clear), { onIntent(BuildUiIntent.ClearLogcat) })
    }
}

// Filter: Suche und Tag, darunter Level-Chips V D I W E, Paket, „Nur Abstürze“ und Quelle.
@Composable
private fun LogcatFilters(state: BuildUiState, onIntent: (BuildUiIntent) -> Unit) {
    val filter = state.logcatFilter
    var packageMenu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().background(CfColors.panel).padding(horizontal = CfSpace.S, vertical = CfSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
            CfSearchField(
                query = filter.textQuery,
                onQuery = { onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(textQuery = it))) },
                placeholder = stringRes(R.string.logcat_filter_search),
                leadingIcon = Icons.Default.Search,
                modifier = Modifier.weight(1f)
            )
            CfSearchField(
                query = filter.tagQuery,
                onQuery = { onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(tagQuery = it))) },
                placeholder = stringRes(R.string.logcat_filter_tag),
                leadingIcon = Icons.Default.Tune,
                modifier = Modifier.width(128.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FILTER_LEVELS.forEach { level ->
                CfChip(level.letter.toString(), filter.minLevel == level, {
                    onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(minLevel = level)))
                })
            }
            Box {
                val label = filter.packageName.ifBlank { stringRes(R.string.logcat_filter_all_packages) }
                CfChip("$label ▾", filter.packageName.isNotBlank(), { packageMenu = true })
                DropdownMenu(expanded = packageMenu, onDismissRequest = { packageMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringRes(R.string.logcat_filter_all_packages)) },
                        onClick = {
                            onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(packageName = "", targetPid = null)))
                            packageMenu = false
                        }
                    )
                    state.recentPackages.forEach { pkg ->
                        DropdownMenuItem(
                            text = { Text(pkg) },
                            onClick = {
                                onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(packageName = pkg, targetPid = null)))
                                packageMenu = false
                            }
                        )
                    }
                }
            }
            CfChip(stringRes(R.string.logcat_filter_crashes_only), filter.crashesOnly, {
                onIntent(BuildUiIntent.UpdateLogcatFilter(filter.copy(crashesOnly = !filter.crashesOnly)))
            })
            CfChip("${sourceLabel(state.logcatSource)} ▾", false, { onIntent(BuildUiIntent.ShowLogcatSourceDialog(true)) })
        }
    }
}

@Composable
private fun sourceLabel(source: LogcatSource): String = stringRes(
    when (source) {
        LogcatSource.OWN_PROCESS -> R.string.logcat_quelle_own_process
        LogcatSource.READ_LOGS_PERMISSION -> R.string.logcat_quelle_read_logs
        LogcatSource.ADB_LOOPBACK -> R.string.logcat_quelle_adb
    }
)

@Composable
private fun levelColor(level: LogLevel): Color = when (level) {
    LogLevel.VERBOSE -> CfColors.textSecondary
    LogLevel.DEBUG -> CfColors.brand
    LogLevel.INFO -> CfColors.success
    LogLevel.WARN -> CfColors.rating
    LogLevel.ERROR, LogLevel.FATAL -> CfColors.error
}

// Eine Logzeile: Streifen in Level-Farbe, Kopf „[Nr] [Datum] Zeit Level Tag (pid-tid)“ und Nachricht, bei Abstürzen
// getönt mit anklickbaren Stack-Frames und Kopier-Knopf. Was erscheint und ob farbig, steht in [view]
// (Einstellungen → Build & Ausführen → Log-Ausgabe).
@Composable
private fun LogcatLine(
    view: OutputPaneSettings,
    index: Int,
    digits: Int,
    entry: LogEntry,
    onCopy: () -> Unit,
    onStackFrameClick: (StackFrame) -> Unit,
) {
    val color = paneColor(OutputPane.LOGCAT, levelColor(entry.level))
    // Nachricht: ab Warnung in Level-Farbe, sonst einheitlich hervorgehoben (Ausnahmen, Stack-Frames, URLs, Prozent).
    val messageLevel = when {
        entry.level.priority >= LogLevel.ERROR.priority -> OutputLevel.ERROR
        entry.level.priority >= LogLevel.WARN.priority -> OutputLevel.WARNING
        else -> OutputLevel.INFO
    }
    val message = highlightedOutput(entry.message, messageLevel, OutputPane.LOGCAT)
    val secondary = CfColors.textSecondary
    val tagColor = tagColorFor(entry.tag, view)
    val prefix = OutputLinePrefix.formatLogcat(view, index, entry.timestamp, digits)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(crashBackground(entry.isCrash && view.colors))
    ) {
        Box(Modifier.width(LEVEL_BAR).fillMaxHeight().background(color))
        Column(Modifier.weight(1f).padding(start = CfSpace.S, end = CfSpace.S, top = 2.dp, bottom = 2.dp)) {
            Text(
                text = logcatHeader(entry, prefix, view.showProcessIds, color, tagColor, secondary),
                style = LOG_TEXT,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            WrappedLogText(message, view.wrapLines)
            entry.stackFrames.forEach { frame -> StackFrameRow(frame) { onStackFrameClick(frame) } }
        }
        if (entry.isCrash) {
            CfIconButton(Icons.Default.ContentCopy, stringRes(R.string.logcat_aktion_copy_entry), onCopy)
        }
    }
    HorizontalDivider(thickness = 1.dp, color = CfColors.border.copy(alpha = 0.4f))
}

// Tag-Farbe: fest je Tag, wenn Farben und farbige Tags an sind, sonst Textfarbe.
@Composable
private fun tagColorFor(tag: String, view: OutputPaneSettings): Color =
    if (view.colors && view.coloredTags) logTagColor(tag) else CfColors.text

// Getönter Hintergrund einer Absturzzeile (nur mit Farben).
@Composable
private fun crashBackground(tinted: Boolean): Color = if (tinted) CfColors.error.copy(alpha = CRASH_ALPHA) else Color.Transparent

// Nachricht einer Logzeile, umbrechend oder einzeilig (Einstellung „Zeilen umbrechen“).
@Composable
private fun WrappedLogText(text: androidx.compose.ui.text.AnnotatedString, wrap: Boolean) {
    Text(
        text = text,
        style = LOG_TEXT,
        softWrap = wrap,
        maxLines = if (wrap) Int.MAX_VALUE else 1,
        overflow = if (wrap) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

// Kopf einer Logzeile: [Vorsatz] Level Tag [pid-tid].
private fun logcatHeader(
    entry: LogEntry,
    prefix: String,
    showIds: Boolean,
    levelColor: Color,
    tagColor: Color,
    secondary: Color,
): androidx.compose.ui.text.AnnotatedString = buildAnnotatedString {
    if (prefix.isNotEmpty()) withStyle(SpanStyle(color = secondary)) { append(prefix) }
    withStyle(SpanStyle(color = levelColor, fontWeight = FontWeight.Bold)) { append(entry.level.letter) }
    append(' ')
    withStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold)) { append(entry.tag) }
    if (showIds) withStyle(SpanStyle(color = secondary)) { append("  ${entry.pid}-${entry.tid}") }
}

@Composable
private fun StackFrameRow(frame: StackFrame, onClick: () -> Unit) {
    Text(
        text = stringRes(R.string.logcat_stacktrace_zeile, "${frame.className}.${frame.methodName}", frame.fileName, frame.lineNumber),
        style = LOG_TEXT,
        color = CfColors.brand,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = CfSpace.L, top = 2.dp, bottom = 2.dp)
    )
}

@Composable
private fun LogcatSourceDialog(
    state: BuildUiState,
    onDismiss: () -> Unit,
    onSelectSource: (LogcatSource) -> Unit
) {
    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringRes(R.string.logcat_quelle_titel),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.availableLogcatSources.forEach { item ->
                    val isSelected = state.logcatSource == item.source
                    val titleText = when (item.source) {
                        LogcatSource.OWN_PROCESS -> stringRes(R.string.logcat_quelle_own_process)
                        LogcatSource.READ_LOGS_PERMISSION -> stringRes(R.string.logcat_quelle_read_logs)
                        LogcatSource.ADB_LOOPBACK -> stringRes(R.string.logcat_quelle_adb)
                    }

                    // Ausgewählte Quelle: Brand-Tönung; nicht verfügbare Quellen sind nicht wählbar.
                    CfCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) CfColors.brand.copy(alpha = 0.14f) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            ),
                        onClick = { onSelectSource(item.source) }.takeIf { item.isAvailable },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val radioIcon = if (isSelected) {
                                        Icons.Default.RadioButtonChecked
                                    } else {
                                        Icons.Default.RadioButtonUnchecked
                                    }
                                    val radioTint = if (isSelected) {
                                        CfColors.brand
                                    } else {
                                        CfColors.textSecondary
                                    }
                                    Icon(
                                        imageVector = radioIcon,
                                        contentDescription = null,
                                        tint = radioTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = titleText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (item.isAvailable) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CfColors.success,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = CfColors.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Text(
                                text = stringRes(item.explanationResId),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = CfColors.textSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )

                            val helpRes = item.helpInstructionResId
                            if (helpRes != null) {
                                Text(
                                    text = stringRes(helpRes),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    fontFamily = FontFamily.Monospace,
                                    color = CfColors.error,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .background(CfColors.error.copy(alpha = 0.12f).copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.logcat_schliessen))
            }
        }
    )
}
