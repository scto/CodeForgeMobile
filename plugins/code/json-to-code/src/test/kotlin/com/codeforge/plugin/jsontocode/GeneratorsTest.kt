package com.codeforge.plugin.jsontocode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorsTest {
    private val json = """{"id": 9000000000, "first_name": "Ann", "score": 1.5, "active": true,
        "tags": ["a", "b"], "address": {"city": "Bern", "zip": 3000},
        "items": [{"sku": "x", "qty": 1}, {"sku": "y", "note": null}]}"""

    @Test
    fun kotlinx() {
        val code = Generators.generate(json, "User", Target.KOTLINX)
        assertTrue(code, code.contains("@Serializable\ndata class User("))
        assertTrue(code.contains("    val id: Long,"))
        assertTrue(code.contains("    @SerialName(\"first_name\") val firstName: String,"))
        assertTrue(code.contains("    val tags: List<String>,"))
        assertTrue(code.contains("    val items: List<Item>,"))
        assertTrue(code.contains("data class Item(\n    val sku: String,\n    val qty: Int? = null,\n    val note: JsonElement? = null,\n)"))
        assertTrue(code.contains("data class Address("))
    }

    @Test
    fun dartAndTypescript() {
        val dart = Generators.generate(json, "User", Target.DART)
        assertTrue(dart, dart.contains("  final int id;"))
        assertTrue(dart.contains("        firstName: json['first_name'] as String,"))
        assertTrue(dart.contains("        items: (json['items'] as List<dynamic>).map((e) => Item.fromJson(e as Map<String, dynamic>)).toList(),"))
        assertTrue(dart.contains("  final int? qty;"))
        val ts = Generators.generate(json, "User", Target.TYPESCRIPT)
        assertTrue(ts, ts.contains("export interface Item {\n  sku: string;\n  qty?: number;\n  note: unknown | null;\n}"))
    }

    @Test
    fun parserAndNames() {
        val m = Json.parse("""{"b":1,"a":[true,null,"xä"]}""") as Map<*, *>
        assertEquals(listOf("b", "a"), m.keys.toList())
        assertEquals("firstName", Names.camel("first_name"))
        assertEquals("UserProfile", Names.pascal("user-profile"))
        assertEquals("Category", Names.pascal(Schema.singular("categories")))
        assertEquals("`class`", Names.kotlinProperty("class"))
    }
}
