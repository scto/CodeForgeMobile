/**
 * Plugin: Medien-Viewer – Wiedergabe mit VideoView/MediaController und Angaben aus MediaMetadataRetriever.
 */
package com.codeforge.plugin.mediaviewer

import android.media.MediaMetadataRetriever
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun info(path: String): List<Pair<String, String>> = runCatching {
    MediaMetadataRetriever().run {
        try {
            setDataSource(path)
            fun m(key: Int) = extractMetadata(key)?.takeIf { it.isNotBlank() }
            listOfNotNull(
                m(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { "Titel" to it },
                m(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { "Interpret" to it },
                m(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { "Dauer" to Media.duration(it) },
                m(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.let { w ->
                    "Auflösung" to "$w × ${m(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)}"
                },
                m(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { "Bitrate" to Media.bitrate(it) },
                m(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { "Typ" to it },
            )
        } finally {
            release()
        }
    }
}.getOrDefault(emptyList())

@Composable
fun MediaView(path: String, modifier: Modifier = Modifier) {
    val details by produceState(emptyList<Pair<String, String>>(), path) { value = withContext(Dispatchers.IO) { info(path) } }
    val video = Media.isVideo(path)
    Column(modifier) {
        CfPanelHeader(title = File(path).name)
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoPath(path)
                    setOnPreparedListener { controller.show(0) }
                }
            },
            onRelease = { it.stopPlayback() },
            modifier = Modifier.fillMaxWidth().height(if (video) VIDEO_HEIGHT.dp else AUDIO_HEIGHT.dp).padding(CfSpace.S),
        )
        if (!video) Text("Audio – Steuerung über die Leiste", color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
        details.forEach { (k, v) -> CfListRow(title = v, subtitle = k) }
    }
}

private const val VIDEO_HEIGHT = 260
private const val AUDIO_HEIGHT = 72

class MediaPreview : PluginPreview {
    override val id = "media"
    override val title = "Medien-Viewer"
    override val filePatterns = listOf("*.{" + (Media.AUDIO + Media.VIDEO).joinToString(",") + "}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) = MediaView(file.path, modifier)
}

class MediaScreen(private val current: () -> String?) : PluginScreen {
    override val id = ID
    override val title = "Medien"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val path = current()
        if (path == null) CfEmptyState("Keine Mediendatei gewählt", modifier, icon = Icons.Filled.Movie) else MediaView(path, modifier.fillMaxSize())
    }

    companion object {
        const val ID = "media"
    }
}
