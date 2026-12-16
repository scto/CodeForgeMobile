package com.codeforge.feature.assetstudio.ui

import com.codeforge.feature.assetstudio.logic.IconPlatform
import androidx.compose.foundation.horizontalScroll

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.Card
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TopAppBarDefaults
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSwitchRow
import com.codeforge.ui3.CfColors
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.assetstudio.AssetStudioEffect
import com.codeforge.feature.assetstudio.AssetStudioIntent
import com.codeforge.feature.assetstudio.AssetStudioUiState
import com.codeforge.feature.assetstudio.AssetStudioViewModel
import com.codeforge.feature.assetstudio.StudioMode
import com.codeforge.feature.assetstudio.IconOutput
import com.codeforge.feature.assetstudio.ManifestOffer
import com.codeforge.feature.assetstudio.StudioSource
import com.codeforge.feature.assetstudio.logic.IconRenderer
import com.codeforge.feature.assetstudio.logic.IconShape

/** Route des Asset-Studios. */
@Composable
fun AssetStudioRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: AssetStudioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.onIntent(AssetStudioIntent.ImageChosen(it.toString())) }
    }
    val pickXml = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.onIntent(AssetStudioIntent.XmlChosen(it.toString())) }
    }
    val pickLayer = rememberLayerPicker(viewModel::onIntent)

    state.manifestOffer?.let { ManifestOfferDialog(it, viewModel::onIntent) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it is AssetStudioEffect.Message) snackbar.showSnackbar(it.text) }
    }
    LaunchedEffect(viewModel) { if (viewModel.launchPickerOnStart) pickImage.launch(IMAGE_MIME) }

    if (state.showM3Picker) {
        M3IconPicker(
            onPick = { viewModel.onIntent(AssetStudioIntent.M3Chosen(it)) },
            onPickRepo = { repo, icon -> viewModel.onIntent(AssetStudioIntent.RepoIconChosen(repo, icon)) },
            onBack = { viewModel.onIntent(AssetStudioIntent.ShowM3Picker(false)) },
            modifier = modifier,
        )
    } else {
        AssetStudioScreen(
            state = state,
            snackbar = snackbar,
            onIntent = viewModel::onIntent,
            onBack = onBack,
            onPickImage = { pickImage.launch(IMAGE_MIME) },
            onPickXml = { pickXml.launch(ANY_MIME) },
            onPickLayer = pickLayer,
            modifier = modifier,
        )
    }
}

// Dateiwähler für Ebenen und den XML-/SVG-Satz (Mehrfachauswahl).
@Composable
private fun rememberLayerPicker(onIntent: (AssetStudioIntent) -> Unit): (LayerPick) -> Unit {
    var pickTarget by remember { mutableStateOf(LayerPick.BACKGROUND_IMAGE) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val u = uri?.toString() ?: return@rememberLauncherForActivityResult
        onIntent(
            when (pickTarget) {
                LayerPick.FOREGROUND_XML -> AssetStudioIntent.ForegroundXmlChosen(u)
                LayerPick.BACKGROUND_IMAGE -> AssetStudioIntent.BackgroundImageChosen(u)
                LayerPick.BACKGROUND_XML -> AssetStudioIntent.BackgroundXmlChosen(u)
                LayerPick.MONOCHROME_XML -> AssetStudioIntent.MonochromeXmlChosen(u)
                LayerPick.ADAPTIVE_XML, LayerPick.SET -> AssetStudioIntent.AdaptiveXmlChosen(u)
            }
        )
    }
    val multiple = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) onIntent(AssetStudioIntent.AdaptiveSetChosen(uris.map { it.toString() }))
    }
    return { target ->
        if (target == LayerPick.SET) {
            multiple.launch(ANY_MIME)
        } else {
            pickTarget = target
            single.launch(if (target == LayerPick.BACKGROUND_IMAGE) IMAGE_MIME else ANY_MIME)
        }
    }
}

