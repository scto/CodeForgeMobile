/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 */
package com.codeforge.feature.plugins

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.domain.model.PluginDetails
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val HUE_STEPS = 360
private const val HUE_SHIFT = 40
private const val ICON_SATURATION = 0.58f
private const val ICON_LIGHT_TOP = 0.52f
private const val ICON_LIGHT_BOTTOM = 0.38f
private const val GLYPH_RATIO = 0.56f
private const val RADIUS_RATIO = 0.25f

/** Farbton (0–359) aus der Plugin-ID; gleiche Formel wie der Web-Store, damit Icons überall gleich aussehen. */
internal fun pluginHue(id: String): Int = id.fold(0) { h, c -> (h * 31 + c.code) % HUE_STEPS }

/**
 * Icon eines Plugins: das Bild aus dem Paket ([iconPath]), sonst eine farbige Kachel (Farbverlauf aus der Plugin-ID)
 * mit dem Symbol der Plugin-Art.
 */
@Composable
fun PluginIcon(plugin: InstalledPlugin, iconPath: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    PluginPackageIcon(iconPath, plugin.id, PluginType.ofPlugin(plugin), modifier, size)
}

/** Icon aus dem Paket ([iconPath]); fehlt es oder ist es nicht lesbar, die farbige Kachel zu [id] und [type]. */
@Composable
fun PluginPackageIcon(iconPath: String?, id: String, type: PluginType, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val bitmap by produceState<ImageBitmap?>(null, iconPath) {
        value = iconPath?.let { path -> withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() } }
    }
    val image = bitmap
    if (image != null) {
        Image(
            image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(RoundedCornerShape(size * RADIUS_RATIO)),
        )
    } else {
        PluginIconTile(id, type, modifier, size)
    }
}

/** Farbige Kachel (Farbverlauf aus [id]) mit dem Symbol von [type]; Icon für Plugins ohne eigenes Bild. */
@Composable
fun PluginIconTile(id: String, type: PluginType, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val brush = remember(id) {
        val hue = pluginHue(id).toFloat()
        Brush.linearGradient(
            listOf(
                Color.hsl(hue, ICON_SATURATION, ICON_LIGHT_TOP),
                Color.hsl((hue + HUE_SHIFT) % HUE_STEPS, ICON_SATURATION, ICON_LIGHT_BOTTOM),
            ),
        )
    }
    Box(modifier.size(size).background(brush, RoundedCornerShape(size * RADIUS_RATIO)), contentAlignment = Alignment.Center) {
        Icon(type.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * GLYPH_RATIO))
    }
}

/**
 * Info-Block unter dem Plugin-Namen: Ersteller, installierte Version, Build-Datum, Lizenz sowie Verweise auf das
 * Repository und – falls abweichend – die Webseite des Erstellers.
 */
@Composable
fun PluginInfoBlock(plugin: InstalledPlugin, details: PluginDetails?, modifier: Modifier = Modifier) {
    val parts = buildList {
        if (plugin.publisher.isNotBlank()) add(stringRes(R.string.plugin_info_by, plugin.publisher))
        add(stringRes(R.string.plugin_info_installed, plugin.version))
        details?.builtAt?.takeIf { it.isNotBlank() }?.let { add(stringRes(R.string.plugin_info_built, it)) }
    }
    Column(modifier) {
        Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        if (details != null) InfoLinks(details)
    }
}

// Verweise (Repository, Webseite) und Lizenz-Kennung.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoLinks(details: PluginDetails) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.Center) {
        if (details.repository.isNotBlank()) {
            val label = if ("github.com/" in details.repository) R.string.plugin_info_github else R.string.plugin_info_repository
            InfoLink(stringRes(label), details.repository)
        }
        if (details.homepage.isNotBlank()) InfoLink(stringRes(R.string.plugin_info_website), details.homepage)
        if (details.license.isNotBlank()) CfBadge(details.license, CfColors.blueprint, Modifier.padding(vertical = 6.dp))
    }
}

