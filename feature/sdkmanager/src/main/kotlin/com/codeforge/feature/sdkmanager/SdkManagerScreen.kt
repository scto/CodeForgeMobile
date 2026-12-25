/**
 * Modul: :feature:sdkmanager
 * @author Thomas Schmid
 */
package com.codeforge.feature.sdkmanager

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.model.ToolType
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import kotlinx.coroutines.flow.collectLatest

/** Route des SDK-Managers. */
@Composable
fun SdkManagerRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: SdkManagerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is SdkManagerEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    SdkManagerScreen(
        modifier = modifier,
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onEvent = viewModel::onEvent
    )
}

/** Reiter des SDK-Managers. */
internal data class CategoryTab(@StringRes val labelRes: Int, val toolType: ToolType, val icon: ImageVector)

internal val TABS = listOf(
    CategoryTab(R.string.sdkmanager_category_build_tools, ToolType.BUILD_TOOLS, Icons.Filled.Build),
    CategoryTab(R.string.sdkmanager_category_platforms, ToolType.PLATFORM, Icons.Filled.Layers),
    CategoryTab(R.string.sdkmanager_category_platform_tools, ToolType.PLATFORM_TOOLS, Icons.Filled.Usb),
    CategoryTab(R.string.sdkmanager_category_cmdline_tools, ToolType.CMDLINE_TOOLS, Icons.Filled.Terminal),
    CategoryTab(R.string.sdkmanager_category_jdk, ToolType.JDK, Icons.Filled.Coffee),
    CategoryTab(R.string.sdkmanager_category_ndk, ToolType.NDK, Icons.Filled.DataObject),
    CategoryTab(R.string.sdkmanager_category_cmake, ToolType.CMAKE, Icons.Filled.Construction),
)

/** Reiter zu [type]. */
internal fun tabOf(type: ToolType): CategoryTab = TABS.first { it.toolType == type }

@Composable
private fun SdkManagerScreen(
    modifier: Modifier = Modifier,
    uiState: SdkManagerState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit = {},
    onEvent: (SdkManagerEvent) -> Unit
) {
    val tab = tabOf(uiState.selectedCategory)
    val selected = uiState.selectedItem

    uiState.pendingUninstallId?.let { id ->
        CfDialog(
            title = stringRes(R.string.sdkmanager_uninstall_title),
            confirmLabel = stringRes(R.string.sdkmanager_uninstall),
            onConfirm = { onEvent(SdkManagerEvent.UninstallConfirmed) },
            onDismiss = { onEvent(SdkManagerEvent.UninstallDismissed) },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.sdkmanager_uninstall_confirm, id), style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (uiState.queueSheetOpen) SdkQueueSheet(uiState, onEvent)

    SettingsScaffold(
        title = stringRes(R.string.sdkmanager_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            CfIconButton(Icons.AutoMirrored.Filled.PlaylistPlay, stringRes(R.string.sdkmanager_queue_title), {
                onEvent(SdkManagerEvent.QueueSheet(open = true))
            }, active = uiState.queue.open.isNotEmpty())
            CfIconButton(Icons.Filled.Refresh, stringRes(R.string.common_aktualisieren), { onEvent(SdkManagerEvent.RefreshRemoteList) })
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(CfColors.panel).navigationBarsPadding()) {
                if (selected != null) {
                    SelectionBar(stringRes(tab.labelRes), selected, uiState, onEvent)
                }
                if (uiState.queue.steps.isNotEmpty()) QueueBar(uiState.queue, onEvent)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            CfTabs(
                tabs = TABS.map { t -> CfTab(stringRes(t.labelRes), uiState.queue.countOf(t.toolType).takeIf { it > 0 }) },
                selected = TABS.indexOf(tab),
                onSelect = { onEvent(SdkManagerEvent.CategorySelected(TABS[it].toolType)) },
            )
            if (uiState.isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CfColors.brand)
            VersionList(tab, uiState, onEvent)
        }
    }
}

@Composable
private fun VersionList(tab: CategoryTab, uiState: SdkManagerState, onEvent: (SdkManagerEvent) -> Unit) {
    val items = uiState.itemsOf(tab.toolType)
    when {
        uiState.isLoading && items.isEmpty() ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CfColors.brand) }

        items.isEmpty() ->
            Text(
                stringRes(R.string.sdkmanager_keine_versionen_verfuegbar),
                style = MaterialTheme.typography.bodyMedium,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(CfSpace.L)
            )

        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(CfSpace.M),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                VersionRow(
                    tab = tab,
                    item = item,
                    release = uiState.tools.release(item.id),
                    selected = item.id == uiState.selectedId,
                    progress = uiState.activeDownloads[item.id] ?: uiState.queue.stepFor(item.id)?.runningPercent(),
                    step = uiState.queue.stepFor(item.id),
                    shape = groupShape(index, items.size),
                    onClick = { onEvent(SdkManagerEvent.ItemSelected(item.id)) }
                )
                if (index < items.lastIndex) HorizontalDivider(color = CfColors.border)
            }
        }
    }
}