/** Bildschirm des Asset-Studios mit Vorschau und Optionen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetStudioScreen(
    state: AssetStudioUiState,
    snackbar: SnackbarHostState,
    onIntent: (AssetStudioIntent) -> Unit,
    onBack: () -> Unit,
    onPickImage: () -> Unit,
    onPickXml: () -> Unit,
    modifier: Modifier = Modifier,
    onPickLayer: (LayerPick) -> Unit = {},
) {
    val isIcon = state.mode == StudioMode.ICON
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                expandedHeight = CfSize.Bar,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CfColors.panel),
                title = { Text(stringRes(R.string.assetstudio_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringRes(R.string.common_zurueck))
                    }
                },
            )
        },
        bottomBar = {
            Button(
                onClick = { onIntent(AssetStudioIntent.Generate) },
                enabled = !state.isWorking,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                if (state.isWorking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(stringRes(R.string.assetstudio_generate))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isIcon, onClick = { onIntent(AssetStudioIntent.SetMode(StudioMode.ICON)) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text(stringRes(R.string.assetstudio_mode_icon)) }
                SegmentedButton(
                    selected = !isIcon, onClick = { onIntent(AssetStudioIntent.SetMode(StudioMode.DRAWABLE)) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text(stringRes(R.string.assetstudio_mode_drawable)) }
            }

            PreviewCard(state)

            if (isIcon) LayersCard(state, onIntent, onPickLayer)

            if (isIcon) OutputCard(state, onIntent)

            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringRes(R.string.assetstudio_source), style = MaterialTheme.typography.titleLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onPickImage, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringRes(R.string.assetstudio_select_image), textAlign = TextAlign.Center)
                        }
                        OutlinedButton(onClick = onPickXml, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringRes(R.string.assetstudio_load_xml))
                        }
                    }
                    OutlinedButton(onClick = { onIntent(AssetStudioIntent.ShowM3Picker(true)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringRes(R.string.assetstudio_m3_icons))
                    }
                    Text(
                        state.source?.let { stringRes(R.string.assetstudio_source_selected, it.label) }
                            ?: stringRes(R.string.assetstudio_source_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = CfColors.textSecondary,
                    )
                }
            }

            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringRes(if (isIcon) R.string.assetstudio_icon_settings else R.string.assetstudio_drawable_settings),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = { onIntent(AssetStudioIntent.SetName(it)) },
                        label = { Text(stringRes(R.string.assetstudio_icon_name)) },
                        singleLine = true,
                        isError = !state.nameValid,
                        supportingText = if (!state.nameValid) ({ Text(stringRes(R.string.assetstudio_name_invalid)) }) else null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isIcon) {
                        Text(stringRes(R.string.assetstudio_shape), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconShape.entries.forEach { shape ->
                                CfChip(
                                    label = stringRes(shapeLabel(shape)),
                                    selected = state.shape == shape,
                                    onClick = { onIntent(AssetStudioIntent.SetShape(shape)) },
                                )
                            }
                        }
                        Text(stringRes(R.string.assetstudio_background), style = MaterialTheme.typography.titleMedium)
                        if (state.backgroundLayer == null) {
                            ColorPickRow(state.backgroundArgb, onColor = { onIntent(AssetStudioIntent.SetBackground(it)) })
                        }
                        Text(stringRes(R.string.assetstudio_scale, (state.scale * 100).toInt()), style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = state.scale,
                            onValueChange = { onIntent(AssetStudioIntent.SetScale(it)) },
                            valueRange = 0.3f..1f,
                        )
                    }
                    if (state.source is StudioSource.Vector) {
                        Text(stringRes(R.string.assetstudio_icon_color), style = MaterialTheme.typography.titleMedium)
                        ColorPickRow(
                            argb = state.tintArgb ?: 0xFF000000.toInt(),
                            onColor = { onIntent(AssetStudioIntent.SetTint(it)) },
                            trailing = {
                                CfChip(
                                    label = stringRes(R.string.assetstudio_original_colors),
                                    selected = state.tintArgb == null,
                                    onClick = { onIntent(AssetStudioIntent.SetTint(null)) },
                                )
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

private fun platformLabel(platform: IconPlatform): Int = when (platform) {
    IconPlatform.IOS -> R.string.assetstudio_platform_ios
    IconPlatform.MACOS -> R.string.assetstudio_platform_macos
    IconPlatform.WINDOWS -> R.string.assetstudio_platform_windows
    IconPlatform.WEB -> R.string.assetstudio_platform_web
}

private fun shapeLabel(shape: IconShape): Int = when (shape) {
    IconShape.CIRCLE -> R.string.assetstudio_shape_circle
    IconShape.SQUARE -> R.string.assetstudio_shape_square
    IconShape.ROUNDED -> R.string.assetstudio_shape_rounded
}

private fun IconShape.toComposeShape(): Shape = when (this) {
    IconShape.CIRCLE -> CircleShape
    IconShape.SQUARE -> RectangleShape
    IconShape.ROUNDED -> RoundedCornerShape(22)
}

@Composable
private fun PreviewCard(state: AssetStudioUiState) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringRes(R.string.assetstudio_preview), style = MaterialTheme.typography.titleLarge)
            val isIcon = state.mode == StudioMode.ICON
            val shape = if (isIcon) state.shape.toComposeShape() else RoundedCornerShape(22)
            val bg = if (isIcon) Color(state.backgroundArgb) else CfColors.elevated
            val zoom = if (isIcon && state.fullBleed) IconRenderer.ADAPTIVE_ZOOM else 1f
            Box(
                modifier = Modifier.size(120.dp).clip(shape).background(bg).graphicsLayer { scaleX = zoom; scaleY = zoom },
                contentAlignment = Alignment.Center,
            ) {
                if (isIcon) {
                    when (val layer = state.backgroundLayer) {
                        is StudioSource.Raster -> Image(bitmap = layer.image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        is StudioSource.Vector -> Image(painter = rememberVectorPainter(layer.vector), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                        null -> Unit
                    }
                }
                val inner = Modifier.fillMaxSize(if (isIcon) state.scale else 0.8f)
                when (val s = state.source) {
                    is StudioSource.Raster -> Image(bitmap = s.image, contentDescription = null, contentScale = ContentScale.Fit, modifier = inner)
                    is StudioSource.Vector -> Image(
                        painter = rememberVectorPainter(s.vector),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = state.tintArgb?.let { ColorFilter.tint(Color(it)) },
                        modifier = inner,
                    )
                    null -> Unit
                }
            }
            Text("120dp × 120dp", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ManifestOfferDialog(offer: ManifestOffer, onIntent: (AssetStudioIntent) -> Unit) {
    CfDialog(
        title = stringRes(R.string.assetstudio_manifest_title),
        confirmLabel = stringRes(R.string.assetstudio_manifest_apply),
        onConfirm = { onIntent(AssetStudioIntent.ApplyManifest) },
        onDismiss = { onIntent(AssetStudioIntent.DismissManifest) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Text(
            stringRes(
                R.string.assetstudio_manifest_text,
                offer.iconName,
                "src/" + offer.manifestPath.substringAfterLast("/src/"),
                offer.currentIcon ?: stringRes(R.string.assetstudio_manifest_none),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun OutputCard(state: AssetStudioUiState, onIntent: (AssetStudioIntent) -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringRes(R.string.assetstudio_output), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CfChip(
                    label = stringRes(R.string.assetstudio_output_adaptive),
                    selected = state.output == IconOutput.ADAPTIVE_AND_PNG,
                    onClick = { onIntent(AssetStudioIntent.SetOutput(IconOutput.ADAPTIVE_AND_PNG)) },
                )
                CfChip(
                    label = stringRes(R.string.assetstudio_output_png),
                    selected = state.output == IconOutput.PNG_ONLY,
                    onClick = { onIntent(AssetStudioIntent.SetOutput(IconOutput.PNG_ONLY)) },
                )
            }
            CfSwitchRow(
                title = stringRes(R.string.assetstudio_playstore),
                checked = state.playStore,
                onCheckedChange = { onIntent(AssetStudioIntent.SetPlayStore(it)) },
            )
            Text(stringRes(R.string.assetstudio_output_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            Text(stringRes(R.string.assetstudio_platforms), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconPlatform.entries.forEach { p ->
                    CfChip(
                        label = stringRes(platformLabel(p)),
                        selected = p in state.platforms,
                        onClick = { onIntent(AssetStudioIntent.TogglePlatform(p)) },
                    )
                }
            }
            Text(stringRes(R.string.assetstudio_platforms_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

/** Ziel eines Dateiwählers für Ebenen. */
enum class LayerPick { FOREGROUND_XML, BACKGROUND_IMAGE, BACKGROUND_XML, MONOCHROME_XML, ADAPTIVE_XML, SET }

