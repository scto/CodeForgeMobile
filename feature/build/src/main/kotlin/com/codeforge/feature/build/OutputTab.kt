/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

import androidx.compose.ui.text.buildAnnotatedString
import com.codeforge.core.domain.runtime.OutputHighlighter
import com.codeforge.core.ui.appendHighlighted
import com.codeforge.core.ui.outputToneColors
import com.codeforge.core.ui.outputPaneSettings
import com.codeforge.core.ui.HorizontalScrollArea
import com.codeforge.core.ui.monospaceWidth
import com.codeforge.core.domain.runtime.OutputLinePrefix
import com.codeforge.core.domain.runtime.OutputPane
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.build.GradleCacheRepair
import com.codeforge.core.domain.runtime.OutputLinks
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/** Reiter mit der Build-Ausgabe. */
@Composable
fun OutputTab(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(state.outputLines.size, state.autoScroll) {
        if (state.autoScroll && state.filteredLines.isNotEmpty()) {
            listState.scrollToItem(state.filteredLines.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        state.cacheRepair?.let { diagnosis ->
            CacheRepairBanner(diagnosis, state.isRepairingCache, onIntent)
        }
        // Such- und Aktionsleiste
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { onIntent(BuildUiIntent.UpdateSearchQuery(it)) },
                placeholder = { Text(stringRes(R.string.build_suchen), fontSize = 12.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringRes(R.string.build_suchen),
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onIntent(BuildUiIntent.UpdateSearchQuery("")) }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = stringRes(R.string.common_loeschen),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
            )

            // Auto-Scroll Toggle
            IconToggleButton(
                checked = state.autoScroll,
                onCheckedChange = { onIntent(BuildUiIntent.ToggleAutoScroll) }
            ) {
                Icon(
                    imageVector = Icons.Default.VerticalAlignBottom,
                    contentDescription = stringRes(R.string.build_auto_scroll),
                    tint = if (state.autoScroll) CfColors.brand else CfColors.textSecondary
                )
            }

            // Löschen
            IconButton(onClick = { onIntent(BuildUiIntent.ClearOutput) }) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringRes(R.string.build_log_loeschen),
                    tint = CfColors.textSecondary
                )
            }
        }

        // Konsolenausgabe
        if (state.filteredLines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringRes(R.string.build_keine_ausgabe),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary
                )
            }
        } else {
            OutputLines(state, listState, onIntent)
        }
    }
}

// Auswahl über Zeilen hinweg (lang drücken); Vorsatz (Nummer, Datum, Zeit) und Umbruch nach den Log-Einstellungen.
@Composable
private fun OutputLines(
    state: BuildUiState,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onIntent: (BuildUiIntent) -> Unit,
) {
    val view = outputPaneSettings(OutputPane.BUILD)
    val digits = OutputLinePrefix.digitsFor(state.outputLines.size)
    val withPrefix = OutputLinePrefix.isActive(view)
    // Ohne Umbruch scrollt die Ausgabe waagerecht; die Breite richtet sich nach der längsten Zeile.
    val longest = remember(state.outputLines.size) { state.outputLines.maxOfOrNull { it.length } ?: 0 }
    val contentWidth = monospaceWidth(longest + digits + PREFIX_EXTRA_CHARS, 11.sp, extra = 24.dp)
    SelectionContainer {
        HorizontalScrollArea(
            enabled = !view.wrapLines,
            contentWidth = contentWidth,
            modifier = Modifier.fillMaxSize().background(CfColors.elevated.copy(alpha = 0.35f)),
        ) { areaModifier ->
        LazyColumn(
            state = listState,
            modifier = areaModifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            items(state.filteredIndices, key = { it }) { index ->
                val line = state.outputLines[index]
                OutputLineItem(
                    line = line,
                    prefix = if (withPrefix) OutputLinePrefix.format(view, index, state.outputTimes.getOrElse(index) { 0L }, digits) else "",
                    wrap = view.wrapLines,
                    onOpen = { onIntent(BuildUiIntent.OpenOutputLine(line)) },
                )
            }
        }
        }
    }
}

// Zeichen für Datum und Zeit im Vorsatz (yyyy-MM-dd HH:mm:ss.SSS + Abstände).
private const val PREFIX_EXTRA_CHARS = 26

@Composable
private fun OutputLineItem(
    line: String,
    prefix: String,
    wrap: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Zeilen mit Datei/Zeile (Compiler-Fehler, Stacktrace) sind unterstrichen; Tipp springt in den Editor.
    val hasLink = remember(line) { OutputLinks.parse(line) != null }
    // Einheitliche Färbung aller Ausgabe-Reiter (Grundfarbe, Task-Pfad/-Ergebnis, Prozent, Dauer, URL, ANSI),
    // Farben und Dämpfung der Gradle-Details nach Einstellungen → Build & Ausführen → Log-Ausgabe.
    val colors = outputToneColors(OutputPane.BUILD)
    val dim = outputPaneSettings(OutputPane.BUILD).dimGradleDetails
    val prefixColor = colors.getValue(com.codeforge.core.domain.runtime.OutputTone.MUTED)
    val text = remember(line, prefix, colors, hasLink, dim) {
        buildAnnotatedString {
            if (prefix.isNotEmpty()) withStyle(SpanStyle(color = prefixColor)) { append(prefix) }
            appendHighlighted(OutputHighlighter.highlight(line, dimDetails = dim), colors, underline = hasLink)
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (hasLink) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            softWrap = wrap,
            maxLines = if (wrap) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Clip,
        )
    }
}

// Hinweis: Gradle-Cache beschädigt – mit „Gradle-Cache reparieren“ (Daemons beenden, Ordner löschen, Build wiederholen).
@Composable
private fun CacheRepairBanner(diagnosis: GradleCacheRepair.Diagnosis, repairing: Boolean, onIntent: (BuildUiIntent) -> Unit) {
    CfCard(modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.S, vertical = CfSpace.Xs)) {
        Text(stringRes(R.string.build_cache_repair_title), style = MaterialTheme.typography.titleSmall, color = CfColors.error)
        Text(
            stringRes(R.string.build_cache_repair_message, diagnosis.dirs.joinToString { it.substringAfter("/.gradle/") }),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(top = CfSpace.Xs)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            modifier = Modifier.padding(top = CfSpace.S)
        ) {
            CfPrimaryButton(
                stringRes(if (repairing) R.string.build_cache_repair_busy else R.string.build_cache_repair_action),
                { onIntent(BuildUiIntent.RepairGradleCache) },
                enabled = !repairing
            )
            CfSecondaryButton(stringRes(R.string.common_schliessen), { onIntent(BuildUiIntent.DismissCacheRepair) }, enabled = !repairing)
        }
    }
}
