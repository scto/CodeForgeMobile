/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.codeforge.feature.plugins.PluginPackageIcon
import com.codeforge.feature.plugins.PluginType
import com.codeforge.ui3.CfSpace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.codeforge.feature.settings.store.StoreCategory
import com.codeforge.ui3.CfColors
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

private const val MAX_STORE_CATEGORY_TAG_COUNT = 8

/** Gruppe `contributes.settings.group` der Sprach-Plugins; sie erscheinen in den Editor-Einstellungen. */
const val LANGUAGES_GROUP = "languages"

/** Abschnitt der Übersicht; Plugin-Seiten mit `settings.group` == [pluginGroup] erscheinen am Ende des Abschnitts. */
private data class SettingsSection(@StringRes val titleRes: Int, val entries: List<SettingsEntry>, val pluginGroup: String? = null)

/** Plugin mit eigenen Einstellungen (Plugin-API 5) für den Abschnitt „Plugin-Einstellungen“. */
@androidx.compose.runtime.Immutable
data class PluginSettingsLink(
    val pluginId: String,
    val title: String,
    val summary: String?,
    /** Gruppe aus `contributes.settings.group` (API 6): appearance, languages, build, tools, system; `null` = eigener Abschnitt. */
    val group: String? = null,
    val icon: String? = null,
    val order: Int = 0,
    /** Kategoriepfade aus dem Store (z. B. `tools/build`); bestimmen die Abschnitte „Plugin-Einstellungen“. */
    val categories: List<String> = emptyList(),
    /** Schlagwörter aus dem Store, für den Info-Block des Abschnitts. */
    val tags: List<String> = emptyList(),
    /** Typ im Store (z. B. „Werkzeug“), für den Info-Block des Abschnitts. */
    val typeTitle: String? = null,
    /** Ersteller des Plugins. */
    val author: String? = null,
    /** Installierte Version. */
    val version: String? = null,
    /** Build-Datum (`JJJJ-MM-TT`). */
    val builtAt: String? = null,
    /** Icon aus dem Paket; `null` = farbige Kachel nach Plugin-Art. */
    val iconPath: String? = null,
)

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
    onNavigateToConfig: () -> Unit = {},
    onNavigateToHelp: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToBasti: () -> Unit = {},
    onNavigateToStore: () -> Unit = {},
    onNavigateToPackages: () -> Unit = {},
    onNavigateToProjectsRoot: () -> Unit = {},
    onNavigateToBuildRun: () -> Unit = {},
    onNavigateToAi: () -> Unit = {},
    onNavigateToPluginSecurity: () -> Unit = {},
    onNavigateToComposePreview: () -> Unit = {},
    onNavigateToCodeStyle: () -> Unit = {},
    onNavigateToKeymap: () -> Unit = {},
    onNavigateToSymbols: () -> Unit = {},
    onNavigateToSnippets: () -> Unit = {},
    onNavigateToUseWithClaude: () -> Unit = {},
    onNavigateToStorage: () -> Unit = {},
    onNavigateToDataPrivacy: () -> Unit = {},
    onNavigateToUpdates: () -> Unit = {},
    pluginSettings: List<PluginSettingsLink> = emptyList(),
    /** Oberste Store-Kategorien mit Kurz- und Langtext; ein Abschnitt je Kategorie. */
    storeCategories: List<StoreCategory> = emptyList(),
    onOpenPluginSettings: (pluginId: String) -> Unit = {}
) {
    val sections = listOf(
        SettingsSection(
            R.string.settings_section_appearance_editor,
            listOf(
                SettingsEntry(R.string.settings_hub_theme, Icons.Filled.Palette, onNavigateToTheme, R.string.settings_hub_theme_summary),
                SettingsEntry(R.string.common_editor, Icons.Filled.Code, onNavigateToEditor, R.string.settings_hub_editor_summary),
                SettingsEntry(R.string.settings_code_style_title, Icons.AutoMirrored.Filled.FormatAlignLeft, onNavigateToCodeStyle, R.string.settings_hub_code_style_summary),
                SettingsEntry(R.string.settings_keymap_title, Icons.Filled.Keyboard, onNavigateToKeymap, R.string.settings_hub_keymap_summary),
                SettingsEntry(R.string.settings_symbols_title, Icons.Filled.DataObject, onNavigateToSymbols, R.string.settings_hub_symbols_summary),
                SettingsEntry(R.string.snippets_title, Icons.AutoMirrored.Filled.ShortText, onNavigateToSnippets)
            ),
            pluginGroup = "appearance"
        ),
        SettingsSection(
            R.string.settings_section_build_run,
            listOf(
                SettingsEntry(R.string.settings_hub_build_run, Icons.Filled.PlayArrow, onNavigateToBuildRun, R.string.settings_hub_build_run_summary),
                SettingsEntry(R.string.sdkmanager_title, Icons.Filled.SdCard, onNavigateToSdkManager, R.string.settings_hub_sdk_summary),
                SettingsEntry(R.string.settings_keystore_manager_title, Icons.Filled.Key, onNavigateToSigning, R.string.settings_hub_keystore_summary),
                SettingsEntry(R.string.settings_compose_preview_title, Icons.Filled.Preview, onNavigateToComposePreview, R.string.settings_hub_compose_preview_summary)
            ),
            pluginGroup = "build"
        ),
        SettingsSection(
            R.string.settings_section_extensions,
            listOf(
                SettingsEntry(R.string.settings_hub_plugins, Icons.Filled.Extension, onNavigateToStore, R.string.settings_hub_plugins_summary),
                SettingsEntry(R.string.virustotal_title, Icons.Filled.Security, onNavigateToPluginSecurity, R.string.settings_hub_plugin_security_summary),
                SettingsEntry(R.string.settings_hub_packages, Icons.Filled.Inventory2, onNavigateToPackages, R.string.settings_hub_packages_summary),
                SettingsEntry(R.string.settings_hub_version_control, Icons.Filled.Source, onNavigateToGit, R.string.settings_hub_version_control_summary),
                SettingsEntry(R.string.settings_hub_ai, Icons.Filled.AutoAwesome, onNavigateToAi, R.string.settings_hub_ai_summary),
                SettingsEntry(R.string.use_with_claude_title, Icons.Filled.IosShare, onNavigateToUseWithClaude, R.string.settings_hub_use_with_claude_summary)
            ),
            pluginGroup = "tools"
        ),
        SettingsSection(
            R.string.settings_section_system,
            listOf(
                SettingsEntry(R.string.updates_settings_title, Icons.Filled.SystemUpdate, onNavigateToUpdates, R.string.updates_settings_summary),
                SettingsEntry(R.string.storage_title, Icons.Filled.Layers, onNavigateToStorage, R.string.settings_hub_storage_summary),
                SettingsEntry(R.string.data_privacy_title, Icons.Filled.Shield, onNavigateToDataPrivacy, R.string.settings_hub_data_privacy_summary),
                SettingsEntry(R.string.settings_hub_projects_root, Icons.Filled.Folder, onNavigateToProjectsRoot, R.string.settings_hub_projects_root_summary),
                SettingsEntry(R.string.settings_hub_terminal, Icons.Filled.Terminal, onNavigateToTerminal, R.string.settings_hub_terminal_summary),
                SettingsEntry(R.string.settings_hub_config, Icons.Filled.Settings, onNavigateToConfig, R.string.settings_hub_config_summary),
                SettingsEntry(R.string.settings_hub_debug, Icons.Filled.BugReport, onNavigateToDebug, R.string.settings_hub_debug_summary)
            ),
            pluginGroup = "system"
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
            // Sprach-Plugins stehen in den Editor-Einstellungen (unter Tree-sitter/Sprachserver).
            val grouped = groupPluginLinks(pluginSettings.filter { it.group != LANGUAGES_GROUP }, sections.mapNotNull { it.pluginGroup }.toSet())
            sections.forEach { section ->
                val plugins = section.pluginGroup?.let { grouped.byGroup[it] }.orEmpty()
                if (section.entries.isNotEmpty() || plugins.isNotEmpty()) {
                    item(key = section.titleRes) { SettingsSectionView(section, plugins, onOpenPluginSettings) }
                }
            }
            storeCategorySections(grouped.ungrouped, storeCategories, onOpenPluginSettings)
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// Eingebaute Einträge eines Abschnitts, darunter die Plugin-Seiten seiner Gruppe (API 6).
@Composable
private fun SettingsSectionView(section: SettingsSection, plugins: List<PluginSettingsLink>, onOpen: (String) -> Unit) {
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
        plugins.forEachIndexed { index, link ->
            if (index > 0 || section.entries.isNotEmpty()) SettingsDivider()
            PluginLinkRow(link, onOpen)
        }
    }
}

/** Abschnitt einer Store-Kategorie in „Plugin-Einstellungen“; `category == null` = Plugins ohne Store-Kategorie. */
internal data class StoreCategorySection(val category: StoreCategory?, val links: List<PluginSettingsLink>)

/**
 * Ordnet [links] den obersten Store-Kategorien zu. Wie im Marktplatz kann ein Paket in mehreren Kategorien stehen und
 * erscheint dann in jedem passenden Abschnitt. Pakete ohne passende Kategorie bilden den letzten Abschnitt.
 */
internal fun groupByStoreCategory(links: List<PluginSettingsLink>, categories: List<StoreCategory>): List<StoreCategorySection> {
    val sections = categories.mapNotNull { category ->
        val members = links.filter { link -> link.categories.any { it == category.id || it.startsWith(category.id + "/") } }
        members.takeIf { it.isNotEmpty() }?.let { StoreCategorySection(category, it) }
    }
    val placed = sections.flatMapTo(HashSet()) { section -> section.links.map { it.pluginId } }
    val rest = links.filter { it.pluginId !in placed }
    return if (rest.isEmpty()) sections else sections + StoreCategorySection(null, rest)
}

// Abschnitte „Plugin-Einstellungen“ (Plugin-API 5) nach Store-Kategorie, nur wenn es Plugins mit Einstellungen gibt.
private fun androidx.compose.foundation.lazy.LazyListScope.storeCategorySections(
    links: List<PluginSettingsLink>,
    categories: List<StoreCategory>,
    onOpen: (String) -> Unit
) {
    groupByStoreCategory(links, categories).forEach { section ->
        item(key = "store-category-${section.category?.id ?: "other"}") {
            StoreCategorySectionView(section, onOpen)
        }
    }
}

@Composable
private fun StoreCategorySectionView(section: StoreCategorySection, onOpen: (String) -> Unit) {
    SettingsSectionLabel(section.category?.title ?: stringRes(R.string.settings_section_plugin_settings))
    section.category?.let { StoreCategoryInfo(it, section.links) }
    SettingsGroup {
        section.links.forEachIndexed { index, link ->
            if (index > 0) SettingsDivider()
            PluginLinkRow(link, onOpen)
        }
    }
}

@Composable
private fun StoreCategoryInfo(category: StoreCategory, links: List<PluginSettingsLink>) {
    val types = links.mapNotNull { it.typeTitle }.distinct()
    val tags = links.flatMap { it.tags }.groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(MAX_STORE_CATEGORY_TAG_COUNT)
        .map { "#${it.key}" }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (types.isNotEmpty()) {
            Text(
                "${stringRes(R.string.settings_plugin_store_type)}: ${types.joinToString(" · ")}",
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary
            )
        }
        if (category.short.isNotBlank()) {
            Text(category.short, style = MaterialTheme.typography.bodyMedium)
        }
        if (category.long.isNotBlank()) {
            Text(category.long, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
        if (tags.isNotEmpty()) {
            Text(
                "${stringRes(R.string.settings_plugin_store_tags)}: ${tags.joinToString(" ")}",
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary
            )
        }
    }
}

// Zeile eines Plugins: Icon, Name, Kurztext und Info-Zeile (Ersteller · Version · Build-Datum).
@Composable
private fun PluginLinkRow(link: PluginSettingsLink, onOpen: (String) -> Unit) {
    val info = listOfNotNull(
        link.author?.let { stringRes(R.string.plugin_info_by, it) },
        link.version?.let { stringRes(R.string.plugin_info_installed, it) },
        link.builtAt?.let { stringRes(R.string.plugin_info_built, it) },
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button) { onOpen(link.pluginId) }
            .padding(horizontal = CfSpace.M, vertical = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val type = PluginType.ofStoreCategory(link.categories.firstOrNull()?.substringBefore('/').orEmpty())
        PluginPackageIcon(link.iconPath, link.pluginId, type)
        Column(Modifier.weight(1f).padding(start = CfSpace.M)) {
            Text(link.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            link.summary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (info.isNotEmpty()) Text(info, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CfColors.textSecondary)
    }
}

/** Plugin-Seiten je Gruppe (nach `order`, dann Titel) und die ohne bekannte Gruppe. */
internal data class GroupedPluginLinks(val byGroup: Map<String, List<PluginSettingsLink>>, val ungrouped: List<PluginSettingsLink>)

/** Verteilt [links] auf die Abschnitte mit den Gruppen [known]; unbekannte oder fehlende Gruppe → „Plugin-Einstellungen“. */
internal fun groupPluginLinks(links: List<PluginSettingsLink>, known: Set<String>): GroupedPluginLinks {
    val sorted = links.sortedWith(compareBy({ it.order }, { it.title.lowercase() }))
    val (grouped, rest) = sorted.partition { it.group != null && it.group in known }
    return GroupedPluginLinks(grouped.groupBy { it.group!! }, rest)
}

/** Symbol aus `contributes.settings.icon` (siehe PluginSettingsIcons); unbekannt → Puzzleteil. */
internal fun pluginSettingsIcon(name: String?): ImageVector = when (name) {
    "palette" -> Icons.Filled.Palette
    "code" -> Icons.Filled.Code
    "translate" -> Icons.Filled.Translate
    "language" -> Icons.Filled.Language
    "build" -> Icons.Filled.Build
    "terminal" -> Icons.Filled.Terminal
    "key" -> Icons.Filled.Key
    "cloud" -> Icons.Filled.Cloud
    "bug" -> Icons.Filled.BugReport
    "settings" -> Icons.Filled.Settings
    "text" -> Icons.AutoMirrored.Filled.ShortText
    else -> Icons.Filled.Extension
}
