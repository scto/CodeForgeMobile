/**
 * Plugin: Bilder-Galerie – Seitenleiste (Raster mit Suche und Format-Chips) und Bildschirm (große Vorschau, Angaben,
 * Pfad kopieren, Referenz einfügen). UI3-Bausteine aus :libs:ui3-kit.
 */
package com.codeforge.plugin.imagegallery

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

/** Seitenleiste „Bilder“. */
class GallerySidebar(private val state: GalleryState) : PluginSidebarView {
    override val id = "image-gallery"
    override val title = "Bilder"
    override val icon: ImageVector = Icons.Filled.Collections

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        var query by rememberSaveable { mutableStateOf("") }
        var formats by rememberSaveable { mutableStateOf(setOf<String>()) }
        LaunchedEffect(scope.projectRoot) { if (ui.root != scope.projectRoot) state.scan(scope.projectRoot) }
        val available = remember(ui.images) { Gallery.formatsIn(ui.images) }
        val hits = remember(ui.images, formats, query) { Gallery.filter(ui.images, formats, query) }
        Column(modifier) {
            CfPanelHeader(title = "Bilder") {
                CfIconButton(Icons.Filled.Refresh, "Neu durchsuchen", { state.scan(scope.projectRoot) })
            }
            CfSearchField(query, { query = it }, "Bilder suchen", Icons.Filled.Search, Modifier.padding(horizontal = CfSpace.L))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                available.forEach { f ->
                    CfChip(f.uppercase(), selected = f in formats, onClick = { formats = if (f in formats) formats - f else formats + f })
                }
            }
            if (ui.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                !ui.scanning && ui.images.isEmpty() -> CfEmptyState("Keine Bilder", message = "Im Projekt wurden keine Bilddateien gefunden.", icon = Icons.Filled.Collections)
                hits.isEmpty() -> CfEmptyState("Keine Treffer", message = "Suche oder Format-Filter anpassen.")
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(TILE.dp),
                    contentPadding = PaddingValues(CfSpace.S),
                    horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
                    verticalArrangement = Arrangement.spacedBy(CfSpace.Xs),
                ) {
                    items(hits, key = { it.relativePath }) { img ->
                        Tile(img, state) {
                            state.select(img)
                            scope.openScreen(GalleryScreen.ID)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(image: GalleryImage, state: GalleryState, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(CfSpace.Xs), horizontalAlignment = Alignment.CenterHorizontally) {
        Preview(image, state, THUMB_PX, Modifier.fillMaxWidth().aspectRatio(1f))
        Text(
            image.file.name,
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
}

@Composable
private fun Preview(image: GalleryImage, state: GalleryState, px: Int, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(null, image.file.path, px) { value = state.thumbnail(image, px) }
    Box(modifier.clip(RoundedCornerShape(CfSpace.S)).background(CfColors.elevated), contentAlignment = Alignment.Center) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp.asImageBitmap(), contentDescription = image.file.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Image, contentDescription = null, tint = CfColors.textSecondary, modifier = Modifier.size(ICON.dp))
                Text(image.format.uppercase(), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            }
        }
    }
}

/** Bildschirm mit großer Vorschau und Aktionen. */
class GalleryScreen(private val state: GalleryState) : PluginScreen {
    override val id = ID
    override val title = "Bild"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val image = ui.selected
        val clipboard = LocalClipboardManager.current
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (image == null) {
                CfEmptyState("Kein Bild gewählt", message = "Ein Bild in der Seitenleiste „Bilder“ antippen.", icon = Icons.Filled.Collections)
                return@Column
            }
            val info by produceState<ImageInfo?>(null, image.file.path) { value = state.info(image) }
            Preview(image, state, LARGE_PX, Modifier.fillMaxWidth().aspectRatio(1f).padding(CfSpace.L))
            CfListRow(title = image.file.name, subtitle = image.folder.ifEmpty { "/" })
            CfListRow(
                title = listOfNotNull(info?.let { "${it.width} × ${it.height} px" }, Gallery.size(image.size), image.format.uppercase())
                    .joinToString(" · "),
                subtitle = Gallery.referenceFor(image, "kotlin").takeIf { it.startsWith("R.") }?.let { "$it · ${Gallery.referenceFor(image, null)}" },
            )
            ui.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
            }
            Row(Modifier.padding(CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Referenz einfügen", onClick = { state.insertReference(image) })
                CfSecondaryButton("Pfad kopieren", onClick = { clipboard.setText(AnnotatedString(image.relativePath)) })
            }
            Row(Modifier.padding(horizontal = CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                if (!Gallery.isRaster(image.format)) CfSecondaryButton("Im Editor öffnen", onClick = { state.openInEditor(image) })
                CfSecondaryButton("Zurück", onClick = { scope.close() })
            }
        }
    }

    companion object {
        const val ID = "image"
    }
}

private const val TILE = 88
private const val THUMB_PX = 192
private const val LARGE_PX = 1024
private const val ICON = 28
