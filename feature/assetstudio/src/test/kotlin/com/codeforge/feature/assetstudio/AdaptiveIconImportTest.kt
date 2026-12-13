package com.codeforge.feature.assetstudio

import com.codeforge.feature.assetstudio.logic.AdaptiveIconImport
import com.codeforge.feature.assetstudio.logic.AssetFilePlanner
import com.codeforge.feature.assetstudio.logic.BackgroundSource
import com.codeforge.feature.assetstudio.logic.ForegroundSource
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveIconImportTest {

    private val ns = """xmlns:android="http://schemas.android.com/apk/res/android""""
    private val vector = """<vector $ns android:width="24dp" android:height="24dp" android:viewportWidth="24" """ +
        """android:viewportHeight="24"><path android:fillColor="#FFFFFF" android:pathData="M0,0h24v24h-24z"/></vector>"""
    private val inset = """<inset $ns android:drawable="@drawable/fg" android:insetLeft="20%" android:insetTop="20%" """ +
        """android:insetRight="20%" android:insetBottom="20%"/>"""
    private val colors = """<resources><color name="brand">#3DDC84</color><color name="bg">@color/brand</color></resources>"""

    private fun res(): File {
        val res = Files.createTempDirectory("res").toFile()
        fun put(path: String, text: String) = File(res, path).run {
            parentFile?.mkdirs()
            writeText(text)
        }
        put("values/colors.xml", colors)
        put("drawable/fg.xml", vector)
        put("drawable/ic_launcher_foreground.xml", inset)
        put("drawable/mono.xml", vector)
        File(res, "mipmap-xxhdpi").mkdirs()
        File(res, "mipmap-xxhdpi/bg_img.png").writeBytes(byteArrayOf(1, 2, 3))
        return res
    }

    private fun adaptive(bg: String) = """<adaptive-icon $ns><background android:drawable="$bg"/>""" +
        """<foreground android:drawable="@drawable/ic_launcher_foreground"/>""" +
        """<monochrome android:drawable="@drawable/mono"/></adaptive-icon>"""

    @Test
    fun resolvesColorInsetMono() {
        val r = AdaptiveIconImport.resolve(adaptive("@color/bg"), res())!!
        assertEquals(AdaptiveIconImport.Layer.Solid(0xFF3DDC84.toInt()), r.background)
        val fg = r.foreground as AdaptiveIconImport.Layer.VectorXml
        assertEquals("fg.xml", fg.file.name)
        assertEquals(0.6f, fg.scale, 0.001f)
        assertTrue(r.monochrome is AdaptiveIconImport.Layer.VectorXml)
    }

    @Test
    fun resolvesRasterBackground() {
        val r = AdaptiveIconImport.resolve(adaptive("@mipmap/bg_img"), res())!!
        assertTrue(r.background is AdaptiveIconImport.Layer.Raster)
        assertEquals(null, AdaptiveIconImport.resolve(vector, res()))
    }

    @Test
    fun plansVectorBackground() {
        val files = AssetFilePlanner.planAdaptiveIcon(
            "ic_app",
            ForegroundSource.VectorXml(vector),
            BackgroundSource.VectorXml(vector),
            0.6f,
            vector,
        )
        val paths = files.map { it.relativePath }
        assertTrue("drawable/ic_app_background.xml" in paths && "drawable/ic_app_monochrome.xml" in paths)
        assertTrue(paths.none { it.startsWith("values/") })
        val xml = files.first { it.relativePath == "mipmap-anydpi-v26/ic_app.xml" }.bytes.toString(Charsets.UTF_8)
        assertTrue(xml.contains("@drawable/ic_app_background") && xml.contains("@drawable/ic_app_monochrome"))
    }
}
