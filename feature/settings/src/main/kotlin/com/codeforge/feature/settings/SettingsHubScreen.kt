/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.automirrored.filled.ShortText
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsDivider
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.core.ui.SettingsLinkRow
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.core.ui.SettingsSectionLabel

private data class SettingsEntry(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
    @StringRes val summaryRes: Int? = null
)

private data class SettingsSection(@StringRes val titleRes: Int, val entries: List<SettingsEntry>)

/** Plugin mit eigenen Einstellungen (Plugin-API 5) für den Abschnitt „Plugin-Einstellungen“. */
@androidx.compose.runtime.Immutable
data class PluginSettingsLink(val pluginId: String, val title: String, val summary: String?)

/** Route der Einstellungsübersicht, gegliedert in Abschnitte wie in CodeAssist. */
@Suppress("LongParameterList")
@Composable
fun SettingsHubRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNavigateToTheme: () -> Unit,
    onNavigateToEditor: () -> Unit,
    onNavigateToTerminal: () -> Unit,
    onNavigateToSdkManager: () -> Unit,
    onNavigateToGit: () -> Unit,
    onNavigateToSigning: () -> Unit = {},
    onNavigateToDebug: () -> Unit = {},
    onNavigateToHelp: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToBasti: () -> Unit = {},
    onNavigateToStore: () -> Unit = {},
    onNavigateToPackages: () -> Unit = {},
    onNavigateToProjectsRoot: () -> Unit = {},
    onNavigateToBuildRun: () -> Unit = {},
    onNavigateToAi: () -> Unit = {},
    onNavigateToComposePreview: () -> Unit = {},
    onNavigateToColorScheme: () -> Unit = {},
    onNavigateToCodeStyle: () -> Unit = {},
    onNavigateToKeymap: () -> Unit = {},
    onNavigateToSymbols: () -> Unit = {},
    onNavigateToSnippets: () -> Unit = {},
    onNavigateToUseWithClaude: () -> Unit = {},
    onNavigateToStorage: () -> Unit = {},
    onNavigateToDataPrivacy: () -> Unit = {},
    onNavigateToUpdates: () -> Unit = {},
    pluginSettings: List<PluginSettingsLink> = emptyList(),
    onOpenPluginSettings: (pluginId: String) -> Unit = {}
) {
    val sections = listOf(
        SettingsSection(
            R.string.settings_section_appearance_editor,
            listOf(
                SettingsEntry(R.string.settings_hub_theme, Icons.Filled.Palette, onNavigateToTheme, R.string.settings_hub_theme_summary),
                SettingsEntry(R.string.common_editor, Icons.Filled.Code, onNavigateToEditor, R.string.settings_hub_editor_summary),
                SettingsEntry(R.string.settings_color_scheme_title, Icons.Filled.ColorLens, onNavigateToColorScheme, R.string.settings_hub_color_scheme_summary),
                SettingsEntry(R.string.settings_code_style_title, Icons.AutoMirrored.Filled.FormatAlignLeft, onNavigateToCodeStyle, R.string.settings_hub_code_style_summary),
                SettingsEntry(R.string.settings_keymap_title, Icons.Filled.Keyboard, onNavigateToKeymap, R.string.settings_hub_keymap_summary),
                SettingsEntry(R.string.settings_symbols_title, Icons.Filled.DataObject, onNavigateToSymbols, R.string.settings_hub_symbols_summary),
                SettingsEntry(R.string.snippets_title, Icons.AutoMirrored.Filled.ShortText, onNavigateToSnippets)
            )
        ),
        SettingsSection(
            R.string.settings_section_build_run,
            listOf(
                SettingsEntry(R.string.settings_hub_build_run, Icons.Filled.PlayArrow, onNavigateToBuildRun, R.string.settings_hub_build_run_summary),
                SettingsEntry(R.string.sdkmanager_title, Icons.Filled.SdCard, onNavigateToSdkManager, R.string.settings_hub_sdk_summary),
                SettingsEntry(R.string.settings_keystore_manager_title, Icons.Filled.Key, onNavigateToSigning, R.string.settings_hub_keystore_summary),
                SettingsEntry(R.string.settings_compose_preview_title, Icons.Filled.Preview, onNavigateToComposePreview, R.string.settings_hub_compose_preview_summary)
            )
        ),
        SettingsSection(
            R.string.settings_section_extensions,
            listOf(
                SettingsEntry(R.string.settings_hub_plugins, Icons.Filled.Extension, onNavigateToStore, R.string.settings_hub_plugins_summary),
                SettingsEntry(R.string.settings_hub_packages, Icons.Filled.Inventory2, onNavigateToPackages, R.string.settings_hub_packages_summary),
                SettingsEntry(R.string.settings_hub_version_control, Icons.Filled.Source, onNavigateToGit, R.string.settings_hub_version_control_summary),
                SettingsEntry(R.string.settings_hub_ai, Icons.Filled.AutoAwesome, onNavigateToAi, R.string.settings_hub_ai_summary),
                SettingsEntry(R.string.use_with_claude_title, Icons.Filled.IosShare, onNavigateToUseWithClaude, R.string.settings_hub_use_with_claude_summary)
            )
        ),
        SettingsSection(
            R.string.settings_section_system,
            listOf(
                SettingsEntry(R.string.updates_settings_title, Icons.Filled.SystemUpdate, onNavigateToUpdates, R.string.updates_settings_summary),
                SettingsEntry(R.string.storage_title, Icons.Filled.Layers, onNavigateToStorage, R.string.settings_hub_storage_summary),
                SettingsEntry(R.string.data_privacy_title, Icons.Filled.Shield, onNavigateToDataPrivacy, R.string.settings_hub_data_privacy_summary),
                SettingsEntry(R.string.settings_hub_projects_root, Icons.Filled.Folder, onNavigateToProjectsRoot, R.string.settings_hub_projects_root_summary),
                SettingsEntry(R.string.settings_hub_terminal, Icons.Filled.Terminal, onNavigateToTerminal, R.string.settings_hub_terminal_summary),
                SettingsEntry(R.string.settings_hub_debug, Icons.Filled.BugReport, onNavigateToDebug, R.string.settings_hub_debug_summary)
            )
        ),
        SettingsSection(
            R.string.settings_section_info,
            listOf(
                SettingsEntry(R.string.settings_hub_help, Icons.AutoMirrored.Filled.HelpOutline, onNavigateToHelp),
                SettingsEntry(R.string.settings_hub_about, Icons.Filled.Info, onNavigateToAbout),
                SettingsEntry(R.string.settings_hub_basti, Icons.Filled.Pets, onNavigateToBasti)
            )
        )
    )

    SettingsScaffold(
        title = stringRes(R.string.settings_hub_title),
        onBack = onBack,
        modifier = modifier
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
            sections.forEach { section ->
                item(key = section.titleRes) {
                    SettingsSectionLabel(stringRes(section.titleRes))
                    SettingsGroup {
                        section.entries.forEachIndexed { index, entry ->
                            if (index > 0) SettingsDivider()
                            SettingsLinkRow(
                                title = stringRes(entry.labelRes),
                                summary = entry.summaryRes?.let { stringRes(it) },
                                icon = entry.icon,
                                onClick = entry.onClick
                            )
                        }
                    }
                }
            }
            pluginSettingsSection(pluginSettings, onOpenPluginSettings)
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// Abschnitt „Plugin-Einstellungen“ (Plugin-API 5), nur wenn es Plugins mit Einstellungen gibt.
private fun androidx.compose.foundation.lazy.LazyListScope.pluginSettingsSection(
    links: List<PluginSettingsLink>,
    onOpen: (String) -> Unit
) {
    if (links.isEmpty()) return
    item(key = "plugin-settings") {
        SettingsSectionLabel(stringRes(R.string.settings_section_plugin_settings))
        SettingsGroup {
            links.forEachIndexed { index, link ->
                if (index > 0) SettingsDivider()
                SettingsLinkRow(title = link.title, summary = link.summary, icon = Icons.Filled.Extension, onClick = { onOpen(link.pluginId) })
            }
        }
    }
}
