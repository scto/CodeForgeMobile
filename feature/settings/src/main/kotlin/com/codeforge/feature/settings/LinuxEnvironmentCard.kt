/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace

/** Karte „Linux-Umgebung“: Termux oder Ubuntu (PRoot) wählen, Ubuntu nachträglich installieren. */
@Composable
internal fun LinuxEnvironmentCard(
    modifier: Modifier = Modifier,
    viewModel: LinuxEnvironmentViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.onEvent(LinuxEnvironmentUiEvent.Refresh) }
    LinuxEnvironmentContent(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

@Composable
private fun LinuxEnvironmentContent(
    state: LinuxEnvironmentUiState,
    onEvent: (LinuxEnvironmentUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    CfCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Text(stringRes(R.string.settings_linux_env), style = MaterialTheme.typography.titleSmall)
                CfBadge(stringRes(R.string.ob_beta), CfColors.blueprint)
            }
            Text(stringRes(R.string.settings_linux_env_text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            CfSegmentedControl(
                options = listOf(stringRes(R.string.settings_linux_env_termux), stringRes(R.string.settings_linux_env_ubuntu)),
                selected = if (state.active == LinuxDistro.UBUNTU) 1 else 0,
                onSelect = { i -> onEvent(LinuxEnvironmentUiEvent.Select(if (i == 1) LinuxDistro.UBUNTU else LinuxDistro.TERMUX)) },
                fillWidth = true,
            )
            StatusLine(state)
            InstallArea(state, onEvent)
            state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.error) }
        }
    }
}

// Fortschritt der Ubuntu-Installation bzw. Knopf zum Installieren.
@Composable
private fun InstallArea(state: LinuxEnvironmentUiState, onEvent: (LinuxEnvironmentUiEvent) -> Unit) {
    if (state.installing) {
        LinearProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = CfColors.brand)
        Text(state.message, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 2)
    } else if (!state.ubuntuInstalled) {
        CfPrimaryButton(stringRes(R.string.settings_linux_env_install_ubuntu), onClick = { onEvent(LinuxEnvironmentUiEvent.InstallUbuntu) })
    }
}

// Status der gewählten Umgebung: eingerichtet, oder was beim nächsten Terminal-Start passiert.
@Composable
private fun StatusLine(state: LinuxEnvironmentUiState) {
    val (text, color) = when {
        state.active == LinuxDistro.UBUNTU -> stringRes(R.string.settings_linux_env_ubuntu_active) to CfColors.success
        state.termuxInstalled -> stringRes(R.string.settings_linux_env_termux_active) to CfColors.success
        else -> stringRes(R.string.settings_linux_env_termux_pending) to CfColors.rating
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}
