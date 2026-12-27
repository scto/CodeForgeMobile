// Modul: :feature:themebuilder
// Bausteine nach dem Vorbild des MaterialKolor-Builders: Grundfarben-Kopf, Stil-Raster, Kontrast/Spezifikation,
// Reiter (App, Komponenten, Rollen, Paletten, Kontrast), geteilte Vorschau und Code-Export.
package com.codeforge.feature.themebuilder

import com.codeforge.core.ui.rememberTextClipboard
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.theme_kit.ColorHex
import com.codeforge.libs.theme_kit.ColorRoles
import com.codeforge.libs.theme_kit.ThemeContrast
import com.codeforge.libs.theme_kit.ThemeExport
import com.codeforge.libs.theme_kit.ThemeInsights
import com.codeforge.libs.theme_kit.ThemeSpecVersion
import com.codeforge.libs.theme_kit.ThemeStyle
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSwitchRow
import com.codeforge.ui3.CfChip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private const val SPLIT_START = 0.5f
private const val SPLIT_MIN = 0.05f

/** Kopf der Grundfarbe: große Hex-Anzeige, HCT, Hinweis zur Primärfarbe, Mischen/Rückgängig/Einfügen. */
@Composable
internal fun SeedHeader(state: ThemeBuilderUiState, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val seed = ColorHex.parse(state.spec.seed) ?: 0
    val clipboard = rememberTextClipboard()
    Surface(color = Color(seed), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        val on = Color(state.light[com.codeforge.libs.theme_kit.ColorRole.ON_PRIMARY]).takeIf { state.hct?.tone ?: 0 < TONE_SPLIT }
            ?: Color(0xFF1B1B1F)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringRes(R.string.themebuilder_seed).uppercase(), color = on, style = MaterialTheme.typography.labelMedium)
            Text(state.spec.seed.uppercase(), color = on, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            state.hct?.let { h ->
                Text(
                    stringRes(R.string.themebuilder_hct, h.hue, h.chroma, h.tone),
                    color = on,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
            if (state.primaryCalmer) {
                Text(stringRes(R.string.themebuilder_primary_calmer), color = on, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { onEvent(ThemeBuilderUiEvent.Shuffle) }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringRes(R.string.themebuilder_shuffle))
                }
                IconButton(onClick = { onEvent(ThemeBuilderUiEvent.Undo) }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringRes(R.string.themebuilder_undo), tint = on)
                }
                IconButton(onClick = { clipboard.paste { onEvent(ThemeBuilderUiEvent.Paste(it)) } }) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = stringRes(R.string.themebuilder_paste), tint = on)
                }
            }
        }
    }
}

private const val TONE_SPLIT = 60

internal val ThemeStyle.descriptionRes: Int
    get() = when (this) {
        ThemeStyle.TONAL_SPOT -> R.string.themebuilder_style_desc_tonal_spot
        ThemeStyle.NEUTRAL -> R.string.themebuilder_style_desc_neutral
        ThemeStyle.VIBRANT -> R.string.themebuilder_style_desc_vibrant
        ThemeStyle.EXPRESSIVE -> R.string.themebuilder_style_desc_expressive
        ThemeStyle.FIDELITY -> R.string.themebuilder_style_desc_fidelity
        ThemeStyle.CONTENT -> R.string.themebuilder_style_desc_content
        ThemeStyle.RAINBOW -> R.string.themebuilder_style_desc_rainbow
        ThemeStyle.FRUIT_SALAD -> R.string.themebuilder_style_desc_fruit_salad
        ThemeStyle.MONOCHROME -> R.string.themebuilder_style_desc_monochrome
        ThemeStyle.CMF -> R.string.themebuilder_style_desc_cmf
    }

private val ThemeStyle.specYearBadge: String?
    get() = when (this) {
        ThemeStyle.TONAL_SPOT, ThemeStyle.NEUTRAL, ThemeStyle.VIBRANT, ThemeStyle.EXPRESSIVE -> null
        ThemeStyle.CMF -> "2026"
        else -> "2021"
    }

