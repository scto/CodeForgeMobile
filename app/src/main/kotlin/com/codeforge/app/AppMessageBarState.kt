// Modul: :app
package com.codeforge.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.runtime.IdeOutputLog
import com.codeforge.core.domain.runtime.IdeProgressKind
import com.codeforge.core.domain.runtime.IdeProgressRegistry
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputLine
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputSection
import com.codeforge.core.domain.runtime.OutputSections
import com.codeforge.core.domain.runtime.SectionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.sample

/**
 * Zustand der Meldungsleiste (App-Meldungen: Installationen, Plugins, Sprachserver). Eine Instanz je Activity; die
 * Leiste im Projekt (fest unter der Symbolleiste) und die schwebende Leiste auf allen anderen Bildschirmen teilen ihn.
 */
@Stable
class AppMessageBarState {
    /** Alle Gruppen des Protokolls (älteste zuerst). */
    var sections by mutableStateOf<List<OutputSection>>(emptyList())
        internal set

    /** Ob die Leiste sichtbar ist (neue Meldung blendet ein, ✕ blendet bis zur nächsten aus). */
    var visible by mutableStateOf(false)
        private set

    /** Aufgeklappt: Gruppen je Vorgang; zugeklappt: Titel mit Fortschritt und laufender Text. */
    var expanded by mutableStateOf(false)

    /** Vollbild-Ansicht aller Meldungen. */
    var viewerOpen by mutableStateOf(false)

    // Gruppen, die seit dem Einblenden Ausgaben bekommen haben, zeigt die Leiste; der Rest steht in der Vollansicht.
    private var shownFromSeq by mutableLongStateOf(0L)

    // Vom Nutzer auf- oder zugeklappte Gruppen (sonst: laufend oder fehlerhaft = offen).
    private val sectionOpen = mutableStateMapOf<Long, Boolean>()

    // Anzahl fest eingebauter Leisten (Projekt); solange > 0 entfällt die schwebende Leiste.
    internal var inlineHosts by mutableIntStateOf(0)

    /** Gruppen der aktuellen Einblendung. */
    val current: List<OutputSection>
        get() = sections.filter { s -> (s.lines.lastOrNull()?.seq ?: 0L) >= shownFromSeq }

    /** Blendet die Leiste ein; die Gruppen zählen ab [fromSeq]. */
    fun show(fromSeq: Long) {
        if (visible) return
        shownFromSeq = fromSeq
        visible = true
    }

    /** Blendet aus und setzt Auf-/Zuklappen zurück. */
    fun dismiss() {
        visible = false
        expanded = false
        sectionOpen.clear()
    }

    /** Ob die Gruppe [section] aufgeklappt ist. */
    fun isOpen(section: OutputSection): Boolean = sectionOpen[section.sourceId]
        ?: (section.status == SectionStatus.RUNNING || section.status == SectionStatus.FAILED)

    /**
     * Hält die Gruppe [section] offen (Berührung ihrer Ausgabe): Sonst klappt sie beim Wechsel von „läuft“ zu „fertig“
     * mitten im Markieren zu, und der SelectionManager stürzt ab (NoSuchElementException: Cannot find value for key).
     */
    fun keepOpen(section: OutputSection) {
        if (sectionOpen[section.sourceId] == null) sectionOpen[section.sourceId] = true
    }

    /** Klappt die Gruppe [section] auf bzw. zu. */
    fun toggle(section: OutputSection) {
        sectionOpen[section.sourceId] = !isOpen(section)
    }
}

/** Was jede Leiste braucht: Zustand, an/aus aus den Einstellungen und Sprünge in den Editor. */
@Stable
class AppMessageBarConfig(
    val state: AppMessageBarState,
    val enabled: Boolean,
    val onOpenLink: suspend (OutputLink) -> Boolean,
)

/** Wird von [AppMessageBarHost] bereitgestellt; `null` außerhalb (Vorschauen). */
val LocalAppMessageBar = staticCompositionLocalOf<AppMessageBarConfig?> { null }

/**
 * Stellt die Meldungsleiste für [content] bereit: sammelt das Protokoll, blendet bei neuen App-Meldungen ein, blendet
 * nach erfolgreichem Abschluss aus und zeigt die Leiste unten, solange kein Bildschirm sie fest einbaut
 * ([AppMessageBarInline]). Die Vollansicht öffnet sich als Dialog.
 */
@OptIn(FlowPreview::class)
@Composable
fun AppMessageBarHost(
    enabled: Boolean,
    onOpenLink: suspend (OutputLink) -> Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = remember { AppMessageBarState() }
    val config = remember(enabled, onOpenLink) { AppMessageBarConfig(state, enabled, onOpenLink) }
    LaunchedEffect(Unit) {
        combine(IdeOutputLog.version.sample(REFRESH_MS), IdeProgressRegistry.items) { _, running ->
            OutputSections.group(IdeOutputLog.snapshot(), running)
        }.flowOn(Dispatchers.Default).collect { state.sections = it }
    }
    LaunchedEffect(enabled) {
        if (enabled) IdeOutputLog.appended.collect { if (opensBar(it)) state.show(it.seq) }
    }
    AutoHide(state)
    CompositionLocalProvider(LocalAppMessageBar provides config) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (state.inlineHosts == 0) {
                AppMessageBar(
                    config = config,
                    floating = true,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .widthIn(max = FLOATING_MAX_WIDTH.dp),
                )
            }
        }
        if (state.viewerOpen) AppMessageViewer(config) { state.viewerOpen = false }
    }
}

/**
 * Meldungsleiste als fester Bereich (z. B. im Projekt zwischen Symbolleiste und Editor). Solange sie eingebaut ist,
 * entfällt die schwebende Leiste unten.
 */
@Composable
fun AppMessageBarInline(modifier: Modifier = Modifier) {
    val config = LocalAppMessageBar.current ?: return
    DisposableEffect(config.state) {
        config.state.inlineHosts++
        onDispose { config.state.inlineHosts-- }
    }
    AppMessageBar(config = config, floating = false, modifier = modifier)
}

// Nach Abschluss ohne Fehler/Warnungen blendet sich die zugeklappte Leiste selbst aus.
@Composable
private fun AutoHide(state: AppMessageBarState) {
    val current = state.current
    val running = current.any { it.status == SectionStatus.RUNNING }
    val problems = current.any { it.status == SectionStatus.FAILED || it.status == SectionStatus.WARNING }
    LaunchedEffect(state.visible, running, problems, state.expanded, state.viewerOpen) {
        val finished = state.visible && !running && !problems
        val untouched = !state.expanded && !state.viewerOpen
        if (finished && untouched) {
            delay(AUTO_HIDE_MS)
            state.dismiss()
        }
    }
}

// Installationen/Plugins öffnen die Leiste mit ihrer Kopfzeile, Sprachserver nur mit Fehlern oder Warnungen.
private fun opensBar(line: OutputLine): Boolean = when {
    !line.kind.isAppMessage -> false
    line.kind == IdeProgressKind.LSP -> line.level == OutputLevel.ERROR || line.level == OutputLevel.WARNING
    else -> line.level == OutputLevel.HEADER
}

private const val REFRESH_MS = 150L
private const val AUTO_HIDE_MS = 6_000L
private const val FLOATING_MAX_WIDTH = 560
