// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

// ---------- Versionen ----------

/** Alle Komponenten mit empfohlener Version; jede lässt sich aufklappen und eine andere Version wählen. */
@Composable
internal fun VersionsStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val (required, optional) = state.components.partition { it.key.required }
    StepScaffold(
        icon = Icons.Filled.Tune,
        title = stringRes(R.string.ob_versions_title),
        subtitle = stringRes(R.string.ob_versions_text),
        modifier = modifier,
        bottom = {
            Row(Modifier.fillMaxWidth()) {
                ValueRowCompact(stringRes(R.string.ob_storage_download), formatMb(state.estimate.downloadMb.toLong()), Modifier.weight(1f))
                ValueRowCompact(stringRes(R.string.ob_storage_installed), formatMb(state.estimate.installedMb.toLong()), Modifier.weight(1f))
            }
            CfPrimaryButton(
                stringRes(R.string.ob_install_size, formatMb(state.estimate.downloadMb.toLong())),
                { onEvent(OnboardingUiEvent.InstallClicked) },
                Modifier.fillMaxWidth(),
                enabled = state.components.isNotEmpty(),
            )
            CfSecondaryButton(stringRes(R.string.ob_back), { onEvent(OnboardingUiEvent.BackClicked) }, Modifier.fillMaxWidth())
        },
    ) {
        catalogStatus(state, onEvent)
        if (required.isNotEmpty()) item(key = "req") { CfSectionHeader(stringRes(R.string.ob_versions_required)) }
        components(required, state.expanded, onEvent)
        if (optional.isNotEmpty()) item(key = "opt") { CfSectionHeader(stringRes(R.string.ob_versions_optional)) }
        components(optional, state.expanded, onEvent)
    }
}

private fun LazyListScope.components(list: List<SetupComponent>, expanded: ComponentKey?, onEvent: (OnboardingUiEvent) -> Unit) {
    list.forEach { c -> item(key = c.key.name) { ComponentCard(c, expanded == c.key, onEvent) } }
}

@Composable
private fun ComponentCard(c: SetupComponent, open: Boolean, onEvent: (OnboardingUiEvent) -> Unit) {
    val choosable = c.options.size > 1
    CfCard(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.M)) {
        ComponentHeader(c, open, choosable, onEvent)
        c.selected?.notes?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.padding(start = 48.dp))
        }
        AnimatedVisibility(open && choosable) { VersionOptions(c, onEvent) }
    }
}

@Composable
private fun ComponentHeader(c: SetupComponent, open: Boolean, choosable: Boolean, onEvent: (OnboardingUiEvent) -> Unit) {
    val selected = c.selected
    Row(
        Modifier.fillMaxWidth().clickable(enabled = choosable, role = Role.Button) { onEvent(OnboardingUiEvent.ComponentExpanded(c.key)) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = c.enabled,
            onCheckedChange = if (c.key.required) null else { _ -> onEvent(OnboardingUiEvent.ComponentToggled(c.key)) },
            enabled = !c.key.required,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringRes(c.key.title), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    versionLabel(selected),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = CfColors.textSecondary,
                )
                Spacer(Modifier.size(CfSpace.S))
                OptionBadge(selected, c.recommendedId, showRecommended = choosable)
            }
        }
        if (choosable) Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = CfColors.textSecondary)
    }
}

@Composable
private fun VersionOptions(c: SetupComponent, onEvent: (OnboardingUiEvent) -> Unit) {
    Column(Modifier.padding(top = CfSpace.S)) {
        Text(stringRes(R.string.ob_versions_all), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        c.options.forEach { option ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(ROW_RADIUS))
                    .clickable(role = Role.RadioButton) { onEvent(OnboardingUiEvent.VersionSelected(c.key, option.id)) }
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option.id == c.selectedId, onClick = null)
                Spacer(Modifier.size(CfSpace.S))
                OptionText(option, Modifier.weight(1f))
                OptionBadge(option, c.recommendedId, showRecommended = true)
            }
        }
    }
}

