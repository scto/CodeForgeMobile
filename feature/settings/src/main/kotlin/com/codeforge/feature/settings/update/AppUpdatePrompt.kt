// Modul: :feature:settings
package com.codeforge.feature.settings.update

import android.content.Intent
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import androidx.compose.runtime.getValue

/**
 * Prüft beim App-Start (laut Intervall) auf eine neue Version und fragt dann: „Jetzt aktualisieren“, „Später“,
 * „Diese Version überspringen“. Bei Ja: Download, SHA-256 prüfen, System-Installer.
 */
@Composable
fun AppUpdatePrompt(modifier: Modifier = Modifier, viewModel: AppUpdateViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.checkOnStart() }
    LaunchedEffect(Unit) {
        viewModel.intents.collect { intent ->
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    val info = state.info ?: return
    AlertDialog(
        containerColor = CfColors.panel,
        modifier = modifier,
        onDismissRequest = { if (state.progress == null) viewModel.later() },
        title = {
            val name = if (info.prerelease) stringRes(R.string.update_prerelease_name, info.versionName) else info.versionName
            Text(stringRes(R.string.update_titel, name))
        },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(stringRes(R.string.update_frage), style = MaterialTheme.typography.bodyMedium)
                if (info.changes.isNotBlank()) {
                    Text(info.changes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                state.progress?.let { p ->
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                }
                state.error?.let { e ->
                    Text(e, color = CfColors.error, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::update, enabled = state.progress == null) { Text(stringRes(R.string.update_jetzt)) }
        },
        dismissButton = {
            if (state.progress == null) {
                Column {
                    TextButton(onClick = viewModel::later) { Text(stringRes(R.string.update_spaeter)) }
                    TextButton(onClick = viewModel::skip) { Text(stringRes(R.string.update_ueberspringen)) }
                }
            }
        },
    )
}