// Kreis mit vier Vierteln (Primär, Sekundär-Container, Tertiär, Fläche) – Vorschau eines Stils.
@Composable
private fun StyleDot(colors: List<Int>, selected: Boolean, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .size(52.dp)
            .clip(CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) CfColors.brand else CfColors.border, CircleShape),
    ) {
        val c = colors.ifEmpty { listOf(0xFF888888.toInt()) }
        val quarter = Size(size.width / 2, size.height / 2)
        listOf(Offset.Zero, Offset(quarter.width, 0f), Offset(0f, quarter.height), Offset(quarter.width, quarter.height))
            .forEachIndexed { i, o -> drawRect(Color(c[i % c.size]), topLeft = o, size = quarter) }
    }
}

/** Raster aller Stile mit Musterfarben, Beschreibung des gewählten und Sperre fürs Mischen. */
@Composable
internal fun StyleGrid(state: ThemeBuilderUiState, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringRes(R.string.themebuilder_style), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ThemeStyle.entries.forEach { style ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(64.dp).clickable { onEvent(ThemeBuilderUiEvent.StyleSelected(style)) },
                ) {
                    StyleDot(state.styleSwatches[style].orEmpty(), selected = style == state.spec.style)
                    Text(stringRes(style.labelRes), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    style.specYearBadge?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary) }
                }
            }
        }
        Text(stringRes(state.spec.style.descriptionRes), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LockChip(ShuffleLock.STYLE, R.string.themebuilder_lock_style, state.locks, onEvent)
            LockChip(ShuffleLock.OVERRIDES, R.string.themebuilder_lock_overrides, state.locks, onEvent)
        }
    }
}

@Composable
private fun LockChip(lock: ShuffleLock, label: Int, locks: Set<ShuffleLock>, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val on = lock in locks
    FilterChip(
        selected = on,
        onClick = { onEvent(ThemeBuilderUiEvent.LockToggled(lock)) },
        label = { Text(stringRes(label)) },
        leadingIcon = { Icon(if (on) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
    )
}

/** Kontrast (Reduziert … Hoch) mit Kurzanzeige des Verhältnisses und Spezifikation 2021/2025. */
@Composable
internal fun ContrastAndSpec(state: ThemeBuilderUiState, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val headline = ThemeInsights.headlineContrast(state.light)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringRes(R.string.themebuilder_contrast), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "%.1f:1 %s".format(headline.ratio, headline.level.label()),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = CfColors.textSecondary,
            )
        }
        val contrasts = listOf(
            ThemeContrast.REDUCED to R.string.themebuilder_contrast_reduced,
            ThemeContrast.STANDARD to R.string.themebuilder_contrast_standard,
            ThemeContrast.MEDIUM to R.string.themebuilder_contrast_medium,
            ThemeContrast.HIGH to R.string.themebuilder_contrast_high,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            contrasts.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = state.spec.contrast == value,
                    onClick = { onEvent(ThemeBuilderUiEvent.ContrastSelected(value)) },
                    shape = SegmentedButtonDefaults.itemShape(i, contrasts.size),
                ) { Text(stringRes(label), maxLines = 1, style = MaterialTheme.typography.labelMedium) }
            }
        }
        Text(stringRes(R.string.themebuilder_spec), style = MaterialTheme.typography.titleMedium)
        val versions = listOf(ThemeSpecVersion.SPEC_2021 to "2021", ThemeSpecVersion.SPEC_2025 to "2025")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            versions.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = state.spec.specVersion == value,
                    enabled = state.spec.style != ThemeStyle.CMF,
                    onClick = { onEvent(ThemeBuilderUiEvent.SpecVersionSelected(value)) },
                    shape = SegmentedButtonDefaults.itemShape(i, versions.size),
                ) { Text(label) }
            }
        }
        Text(
            stringRes(if (state.spec.style == ThemeStyle.CMF) R.string.themebuilder_spec_cmf else R.string.themebuilder_spec_hint),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
        )
        CfSwitchRow(
            title = stringRes(R.string.themebuilder_amoled),
            subtitle = stringRes(R.string.themebuilder_amoled_hint),
            checked = state.spec.amoled,
            onCheckedChange = { onEvent(ThemeBuilderUiEvent.AmoledToggled(it)) },
        )
    }
}

