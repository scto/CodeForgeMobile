/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardDefaults
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfColors
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

/** Route der Debug-Einstellungen. */
@Composable
fun DebugSettingsRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenSystemInfo: () -> Unit = {},
    viewModel: DebugSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    DebugSettingsScreen(
        modifier = modifier,
        uiState = uiState,
        onBack = onBack,
        onOpenSystemInfo = onOpenSystemInfo,
        onEvent = viewModel::onEvent
    )
}

/** Bildschirm der Debug-Einstellungen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DebugSettingsScreen(
    uiState: DebugSettingsUiState,
    onEvent: (DebugSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenSystemInfo: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.restartPending) {
        if (uiState.restartPending) context.restartApp()
    }
    if (confirmReset) {
        CfDialog(
            title = stringRes(R.string.debug_onboarding_reset_confirm_title),
            confirmLabel = stringRes(R.string.debug_onboarding_reset_button),
            dismissLabel = stringRes(R.string.common_abbrechen),
            onConfirm = {
                confirmReset = false
                onEvent(DebugSettingsUiEvent.ResetOnboarding)
            },
            onDismiss = { confirmReset = false },
        ) { Text(stringRes(R.string.debug_onboarding_reset_confirm_text)) }
    }
    val message = uiState.lastMessage?.let { msg ->
        when (msg) {
            is DebugMessage.LogsCleared -> stringRes(R.string.debug_logs_geloescht, msg.count)
            is DebugMessage.Exported -> stringRes(R.string.debug_export_done, msg.count, msg.directory)
            is DebugMessage.ExportFailed -> stringRes(R.string.debug_export_failed, msg.reason)
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(DebugSettingsUiEvent.MessageShown)
        }
    }

    SettingsScaffold(
        title = stringRes(R.string.debug_settings_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border), onClick = onOpenSystemInfo, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(stringRes(R.string.sysinfo_open), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringRes(R.string.sysinfo_open_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary
                    )
                }
            }

            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringRes(R.string.debug_log_enabled), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringRes(R.string.debug_log_enabled_beschreibung),
                            style = MaterialTheme.typography.bodySmall,
                            color = CfColors.textSecondary
                        )
                    }
                    Switch(
                        checked = uiState.logEnabled,
                        onCheckedChange = { onEvent(DebugSettingsUiEvent.LogEnabledChanged(it)) }
                    )
                }
            }

            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringRes(R.string.debug_log_verzeichnis), style = MaterialTheme.typography.titleSmall)
                    Text(
                        uiState.logDirectory.ifBlank { stringRes(R.string.debug_log_verzeichnis_nicht_verfuegbar) },
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary
                    )
                    Text(
                        stringRes(R.string.debug_log_dateien, uiState.logFileCount, formatSize(uiState.logSizeBytes)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = { onEvent(DebugSettingsUiEvent.ClearLogs) },
                        enabled = uiState.logFileCount > 0
                    ) {
                        Text(stringRes(R.string.debug_logs_loeschen))
                    }
                }
            }

            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringRes(R.string.debug_files_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringRes(R.string.debug_files_naming),
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringRes(R.string.debug_max_files), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { onEvent(DebugSettingsUiEvent.MaxLogFilesChanged(uiState.maxLogFiles - 1)) },
                            enabled = uiState.maxLogFiles > 1
                        ) { Text("−") }
                        Text(uiState.maxLogFiles.toString(), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = { onEvent(DebugSettingsUiEvent.MaxLogFilesChanged(uiState.maxLogFiles + 1)) },
                            enabled = uiState.maxLogFiles < com.codeforge.core.common.log.CfmLogger.MAX_LOG_FILES_LIMIT
                        ) { Text("+") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringRes(R.string.debug_compress), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringRes(R.string.debug_compress_sum),
                                style = MaterialTheme.typography.bodySmall,
                                color = CfColors.textSecondary
                            )
                        }
                        Switch(
                            checked = uiState.compressLogs,
                            onCheckedChange = { onEvent(DebugSettingsUiEvent.CompressLogsChanged(it)) }
                        )
                    }
                }
            }

            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringRes(R.string.debug_export_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringRes(R.string.debug_export_sum),
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val canExport = uiState.logFileCount > 0 && !uiState.isExporting
                        OutlinedButton(
                            onClick = { onEvent(DebugSettingsUiEvent.ExportLogs(com.codeforge.core.common.log.CfmLogExporter.Format.HTML)) },
                            enabled = canExport
                        ) { Text(stringRes(R.string.debug_export_html)) }
                        OutlinedButton(
                            onClick = { onEvent(DebugSettingsUiEvent.ExportLogs(com.codeforge.core.common.log.CfmLogExporter.Format.XML)) },
                            enabled = canExport
                        ) { Text(stringRes(R.string.debug_export_xml)) }
                    }
                }
            }

            StoreCodePluginsCard(
                enabled = uiState.storeCodePlugins,
                onChange = { onEvent(DebugSettingsUiEvent.StoreCodePluginsChanged(it)) },
            )

            CfCard {
                Text(stringRes(R.string.debug_onboarding_reset_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringRes(R.string.debug_onboarding_reset_sum),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(top = CfSpace.Xs, bottom = CfSpace.S)
                )
                CfSecondaryButton(text = stringRes(R.string.debug_onboarding_reset_button), onClick = { confirmReset = true })
            }

            Text(
                stringRes(R.string.debug_crash_hinweis),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary
            )
        }
    }
}

// Schalter „Code-Plugins aus dem Store“: Einschalten nur nach Rückfrage (Code-Plugins laufen mit allen Rechten der
// App), Ausschalten sofort.
@Composable
private fun StoreCodePluginsCard(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        CfDialog(
            title = stringRes(R.string.debug_store_code_confirm_title),
            confirmLabel = stringRes(R.string.debug_store_code_enable),
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
            onConfirm = {
                confirm = false
                onChange(true)
            },
            onDismiss = { confirm = false },
        ) { Text(stringRes(R.string.debug_store_code_confirm_text)) }
    }
    CfCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringRes(R.string.debug_store_code_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringRes(R.string.debug_store_code_sum),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(top = CfSpace.Xs),
                )
            }
            Switch(checked = enabled, onCheckedChange = { on -> if (on) confirm = true else onChange(false) })
        }
    }
}

/** Formatiert eine Größe in Bytes lesbar. */
internal fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KiB".format(bytes / 1024.0)
    else -> "%.1f MiB".format(bytes / (1024.0 * 1024.0))
}

// Startet die App neu (Launcher-Activity als neue Aufgabe), damit der Start das Onboarding-Flag frisch liest.
private fun Context.restartApp() {
    val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
    startActivity(Intent.makeRestartActivityTask(launch.component))
    Runtime.getRuntime().exit(0)
}
