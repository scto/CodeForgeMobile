// Modul: :app
package com.codeforge.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.runtime.OutputLine
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputSection
import com.codeforge.core.domain.runtime.OutputSections
import com.codeforge.core.domain.runtime.IdeOutputLog
import com.codeforge.core.domain.runtime.SectionStatus
import com.codeforge.core.domain.runtime.asText
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import kotlinx.coroutines.launch

/**
 * Meldungsleiste (Flashbar) für App-Meldungen. Zugeklappt: Titel mit Fortschrittsbalken und laufendem Text der
 * neuesten Ausgabe. Ein Tipp auf die Titelleiste klappt auf: je Vorgang (Werkzeug, Plugin, Sprachserver) eine Gruppe,
 * per ▸ aufklappbar, mit farbiger Ausgabe; dazu Alles anzeigen, Kopieren, Teilen, Leeren.
 *
 * [floating]: schwebend mit Schatten (unten auf Bildschirmen ohne festen Bereich), sonst bündig als fester Bereich.
 */
@Composable
internal fun AppMessageBar(config: AppMessageBarConfig, floating: Boolean, modifier: Modifier = Modifier) {
    val state = config.state
    val sections = state.current
    AnimatedVisibility(
        visible = config.enabled && state.visible && sections.isNotEmpty(),
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.barFrame(floating)) {
            TitleBar(state, sections)
            BarBody(config, sections)
            if (!floating) HorizontalDivider(color = CfColors.border)
        }
    }
}

// Schwebend: abgerundet mit Schatten und Rand; fest: bündig.
@Composable
private fun Modifier.barFrame(floating: Boolean): Modifier {
    val shape = if (floating) RoundedCornerShape(12.dp) else RectangleShape
    val frame = if (floating) Modifier.shadow(8.dp, shape) else Modifier
    val border = if (floating) Modifier.border(1.dp, CfColors.border, shape) else Modifier
    return fillMaxWidth()
        .then(frame)
        .clip(shape)
        .background(CfColors.panel)
        .then(border)
        .animateContentSize()
        .semantics { liveRegion = LiveRegionMode.Polite }
}

@Composable
private fun BarBody(config: AppMessageBarConfig, sections: List<OutputSection>) {
    val state = config.state
    if (state.expanded) {
        ActionRow(state, sections)
        SectionList(state, sections, config.onOpenLink)
    } else {
        Ticker(sections)
    }
}

@Composable
private fun TitleBar(state: AppMessageBarState, sections: List<OutputSection>) {
    val running = sections.filter { it.status == SectionStatus.RUNNING }
    val failed = sections.count { it.status == SectionStatus.FAILED }
    val done = sections.size - running.size
    val headline = running.lastOrNull()
    val stateText = stringRes(if (state.expanded) R.string.flashbar_expanded else R.string.flashbar_collapsed)
    val title = titleOf(headline, done, failed)
    Column(
        Modifier
            .fillMaxWidth()
            .background(CfColors.elevated)
            .clickable(role = Role.Button) { state.expanded = !state.expanded }
            .semantics { stateDescription = stateText },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 10.dp, end = 2.dp).height(TITLE_HEIGHT.dp),
        ) {
            StatusIcon(overallStatus(sections))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = CfColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            headline?.percent?.let { Text("$it %", style = MaterialTheme.typography.labelMedium, color = CfColors.brand) }
            if (sections.size > 1) {
                Text(
                    stringRes(R.string.appmsg_progress, done, sections.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                )
            }
            Icon(
                if (state.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = CfColors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            CfIconButton(Icons.Filled.Close, stringRes(R.string.output_window_close), state::dismiss)
        }
        if (headline != null) TitleProgress(sections, running)
    }
}

@Composable
private fun titleOf(headline: OutputSection?, done: Int, failed: Int): String = when {
    headline != null -> stringRes(kindLabel(headline.kind), headline.title)
    failed > 0 -> stringRes(R.string.appmsg_summary_failed, done, failed)
    else -> stringRes(R.string.appmsg_summary_ok, done)
}

private fun overallStatus(sections: List<OutputSection>): SectionStatus {
    val statuses = sections.map { it.status }.toSet()
    return listOf(SectionStatus.RUNNING, SectionStatus.FAILED, SectionStatus.WARNING).firstOrNull { it in statuses }
        ?: SectionStatus.SUCCESS
}

// Gesamtfortschritt: erledigte Gruppen plus Anteil der laufenden; ohne Prozentangaben unbestimmt.
@Composable
private fun TitleProgress(sections: List<OutputSection>, running: List<OutputSection>) {
    val known = running.mapNotNull { it.percent }
    val modifier = Modifier.fillMaxWidth().height(3.dp)
    if (sections.size == 1 && known.isEmpty()) {
        LinearProgressIndicator(modifier = modifier, color = CfColors.brand, trackColor = CfColors.border)
    } else {
        val done = sections.size - running.size + known.sum() / PERCENT
        LinearProgressIndicator(
            progress = { (done / sections.size).coerceIn(0f, 1f) },
            modifier = modifier,
            color = CfColors.brand,
            trackColor = CfColors.border,
        )
    }
}

// Zugeklappt: die letzten Zeilen der neuesten Ausgabe; neue Zeilen schieben sich von unten herein.
@Composable
private fun Ticker(sections: List<OutputSection>) {
    val source = sections.lastOrNull { it.status == SectionStatus.RUNNING } ?: sections.lastOrNull() ?: return
    val lines = source.lines.takeLast(TICKER_LINES)
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        lines.dropLast(1).forEach { OutputText(it, maxLines = 1) }
        AnimatedContent(
            targetState = lines.last(),
            transitionSpec = { slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut() },
            contentKey = { it.seq },
            label = "ticker",
        ) { line -> OutputText(line, maxLines = 1) }
    }
}

