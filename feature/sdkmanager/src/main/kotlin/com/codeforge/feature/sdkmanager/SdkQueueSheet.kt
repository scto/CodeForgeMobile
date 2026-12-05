/**
 * Modul: :feature:sdkmanager
 * @author Thomas Schmid
 */
package com.codeforge.feature.sdkmanager

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.ToolType
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/**
 * Installationskette: vorgemerkte Schritte (Entfernen vor Installieren), Android-Version wechseln (Plattform,
 * Build-Tools, Platform-Tools in einem Zug), Rückgängig, Zurücksetzen und „Los geht's“.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SdkQueueSheet(uiState: SdkManagerState, onEvent: (SdkManagerEvent) -> Unit) {
    val queue = uiState.queue
    ModalBottomSheet(
        onDismissRequest = { onEvent(SdkManagerEvent.QueueSheet(open = false)) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CfColors.panel,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Header(queue, onEvent)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                ApiSwitch(uiState, onEvent)
                CfSectionHeader(stringRes(R.string.sdkmanager_queue_steps), count = queue.steps.size)
                if (queue.steps.isEmpty()) {
                    Text(
                        stringRes(R.string.sdkmanager_queue_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary,
                        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
                    )
                } else {
                    Text(
                        stringRes(R.string.sdkmanager_queue_order_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = CfColors.textSecondary,
                        modifier = Modifier.padding(horizontal = CfSpace.L),
                    )
                    SdkQueuePlanner.executionOrder(queue.steps).plus(queue.steps.filter { it.status == SdkStepStatus.DONE })
                        .forEach { StepRow(it, queue.running, onEvent) }
                }
            }
            Footer(queue, onEvent)
        }
    }
}

@Composable
private fun Header(queue: SdkQueueState, onEvent: (SdkManagerEvent) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.Xs),
    ) {
        Text(stringRes(R.string.sdkmanager_queue_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (queue.running) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
        CfIconButton(Icons.Filled.Close, stringRes(R.string.common_schliessen), { onEvent(SdkManagerEvent.QueueSheet(open = false)) })
    }
    HorizontalDivider(color = CfColors.border)
}

// Android-Version wechseln: je verfügbare API ein Chip; erzeugt die Kette neu.
@Composable
private fun ApiSwitch(uiState: SdkManagerState, onEvent: (SdkManagerEvent) -> Unit) {
    val levels = SdkQueuePlanner.apiLevels(uiState.itemsOf(ToolType.PLATFORM))
    if (levels.isEmpty()) return
    val installed = uiState.itemsOf(ToolType.PLATFORM).filter { it.isInstalled }.mapNotNull { SdkQueuePlanner.major(it.version) }.toSet()
    CfSectionHeader(stringRes(R.string.sdkmanager_queue_switch_api))
    Text(
        stringRes(R.string.sdkmanager_queue_switch_hint),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L),
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = CfSpace.L, vertical = CfSpace.S),
    ) {
        items(levels) { api ->
            CfChip(
                label = stringRes(R.string.sdkmanager_queue_api, api),
                selected = api in installed,
                onClick = { if (!uiState.queue.running) onEvent(SdkManagerEvent.QueueSwitchApi(api)) },
            )
        }
    }
}

@Composable
private fun StepRow(step: SdkQueueStep, running: Boolean, onEvent: (SdkManagerEvent) -> Unit) {
    val install = step.action == SdkStepAction.INSTALL
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
        modifier = Modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.Xs, top = CfSpace.Xs, bottom = CfSpace.Xs),
    ) {
        CfIconTile(
            if (install) Icons.Filled.Add else Icons.Filled.Remove,
            tint = if (install) CfColors.success else CfColors.error,
        )
        Column(Modifier.weight(1f)) {
            Text(
                "${stringRes(tabOf(step.type).labelRes)} ${step.version}",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                step.message ?: stringRes(if (install) R.string.sdkmanager_install else R.string.sdkmanager_uninstall),
                style = MaterialTheme.typography.labelSmall,
                color = if (step.status == SdkStepStatus.FAILED) CfColors.error else CfColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StepStatus(step, running, onEvent)
    }
}

@Composable
private fun StepStatus(step: SdkQueueStep, running: Boolean, onEvent: (SdkManagerEvent) -> Unit) {
    when (step.status) {
        SdkStepStatus.RUNNING -> {
            step.percent?.takeIf { it > 0 }?.let { CfBadge("$it %", CfColors.brand) }
            CircularProgressIndicator(Modifier.padding(end = CfSpace.M).size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
        }
        SdkStepStatus.DONE -> {
            Icon(Icons.Filled.CheckCircle, null, tint = CfColors.success, modifier = Modifier.padding(end = CfSpace.M).size(20.dp))
        }
        SdkStepStatus.FAILED, SdkStepStatus.PENDING -> {
            if (step.status == SdkStepStatus.FAILED) Icon(Icons.Filled.Error, null, tint = CfColors.error, modifier = Modifier.size(20.dp))
            CfIconButton(
                Icons.Filled.Close,
                stringRes(R.string.sdkmanager_queue_remove),
                { onEvent(SdkManagerEvent.QueueRemove(step.id)) },
                enabled = !running,
            )
        }
    }
}

@Composable
private fun Footer(queue: SdkQueueState, onEvent: (SdkManagerEvent) -> Unit) {
    HorizontalDivider(color = CfColors.border)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.M),
    ) {
        val editable = !queue.running
        CfSecondaryButton(stringRes(R.string.sdkmanager_queue_undo), { onEvent(SdkManagerEvent.QueueUndo) }, enabled = editable && queue.open.isNotEmpty())
        CfSecondaryButton(stringRes(R.string.sdkmanager_queue_reset), { onEvent(SdkManagerEvent.QueueReset) }, enabled = editable && queue.steps.isNotEmpty())
        Spacer(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.sdkmanager_queue_run), { onEvent(SdkManagerEvent.QueueRun) }, enabled = editable && queue.open.isNotEmpty())
    }
}
