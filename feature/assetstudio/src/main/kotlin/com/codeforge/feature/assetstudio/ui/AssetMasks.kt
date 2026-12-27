package com.codeforge.feature.assetstudio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.assetstudio.AssetStudioIntent
import com.codeforge.feature.assetstudio.AssetStudioUiState
import com.codeforge.feature.assetstudio.ExportTarget
import com.codeforge.feature.assetstudio.StudioSource
import com.codeforge.feature.assetstudio.logic.IconRenderer
import com.codeforge.feature.assetstudio.logic.IconShape
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSwitchRow
import kotlin.math.roundToInt

/** Compose-Form einer Launcher-Maske (gleicher Umriss wie beim Rendern der PNGs). */
fun IconShape.toMaskShape(): Shape = GenericShape { size, _ -> addPath(IconRenderer.shapePath(this@toMaskShape, size.minDimension)) }

/** Ebenen des Symbols (Hintergrund, Vordergrund mit Größe/Versatz/Farbe) in einer Fläche; [themed] = Android-13-Stil. */
@Composable
fun IconLayers(state: AssetStudioUiState, themed: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val side = maxWidth
        val zoom = if (state.fullBleed) IconRenderer.ADAPTIVE_ZOOM else 1f
        Box(Modifier.fillMaxSize().background(if (themed) THEMED_BG else Color(state.backgroundArgb)).graphicsLayer { scaleX = zoom; scaleY = zoom }) {
            if (!themed) BackgroundLayer(state.backgroundLayer)
            val fg = Modifier.fillMaxSize(state.scale).align(Alignment.Center)
                .offset(x = side * state.offsetX, y = side * state.offsetY)
            Foreground(state, themed, fg)
        }
    }
}

@Composable
private fun Foreground(state: AssetStudioUiState, themed: Boolean, modifier: Modifier) {
    val themedFilter = ColorFilter.tint(THEMED_FG)
    val mono = state.monochrome
    if (themed && mono != null) {
        VectorLayer(mono, themedFilter, modifier)
        return
    }
    when (val s = state.source) {
        is StudioSource.Raster -> Image(bitmap = s.image, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier,
            colorFilter = if (themed) themedFilter else null)
        is StudioSource.Vector -> VectorLayer(s, if (themed) themedFilter else state.tintArgb?.let { ColorFilter.tint(Color(it)) }, modifier)
        null -> Unit
    }
}

