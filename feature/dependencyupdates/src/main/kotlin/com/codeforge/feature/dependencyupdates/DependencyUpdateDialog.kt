/**
 * Modul: :feature:dependencyupdates
 * @author Thomas Schmid
 */
package com.codeforge.feature.dependencyupdates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.dependency_updater_api.DependencyUpdate
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/**
 * Wird im Projekt-Workspace (:app) eingebunden. Startet beim ersten Komposition je Projekt die
 * Hintergrundprüfung und zeigt für jedes fällige Update nacheinander den Dialog.
 */
@Composable
fun DependencyUpdatesHost(
    rootPath: String,
    modifier: Modifier = Modifier,
    viewModel: DependencyUpdatesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(rootPath) { viewModel.start(rootPath) }

    state.current?.let { update ->
        DependencyUpdateDialog(
            modifier = modifier,
            update = update,
            remaining = state.remaining,
            isApplying = state.isApplying,
            errorMessage = state.errorMessage,
            onEvent = viewModel::onEvent
        )
    }
}

/** Dialog zur Suche und Anwendung von Abhängigkeits-Updates (UI3: Panel, Versionen Mono, kompakte Buttons). */
@Composable
fun DependencyUpdateDialog(
    modifier: Modifier = Modifier,
    update: DependencyUpdate,
    remaining: Int,
    isApplying: Boolean,
    errorMessage: String?,
    onEvent: (DependencyUpdatesEvent) -> Unit
) {
    Dialog(
        // Zurück/Außen-Tippen = „Ask later“ (nicht destruktiv)
        onDismissRequest = { if (!isApplying) onEvent(DependencyUpdatesEvent.AskLater) },
        properties = DialogProperties(
            dismissOnBackPress = !isApplying,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = modifier.fillMaxWidth().padding(horizontal = CfSpace.Xl),
            shape = RoundedCornerShape(CfRadius.Card),
            color = CfColors.panel,
            border = BorderStroke(CfSize.Hairline, CfColors.border),
        ) {
            Column(modifier = Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Text(stringRes(R.string.dependencyupdates_dependency_update_verfuegbar), style = MaterialTheme.typography.titleMedium)
                UpdateDetails(update, remaining, errorMessage)
                if (isApplying) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = CfColors.brand)
                UpdateActions(remaining, isApplying, onEvent)
            }
        }
    }
}

@Composable
private fun UpdateDetails(update: DependencyUpdate, remaining: Int, errorMessage: String?) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(CfColors.canvas, RoundedCornerShape(CfRadius.Control))
            .border(CfSize.Hairline, CfColors.border, RoundedCornerShape(CfRadius.Control))
            .padding(CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(CfSpace.Xs),
    ) {
        Text(update.displayName, style = MaterialTheme.typography.titleSmall)
        if (update.coordinates.size > 1) {
            Text(
                update.coordinates.take(MAX_LISTED_COORDINATES).joinToString("\n") { it.key } +
                    if (update.coordinates.size > MAX_LISTED_COORDINATES) "\n…" else "",
                fontFamily = FontFamily.Monospace,
                fontSize = MONO_SP.sp,
                color = CfColors.textSecondary
            )
        }
        VersionRow(label = Res.string(R.string.common_aktuell), value = update.currentVersion)
        VersionRow(label = Res.string(R.string.common_update), value = update.newVersion, emphasized = true)
    }
    val fileCount = update.locations.map { it.filePath }.distinct().size
    if (update.locations.size > 1) {
        Text(
            stringRes(R.string.dependencyupdates_fundstellen_in_dateien, update.locations.size, fileCount),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
        )
    }
    if (remaining > 0) {
        CfBadge(stringRes(R.string.dependencyupdates_weitere_updates, remaining), CfColors.blueprint)
    }
    if (errorMessage != null) {
        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = CfColors.error)
    }
}

@Composable
private fun UpdateActions(remaining: Int, isApplying: Boolean, onEvent: (DependencyUpdatesEvent) -> Unit) {
    CfPrimaryButton(
        stringRes(R.string.common_update),
        { onEvent(DependencyUpdatesEvent.Update) },
        Modifier.fillMaxWidth(),
        enabled = !isApplying,
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfSecondaryButton(stringRes(R.string.dependencyupdates_dismiss), { onEvent(DependencyUpdatesEvent.Dismiss) }, Modifier.weight(1f), !isApplying)
        CfSecondaryButton(stringRes(R.string.dependencyupdates_ask_later), { onEvent(DependencyUpdatesEvent.AskLater) }, Modifier.weight(1f), !isApplying)
    }
    if (remaining > 0) BulkActions(remaining, isApplying, onEvent)
}

// Sammelaktionen für alle offenen Updates. „Alle ignorieren“ ist dauerhaft und fragt daher einmal nach.
@Composable
private fun BulkActions(remaining: Int, isApplying: Boolean, onEvent: (DependencyUpdatesEvent) -> Unit) {
    run {
        var confirmDismissAll by rememberSaveable { mutableStateOf(false) }
        HorizontalDivider(color = CfColors.border)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            TextButton(
                modifier = Modifier.weight(1f),
                enabled = !isApplying,
                onClick = { if (confirmDismissAll) onEvent(DependencyUpdatesEvent.DismissAll) else confirmDismissAll = true }
            ) {
                Text(
                    stringRes(
                        if (confirmDismissAll) R.string.dependencyupdates_dismiss_all_confirm else R.string.dependencyupdates_dismiss_all,
                        remaining + 1
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (confirmDismissAll) CfColors.error else CfColors.textSecondary,
                    maxLines = 2
                )
            }
            TextButton(
                modifier = Modifier.weight(1f),
                enabled = !isApplying,
                onClick = { onEvent(DependencyUpdatesEvent.AskLaterAll) }
            ) {
                Text(
                    stringRes(R.string.dependencyupdates_ask_later_all, remaining + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = CfColors.textSecondary,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun VersionRow(label: String, value: String, emphasized: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        Text(
            value,
            fontFamily = FontFamily.Monospace,
            fontSize = MONO_SP.sp,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            color = if (emphasized) CfColors.brand else CfColors.text
        )
    }
}

private const val MAX_LISTED_COORDINATES = 4
private const val MONO_SP = 12
