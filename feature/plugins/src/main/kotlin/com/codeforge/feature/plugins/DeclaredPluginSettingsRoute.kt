// Modul: :feature:plugins
package com.codeforge.feature.plugins

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.ui.SettingsTopBar
import androidx.compose.runtime.getValue

/**
 * Einstellungen eines Plugins aus `contributes.settings` als eigene Seite (Einstellungen → Plugin-Einstellungen).
 * Früher führte der Eintrag in den Store.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeclaredPluginSettingsRoute(
    pluginId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PluginsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val known = pluginId in uiState.pluginsWithSettings
    LaunchedEffect(pluginId, known) { if (known) viewModel.onEvent(PluginsUiEvent.SettingsClicked(pluginId)) }
    val sheet = uiState.settingsSheet?.takeIf { it.pluginId == pluginId }
    Scaffold(
        modifier = modifier,
        topBar = {
            SettingsTopBar(
                title = sheet?.title ?: uiState.plugins.firstOrNull { it.id == pluginId }?.name ?: pluginId,
                onBack = onBack,
            )
        },
    ) { padding ->
        if (sheet == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            PluginSettingsContent(sheet, viewModel::onEvent, Modifier.padding(padding))
        }
    }
}