// Version, darunter Größe und (bei der gewählten) der Hinweis aus dem Werkzeugkatalog.
@Composable
private fun OptionText(option: ComponentOption, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 4.dp)) {
        Text(versionLabel(option), style = MaterialTheme.typography.bodyMedium)
        val meta = buildList {
            if (option.downloadMb > 0) add(formatMb(option.downloadMb.toLong()))
            if (option.legacy) add(stringRes(R.string.ob_version_legacy))
        }.joinToString(" · ")
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
    }
}

// „Installiert“ vor „Empfohlen“.
@Composable
private fun OptionBadge(option: ComponentOption?, recommendedId: String, showRecommended: Boolean) {
    when {
        option?.installed == true -> CfBadge(stringRes(R.string.ob_installed), CfColors.success)
        showRecommended && option != null && option.id == recommendedId -> CfBadge(stringRes(R.string.ob_recommended), CfColors.blueprint)
    }
}

@Composable
private fun versionLabel(option: ComponentOption?): String = when {
    option == null -> "–"
    option.version == SetupPlan.PACKAGE_VERSION ->
        stringRes(R.string.ob_version_package) + option.label.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    option.version == SetupPlan.PLUGIN_VERSION -> stringRes(R.string.ob_version_plugin)
    option.label.isNotBlank() && option.label != option.version -> "${option.version} · ${option.label}"
    else -> option.version
}

@Composable
private fun ValueRowCompact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

// ---------- Installation ----------

/** Warteschlange: aktueller Eintrag mit Fortschritt, Live-Konsole, Liste aller Komponenten. */
@Composable
internal fun InstallStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val current = state.current
    val done = state.queue.count { it.state != QueueState.PENDING && it.state != QueueState.RUNNING }
    val title = current?.let { stringRes(R.string.ob_install_title, stringRes(it.key.title)) } ?: stringRes(R.string.ob_install_preparing)
    StepScaffold(
        icon = Icons.Filled.Download,
        title = title,
        subtitle = stringRes(R.string.ob_install_text, done, state.queue.size),
        modifier = modifier,
        bottom = {
            CfSecondaryButton(stringRes(R.string.ob_install_cancel), { onEvent(OnboardingUiEvent.CancelInstall) }, Modifier.fillMaxWidth())
        },
    ) {
        item(key = "overall") {
            Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Text(
                    stringRes(if (state.showLog) R.string.ob_install_hide_console else R.string.ob_install_show_console),
                    style = MaterialTheme.typography.labelLarge,
                    color = CfColors.brand,
                    modifier = Modifier.clickable(role = Role.Button) { onEvent(OnboardingUiEvent.ToggleLog) }.padding(vertical = CfSpace.Xs),
                )
                LinearProgressIndicator(progress = { state.overallPercent / FULL }, modifier = Modifier.fillMaxWidth())
                Text("${state.overallPercent} %", style = MaterialTheme.typography.labelSmall, color = CfColors.blueprint)
                current?.let { CurrentItem(it) }
            }
        }
        if (state.showLog) item(key = "log") { Console(state.log) }
        item(key = "queue-head") { CfSectionHeader(stringRes(R.string.ob_install_queue)) }
        state.queue.forEach { q -> item(key = "q-" + q.id) { QueueRow(q) } }
    }
}