@Composable
private fun ActionRow(state: AppMessageBarState, sections: List<OutputSection>) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    ) {
        CfIconButton(Icons.Filled.OpenInFull, stringRes(R.string.appmsg_view), { state.viewerOpen = true })
        CfIconButton(Icons.Filled.ContentCopy, stringRes(R.string.output_window_copy), { copyText(context, OutputSections.asText(sections)) })
        CfIconButton(Icons.Filled.Share, stringRes(R.string.output_window_share), { shareText(context, OutputSections.asText(sections)) })
        CfIconButton(Icons.Filled.DeleteSweep, stringRes(R.string.output_window_clear), {
            IdeOutputLog.clear()
            state.dismiss()
        })
    }
}

@Composable
private fun SectionList(state: AppMessageBarState, sections: List<OutputSection>, onOpenLink: suspend (OutputLink) -> Boolean) {
    val open = rememberLinkOpener(onOpenLink)
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = EXPANDED_MAX_HEIGHT.dp)) {
        items(sections, key = { it.sourceId }) { section ->
            SectionHeader(section, state.isOpen(section)) { state.toggle(section) }
            if (state.isOpen(section)) {
                SectionBody(section, open, onTouch = { state.keepOpen(section) }) { state.viewerOpen = true }
            }
            HorizontalDivider(color = CfColors.border.copy(alpha = DIVIDER_ALPHA))
        }
    }
}

/** Kopfzeile einer Gruppe: ▸, Zustand, Titel, Fortschritt/Zeilen, Kopieren. */
@Composable
internal fun SectionHeader(section: OutputSection, open: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val toggleLabel = stringRes(R.string.appmsg_section_toggle, section.title)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = toggleLabel, onClick = onToggle)
            .padding(start = 6.dp, end = 2.dp)
            .height(SECTION_HEIGHT.dp),
    ) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CfColors.textSecondary,
            modifier = Modifier.size(18.dp).rotate(if (open) OPEN_DEGREES else 0f),
        )
        StatusIcon(section.status, size = 14.dp)
        Icon(kindIcon(section.kind), contentDescription = null, tint = CfColors.textSecondary, modifier = Modifier.size(14.dp))
        Text(
            section.title,
            style = MaterialTheme.typography.labelLarge,
            color = CfColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val meta = section.percent?.let { "$it %" } ?: stringRes(R.string.appmsg_lines, section.lines.size)
        Text(meta, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        if (open) {
            CfIconButton(Icons.Filled.ContentCopy, stringRes(R.string.appmsg_copy_section), { copyText(context, section.asText()) })
        }
    }
}

// Ausgabe einer Gruppe: die letzten Zeilen, markierbar; frühere über „Alles anzeigen“. Folgt laufender Ausgabe.
@Composable
private fun SectionBody(section: OutputSection, open: (OutputLink) -> Unit, onTouch: () -> Unit, onShowAll: () -> Unit) {
    val scroll = rememberScrollState()
    val lines = section.lines.takeLast(SECTION_LINES)
    LaunchedEffect(lines.lastOrNull()?.seq) {
        if (section.status == SectionStatus.RUNNING || scroll.value == 0) scroll.scrollTo(scroll.maxValue)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = SECTION_MAX_HEIGHT.dp)
            .background(CfColors.canvas)
            .verticalScroll(scroll)
            .onAnyTouch(onTouch)
            .padding(start = 30.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
    ) {
        val earlier = section.lines.size - lines.size
        if (earlier > 0) {
            Text(
                stringRes(R.string.appmsg_earlier, earlier),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.brand,
                modifier = Modifier.clickable(onClick = onShowAll).padding(vertical = 2.dp),
            )
        }
        SelectionContainer { OutputBlock(lines, open) }
    }
}

// Meldet jede Berührung (vor den Kindern, ohne sie zu verbrauchen) – z. B. Beginn des Markierens.
private fun Modifier.onAnyTouch(onTouch: () -> Unit): Modifier = pointerInput(onTouch) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onTouch()
    }
}

/** Mehrere farbige Ausgabezeilen als ein markierbarer Text; Zeilen mit Datei/Zeile sind antippbar. */
@Composable
internal fun OutputBlock(lines: List<OutputLine>, onOpenLink: (OutputLink) -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = colorizeBlock(lines, onOpenLink),
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Eine farbige Ausgabezeile (ohne Markieren, z. B. im laufenden Text). */
@Composable
internal fun OutputText(line: OutputLine, maxLines: Int = Int.MAX_VALUE) {
    Text(
        text = colorize(line),
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Tipp auf eine Zeile mit Datei/Zeile: in den Editor springen, sonst kurzer Hinweis. */
@Composable
internal fun rememberLinkOpener(onOpenLink: suspend (OutputLink) -> Boolean): (OutputLink) -> Unit {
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
                    android.widget.Toast.makeText(context, notFound.format(name), android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

private const val TITLE_HEIGHT = 40
private const val SECTION_HEIGHT = 36
private const val EXPANDED_MAX_HEIGHT = 300
private const val SECTION_MAX_HEIGHT = 180
private const val SECTION_LINES = 300
private const val TICKER_LINES = 2
private const val PERCENT = 100f
private const val OPEN_DEGREES = 90f
private const val DIVIDER_ALPHA = 0.5f
