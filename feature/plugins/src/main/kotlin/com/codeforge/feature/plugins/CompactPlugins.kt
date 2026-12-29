/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 *
 * Kompakte Darstellung der installierten Plugins für die Seitenleiste des Arbeitsbereichs: eine Zeile je Plugin
 * (Symbol, Name, Version/Zustand, roter Marker) und ein Menü mit allen Aktionen der großen Verwaltung.
 */
package com.codeforge.feature.plugins

import android.net.Uri
import com.codeforge.ui3.CfColors
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/** Symbol eines Plugin-Typs (Seitenleiste, Store). */
val PluginType.icon: ImageVector
    get() = when (this) {
        PluginType.BUNDLE -> Icons.Filled.Inventory2
        PluginType.LSP -> Icons.Filled.Code
        PluginType.FORMATTER -> Icons.AutoMirrored.Filled.FormatAlignLeft
        PluginType.GRAMMAR -> Icons.Filled.Spellcheck
        PluginType.SNIPPETS -> Icons.AutoMirrored.Filled.ShortText
        PluginType.TEMPLATE -> Icons.Filled.Dashboard
        PluginType.TOOL -> Icons.Filled.Build
        PluginType.PLUGIN -> Icons.Filled.Extension
        PluginType.THEME -> Icons.Filled.Palette
        PluginType.ICONS -> Icons.Filled.Image
        PluginType.LANGUAGE -> Icons.Filled.Translate
    }

/** Quadratisches Typ-Symbol (32 dp) für kompakte Listen. */
@Composable
fun PluginTypeBadge(type: PluginType, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(32.dp)
            .background(CfColors.elevated, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(type.icon, contentDescription = null, tint = CfColors.text, modifier = Modifier.size(18.dp))
    }
}

/** Dialoge der Plugin-Verwaltung (Voraussetzungen, Protokoll, Einstellungen, Sprachserver-Info). */
@Composable
fun PluginDialogs(uiState: PluginsUiState, onEvent: (PluginsUiEvent) -> Unit) {
    uiState.requirementDialog?.let { RequirementDialogView(it, onEvent) }
    uiState.securityScan?.let { SecurityScanDialogView(it, onEvent) }
    uiState.logDialog?.let { PluginLogDialogView(it, onEvent) }
    uiState.settingsSheet?.let { PluginSettingsSheetView(it, onEvent) }
    uiState.detailsSheet?.let { PluginDetailsSheetView(it, onEvent) }
    uiState.infoDialog?.let { info ->
        com.codeforge.core.ui.LspInfoDialog(
            model = info.model,
            runtime = info.runtime,
            onDismiss = { onEvent(PluginsUiEvent.InfoDismissed) },
        )
    }
}

/** Dateiauswahl für ein Plugin-Archiv (Sideload); liefert die Funktion, die die Auswahl öffnet. */
@Composable
fun rememberPluginArchivePicker(onEvent: (PluginsUiEvent) -> Unit): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        copyToCacheFile(context, uri)?.let { onEvent(PluginsUiEvent.InstallFromFile(it.path)) }
    }
    return remember(picker) { { picker.launch(arrayOf("application/zip", "application/octet-stream")) } }
}

/** Installierte Plugins, die zu [query] passen (Name, ID, Beschreibung); Plugins mit Problemen zuerst. */
fun PluginsUiState.compactPlugins(query: String): List<InstalledPlugin> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val problems = problemIds
    return plugins
        .filter { p -> words.all { w -> w in (p.name + " " + p.id + " " + p.description).lowercase() } }
        .sortedWith(compareBy<InstalledPlugin> { it.id !in problems }.thenBy { it.name.lowercase() })
}

/** Kompakte Zeilen der installierten [plugins] für eine LazyColumn. */
fun LazyListScope.compactInstalledPlugins(
    plugins: List<InstalledPlugin>,
    uiState: PluginsUiState,
    onEvent: (PluginsUiEvent) -> Unit,
) {
    val problems = uiState.problemIds
    items(plugins, key = { "installed:" + it.id }) { plugin ->
        CompactPluginRow(
            plugin = plugin,
            uiState = uiState,
            problem = plugin.id in problems,
            onEvent = onEvent,
        )
    }
}

@Composable
private fun CompactPluginRow(
    plugin: InstalledPlugin,
    uiState: PluginsUiState,
    problem: Boolean,
    onEvent: (PluginsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    val missing = uiState.missingRequirements[plugin.id].orEmpty()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { menu = true }
            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            PluginIcon(plugin, uiState.details[plugin.id]?.iconPath, size = 32.dp)
            if (problem) ProblemMarker(modifier = Modifier.align(Alignment.TopEnd).padding(0.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(plugin.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = compactStatus(plugin, uiState, missing.joinToString { it.name }),
                style = MaterialTheme.typography.labelSmall,
                color = if (problem) CfColors.error else CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringRes(R.string.plugins_settings)) }
            CompactPluginMenu(plugin, uiState, missing.isNotEmpty(), menu, { menu = false }, onEvent)
        }
    }
}

// Zweite Zeile: Version und Zustand bzw. der wichtigste Hinweis.
@Composable
private fun compactStatus(plugin: InstalledPlugin, uiState: PluginsUiState, missing: String): String {
    val state = when {
        missing.isNotEmpty() -> stringRes(R.string.plugins_fehlt, missing)
        plugin.id in uiState.needsSettings -> stringRes(R.string.plugins_einstellungen_kurz)
        uiState.issues[plugin.id].orEmpty().isNotEmpty() -> stringRes(R.string.plugins_inkompatibel)
        !plugin.isEnabled -> stringRes(R.string.plugins_deaktiviert)
        plugin.isDeclarativeOnly || plugin.id in uiState.loadedPluginIds -> stringRes(R.string.plugins_aktiv)
        else -> stringRes(R.string.plugins_nicht_geladen)
    }
    return "v${plugin.version} · $state"
}

@Composable
private fun CompactPluginMenu(
    plugin: InstalledPlugin,
    uiState: PluginsUiState,
    hasMissing: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEvent: (PluginsUiEvent) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val entry: @Composable (Int, PluginsUiEvent) -> Unit = { label, event ->
            DropdownMenuItem(text = { Text(stringRes(label)) }, onClick = { onDismiss(); onEvent(event) })
        }
        entry(R.string.plugin_info_title, PluginsUiEvent.Details.Open(plugin.id))
        uiState.projectRecommended?.let { rec ->
            entry(
                if (plugin.id in rec) R.string.plugins_project_unrecommend else R.string.plugins_project_recommend,
                PluginsUiEvent.Details.ToggleRecommended(plugin.id),
            )
        }
        entry(
            if (plugin.isEnabled) R.string.plugins_deaktivieren else R.string.plugins_aktivieren,
            PluginsUiEvent.ToggleEnabled(plugin.id, !plugin.isEnabled),
        )
        if (hasMissing) entry(R.string.plugins_voraussetzungen_installieren, PluginsUiEvent.RequirementsClicked(plugin.id))
        if (plugin.id in uiState.pluginsWithSettings) entry(R.string.plugins_settings, PluginsUiEvent.SettingsClicked(plugin.id))
        if (PluginLspInfo.isLspPlugin(plugin)) entry(R.string.lspinfo_button, PluginsUiEvent.InfoClicked(plugin.id))
        if (!plugin.isDeclarativeOnly) entry(R.string.plugins_log, PluginsUiEvent.LogClicked(plugin.id))
        entry(R.string.common_entfernen, PluginsUiEvent.Uninstall(plugin.id))
    }
}