@Composable
private fun LayersCard(state: AssetStudioUiState, onIntent: (AssetStudioIntent) -> Unit, onPickLayer: (LayerPick) -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = CfColors.panel), border = BorderStroke(CfSize.Hairline, CfColors.border)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringRes(R.string.assetstudio_layers), style = MaterialTheme.typography.titleLarge)
            Text(stringRes(R.string.assetstudio_layers_hint_v2), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            LayerRow(
                title = stringRes(R.string.assetstudio_layer_foreground),
                current = state.source?.takeIf { state.fullBleed }?.label
                    ?: state.source?.let { stringRes(R.string.assetstudio_layer_foreground_motif, it.label) }
                    ?: stringRes(R.string.assetstudio_layer_none),
                onImage = null,
                onXml = { onPickLayer(LayerPick.FOREGROUND_XML) },
                onClear = state.source?.let { { onIntent(AssetStudioIntent.ClearForeground) } },
            )
            LayerRow(
                title = stringRes(R.string.assetstudio_layer_background),
                current = state.backgroundLayer?.label ?: stringRes(R.string.assetstudio_layer_color),
                onImage = { onPickLayer(LayerPick.BACKGROUND_IMAGE) },
                onXml = { onPickLayer(LayerPick.BACKGROUND_XML) },
                onClear = state.backgroundLayer?.let { { onIntent(AssetStudioIntent.ClearBackgroundLayer) } },
            )
            LayerRow(
                title = stringRes(R.string.assetstudio_layer_monochrome),
                current = state.monochrome?.label ?: stringRes(R.string.assetstudio_layer_from_foreground),
                onImage = null,
                onXml = { onPickLayer(LayerPick.MONOCHROME_XML) },
                onClear = state.monochrome?.let { { onIntent(AssetStudioIntent.ClearMonochrome) } },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringRes(R.string.assetstudio_layer_adaptive), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringRes(R.string.assetstudio_layer_adaptive_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CfChip(label = stringRes(R.string.assetstudio_import_adaptive), selected = false, onClick = { onPickLayer(LayerPick.ADAPTIVE_XML) })
                    CfChip(label = stringRes(R.string.assetstudio_import_project), selected = false, onClick = { onIntent(AssetStudioIntent.ImportProjectLauncher) })
                }
            }
            CfPrimaryButton(
                text = stringRes(R.string.assetstudio_import_set),
                onClick = { onPickLayer(LayerPick.SET) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringRes(R.string.assetstudio_import_set_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun LayerRow(title: String, current: String, onImage: (() -> Unit)?, onXml: () -> Unit, onClear: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(current, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onImage != null) CfChip(label = stringRes(R.string.assetstudio_layer_image), selected = false, onClick = onImage)
            CfChip(label = stringRes(R.string.assetstudio_layer_vector_svg), selected = false, onClick = onXml)
            if (onClear != null) CfChip(label = stringRes(R.string.assetstudio_layer_clear), selected = false, onClick = onClear)
        }
    }
}

private const val IMAGE_MIME = "image/*"
private const val ANY_MIME = "*/*"
