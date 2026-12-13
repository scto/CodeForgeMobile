package com.codeforge.feature.assetstudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.feature.assetstudio.logic.AdaptiveIconImport
import com.codeforge.feature.assetstudio.logic.AdaptiveSetImport
import com.codeforge.feature.assetstudio.logic.AssetFilePlanner
import com.codeforge.feature.assetstudio.logic.BackgroundSource
import com.codeforge.feature.assetstudio.logic.IconRenderer
import com.codeforge.feature.assetstudio.logic.SvgToVector
import com.codeforge.feature.assetstudio.logic.VectorXmlReader
import java.io.ByteArrayOutputStream
import java.io.File

/** Lädt Ebenen (Bild, Vektor-XML, vorhandenes Adaptive Icon) aus Dateiwähler-URIs oder dem Projekt. Blockierend (IO). */
internal class StudioLayerLoader(private val context: Context) {

    fun readUri(uriString: String): Pair<String, ByteArray> {
        val uri = Uri.parse(uriString)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("empty")
        return uri.lastPathSegment.orEmpty().substringAfterLast('/') to bytes
    }

    /** Bild (auf höchstens 1024 px verkleinert) als PNG-Quelle. */
    fun raster(label: String, bytes: ByteArray): StudioSource.Raster {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PX) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("decode")
        val png = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        return StudioSource.Raster(label, png, bmp.asImageBitmap())
    }

    /** Vektor-XML oder SVG (wird umgewandelt) als Vektorquelle (verlustfrei exportierbar). */
    fun vector(label: String, xml: String): StudioSource.Vector {
        val text = if (SvgToVector.isSvg(xml)) SvgToVector.convert(xml)?.xml ?: error(Res.string(R.string.assetstudio_xml_unsupported)) else xml
        val vector = VectorXmlReader.parse(text) ?: error(Res.string(R.string.assetstudio_xml_unsupported))
        return StudioSource.Vector(label, vector, text)
    }

    /** Bild oder SVG (an Inhalt erkannt). */
    fun imageOrSvg(label: String, bytes: ByteArray): StudioSource {
        val head = bytes.copyOf(minOf(bytes.size, SNIFF)).toString(Charsets.UTF_8)
        return if (SvgToVector.isSvg(head)) vector(label, bytes.toString(Charsets.UTF_8)) else raster(label, bytes)
    }

    /** Gemeinsam gewählte Launcher-Dateien (siehe [AdaptiveSetImport]). */
    fun importSet(uriStrings: List<String>, rootPath: String): Pair<Imported, List<String>> {
        val picked = uriStrings.map { readUri(it) }.map { (n, b) -> AdaptiveSetImport.Picked(n, b.toString(Charsets.UTF_8)) }
        val resDir = rootPath.takeIf { it.isNotEmpty() }?.let { AssetFilePlanner.findResDir(File(it)) }
        val result = AdaptiveSetImport.resolve(picked, resDir) ?: error(Res.string(R.string.assetstudio_set_invalid))
        return toImported(result.iconName, result.layers) to result.missing
    }

    /** Ergebnis eines Imports: Werte für den Zustand. */
    data class Imported(
        val name: String,
        val foreground: StudioSource?,
        val scale: Float?,
        val backgroundArgb: Int?,
        val backgroundLayer: StudioSource?,
        val monochrome: StudioSource.Vector?,
    )

    /** Übernimmt ein `<adaptive-icon>`; Ebenen werden im `res`-Ordner von [rootPath] aufgelöst. */
    fun importAdaptive(name: String, xml: String, rootPath: String): Imported {
        val resDir = AssetFilePlanner.findResDir(File(rootPath)) ?: error(Res.string(R.string.assetstudio_no_res))
        val result = AdaptiveIconImport.resolve(xml, resDir) ?: error(Res.string(R.string.assetstudio_adaptive_invalid))
        return toImported(name, result)
    }

    private fun toImported(name: String, result: AdaptiveIconImport.Result): Imported {
        val fg = result.foreground?.let(::toSource)
        val fgScale = when (val f = result.foreground) {
            is AdaptiveIconImport.Layer.VectorXml -> f.scale
            is AdaptiveIconImport.Layer.Raster -> f.scale
            else -> null
        }
        val bg = result.background
        val mono = (result.monochrome as? AdaptiveIconImport.Layer.VectorXml)
            ?.takeIf { it.file != (result.foreground as? AdaptiveIconImport.Layer.VectorXml)?.file }
            ?.let { vector(it.file.name, it.xml) }
        return Imported(
            name = name,
            foreground = fg,
            scale = fgScale,
            backgroundArgb = (bg as? AdaptiveIconImport.Layer.Solid)?.argb,
            backgroundLayer = bg?.takeIf { it !is AdaptiveIconImport.Layer.Solid }?.let(::toSource),
            monochrome = mono,
        )
    }

    /** `mipmap-anydpi-v26/ic_launcher.xml` des Projekts. */
    fun projectLauncher(rootPath: String): Pair<String, String> {
        val resDir = AssetFilePlanner.findResDir(File(rootPath)) ?: error(Res.string(R.string.assetstudio_no_res))
        val file = File(resDir, "mipmap-anydpi-v26/ic_launcher.xml").takeIf { it.isFile }
            ?: File(resDir, "mipmap-anydpi/ic_launcher.xml").takeIf { it.isFile }
            ?: error(Res.string(R.string.assetstudio_no_launcher))
        return "ic_launcher" to file.readText()
    }

    private fun toSource(layer: AdaptiveIconImport.Layer): StudioSource? = when (layer) {
        is AdaptiveIconImport.Layer.VectorXml -> vector(layer.file.name, layer.xml)
        is AdaptiveIconImport.Layer.Raster -> raster(layer.file.name, layer.file.readBytes())
        is AdaptiveIconImport.Layer.Solid -> null
    }

    companion object {
        private const val MAX_PX = 1024
        private const val SNIFF = 4096

        /** Hintergrund-Ebene für die XML-Dateien. */
        fun backgroundSource(state: AssetStudioUiState): BackgroundSource = when (val bg = state.backgroundLayer) {
            is StudioSource.Raster -> BackgroundSource.Png(bg.png)
            is StudioSource.Vector -> BackgroundSource.VectorXml(bg.originalXml ?: com.codeforge.feature.assetstudio.logic.VectorXmlWriter.toXml(bg.vector, null))
            null -> BackgroundSource.Solid(state.backgroundArgb)
        }

        /** Hintergrund für die Legacy-PNGs. */
        fun backgroundRender(state: AssetStudioUiState): IconRenderer.Background = when (val bg = state.backgroundLayer) {
            is StudioSource.Raster -> IconRenderer.Background.Raster(bg.image)
            is StudioSource.Vector -> IconRenderer.Background.Vector(bg.vector)
            null -> IconRenderer.Background.Solid(state.backgroundArgb)
        }
    }
}