@Composable
private fun BackgroundLayer(layer: StudioSource?) {
    when (layer) {
        is StudioSource.Raster -> Image(bitmap = layer.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        is StudioSource.Vector -> Image(painter = rememberVectorPainter(layer.vector), contentDescription = null,
            contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        null -> Unit
    }
}

@Composable
private fun VectorLayer(source: StudioSource.Vector, filter: ColorFilter?, modifier: Modifier) {
    Image(painter = rememberVectorPainter(source.vector), contentDescription = null, contentScale = ContentScale.Fit,
        colorFilter = filter, modifier = modifier)
}

/** Vorschau aller Masken: groß die gewählte, darunter Kreis, Squircle, Abgerundet, Quadrat, Tropfen, Themed, Legacy, Play Store. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaskPreviewCard(state: AssetStudioUiState, onIntent: (AssetStudioIntent) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel),
        border = BorderStroke(CfSize.Hairline, CfColors.border)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringRes(R.string.assetstudio_masks), style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            Box(Modifier.size(LARGE)) {
                IconLayers(state, themed = false, modifier = Modifier.fillMaxSize().clip(state.shape.toMaskShape()))
                if (state.safeZone) {
                    Box(Modifier.size(LARGE * SAFE_ZONE).align(Alignment.Center).border(1.5.dp, SAFE_ZONE_COLOR, CircleShape))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                IconShape.entries.forEach { shape ->
                    MaskTile(label = stringRes(shapeLabel(shape)), selected = state.shape == shape, onClick = { onIntent(AssetStudioIntent.SetShape(shape)) }) {
                        IconLayers(state, themed = false, modifier = Modifier.fillMaxSize().clip(shape.toMaskShape()))
                    }
                }
                MaskTile(label = stringRes(R.string.assetstudio_mask_themed)) {
                    IconLayers(state, themed = true, modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
                MaskTile(label = stringRes(R.string.assetstudio_mask_legacy)) {
                    Box(Modifier.fillMaxSize().padding(LEGACY_PAD).shadow(3.dp, RoundedCornerShape(LEGACY_RADIUS)).clip(RoundedCornerShape(LEGACY_RADIUS))) {
                        IconLayers(state, themed = false, modifier = Modifier.fillMaxSize())
                    }
                }
                MaskTile(label = stringRes(R.string.assetstudio_mask_playstore)) {
                    IconLayers(state, themed = false, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(PLAY_RADIUS)))
                }
            }
            Text(stringRes(R.string.assetstudio_masks_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            CfSwitchRow(title = stringRes(R.string.assetstudio_safe_zone), checked = state.safeZone, onCheckedChange = { onIntent(AssetStudioIntent.SetSafeZone(it)) })
        }
    }
}

@Composable
private fun MaskTile(label: String, selected: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(2.dp),
    ) {
        Box(
            Modifier.size(TILE).then(if (selected) Modifier.border(2.dp, CfColors.brand, RoundedCornerShape(12.dp)).padding(4.dp) else Modifier.padding(4.dp)),
        ) { content() }
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) CfColors.brand else CfColors.textSecondary,
            textAlign = TextAlign.Center, modifier = Modifier.size(width = TILE, height = 16.dp))
    }
}

/** Karte „Ebenen bearbeiten“: Größe und Versatz des Vordergrunds. */
@Composable
fun LayerEditCard(state: AssetStudioUiState, onIntent: (AssetStudioIntent) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel),
        border = BorderStroke(CfSize.Hairline, CfColors.border)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringRes(R.string.assetstudio_edit_layers), style = MaterialTheme.typography.titleLarge)
            Text(stringRes(R.string.assetstudio_scale, (state.scale * PERCENT).roundToInt()), style = MaterialTheme.typography.titleMedium)
            Slider(value = state.scale, onValueChange = { onIntent(AssetStudioIntent.SetScale(it)) }, valueRange = 0.3f..1f)
            Text(stringRes(R.string.assetstudio_offset_x, (state.offsetX * PERCENT).roundToInt()), style = MaterialTheme.typography.titleMedium)
            Slider(value = state.offsetX, onValueChange = { onIntent(AssetStudioIntent.SetOffset(it, state.offsetY)) }, valueRange = -MAX_OFFSET..MAX_OFFSET)
            Text(stringRes(R.string.assetstudio_offset_y, (state.offsetY * PERCENT).roundToInt()), style = MaterialTheme.typography.titleMedium)
            Slider(value = state.offsetY, onValueChange = { onIntent(AssetStudioIntent.SetOffset(state.offsetX, it)) }, valueRange = -MAX_OFFSET..MAX_OFFSET)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CfChip(label = stringRes(R.string.assetstudio_reset_position), selected = false, onClick = { onIntent(AssetStudioIntent.SetOffset(0f, 0f)) })
            }
        }
    }
}

/** Auswahl des Ziels (Projekt, ZIP, Ordner). */
@Composable
fun ExportTargetRow(state: AssetStudioUiState, onIntent: (AssetStudioIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringRes(R.string.assetstudio_target), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportTarget.entries.forEach { t ->
                CfChip(
                    label = stringRes(
                        when (t) {
                            ExportTarget.PROJECT -> R.string.assetstudio_target_project
                            ExportTarget.ZIP -> R.string.assetstudio_target_zip
                            ExportTarget.FOLDER -> R.string.assetstudio_target_folder
                        },
                    ),
                    selected = state.exportTarget == t,
                    onClick = { onIntent(AssetStudioIntent.SetExportTarget(t)) },
                )
            }
        }
        Text(stringRes(R.string.assetstudio_target_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
    }
}

/** Beschriftung einer Maske. */
fun shapeLabel(shape: IconShape): Int = when (shape) {
    IconShape.CIRCLE -> R.string.assetstudio_shape_circle
    IconShape.SQUIRCLE -> R.string.assetstudio_shape_squircle
    IconShape.ROUNDED -> R.string.assetstudio_shape_rounded
    IconShape.SQUARE -> R.string.assetstudio_shape_square
    IconShape.TEARDROP -> R.string.assetstudio_shape_teardrop
}

private val LARGE: Dp = 160.dp
private val TILE: Dp = 64.dp
private val LEGACY_PAD: Dp = 6.dp
private val LEGACY_RADIUS: Dp = 6.dp
private val PLAY_RADIUS: Dp = 12.dp
private const val SAFE_ZONE = 66f / 108f
private const val PERCENT = 100f
private const val MAX_OFFSET = 0.25f
private val SAFE_ZONE_COLOR = Color(0xCCFF4081)
private val THEMED_BG = Color(0xFFD9E3FF)
private val THEMED_FG = Color(0xFF1B2B5C)