// Laufender Schritt: Prozent (0 = unbestimmt), sonst keine Anzeige.
private fun SdkQueueStep.runningPercent(): Int? = if (status == SdkStepStatus.RUNNING) percent ?: 0 else null

/** Ecken einer Gruppenzeile: außen 12 dp, innen eckig (zusammenhängender Block). */
private fun groupShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 12.dp
    val top = if (index == 0) outer else 0.dp
    val bottom = if (index == count - 1) outer else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun VersionRow(
    tab: CategoryTab,
    item: ToolItem,
    selected: Boolean,
    progress: Int?,
    step: SdkQueueStep?,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    release: com.codeforge.core.domain.model.ToolRelease? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(if (selected) CfColors.hover else CfColors.panel, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            SelectionAccent(selected)
            RowContent(tab, item, step, Modifier.weight(1f), release)
        }
        // Hinweis aus dem Werkzeugkatalog beim gewählten Eintrag.
        release?.notes?.takeIf { selected && it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.padding(start = 56.dp, end = CfSpace.M, bottom = 8.dp))
        }
        progress?.let { RowProgress(it) }
    }
}

// Auswahl-Akzent links (3 dp).
@Composable
private fun SelectionAccent(selected: Boolean) {
    Box(
        Modifier
            .width(3.dp)
            .height(ACCENT_HEIGHT.dp)
            .background(if (selected) CfColors.brand else CfColors.panel.copy(alpha = 0f), RoundedCornerShape(2.dp))
    )
}

@Composable
private fun RowContent(
    tab: CategoryTab,
    item: ToolItem,
    step: SdkQueueStep?,
    modifier: Modifier = Modifier,
    release: com.codeforge.core.domain.model.ToolRelease? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
        modifier = modifier.padding(horizontal = CfSpace.M, vertical = 10.dp),
    ) {
        CfIconTile(tab.icon, tint = if (item.isInstalled) CfColors.success else CfColors.brand)
        Column(Modifier.weight(1f)) {
            Text(stringRes(tab.labelRes), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                versionLine(item, release),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        step?.let { StepBadge(it) }
        if (release?.recommended == true && !item.isInstalled) CfBadge(stringRes(R.string.ob_recommended), CfColors.blueprint)
        if (item.isInstalled) CfBadge(stringRes(R.string.sdkmanager_installiert), CfColors.success)
    }
}

// „Version 37.0 · API 37.0 · 64 MB“ – Bezeichnung und Download-Größe aus dem Werkzeugkatalog.
@Composable
private fun versionLine(item: ToolItem, release: com.codeforge.core.domain.model.ToolRelease?): String = buildList {
    add(stringRes(R.string.sdkmanager_version, item.version))
    release?.label?.takeIf { it.isNotBlank() && it != item.version }?.let(::add)
    release?.downloadBytes?.takeIf { it > 0 }?.let { add("${it / BYTES_PER_MB} MB") }
}.joinToString(" · ")

private const val BYTES_PER_MB = 1_048_576L

// Fortschritt: Prozent, 0 = unbestimmt.
@Composable
private fun RowProgress(progress: Int) {
    if (progress > 0) {
        LinearProgressIndicator(progress = { progress / PERCENT }, modifier = Modifier.fillMaxWidth(), color = CfColors.brand)
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CfColors.brand)
    }
}

