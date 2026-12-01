/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 */
package com.codeforge.feature.plugins

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes

/**
 * Art eines Plugins für die aufklappbaren Bereiche in „Alle“ und „Installiert“. [key] entspricht der Store-Kategorie
 * (`category` im Katalog) bzw. der Endung der Plugin-ID (`…​.theme`, `…​.lsp`, …); die Reihenfolge ist die der Bereiche.
 */
enum class PluginType(val key: String, @param:StringRes val title: Int) {
    BUNDLE("bundle", R.string.plugin_typ_bundle),
    LSP("lsp", R.string.plugin_typ_lsp),
    FORMATTER("formatter", R.string.plugin_typ_formatter),
    GRAMMAR("grammar", R.string.plugin_typ_grammar),
    SNIPPETS("snippets", R.string.plugin_typ_snippets),
    TEMPLATE("template", R.string.plugin_typ_template),
    TOOL("tool", R.string.plugin_typ_tool),
    PLUGIN("plugin", R.string.plugin_typ_plugin),
    THEME("theme", R.string.plugin_typ_theme),
    ICONS("icons", R.string.plugin_typ_icons),
    LANGUAGE("language", R.string.plugin_typ_language);

    companion object {
        private val BY_KEY = entries.associateBy { it.key }

        // Contribution-Art → Typ, für Plugins ohne sprechende ID-Endung (Reihenfolge = Vorrang).
        private val BY_CONTRIBUTION = listOf(
            "extensionPack" to BUNDLE, "lspServers" to LSP, "formatters" to FORMATTER, "projectTemplates" to TEMPLATE,
            "tools" to TOOL, "grammars" to GRAMMAR, "snippets" to SNIPPETS, "colorThemes" to THEME,
            "terminalThemes" to THEME, "iconThemes" to ICONS, "languagePacks" to LANGUAGE,
        )

        /** Typ einer Store-Kategorie (`theme`, `lsp`, …); Unbekanntes zählt als Code-Plugin. */
        fun ofStoreCategory(category: String): PluginType = BY_KEY[category] ?: PLUGIN

        /** Typ eines installierten Plugins: ID-Endung, sonst die beigesteuerten Arten, sonst Code-Plugin. */
        fun ofPlugin(plugin: InstalledPlugin): PluginType = BY_KEY[plugin.id.substringAfterLast('.')] ?: when {
            plugin.id.endsWith(".feature") -> TOOL
            !plugin.isDeclarativeOnly -> PLUGIN
            else -> BY_CONTRIBUTION.firstOrNull { (kind, _) -> kind in plugin.contributionKinds }?.second ?: PLUGIN
        }

        /** Einträge nach Typ gruppiert (Reihenfolge der Bereiche, leere Bereiche entfallen). */
        fun <T> group(items: List<T>, typeOf: (T) -> PluginType): List<Pair<PluginType, List<T>>> {
            val byType = items.groupBy(typeOf)
            return entries.mapNotNull { type -> byType[type]?.let { type to it } }
        }
    }
}

/** Kopfzeile eines aufklappbaren Bereichs: Titel mit Anzahl und Pfeil. */
@Composable
fun PluginTypeHeader(
    type: PluginType,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    problems: Int = 0,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringRes(R.string.plugin_typ_bereich, stringRes(type.title), count),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (problems > 0) ProblemMarker(problems)
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Roter Marker: Plugin(s) nicht in Ordnung (fehlende Programme, Einstellungen, Inkompatibilität). */
@Composable
fun ProblemMarker(count: Int = 0, modifier: Modifier = Modifier) {
    androidx.compose.material3.Badge(
        containerColor = MaterialTheme.colorScheme.error,
        modifier = modifier.padding(horizontal = 8.dp),
    ) { if (count > 0) Text("$count") }
}
