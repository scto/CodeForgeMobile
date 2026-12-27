/**
 * Plugin: SVG-Studio – Export in Dateien: Vector Drawable (nach `res/drawable` des App-Moduls), Compose-ImageVector
 * (Kotlin-Datei), PNG in beliebiger Größe und PNG je Android-Dichte (`drawable-mdpi` … `drawable-xxxhdpi`).
 */
package com.codeforge.plugin.svgtools

import android.content.Context
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android-Dichte mit Faktor zu mdpi. */
enum class Density(val folder: String, val factor: Float) {
    MDPI("drawable-mdpi", 1f),
    HDPI("drawable-hdpi", 1.5f),
    XHDPI("drawable-xhdpi", 2f),
    XXHDPI("drawable-xxhdpi", 3f),
    XXXHDPI("drawable-xxxhdpi", 4f),
}

class SvgExporter(private val session: SvgSession, private val projectRoot: () -> String?) {

    /** `res`-Ordner des App-Moduls (app/src/main/res, sonst das erste Modul mit res), sonst `null`. */
    fun resDir(svgPath: String): File? {
        val root = projectRoot()?.let(::File)
        val preferred = root?.let { File(it, "app/src/main/res") }?.takeIf { it.isDirectory }
        val anyModule = root?.listFiles()?.asSequence()?.map { File(it, "src/main/res") }?.firstOrNull { it.isDirectory }
        // Liegt das SVG selbst in einem Modul, gewinnt dessen res.
        val own = generateSequence(File(svgPath).parentFile) { it.parentFile }
            .take(MAX_UP).map { File(it, "src/main/res") }.firstOrNull { it.isDirectory }
        return own ?: preferred ?: anyModule
    }

    /** Schreibt das Vector Drawable; Ergebnis ist der Pfad. */
    suspend fun saveVectorDrawable(svgPath: String, xml: String, name: String): String {
        val dir = resDir(svgPath)?.let { File(it, "drawable") } ?: File(svgPath).parentFile
        val file = File(dir, "$name.xml")
        session.write(file.absolutePath, xml)
        return file.absolutePath
    }

    /** Schreibt die ImageVector-Datei neben das SVG. */
    suspend fun saveImageVector(svgPath: String, kotlin: String, name: String): String {
        val file = File(File(svgPath).parentFile, "$name.kt")
        session.write(file.absolutePath, kotlin)
        return file.absolutePath
    }

    /** PNG in [pixels] (Breite × Höhe) neben das SVG (`name.png` bzw. `name@2x.png`). */
    suspend fun savePng(context: Context, svgPath: String, svg: String, pixels: Pair<Int, Int>, suffix: String): String {
        val bytes = SvgRaster.png(context, svg, pixels.first, pixels.second)
        val file = File(File(svgPath).parentFile, File(svgPath).nameWithoutExtension + suffix + ".png")
        withContext(Dispatchers.IO) { file.writeBytes(bytes) }
        return file.absolutePath
    }

    /** PNG je Dichte für [sizeDp] (Breite) nach `res/drawable-*`; Ergebnis ist die Zahl der Dateien. */
    suspend fun saveDensities(context: Context, svgPath: String, svg: String, sizeDp: Float, name: String): Int {
        val size = SvgEdits.size(svg) ?: SvgSize(sizeDp, sizeDp)
        val res = resDir(svgPath) ?: File(File(svgPath).parentFile, "res")
        var count = 0
        Density.entries.forEach { d ->
            val w = (sizeDp * d.factor).roundToInt().coerceAtLeast(1)
            val h = (w * size.height / size.width).roundToInt().coerceAtLeast(1)
            val bytes = SvgRaster.png(context, svg, w, h)
            withContext(Dispatchers.IO) { File(res, "${d.folder}/$name.png").apply { parentFile?.mkdirs() }.writeBytes(bytes) }
            count++
        }
        return count
    }

    private companion object {
        const val MAX_UP = 6
    }
}
