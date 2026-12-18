package com.codeforge.core.domain.config

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsoncEditTest {

    private val doc = listOf(
        "// Kopf",
        "{",
        "  // Plugins",
        """  "plugins": {""",
        """    "a": { "x": 1 } // nach a""",
        "  },",
        """  "editor": { "tabSize": 4 }""",
        "}",
        "",
    ).joinToString("\n")

    @Test
    fun `set keeps comments`() {
        val out = JsoncEdit.set(doc, listOf("editor", "tabSize"), JsonPrimitive(2))!!
        assertTrue(out.contains(""""tabSize": 2"""))
        assertTrue(out.contains("// Plugins") && out.contains("// nach a") && out.startsWith("// Kopf"))
        assertEquals("2", JsoncEdit.valueText(out, listOf("editor", "tabSize")))
    }

    @Test
    fun `set creates missing objects`() {
        val out = JsoncEdit.set(doc, listOf("tools", "env", "JAVA_HOME"), JsonPrimitive("/j"))!!
        assertEquals(""""/j"""", JsoncEdit.valueText(out, listOf("tools", "env", "JAVA_HOME")))
        assertNotNull(IdeConfigParser.parseObject(out))
    }

    @Test
    fun `remove deletes member line`() {
        val out = JsoncEdit.remove(doc, listOf("plugins", "a"))!!
        assertNull(JsoncEdit.valueText(out, listOf("plugins", "a")))
        assertNotNull(IdeConfigParser.parseObject(out))
        assertTrue(out.contains("// Plugins"))
    }

    @Test
    fun `block insert and remove`() {
        val members = listOf("b" to buildJsonObject { put("y", true) }, "a" to JsonPrimitive(1))
        val out = JsoncEdit.insertBlock(doc, listOf("plugins"), "suite.x", "note", members, commented = false)!!
        assertTrue(JsoncEdit.hasBlock(out, "suite.x"))
        val parsed = IdeConfigParser.parseObject(out)!!
        assertEquals("{\"y\":true}", (parsed["plugins"] as kotlinx.serialization.json.JsonObject)["b"].toString())
        // "a" gab es schon: nicht doppelt eingetragen
        assertEquals(1, Regex(""""a":""").findAll(out).count())
        val back = JsoncEdit.removeBlock(out, "suite.x")
        assertFalse(JsoncEdit.hasBlock(back, "suite.x"))
        assertNotNull(IdeConfigParser.parseObject(back))
    }

    @Test
    fun `commented block has no effect`() {
        val members = listOf("c" to JsonPrimitive("v"))
        val out = JsoncEdit.insertBlock(doc, listOf("plugins"), "s", "n", members, commented = true)!!
        val plugins = IdeConfigParser.parseObject(out)!!["plugins"] as kotlinx.serialization.json.JsonObject
        assertFalse("c" in plugins)
        assertTrue(out.contains("""// "c": "v","""))
    }

    @Test
    fun `inline empty object gets block`() {
        val out = JsoncEdit.insertBlock("{}", emptyList(), "s", "n", listOf("k" to JsonPrimitive(1)), false)!!
        assertEquals("1", IdeConfigParser.parseObject(out)!!["k"].toString())
    }

    @Test
    fun `invalid text is untouched`() {
        assertNull(JsoncEdit.set("{ nope", listOf("a"), JsonPrimitive(1)))
    }
}
