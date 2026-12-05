// Modul: :app
package com.codeforge.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codeforge.core.domain.runtime.IdeOutputLog
import com.codeforge.core.domain.runtime.OutputSections
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton

/**
 * Vollansicht aller App-Meldungen im Verlauf (auch frühere Einblendungen): jede Gruppe aufklappbar, alle Zeilen
 * markierbar, Kopieren/Teilen/Leeren. Zeilen werden faul geladen – auch bei 30 Installationen mit tausenden Zeilen.
 */
@Composable
internal fun AppMessageViewer(config: AppMessageBarConfig, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sections = config.state.sections
    // Vom Nutzer zugeklappte Gruppen (Standard: alle offen).
    val closed = remember { mutableStateMapOf<Long, Boolean>() }
    val open = rememberLinkOpener(config.onOpenLink)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(CfColors.panel).safeDrawingPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().background(CfColors.elevated).padding(start = 12.dp, end = 2.dp),
            ) {
                Text(
                    stringRes(R.string.output_window_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = CfColors.text,
                    modifier = Modifier.weight(1f),
                )
                CfIconButton(Icons.Filled.ContentCopy, stringRes(R.string.output_window_copy), { copyText(context, OutputSections.asText(sections)) })
                CfIconButton(Icons.Filled.Share, stringRes(R.string.output_window_share), { shareText(context, OutputSections.asText(sections)) })
                CfIconButton(Icons.Filled.DeleteSweep, stringRes(R.string.output_window_clear), {
                    IdeOutputLog.clear()
                    config.state.dismiss()
                })
                CfIconButton(Icons.Filled.Close, stringRes(R.string.output_window_close), onDismiss)
            }
            if (sections.isEmpty()) {
                Text(
                    stringRes(R.string.output_window_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(16.dp),
                )
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize()) {
                sections.forEach { section ->
                    val isOpen = closed[section.sourceId] != true
                    item(key = "h${section.sourceId}") {
                        SectionHeader(section, isOpen) { closed[section.sourceId] = isOpen }
                    }
                    if (isOpen) {
                        // Je Block ein markierbarer Text: Markieren bleibt innerhalb eines Blocks, so kann kein
                        // Element mitten im Ziehen verschwinden (Absturz im SelectionManager bei LazyColumn).
                        val blocks = section.lines.chunked(VIEWER_BLOCK_LINES)
                        items(blocks.size, key = { "b${section.sourceId}_$it" }) { index ->
                            SelectionContainer {
                                OutputBlock(
                                    blocks[index],
                                    open,
                                    Modifier.background(CfColors.canvas).padding(start = 30.dp, end = 8.dp),
                                )
                            }
                        }
                    }
                    item(key = "d${section.sourceId}") { HorizontalDivider(color = CfColors.border) }
                }
            }
        }
    }
}

private const val VIEWER_BLOCK_LINES = 200