private fun ThemeInsights.ContrastLevel.label(): String = when (this) {
    ThemeInsights.ContrastLevel.AAA -> "AAA"
    ThemeInsights.ContrastLevel.AA -> "AA"
    ThemeInsights.ContrastLevel.AA_LARGE -> "AA+"
    ThemeInsights.ContrastLevel.FAIL -> "✗"
}

/** Reiter über der Vorschau. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BuilderTabs(selected: BuilderTab, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val tabs = listOf(
        BuilderTab.APP to R.string.themebuilder_tab_app,
        BuilderTab.COMPONENTS to R.string.themebuilder_tab_components,
        BuilderTab.ROLES to R.string.themebuilder_roles,
        BuilderTab.PALETTES to R.string.themebuilder_tab_palettes,
        BuilderTab.CONTRAST to R.string.themebuilder_contrast,
        BuilderTab.TYPOGRAPHY to R.string.themebuilder_tab_typography,
        BuilderTab.SHAPES to R.string.themebuilder_tab_shapes,
        BuilderTab.GRADIENTS to R.string.themebuilder_tab_gradients,
        BuilderTab.EXTENSIONS to R.string.themebuilder_tab_extensions,
    )
    PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOfFirst { it.first == selected }, edgePadding = 0.dp, containerColor = CfColors.canvas) {
        tabs.forEach { (tab, label) ->
            Tab(selected = tab == selected, onClick = { onEvent(ThemeBuilderUiEvent.TabSelected(tab)) }, text = { Text(stringRes(label)) })
        }
    }
}

/** Hell / Dunkel / Geteilt. */
@Composable
internal fun PreviewModeRow(mode: PreviewMode, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val modes = listOf(
        PreviewMode.LIGHT to R.string.themebuilder_hell,
        PreviewMode.SPLIT to R.string.themebuilder_split,
        PreviewMode.DARK to R.string.themebuilder_dunkel,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        modes.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = mode == value,
                onClick = { onEvent(ThemeBuilderUiEvent.PreviewModeSelected(value)) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
            ) { Text(stringRes(label)) }
        }
    }
}

/**
 * Inhalt im Modus „Geteilt“: links hell, rechts dunkel, mit verschiebbarem Trenner. [content] wird zweimal
 * gezeichnet (einmal je Schema).
 */
@Composable
internal fun SplitPreview(light: ColorScheme, dark: ColorScheme, content: @Composable (ColorScheme) -> Unit) {
    var fraction by remember { mutableFloatStateOf(SPLIT_START) }
    var width by remember { mutableFloatStateOf(1f) }
    val divider = CfColors.brand
    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, drag ->
                    change.consume()
                    fraction = (fraction + drag / width).coerceIn(SPLIT_MIN, 1f - SPLIT_MIN)
                }
            }
            .drawWithContent {
                drawContent()
                val x = size.width * fraction
                drawLine(divider, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                drawCircle(divider, radius = 10.dp.toPx(), center = Offset(x, size.height / 2))
            },
    ) {
        content(dark)
        Box(Modifier.drawWithContent { clipRect(right = size.width * fraction) { this@drawWithContent.drawContent() } }) {
            content(light)
        }
    }
}

