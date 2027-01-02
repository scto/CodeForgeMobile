// Modul: :feature:settings
package com.codeforge.feature.settings.outputlog

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.domain.runtime.OutputHighlighter
import com.codeforge.core.domain.runtime.OutputLinePrefix
import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.domain.runtime.OutputTone
import com.codeforge.core.domain.runtime.OutputPaneSettings
import com.codeforge.core.domain.runtime.pane
import androidx.compose.ui.text.AnnotatedString
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.LocalOutputViewSettings
import com.codeforge.core.ui.OUTPUT_COLOR_CHOICES
import com.codeforge.core.ui.SettingsDivider
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.core.ui.SettingsHint
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.core.ui.SettingsSectionLabel
import com.codeforge.core.ui.SettingsSwitchRow
import com.codeforge.core.ui.appendHighlighted
import com.codeforge.core.ui.logTagColor
import com.codeforge.core.ui.outputToneColor
import com.codeforge.core.ui.outputToneColors
import com.codeforge.core.ui.themeToneColor
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace

/** Route „Log-Ausgabe“ (Einstellungen → Build & Ausführen). */
@Composable
fun OutputLogRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: OutputLogViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OutputLogScreen(state = state, onBack = onBack, onEvent = viewModel::onEvent, modifier = modifier)
}

/** Zustandslose Seite „Log-Ausgabe“: Optionen je Reiter, Vorschau und eigene Farben. */
@Composable
fun OutputLogScreen(
    state: OutputLogState,
    onBack: () -> Unit,
    onEvent: (OutputLogEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    state.editingTone?.let { tone -> ToneColorDialog(tone, state.settings.toneColors[tone], onEvent) }
    // Vorschau und Farbfelder zeigen sofort den Stand dieser Seite.
    CompositionLocalProvider(LocalOutputViewSettings provides state.settings) {
        SettingsScaffold(title = stringRes(R.string.outputlog_title), onBack = onBack, modifier = modifier) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = CfSpace.Xl),
            ) {
                PaneSection(state, onEvent)
                ColorSection(state, onEvent)
            }
        }
    }
}

@Composable
private fun PaneSection(state: OutputLogState, onEvent: (OutputLogEvent) -> Unit) {
    val panes = OutputPane.entries
    SettingsSectionLabel(stringRes(R.string.outputlog_section_panes))
    CfSegmentedControl(
        options = panes.map { stringRes(it.labelRes) },
        selected = panes.indexOf(state.pane),
        onSelect = { onEvent(OutputLogEvent.SelectPane(panes[it])) },
        fillWidth = true,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    val pane = state.settings.pane(state.pane)
    SettingsGroup {
        OutputOptions.available(state.pane).forEachIndexed { index, option ->
            if (index > 0) SettingsDivider()
            SettingsSwitchRow(
                title = stringRes(option.titleRes),
                summary = stringRes(option.summaryRes),
                checked = OutputOptions.value(pane, option),
                enabled = !OutputOptions.needsColors(option) || pane.colors,
                onCheckedChange = { onEvent(OutputLogEvent.SetOption(option, it)) },
            )
        }
    }
    SettingsSectionLabel(stringRes(R.string.outputlog_preview))
    SettingsGroup { Preview(state.pane) }
}

// Beispielzeilen mit den aktuellen Einstellungen, so wie sie im Reiter erscheinen.
@Composable
private fun Preview(pane: OutputPane) {
    val view = LocalOutputViewSettings.current.pane(pane)
    val colors = outputToneColors(pane)
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxWidth().background(CfColors.canvas).padding(CfSpace.M)) {
        val text = CfColors.text
        sampleLines(pane).forEachIndexed { index, line ->
            val prefix = if (pane == OutputPane.LOGCAT) {
                OutputLinePrefix.formatLogcat(view, index, "01-01 23:40:0$index.123", 1)
            } else {
                OutputLinePrefix.format(view, index, now + index * SAMPLE_STEP_MS, 1)
            }
            Text(
                text = previewLine(pane, view, line, prefix, colors, text),
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                softWrap = view.wrapLines,
                maxLines = if (view.wrapLines) Int.MAX_VALUE else 1,
            )
        }
    }
}

// Eine Vorschauzeile: Vorsatz gedämpft, bei Logcat Tag (farbig je Einstellung) und pid-tid, dann der hervorgehobene Text.
private fun previewLine(
    pane: OutputPane,
    view: OutputPaneSettings,
    line: String,
    prefix: String,
    colors: Map<OutputTone, Color>,
    text: Color,
): AnnotatedString = buildAnnotatedString {
    val muted = colors.getValue(OutputTone.MUTED)
    if (prefix.isNotEmpty()) withStyle(SpanStyle(color = muted)) { append(prefix) }
    if (pane != OutputPane.LOGCAT) {
        appendHighlighted(OutputHighlighter.highlight(line, dimDetails = view.dimGradleDetails), colors)
        return@buildAnnotatedString
    }
    val tag = line.substringBefore(':')
    val tagColor = if (view.colors && view.coloredTags) logTagColor(tag) else text
    withStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold)) { append(tag) }
    if (view.showProcessIds) withStyle(SpanStyle(color = muted)) { append("  1234-1250") }
    append("  ")
    appendHighlighted(OutputHighlighter.highlight(line.substringAfter(": ")), colors)
}

