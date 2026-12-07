package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginSettingsTest {

    private fun manifest(settings: String) = """
        {"id":"p","name":"P","version":"1","contributes":{"settings":$settings}}
    """.trimIndent()

    @Test
    fun parsesAllTypes() {
        val parsed = PluginManifestParser.parse(
            manifest(
                """
                    {"title":"T","items":[
                    {"key":"name","type":"text","title":"Name","default":"x"},
                    {"key":"on","type":"boolean"},
                    {"key":"mode","type":"choice","options":[{"value":"a","label":"A"},{"value":"b"}],"default":"b"},
                    {"key":"n","type":"number","min":1,"max":5,"default":3}]}
                """.trimIndent()
            )
        ).getOrThrow().contributes.settings!!
        assertEquals("T", parsed.title)
        assertEquals(listOf("x", "false", "b", "3"), parsed.items.map { it.default })
        assertEquals("b", parsed.items[2].options[1].label)
    }

    @Test
    fun rejectsInvalid() {
        val bad = listOf(
            """{"items":[{"key":"1x","type":"text"}]}""",
            """{"items":[{"key":"a","type":"color"}]}""",
            """{"items":[{"key":"a","type":"choice"}]}""",
            """{"items":[{"key":"a","type":"number","min":1,"max":2,"default":9}]}""",
            """{"items":[{"key":"a","type":"text"},{"key":"a","type":"text"}]}"""
        )
        bad.forEach { assertTrue(it, PluginManifestParser.parse(manifest(it)).isFailure) }
    }

    @Test
    fun normalizeAndPlaceholders() {
        val n = PluginSettingItem("n", PluginSettingType.NUMBER, "N", default = "3", min = 1, max = 5)
        assertEquals("5", n.normalize("99"))
        assertEquals("3", n.normalize("abc"))
        val b = PluginSettingItem("b", PluginSettingType.BOOLEAN, "B", default = "false")
        assertEquals("false", b.normalize("ja"))
        val values = listOf(n, b).effectiveValues(mapOf("n" to "2"))
        assertEquals(mapOf("n" to "2", "b" to "false"), values)
        assertEquals("--n=2 --x=", resolveSettingPlaceholders("--n=\${setting:n} --x=\${setting:x}", values))
    }

    @Test
    fun conditionalPlaceholders() {
        val values = mapOf("style" to "aosp", "sort" to "false", "only" to "true")
        val args = listOf(
            "\${setting:style=aosp?--aosp}", "\${setting:style=google?--google}", "\${setting:sort=false?--skip-sort}",
            "\${setting:only?--only}", "\${setting:missing?--x}", "-Xmx\${setting:style}"
        )
        assertEquals(listOf("--aosp", "--skip-sort", "--only", "-Xmxaosp"), resolveSettingArgs(args, values))
        assertEquals("a  b", resolveSettingPlaceholders("a \${setting:sort?--s} b", values))
    }

    @Test
    fun parsesApi6Fields() {
        val parsed = PluginManifestParser.parse(
            manifest(
                """
                    {"title":"Kotlin","group":"languages","icon":"code","order":5,"items":[
                    {"key":"pkg","type":"text","pattern":"[a-z]+(\\.[a-z]+)*","default":"com.app"},
                    {"key":"heap","type":"number","min":256,"max":2048,"step":128,"default":768}]}
                """.trimIndent()
            )
        ).getOrThrow().contributes.settings!!
        assertEquals(PluginSettingsGroup.LANGUAGES, parsed.group)
        assertEquals("code", parsed.icon)
        assertEquals(5, parsed.order)
        val (pkg, heap) = parsed.items
        assertTrue(pkg.matchesPattern("com.app.feature"))
        assertFalse(pkg.matchesPattern("Com-App"))
        assertTrue(pkg.matchesPattern(""))
        assertEquals("com.app", pkg.normalize("Com-App"))
        assertTrue(heap.isSlider)
        assertEquals("768", heap.normalize("800"))
        assertEquals("896", heap.normalize("850"))
        assertEquals("2048", heap.normalize("9999"))
    }

    @Test
    fun rejectsInvalidApi6Fields() {
        val bad = listOf(
            """{"group":"misc","items":[{"key":"a","type":"text"}]}""",
            """{"icon":"rocket","items":[{"key":"a","type":"text"}]}""",
            """{"items":[{"key":"a","type":"text","pattern":"[a-"}]}""",
            """{"items":[{"key":"a","type":"text","pattern":"[a-z]+","default":"ABC"}]}""",
            """{"items":[{"key":"a","type":"number","step":0,"min":0,"max":10}]}""",
            """{"items":[{"key":"a","type":"number","step":5}]}""",
            """{"items":[{"key":"a","type":"number","min":0,"max":10,"step":20}]}""",
            """{"items":[{"key":"a","type":"number","min":0,"max":10,"step":4,"default":3}]}"""
        )
        bad.forEach { assertTrue(it, PluginManifestParser.parse(manifest(it)).isFailure) }
    }
}