/** Komponenten-Galerie im Schema (Schaltflächen, Auswahl, Eingaben, Fortschritt). */
@Composable
internal fun ComponentsGallery(scheme: ColorScheme, design: com.codeforge.libs.theme_kit.ThemeSpec? = null) {
    MaterialTheme(
        colorScheme = scheme,
        typography = design?.typography?.toTypography() ?: MaterialTheme.typography,
        shapes = design?.shapes?.toShapes() ?: MaterialTheme.shapes,
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {}) { Text(stringRes(R.string.themebuilder_demo_save)) }
                    FilledTonalButton(onClick = {}) { Text(stringRes(R.string.themebuilder_demo_share)) }
                    OutlinedButton(onClick = {}) { Text(stringRes(R.string.themebuilder_demo_cancel)) }
                    TextButton(onClick = {}) { Text(stringRes(R.string.themebuilder_demo_help)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = true, onClick = {}, label = { Text(stringRes(R.string.themebuilder_demo_filter)) })
                    FilterChip(selected = false, onClick = {}, label = { Text(stringRes(R.string.themebuilder_demo_help)) })
                    InputChip(selected = false, onClick = {}, label = { Text("Kotlin") })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Checkbox(checked = true, onCheckedChange = {})
                    RadioButton(selected = true, onClick = {})
                    Switch(checked = true, onCheckedChange = {})
                    Switch(checked = false, onCheckedChange = {})
                }
                Slider(value = 0.6f, onValueChange = {})
                LinearProgressIndicator(progress = { 0.4f }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = "CodeForge", onValueChange = {}, label = { Text(stringRes(R.string.themebuilder_demo_name)) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer,
                        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
                        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer,
                    ).forEach { (bg, fg) ->
                        Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(bg), contentAlignment = Alignment.Center) {
                            Text("Aa", color = fg, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/** Die sechs Tonalpaletten als Streifen (Ton 0 bis 100). */
@Composable
internal fun PalettesView(palettes: List<ThemeInsights.Palette>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        palettes.forEach { p ->
            Text(p.key, style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))) {
                p.tones.forEach { (tone, argb) ->
                    Box(Modifier.weight(1f).height(40.dp).background(Color(argb)), contentAlignment = Alignment.Center) {
                        Text(
                            tone.toString(),
                            fontSize = 9.sp,
                            color = if (tone < TONE_SPLIT) Color.White else Color.Black,
                        )
                    }
                }
            }
        }
    }
}

/** Kontrastpaare mit Verhältnis und WCAG-Stufe. */
@Composable
internal fun ContrastView(roles: ColorRoles) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ThemeInsights.contrastPairs(roles).forEach { pair ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(roles[pair.background]))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${pair.foreground.key} / ${pair.background.key}",
                    color = Color(roles[pair.foreground]),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "%.1f:1  %s".format(pair.ratio, pair.level.label()),
                    color = Color(roles[pair.foreground]),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
    }
}

/** Code exportieren: Compose, XML oder JSON, mit Kopieren. */
@Composable
internal fun ExportDialog(state: ThemeBuilderUiState, format: ExportFormat, onEvent: (ThemeBuilderUiEvent) -> Unit) {
    val clipboard = rememberTextClipboard()
    val code = remember(state.spec, format) {
        when (format) {
            ExportFormat.THEME_KT -> ThemeExport.themeKotlin(state.spec)
            ExportFormat.MATERIAL_KOLOR -> ThemeExport.materialKolor(state.spec)
            ExportFormat.COMPOSE -> ThemeExport.compose(state.spec)
            ExportFormat.XML -> ThemeExport.xml(state.spec)
            ExportFormat.JSON -> ThemeExport.json(state.spec)
        }
    }
    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = { onEvent(ThemeBuilderUiEvent.ShowExport(null)) },
        title = { Text(stringRes(R.string.themebuilder_export)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExportFormat.THEME_KT to "Theme.kt", ExportFormat.MATERIAL_KOLOR to "MaterialKolor", ExportFormat.COMPOSE to "Colors.kt", ExportFormat.XML to "XML", ExportFormat.JSON to "JSON").forEach { (f, label) ->
                        CfChip(label = label, selected = f == format, onClick = { onEvent(ThemeBuilderUiEvent.ShowExport(f)) })
                    }
                }
                SelectionContainer {
                    Text(
                        code,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState()),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { clipboard.copy(code) }) { Text(stringRes(R.string.themebuilder_copy)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(ThemeBuilderUiEvent.ShowExport(null)) }) { Text(stringRes(R.string.themebuilder_close)) }
        },
    )
}
