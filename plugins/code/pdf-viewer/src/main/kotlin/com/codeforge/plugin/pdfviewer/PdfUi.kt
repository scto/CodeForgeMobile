/**
 * Plugin: PDF-Viewer – Seiten untereinander, Zoom, Sprung zu Seite (Bildschirm und Datei-Vorschau).
 */
package com.codeforge.plugin.pdfviewer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** PDF-Ansicht für eine Datei. */
@Composable
fun PdfView(path: String, modifier: Modifier = Modifier) {
    var doc by remember(path) { mutableStateOf<PdfDocument?>(null) }
    var error by remember(path) { mutableStateOf<String?>(null) }
    var zoom by remember(path) { mutableFloatStateOf(1f) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    DisposableEffect(path) {
        val job = scope.launch {
            withContext(Dispatchers.IO) { runCatching { PdfDocument(File(path)) } }
                .onSuccess { doc = it }
                .onFailure { error = it.message ?: "PDF nicht lesbar" }
        }
        onDispose {
            job.cancel()
            doc?.close()
        }
    }
    val page by remember { derivedStateOf { list.firstVisibleItemIndex + 1 } }
    Column(modifier) {
        val d = doc
        CfPanelHeader(title = d?.let { "Seite $page / ${it.pageCount}" } ?: File(path).name) {
            CfIconButton(Icons.Filled.ZoomOut, "Verkleinern", { zoom = Zoom.next(zoom, up = false) })
            CfIconButton(Icons.Filled.ZoomIn, "Vergrößern", { zoom = Zoom.next(zoom, up = true) })
            PreviewThemeButton()
        }
        when {
            error != null -> CfEmptyState("PDF nicht lesbar", message = error, icon = Icons.Filled.PictureAsPdf)
            d == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            else -> BoxWithConstraints(Modifier.fillMaxSize().background(CfColors.canvas)) {
                val density = LocalDensity.current
                val viewport = with(density) { maxWidth.roundToPx() }
                val pageWidth = maxWidth * zoom
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(CfSpace.S),
                ) {
                    items(d.pageCount) { i -> PdfPage(d, i, Zoom.renderWidth(viewport, zoom), Modifier.width(pageWidth)) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(doc: PdfDocument, index: Int, widthPx: Int, modifier: Modifier) {
    val ratio by produceState(DEFAULT_RATIO, doc, index) { value = withContext(Dispatchers.IO) { doc.ratio(index) } }
    val bitmap by produceState<Bitmap?>(null, doc, index, widthPx) { value = withContext(Dispatchers.IO) { runCatching { doc.render(index, widthPx) }.getOrNull() } }
    // Dunkel: Seite invertiert (weißes Papier wird dunkel, Schrift hell); Automatisch und Hell zeigen das Original.
    val dark = PreviewTheme.mode == PreviewThemeMode.DARK
    Box(modifier.aspectRatio(1f / ratio).background(if (dark) Color.Black else Color.White), contentAlignment = Alignment.Center) {
        bitmap?.let {
            Image(
                it.asImageBitmap(),
                contentDescription = "Seite ${index + 1}",
                modifier = Modifier.fillMaxSize(),
                colorFilter = if (dark) InvertFilter else null,
            )
        }
            ?: Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
    }
}

private const val DEFAULT_RATIO = 1.414f

// Farben umkehren (RGB), Alpha bleibt.
private val InvertFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(
    androidx.compose.ui.graphics.ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

class PdfPreview : PluginPreview {
    override val id = "pdf"
    override val title = "PDF-Viewer"
    override val filePatterns = listOf("*.pdf")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) = PdfView(file.path, modifier.padding(0.dp))
}

class PdfScreen(private val current: () -> String?) : PluginScreen {
    override val id = ID
    override val title = "PDF"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val path = current()
        if (path == null) CfEmptyState("Keine PDF-Datei gewählt", modifier) else PdfView(path, modifier.fillMaxSize())
    }

    companion object {
        const val ID = "pdf"
    }
}
