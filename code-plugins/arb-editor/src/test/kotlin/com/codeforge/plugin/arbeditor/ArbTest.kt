package com.codeforge.plugin.arbeditor

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArbTest {
    private val en = """
        {
          "@@locale": "en",
          "hello": "Hello {name}",
          "@hello": {
            "description": "Greeting",
            "placeholders": {"name": {"type": "String"}}
          },
          "items": "{count, plural, =0{none} other{{count} items}}",
          "bye": "Bye"
        }
    """.trimIndent()

    @Test
    fun jsonRoundTripKeepsOrder() {
        val parsed = Json.parse(en) as Map<*, *>
        assertEquals(listOf("@@locale", "hello", "@hello", "items", "bye"), parsed.keys.toList())
        val written = Json.write(parsed)
        assertEquals(parsed, Json.parse(written))
        assertTrue(written.startsWith("{\n  \"@@locale\": \"en\",\n  \"hello\": \"Hello {name}\""))
        assertEquals("\"a\\\"b\\n\"\n", Json.write("a\"b\n"))
    }

    @Test
    fun tableAndProblems() {
        val dir = Files.createTempDirectory("arb").toFile()
        File(dir, "app_en.arb").writeText(en)
        File(dir, "app_de.arb").writeText("""{"hello": "Hallo", "items": "{count, plural, other{{count} Dinge}}", "extra": ""}""")
        val files = Arb.load(dir, "app_en.arb")
        assertEquals(listOf("en", "de"), files.map { it.locale })
        val rows = Arb.rows(files)
        assertEquals(listOf("hello", "items", "bye", "extra"), rows.map { it.key })
        assertEquals("Greeting", rows[0].description)
        assertEquals(mapOf("de" to "Platzhalter name erwartet"), Arb.problems(rows[0], "en"))
        assertTrue(Arb.problems(rows[1], "en").isEmpty())
        assertEquals(mapOf("de" to "fehlt"), Arb.problems(rows[2], "en"))
        assertEquals(mapOf("en" to "fehlt", "de" to "leer"), Arb.problems(rows[3], "en"))
    }

    @Test
    fun editAndRename() {
        @Suppress("UNCHECKED_CAST")
        val f = ArbFile("en", "x", Json.parse(en) as LinkedHashMap<String, Any?>)
        val added = Arb.set(f, "newKey", "Neu", isTemplate = true)
        assertEquals(listOf("@@locale", "hello", "@hello", "items", "bye", "newKey", "@newKey"), added.entries.keys.toList())
        val renamed = Arb.rename(added, "hello", "greeting")
        assertEquals(listOf("@@locale", "greeting", "@greeting", "items", "bye", "newKey", "@newKey"), renamed.entries.keys.toList())
        assertTrue(Arb.validKey("loginTitle"))
        assertFalse(Arb.validKey("Login") || Arb.validKey("a-b"))
        assertEquals("de_CH", Arb.localeOf("app_de_CH.arb", emptyMap()))
    }
}
