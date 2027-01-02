// Plugin: Bilder-Galerie – Zustand, Suche im Projekt, Vorschaubilder (LRU im Speicher) und Aktionen.
package com.codeforge.plugin.imagegallery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand der Galerie. */
data class GalleryUi(
    val root: String? = null,
    val images: List<GalleryImage> = emptyList(),
    val scanning: Boolean = false,
    val selected: GalleryImage? = null,
    val message: String? = null,
)

/** Abmessungen eines Rasterbilds oder `null`. */
data class ImageInfo(val width: Int, val height: Int)

class GalleryState(
    private val scope: CoroutineScope,
    private val ide: IdeApi,
    /** Einstellung „Überall suchen“ (alle Ordner, auch build, .gradle, versteckte). */
    private val everywhere: () -> Boolean = { false },
) {
    private val _ui = MutableStateFlow(GalleryUi())
    val ui: StateFlow<GalleryUi> = _ui.asStateFlow()
    private var scanJob: Job? = null
    private val thumbs = object : LruCache<String, Bitmap>(THUMB_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Durchsucht das Projekt (beim Öffnen und auf Wunsch). */
    fun scan(root: String? = ide.files.projectRoot()) {
        scanJob?.cancel()
        if (root == null) {
            _ui.value = GalleryUi()
            return
        }
        _ui.update { it.copy(root = root, scanning = true) }
        scanJob = scope.launch {
            val all = everywhere()
            val images = withContext(Dispatchers.IO) {
                runCatching { Gallery.scan(File(root), everywhere = all) }.getOrDefault(emptyList())
            }
            _ui.update { if (it.root == root) it.copy(images = images, scanning = false) else it }
        }
    }

    fun select(image: GalleryImage?) = _ui.update { it.copy(selected = image) }

    /** Vorschaubild (höchstens [px] Kantenlänge) oder `null` für Vektoren und nicht lesbare Dateien. */
    suspend fun thumbnail(image: GalleryImage, px: Int): Bitmap? {
        if (!Gallery.isRaster(image.format)) return null
        val key = "${image.file.path}@$px"
        thumbs.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(image.file.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= px) sample *= 2
            BitmapFactory.decodeFile(image.file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }?.also { thumbs.put(key, it) }
    }

    /** Abmessungen (nur Kopf gelesen). */
    suspend fun info(image: GalleryImage): ImageInfo? = withContext(Dispatchers.IO) {
        if (!Gallery.isRaster(image.format)) return@withContext null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(image.file.path, o)
        if (o.outWidth > 0) ImageInfo(o.outWidth, o.outHeight) else null
    }

    /** Fügt die Referenz des Bilds an der Cursorposition der aktiven Datei ein. */
    fun insertReference(image: GalleryImage) {
        scope.launch {
            val snap = ide.editor.snapshot()
            val path = snap.path
            if (path == null) {
                _ui.update { it.copy(message = "Keine Datei im Editor geöffnet") }
                return@launch
            }
            val lang = when (File(path).extension) {
                "kt", "kts" -> "kotlin"
                "java" -> "java"
                else -> null
            }
            val ref = Gallery.referenceFor(image, lang)
            val at = snap.caret.coerceIn(0, snap.text.length)
            val ok = ide.editor.applyEdits(path, listOf(IdeTextEdit(at, at, ref)))
            _ui.update { it.copy(message = if (ok) "Eingefügt: $ref" else "Einfügen nicht möglich") }
        }
    }

    /** Öffnet SVG/XML im Editor. */
    fun openInEditor(image: GalleryImage) {
        scope.launch { ide.editor.open(image.file.absolutePath) }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    private companion object {
        const val THUMB_CACHE_BYTES = 24 * 1024 * 1024
    }
}
