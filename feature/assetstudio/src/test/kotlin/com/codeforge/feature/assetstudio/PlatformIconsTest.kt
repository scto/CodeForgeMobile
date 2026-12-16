package com.codeforge.feature.assetstudio

import com.codeforge.feature.assetstudio.logic.IconPlatform
import com.codeforge.feature.assetstudio.logic.IconRasterizer
import com.codeforge.feature.assetstudio.logic.IconStyle
import com.codeforge.feature.assetstudio.logic.PlatformIcons
import com.codeforge.feature.assetstudio.logic.PlatformTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class PlatformIconsTest {
    private val calls = mutableListOf<Pair<Int, IconStyle>>()
    private val raster = IconRasterizer { px, style -> calls += px to style; "$px-$style".toByteArray() }
    private val fallback = PlatformTargets.detect(Files.createTempDirectory("plain").toFile())

    @Test
    fun detectsFlutterAndFallback() {
        val root = Files.createTempDirectory("flutter").toFile()
        listOf("ios/Runner", "macos/Runner", "windows/runner/resources", "web").forEach { File(root, it).mkdirs() }
        File(root, "web/manifest.json").writeText("{}")
        File(root, "pubspec.yaml").writeText("name: x")
        val t = PlatformTargets.detect(root)
        assertEquals("ios/Runner/Assets.xcassets/AppIcon.appiconset", t.iosIconSet)
        assertEquals("macos/Runner/Assets.xcassets/AppIcon.appiconset", t.macIconSet)
        assertEquals("windows/runner/resources/app_icon.ico", t.windowsIco)
        assertTrue(t.flutterWeb)
        assertEquals("app-icons/ios/AppIcon.appiconset", fallback.iosIconSet)
        assertNull(fallback.macIconSet)
        assertEquals("app-icons/web", fallback.webDir)
        assertFalse(fallback.flutterWeb)
    }

    @Test
    fun iosSetHasAllSizesAndContents() {
        val files = PlatformIcons.plan(setOf(IconPlatform.IOS), fallback, raster, "App")
        assertEquals(19, files.size)
        val contents = files.first { it.relativePath.endsWith("Contents.json") }.bytes.toString(Charsets.UTF_8)
        assertTrue(contents.contains("\"Icon-App-83.5x83.5@2x.png\"") && contents.contains("ios-marketing"))
        assertTrue(calls.all { it.second == IconStyle.SQUARE })
        assertTrue(167 to IconStyle.SQUARE in calls && 1024 to IconStyle.SQUARE in calls)
        // 120 px kommt zweimal vor (40@3x, 60@2x) und wird nur einmal gezeichnet.
        assertEquals(1, calls.count { it.first == 120 })
    }

    @Test
    fun icoHeaderAndEntries() {
        val ico = PlatformIcons.ico(listOf(ByteArray(3), ByteArray(5)), listOf(16, 256))
        val b = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, b.getShort(0).toInt())
        assertEquals(1, b.getShort(2).toInt())
        assertEquals(2, b.getShort(4).toInt())
        assertEquals(16, ico[6].toInt())
        assertEquals(0, ico[6 + 16].toInt()) // 256 → 0
        assertEquals(3, b.getInt(6 + 8))
        assertEquals(6 + 32, b.getInt(6 + 12))
        assertEquals(6 + 32 + 3, b.getInt(6 + 16 + 12))
        assertEquals(6 + 32 + 8, ico.size)
    }

    @Test
    fun icnsStructure() {
        val icns = PlatformIcons.icns(listOf("ic07" to ByteArray(4), "ic10" to ByteArray(2)))
        val b = ByteBuffer.wrap(icns).order(ByteOrder.BIG_ENDIAN)
        assertEquals("icns", String(icns, 0, 4))
        assertEquals(icns.size, b.getInt(4))
        assertEquals("ic07", String(icns, 8, 4))
        assertEquals(12, b.getInt(12))
        assertEquals("ic10", String(icns, 20, 4))
    }

    @Test
    fun webAndDesktopFiles() {
        val files = PlatformIcons.plan(setOf(IconPlatform.WEB, IconPlatform.WINDOWS, IconPlatform.MACOS), fallback, raster, "Meine \"App\"")
        val paths = files.map { it.relativePath }
        assertTrue("app-icons/web/site.webmanifest" in paths && "app-icons/web/favicon.ico" in paths)
        assertTrue("app-icons/windows/app_icon.ico" in paths && "app-icons/macos/AppIcon.icns" in paths)
        val manifest = files.first { it.relativePath.endsWith("site.webmanifest") }.bytes.toString(Charsets.UTF_8)
        assertTrue(manifest, manifest.contains("""Meine \"App\"""") && manifest.contains("maskable"))
        assertTrue(512 to IconStyle.SQUARE in calls && 1024 to IconStyle.MAC in calls && 256 to IconStyle.SHAPED in calls)
    }
}
