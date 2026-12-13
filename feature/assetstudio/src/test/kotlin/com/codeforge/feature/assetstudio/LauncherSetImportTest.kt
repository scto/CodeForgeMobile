package com.codeforge.feature.assetstudio

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import com.codeforge.feature.assetstudio.logic.AdaptiveIconImport
import com.codeforge.feature.assetstudio.logic.AdaptiveSetImport
import com.codeforge.feature.assetstudio.logic.ManifestIconPatcher
import com.codeforge.feature.assetstudio.logic.SvgToVector
import com.codeforge.feature.assetstudio.logic.VectorXmlReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherSetImportTest {

    private val set = listOf("ic_launcher.xml", "ic_launcher_background.xml", "ic_launcher_foreground.xml", "ic_launcher_monochrome.xml")
        .map { AdaptiveSetImport.Picked("e8702a49-$it", res(it)) }

    private fun res(name: String) = javaClass.classLoader!!.getResource("launcher/$name")!!.readText()

    @Test
    fun resolvesPickedSet() {
        val result = AdaptiveSetImport.resolve(set, resDir = null)
        assertNotNull(result)
        result!!
        assertEquals("ic_launcher", result.iconName)
        assertTrue(result.missing.isEmpty())
        assertTrue(result.layers.foreground is AdaptiveIconImport.Layer.VectorXml)
        assertTrue(result.layers.background is AdaptiveIconImport.Layer.VectorXml)
        assertTrue((result.layers.monochrome as AdaptiveIconImport.Layer.VectorXml).xml.contains("Themed Icons"))
    }

    @Test
    fun resolvesByFileName() {
        val result = AdaptiveSetImport.resolve(set.drop(1), resDir = null)!!
        assertEquals("ic_launcher", result.iconName)
        assertTrue(result.layers.background is AdaptiveIconImport.Layer.VectorXml)
    }

    @Test
    fun reportsMissingReferences() {
        val result = AdaptiveSetImport.resolve(set.filterNot { it.fileName.endsWith("monochrome.xml") }, resDir = null)!!
        assertEquals(listOf("@drawable/ic_launcher_monochrome"), result.missing)
    }

    @Test
    fun readsGradientsAndGroups() {
        val vector = VectorXmlReader.parse(res("ic_launcher_foreground.xml"))
        assertNotNull(vector)
        val outer = vector!!.root[0] as VectorGroup
        assertEquals(0.66f, outer.scaleX, 0.001f)
        val bracket = outer[1] as VectorPath
        assertTrue(bracket.stroke is Brush && bracket.stroke !is SolidColor)
        assertEquals(0f, (bracket.fill as SolidColor).value.alpha, 0.001f)
        val puzzle = (outer[4] as VectorGroup)[0] as VectorPath
        assertTrue(puzzle.fill !is SolidColor)
    }

    @Test
    fun convertsSvg() {
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="48" height="48">
              <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#6366F1"/><stop offset="100%" stop-color="rgb(6,182,212)"/></linearGradient></defs>
              <rect x="2" y="2" width="20" height="20" rx="4" fill="url(#g)"/>
              <g transform="translate(12 12) rotate(45)" style="fill:none;stroke:#fff;stroke-width:2;stroke-linecap:round">
                <line x1="-4" y1="0" x2="4" y2="0"/>
              </g>
              <circle cx="12" cy="12" r="3" fill="red" opacity="0.5"/>
              <text x="0" y="0">x</text>
            </svg>
        """.trimIndent()
        val result = SvgToVector.convert(svg)!!
        assertTrue(result.xml.contains("""android:width="48dp""""))
        assertTrue(result.xml.contains("""android:viewportWidth="24""""))
        assertTrue(result.xml.contains("""<gradient android:type="linear" android:startX="2" android:startY="2""""))
        assertTrue(result.xml.contains("""android:color="#FF06B6D4""""))
        assertTrue(result.xml.contains("""android:translateX="12""""))
        assertTrue(result.xml.contains("""android:rotation="45""""))
        assertTrue(result.xml.contains("""android:strokeLineCap="round""""))
        assertTrue(result.xml.contains("""android:fillColor="#FFFF0000""""))
        assertTrue(result.xml.contains("""android:fillAlpha="0.5""""))
        assertEquals(listOf("text"), result.skipped)
        assertNotNull(VectorXmlReader.parse(result.xml))
    }

    @Test
    fun svgDetection() {
        assertTrue(SvgToVector.isSvg("""<?xml version="1.0"?><svg xmlns="http://www.w3.org/2000/svg"/>"""))
        assertFalse(SvgToVector.isSvg(res("ic_launcher_background.xml")))
        assertNull(SvgToVector.convert("<vector/>"))
    }

    @Test
    fun patchesManifestIcons() {
        val manifest = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application
                    android:label="@string/app_name"
                    android:icon="@mipmap/old"
                    android:theme="@style/App">
                    <activity android:name=".Main" />
                </application>
            </manifest>
        """.trimIndent()
        assertEquals("@mipmap/old", ManifestIconPatcher.current(manifest)!!.icon)
        assertFalse(ManifestIconPatcher.isUpToDate(manifest, "ic_launcher"))
        val patched = ManifestIconPatcher.patch(manifest, "ic_launcher")!!
        assertTrue(patched.contains("""android:icon="@mipmap/ic_launcher""""))
        assertTrue(patched.contains("""        android:roundIcon="@mipmap/ic_launcher_round""""))
        assertTrue(ManifestIconPatcher.isUpToDate(patched, "ic_launcher"))
        assertNull(ManifestIconPatcher.patch("<manifest/>", "x"))
    }
}
