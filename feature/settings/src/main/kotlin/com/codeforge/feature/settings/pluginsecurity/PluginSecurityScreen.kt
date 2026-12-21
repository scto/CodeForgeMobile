// Modul: :feature:settings
package com.codeforge.feature.settings.pluginsecurity

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.security.VirusTotalMode
import com.codeforge.core.domain.security.VirusTotalResult
import com.codeforge.core.domain.security.reportUrl
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfRadioOption
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

/** Route „Plugin-Sicherheit“ (VirusTotal). */
@Composable
fun PluginSecurityRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: PluginSecurityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    PluginSecurityScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier, onBack = onBack)
}

/**
 * Prüfung von Plugin-Downloads mit VirusTotal: Modus (aus, warnen, sperren), eigener API-Schlüssel, Umgang mit
 * unbekannten Dateien und eine manuelle Prüfung beliebiger Dateien. Gesendet wird nur die SHA-256.
 */
@Composable
internal fun PluginSecurityScreen(
    state: PluginSecurityUiState,
    onEvent: (PluginSecurityEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onEvent(PluginSecurityEvent.CheckFile(uri.toString()))
    }
    SettingsScaffold(title = stringRes(R.string.virustotal_title), onBack = onBack, modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CfSpace.L)
                .padding(bottom = CfSpace.Xl),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M),
        ) {
            CfIconTile(Icons.Filled.Security, size = TILE.dp, tint = CfColors.brand, modifier = Modifier.padding(top = CfSpace.S))
            Text(stringRes(R.string.virustotal_header), style = MaterialTheme.typography.titleLarge, color = CfColors.text)
            Text(stringRes(R.string.virustotal_text), style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
            ModeOptions(state.mode) { onEvent(PluginSecurityEvent.ModeChanged(it)) }
            HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
            KeyField(state, onEvent)
            KeyActions(state, onEvent)
            CfSwitchRow(
                title = stringRes(R.string.virustotal_block_unknown),
                subtitle = stringRes(R.string.virustotal_block_unknown_desc),
                checked = state.blockUnknown,
                onCheckedChange = { onEvent(PluginSecurityEvent.BlockUnknownChanged(it)) },
                enabled = state.mode != VirusTotalMode.OFF,
            )
            HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
            Text(stringRes(R.string.virustotal_check_file_title), style = MaterialTheme.typography.titleSmall, color = CfColors.text)
            Text(stringRes(R.string.virustotal_check_file_desc), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            CfSecondaryButton(
                text = stringRes(R.string.virustotal_check_file),
                onClick = { picker.launch(arrayOf("*/*")) },
                enabled = state.hasKey && state.fileCheck !is VtCheck.Running,
            )
            CheckView(state.fileCheck, forFile = true)
            Text(stringRes(R.string.virustotal_privacy), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun ModeOptions(mode: VirusTotalMode, onSelect: (VirusTotalMode) -> Unit) {
    VirusTotalMode.entries.forEach { m ->
        CfRadioOption(
            title = stringRes(
                when (m) {
                    VirusTotalMode.OFF -> R.string.virustotal_mode_off
                    VirusTotalMode.WARN -> R.string.virustotal_mode_warn
                    VirusTotalMode.BLOCK -> R.string.virustotal_mode_block
                }
            ),
            description = stringRes(
                when (m) {
                    VirusTotalMode.OFF -> R.string.virustotal_mode_off_desc
                    VirusTotalMode.WARN -> R.string.virustotal_mode_warn_desc
                    VirusTotalMode.BLOCK -> R.string.virustotal_mode_block_desc
                }
            ),
            selected = m == mode,
            onClick = { onSelect(m) },
            badge = if (m == VirusTotalMode.WARN) stringRes(R.string.virustotal_recommended) else null,
        )
    }
}

@Composable
private fun KeyField(state: PluginSecurityUiState, onEvent: (PluginSecurityEvent) -> Unit) {
    OutlinedTextField(
        value = state.apiKey,
        onValueChange = { onEvent(PluginSecurityEvent.ApiKeyChanged(it)) },
        label = { Text(stringRes(R.string.virustotal_api_key)) },
        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = if (state.hasKey) CfColors.brand else CfColors.textSecondary) },
        trailingIcon = {
            IconButton(onClick = { onEvent(PluginSecurityEvent.ToggleKeyVisible) }) {
                Icon(
                    if (state.keyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringRes(R.string.aiset_toggle_key),
                )
            }
        },
        supportingText = if (state.mode != VirusTotalMode.OFF && !state.hasKey) {
            { Text(stringRes(R.string.virustotal_key_required), color = CfColors.error) }
        } else {
            null
        },
        visualTransformation = if (state.keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        shape = MaterialTheme.shapes.small,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyActions(state: PluginSecurityUiState, onEvent: (PluginSecurityEvent) -> Unit) {
    val uri = LocalUriHandler.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        CfSecondaryButton(
            text = stringRes(R.string.virustotal_test_key),
            onClick = { onEvent(PluginSecurityEvent.TestKey) },
            enabled = state.hasKey && state.keyTest !is VtCheck.Running,
        )
        TextButton(onClick = { runCatching { uri.openUri(KEY_PAGE) } }) {
            Text(stringRes(R.string.virustotal_get_key), color = CfColors.brand)
        }
    }
    CheckView(state.keyTest, forFile = false)
}

@Composable
private fun CheckView(check: VtCheck, forFile: Boolean) {
    when (check) {
        VtCheck.Idle -> Unit
        VtCheck.Running -> CircularProgressIndicator(modifier = Modifier.size(BUSY.dp), strokeWidth = 2.dp)
        is VtCheck.Done -> ResultRow(check, forFile)
    }
}

@Composable
private fun ResultRow(check: VtCheck.Done, forFile: Boolean) {
    val result = check.result
    val (icon, tint, text) = describe(result, forFile)
    val uri = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(ICON.dp))
            Spacer(Modifier.width(CfSpace.S))
            Column(Modifier.weight(1f)) {
                check.fileName?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = CfColors.text) }
                Text(text, style = MaterialTheme.typography.bodySmall, color = tint)
                if (forFile && result.sha256.isNotEmpty()) {
                    Text(result.sha256, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CfColors.textSecondary)
                }
            }
        }
        if (forFile && result is VirusTotalResult.Found) {
            TextButton(onClick = { runCatching { uri.openUri(result.reportUrl) } }) {
                Text(stringRes(R.string.virustotal_open_report), color = CfColors.brand)
            }
        }
    }
}