/** Badge eines vorgemerkten Schritts („＋ vorgemerkt“, „− vorgemerkt“, erledigt, Fehler). */
@Composable
internal fun StepBadge(step: SdkQueueStep) {
    val (text, color) = when (step.status) {
        SdkStepStatus.DONE -> stringRes(R.string.sdkmanager_queue_done) to CfColors.success
        SdkStepStatus.FAILED -> stringRes(R.string.sdkmanager_queue_error) to CfColors.error
        else -> if (step.action == SdkStepAction.INSTALL) {
            stringRes(R.string.sdkmanager_queue_badge_install) to CfColors.brand
        } else {
            stringRes(R.string.sdkmanager_queue_badge_uninstall) to CfColors.error
        }
    }
    CfBadge(text, color)
}

@Composable
private fun SelectionBar(title: String, item: ToolItem, uiState: SdkManagerState, onEvent: (SdkManagerEvent) -> Unit) {
    val busy = item.id in uiState.activeDownloads || uiState.queue.running
    val action = if (item.isInstalled) SdkStepAction.UNINSTALL else SdkStepAction.INSTALL
    val queued = uiState.queue.stepFor(item.id)?.takeIf { it.status != SdkStepStatus.DONE }
    val queueLabel = when {
        queued?.action == action -> R.string.sdkmanager_queue_unmark
        action == SdkStepAction.INSTALL -> R.string.sdkmanager_queue_mark_install
        else -> R.string.sdkmanager_queue_mark_uninstall
    }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = CfColors.border)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("v${item.version}", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1)
            }
            if (item.isInstalled) {
                CfSecondaryButton(stringRes(R.string.sdkmanager_uninstall), { onEvent(SdkManagerEvent.UninstallRequested) }, enabled = !busy)
            }
            CfPrimaryButton(
                stringRes(if (item.isInstalled) R.string.sdkmanager_reinstall else R.string.sdkmanager_install),
                { onEvent(SdkManagerEvent.InstallSelected) },
                enabled = !busy,
            )
        }
        CfSecondaryButton(
            stringRes(queueLabel),
            { onEvent(SdkManagerEvent.QueueToggle(action)) },
            modifier = Modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.L, bottom = CfSpace.S),
            enabled = !uiState.queue.running,
        )
    }
}

@Composable
private fun QueueBar(queue: SdkQueueState, onEvent: (SdkManagerEvent) -> Unit) {
    val total = queue.steps.size
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = CfColors.border)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S)
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringRes(R.string.sdkmanager_queue_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (queue.running) {
                        stringRes(R.string.sdkmanager_queue_running, queue.done + 1, total)
                    } else {
                        stringRes(R.string.sdkmanager_queue_summary, queue.open.size, queue.done)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                )
            }
            CfSecondaryButton(stringRes(R.string.sdkmanager_queue_show), { onEvent(SdkManagerEvent.QueueSheet(open = true)) })
            CfPrimaryButton(stringRes(R.string.sdkmanager_queue_run), { onEvent(SdkManagerEvent.QueueRun) }, enabled = !queue.running && queue.open.isNotEmpty())
        }
        if (queue.running) {
            LinearProgressIndicator(
                progress = { (queue.done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = CfColors.brand,
            )
        }
    }
}

private const val PERCENT = 100f
private const val ACCENT_HEIGHT = 36