@Composable
private fun InfoLink(label: String, url: String) {
    val uri = LocalUriHandler.current
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = CfColors.brand,
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clickable(role = Role.Button) { runCatching { uri.openUri(url) } }
            .padding(vertical = 6.dp),
    )
}

/** Info-Seite eines Plugins: Kopf mit Icon und Info-Block, Reiter Beschreibung · Änderungen · Lizenz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PluginDetailsSheetView(sheet: PluginDetailsSheet, onEvent: (PluginsUiEvent) -> Unit, modifier: Modifier = Modifier) {
    ModalBottomSheet(onDismissRequest = { onEvent(PluginsUiEvent.Details.Dismiss) }, modifier = modifier) {
        PluginDetailsContent(sheet)
    }
}

// Reiter der Info-Seite; „Änderungen“ nur, wenn das Paket ein Änderungsprotokoll mitbringt.
private enum class DetailsTab { DESCRIPTION, CHANGELOG, LICENSE }

@Composable
private fun PluginDetailsContent(sheet: PluginDetailsSheet) {
    val tabs = remember(sheet) { DetailsTab.entries.filter { it != DetailsTab.CHANGELOG || sheet.changelog != null } }
    var selected by rememberSaveable(sheet.plugin.id) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp), verticalAlignment = Alignment.Top) {
            PluginIcon(sheet.plugin, sheet.details.iconPath, size = 48.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(sheet.plugin.name, style = MaterialTheme.typography.titleLarge)
                PluginInfoBlock(sheet.plugin, sheet.details)
            }
        }
        CfTabs(
            tabs = tabs.map { CfTab(stringRes(it.title)) },
            selected = selected.coerceIn(0, tabs.lastIndex),
            onSelect = { selected = it },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            when (tabs[selected.coerceIn(0, tabs.lastIndex)]) {
                DetailsTab.DESCRIPTION -> DocumentText(
                    sheet.readme ?: sheet.plugin.description.ifBlank { stringRes(R.string.plugin_info_no_description) },
                )
                DetailsTab.CHANGELOG -> DocumentText(sheet.changelog.orEmpty())
                DetailsTab.LICENSE -> LicenseContent(sheet)
            }
        }
    }
}

private val DetailsTab.title: Int
    get() = when (this) {
        DetailsTab.DESCRIPTION -> R.string.plugin_info_tab_description
        DetailsTab.CHANGELOG -> R.string.plugin_info_tab_changelog
        DetailsTab.LICENSE -> R.string.plugin_info_tab_license
    }

@Composable
private fun DocumentText(text: String, monospace: Boolean = false) {
    SelectionContainer {
        Text(
            text,
            style = if (monospace) MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyMedium,
            color = CfColors.text,
        )
    }
}

@Composable
private fun LicenseContent(sheet: PluginDetailsSheet) {
    val license = sheet.details.license
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (license.isNotBlank()) stringRes(R.string.plugin_info_license_id, license) else stringRes(R.string.plugin_info_license_unknown),
            style = MaterialTheme.typography.titleSmall,
        )
        val text = sheet.licenseText
        if (text != null) {
            DocumentText(text, monospace = true)
        } else {
            licenseUrl(sheet.details)?.let { InfoLink(stringRes(R.string.plugin_info_license_full), it) }
        }
    }
}

/** Verweis auf den Lizenztext, wenn das Paket keinen mitbringt: LICENSE im GitHub-Repository, sonst die SPDX-Seite. */
internal fun licenseUrl(details: PluginDetails): String? = when {
    "https://github.com/" in details.repository -> details.repository.trimEnd('/') + "/blob/HEAD/LICENSE"
    details.license.matches(Regex("[A-Za-z0-9.+-]{2,40}")) -> "https://spdx.org/licenses/${details.license}.html"
    else -> null
}