// Aktueller Eintrag: eigener Fortschritt, beim Download Größe, Geschwindigkeit und Restzeit.
@Composable
private fun CurrentItem(item: QueueItem) {
    CfCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringRes(item.key.title) + if (SetupPlan.showsVersion(item.version)) " ${item.version}" else "",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text("${item.percent} %", style = MaterialTheme.typography.labelMedium, color = CfColors.brand)
        }
        Spacer(Modifier.size(CfSpace.S))
        LinearProgressIndicator(progress = { item.percent / FULL }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.size(CfSpace.S))
        item.download?.let { DownloadLine(it) }
        if (item.message.isNotBlank() && item.download == null) {
            Text(item.message, style = monoSmall(), color = CfColors.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Download-Stand: Größe, Geschwindigkeit, Restzeit. */
@Composable
internal fun DownloadLine(d: com.codeforge.core.domain.model.DownloadStats) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        Text(DownloadFormat.progress(d), style = monoSmall(), color = CfColors.text, modifier = Modifier.weight(1f))
        if (d.bytesPerSecond > 0) {
            Text("${DownloadFormat.bytes(d.bytesPerSecond)}/s", style = monoSmall(), color = CfColors.blueprint)
        }
        if (d.etaSeconds >= 0 && d.bytesPerSecond > 0) {
            Text(stringRes(R.string.ob_install_remaining, DownloadFormat.eta(d.etaSeconds)), style = monoSmall(), color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun QueueRow(item: QueueItem) {
    val active = item.state == QueueState.RUNNING
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(ROW_RADIUS))
            .background(if (active) CfColors.elevated else androidx.compose.ui.graphics.Color.Transparent)
            .padding(horizontal = CfSpace.S, vertical = CfSpace.S),
        verticalAlignment = Alignment.Top,
    ) {
        QueueStateIcon(item.state, Modifier.padding(top = 2.dp))
        Spacer(Modifier.size(CfSpace.M))
        QueueRowText(item, Modifier.weight(1f))
    }
}

@Composable
private fun QueueRowText(item: QueueItem, modifier: Modifier = Modifier) {
    val version = if (SetupPlan.showsVersion(item.version)) " ${item.version}" else ""
    val skipped = stringRes(R.string.ob_install_skipped)
    val note = when (item.state) {
        QueueState.RUNNING -> item.download?.let { listOf(DownloadFormat.progress(it), DownloadFormat.short(it)).filter(String::isNotBlank).joinToString(" · ") }
            ?: item.message
        QueueState.FAILED -> item.message
        QueueState.SKIPPED -> skipped
        else -> ""
    }
    Column(modifier) {
        Text(
            stringRes(item.key.title) + version,
            style = MaterialTheme.typography.bodyMedium,
            color = if (item.state == QueueState.PENDING) CfColors.textSecondary else CfColors.text,
        )
        if (note.isNotBlank()) {
            Text(
                note,
                style = monoSmall(),
                color = if (item.state == QueueState.FAILED) CfColors.error else CfColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Console(lines: List<String>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(ROW_RADIUS)).background(CfColors.canvas).padding(CfSpace.S),
    ) {
        lines.takeLast(CONSOLE_LINES).forEach { line ->
            Text(line, style = monoSmall(), color = if (line.startsWith("!")) CfColors.error else CfColors.textSecondary)
        }
    }
}

// ---------- Fertig ----------

/** Ergebnis der Einrichtung. */
@Composable
internal fun DoneStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val failed = state.queue.count { it.state == QueueState.FAILED }
    StepScaffold(
        icon = if (failed == 0) Icons.Filled.CheckCircle else Icons.Filled.Warning,
        title = stringRes(if (failed == 0) R.string.ob_done_title else R.string.ob_done_partial),
        subtitle = stringRes(if (failed == 0) R.string.ob_done_text else R.string.ob_done_partial_text, failed),
        modifier = modifier,
        bottom = {
            CfPrimaryButton(stringRes(R.string.ob_start_building), { onEvent(OnboardingUiEvent.FinishClicked) }, Modifier.fillMaxWidth())
            if (failed > 0) {
                CfSecondaryButton(stringRes(R.string.ob_retry_failed), { onEvent(OnboardingUiEvent.RetryFailed) }, Modifier.fillMaxWidth())
            }
            TextButton(onClick = { onEvent(OnboardingUiEvent.ToggleLog) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringRes(if (state.showLog) R.string.ob_install_hide_console else R.string.ob_install_show_console))
            }
        },
    ) {
        item(key = "terminal") {
            CfCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Terminal, null, Modifier.size(18.dp), tint = CfColors.brand)
                    Spacer(Modifier.size(CfSpace.S))
                    Text(stringRes(R.string.ob_done_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
            }
        }
        state.queue.forEach { q -> item(key = "d-" + q.id) { QueueRow(q) } }
        if (state.showLog) item(key = "log") { Console(state.log) }
    }
}

@Composable
private fun monoSmall() = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)

private const val FULL = 100f
private const val CONSOLE_LINES = 120
private val ROW_RADIUS = 8.dp