@Composable
private fun describe(result: VirusTotalResult, forFile: Boolean): Triple<ImageVector, Color, String> = when (result) {
    is VirusTotalResult.Found -> when {
        !forFile -> Triple(Icons.Filled.CheckCircle, CfColors.brand, stringRes(R.string.virustotal_key_ok))
        result.stats.flagged -> Triple(
            Icons.Filled.GppMaybe, CfColors.error,
            stringRes(R.string.virustotal_result_flagged, result.stats.detections, result.stats.engines),
        )
        else -> Triple(Icons.Filled.CheckCircle, CfColors.brand, stringRes(R.string.virustotal_result_clean, result.stats.engines))
    }
    is VirusTotalResult.NotFound -> if (forFile) {
        Triple(Icons.AutoMirrored.Filled.HelpOutline, CfColors.textSecondary, stringRes(R.string.virustotal_result_unknown))
    } else {
        Triple(Icons.Filled.CheckCircle, CfColors.brand, stringRes(R.string.virustotal_key_ok))
    }
    is VirusTotalResult.Failed -> Triple(
        Icons.Filled.Error, CfColors.error,
        when (result.reason) {
            VirusTotalResult.Reason.UNAUTHORIZED -> stringRes(R.string.virustotal_error_key)
            VirusTotalResult.Reason.QUOTA -> stringRes(R.string.virustotal_error_quota)
            VirusTotalResult.Reason.NETWORK -> stringRes(R.string.virustotal_error_network)
            VirusTotalResult.Reason.OTHER -> stringRes(R.string.virustotal_error_other, result.detail)
        },
    )
}

private const val KEY_PAGE = "https://www.virustotal.com/gui/my-apikey"
private const val TILE = 48
private const val BUSY = 18
private const val ICON = 20
