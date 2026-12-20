/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.android

import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.core.domain.model.LspPosition
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidResourcesTest {
    private val strings = """
        <resources>
          <string name="app_name">Meine App</string>
          <string name="alias">@string/app_name</string>
          <string name="quote">Don\'t &amp; go</string>
          <color name="brand">#6366F1</color>
          <color name="accent">@color/brand</color>
          <dimen name="pad">16dp</dimen>
          <bool name="flag">true</bool>
        </resources>
    """.trimIndent()

    private val values = AndroidResources.parseValues(strings)

    @Test
    fun parsesAndResolves() {
        assertEquals("Meine App", AndroidResources.resolve(values, "string/alias"))
        assertEquals("Don't & go", values["string/quote"])
        assertEquals("#6366F1", AndroidResources.resolve(values, "color/accent"))
        assertNull(AndroidResources.resolve(values, "string/missing"))
    }

    @Test
    fun hintsInXmlAndCode() {
        val index = AndroidResources.Index(values)
        val xml = """
            <TextView
              android:text="@string/app_name"
              android:padding="@dimen/pad" />
        """.trimIndent()
        val hints = AndroidResources.hints(xml, isXml = true, index)
        assertEquals(listOf("\"Meine App\"", "16dp"), hints.map { it.label })
        assertEquals(LspPosition(1, 32), hints[0].position)
        assertEquals(LspInlayHintKind.RESOURCE, hints[0].kind)
        val code = "val t = getString(R.string.alias) + com.x.R.bool.flag"
        assertEquals(listOf("\"Meine App\""), AndroidResources.hints(code, isXml = false, index).map { it.label })
    }

    @Test
    fun colorsAndLabels() {
        val index = AndroidResources.Index(values)
        assertEquals(listOf("#FF6366F1"), AndroidResources.hints("val c = ContextCompat(R.color.accent)", false, index).map { it.label })
        assertEquals(40, AndroidResources.label("dimen/x", "y".repeat(80)).length)
        assertEquals(0x80FF0000L, AndroidResources.argb("#80FF0000"))
    }

    @Test
    fun loadsLocalesAndHover() {
        val res = Files.createTempDirectory("res").toFile()
        File(res, "values").mkdirs(); File(res, "values/strings.xml").writeText(strings)
        File(res, "values-en").mkdirs(); File(res, "values-en/strings.xml").writeText("<resources><string name=\"app_name\">My App</string></resources>")
        val index = AndroidResourceFiles.load(res)
        val hover = AndroidResources.hover("string/app_name", index)!!
        assertTrue(hover.contains("Standard: Meine App"))
        assertTrue(hover.contains("en: My App"))
        val file = File(res.parentFile, "java/A.kt")
        assertEquals(null, AndroidResourceFiles.resDirOf(file))
    }
}