@Composable
private fun ColorSection(state: OutputLogState, onEvent: (OutputLogEvent) -> Unit) {
    SettingsSectionLabel(stringRes(R.string.outputlog_section_colors)) {
        if (state.settings.toneColors.isNotEmpty()) {
            TextButton(onClick = { onEvent(OutputLogEvent.ResetColors) }) { Text(stringRes(R.string.outputlog_colors_reset)) }
        }
    }
    SettingsGroup {
        OutputOptions.TONES.forEachIndexed { index, tone ->
            if (index > 0) SettingsDivider()
            val custom = state.settings.toneColors[tone] != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onEvent(OutputLogEvent.EditTone(tone)) }
                    .padding(horizontal = CfSpace.L, vertical = CfSpace.M),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringRes(tone.labelRes), style = MaterialTheme.typography.titleSmall, color = outputToneColor(tone))
                    Text(
                        stringRes(if (custom) R.string.outputlog_color_custom else R.string.outputlog_color_theme),
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary,
                    )
                }
                Swatch(outputToneColor(tone), selected = false)
            }
        }
    }
    SettingsHint(stringRes(R.string.outputlog_colors_hint), modifier = Modifier.padding(horizontal = CfSpace.Xl, vertical = CfSpace.S))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToneColorDialog(tone: OutputTone, current: Long?, onEvent: (OutputLogEvent) -> Unit) {
    CfDialog(
        title = stringRes(tone.labelRes),
        confirmLabel = stringRes(R.string.outputlog_color_theme),
        onConfirm = { onEvent(OutputLogEvent.SetToneColor(tone, null)) },
        onDismiss = { onEvent(OutputLogEvent.EditTone(null)) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Swatch(themeToneColor(tone), selected = current == null)
                Text(stringRes(R.string.outputlog_color_theme), style = MaterialTheme.typography.bodyMedium)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                OUTPUT_COLOR_CHOICES.forEach { argb ->
                    Box(Modifier.clickable(role = Role.Button) { onEvent(OutputLogEvent.SetToneColor(tone, argb)) }) {
                        Swatch(Color(argb.toInt()), selected = current == argb)
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean) {
    Box(
        Modifier
            .size(SWATCH_DP.dp)
            .background(color, CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) CfColors.text else CfColors.border, CircleShape),
    )
}

private fun sampleLines(pane: OutputPane): List<String> = if (pane == OutputPane.LOGCAT) {
    listOf(
        "ActivityManager: Start proc 1234:com.example/u0a123",
        "MainActivity: onCreate() in 42ms",
        "OkHttp: --> GET https://example.com/api",
        "AndroidRuntime: FATAL EXCEPTION: main java.lang.IllegalStateException",
    )
} else {
    listOf(
        "> Task :app:compileDebugKotlin",
        "Stored cache entry for ClasspathEntrySnapshotTransform: /data/gradle/caches/kotlin-stdlib.jar",
        "w: MainActivity.kt:12:5 Variable 'x' is never used",
        "e: PlayerScreen.kt:40:9 Unresolved reference: foo",
        "BUILD SUCCESSFUL in 12s",
    )
}

private const val SWATCH_DP = 28
private const val SAMPLE_STEP_MS = 180L

private val OutputPane.labelRes: Int
    @StringRes get() = when (this) {
        OutputPane.BUILD -> R.string.outputlog_pane_build
        OutputPane.LOGCAT -> R.string.outputlog_pane_logcat
        OutputPane.PROBLEMS -> R.string.outputlog_pane_problems
        OutputPane.TESTS -> R.string.outputlog_pane_tests
    }

private val OutputOption.titleRes: Int
    @StringRes get() = when (this) {
        OutputOption.COLORS -> R.string.outputlog_opt_colors
        OutputOption.DIM_GRADLE -> R.string.outputlog_opt_dim
        OutputOption.COLORED_TAGS -> R.string.outputlog_opt_tags
        OutputOption.LINE_NUMBERS -> R.string.outputlog_opt_numbers
        OutputOption.DATE -> R.string.outputlog_opt_date
        OutputOption.TIME -> R.string.outputlog_opt_time
        OutputOption.PROCESS_IDS -> R.string.outputlog_opt_pids
        OutputOption.WRAP -> R.string.outputlog_opt_wrap
    }

private val OutputOption.summaryRes: Int
    @StringRes get() = when (this) {
        OutputOption.COLORS -> R.string.outputlog_opt_colors_sum
        OutputOption.DIM_GRADLE -> R.string.outputlog_opt_dim_sum
        OutputOption.COLORED_TAGS -> R.string.outputlog_opt_tags_sum
        OutputOption.LINE_NUMBERS -> R.string.outputlog_opt_numbers_sum
        OutputOption.DATE -> R.string.outputlog_opt_date_sum
        OutputOption.TIME -> R.string.outputlog_opt_time_sum
        OutputOption.PROCESS_IDS -> R.string.outputlog_opt_pids_sum
        OutputOption.WRAP -> R.string.outputlog_opt_wrap_sum
    }

private val OutputTone.labelRes: Int
    @StringRes get() = when (this) {
        OutputTone.ERROR -> R.string.outputlog_tone_error
        OutputTone.WARNING -> R.string.outputlog_tone_warning
        OutputTone.SUCCESS -> R.string.outputlog_tone_success
        OutputTone.TASK -> R.string.outputlog_tone_task
        OutputTone.HEADER -> R.string.outputlog_tone_header
        OutputTone.COMMAND -> R.string.outputlog_tone_command
        OutputTone.STEP -> R.string.outputlog_tone_step
        OutputTone.LINK -> R.string.outputlog_tone_link
        OutputTone.ACCENT -> R.string.outputlog_tone_accent
        OutputTone.MUTED -> R.string.outputlog_tone_muted
        OutputTone.NORMAL -> R.string.outputlog_tone_normal
    }
