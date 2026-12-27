package com.codeforge.plugin.jsontocode

/** Aus JSON abgeleiteter Typ. */
sealed interface JType {
    data object Str : JType
    data class Integer(val long: Boolean) : JType
    data object Dbl : JType
    data object Bool : JType
    data object Null : JType
    data object AnyT : JType
    data class Arr(val element: JType) : JType
    data class Obj(val name: String, val fields: Map<String, Field>) : JType
}

/** Feld eines Objekts; [optional] = fehlt in manchen Elementen oder ist `null`. */
data class Field(val type: JType, val optional: Boolean)

/** Leitet Typen ab und führt Objekte aus Listen zusammen. */
object Schema {
    fun infer(value: Any?, name: String): JType = when (value) {
        null -> JType.Null
        is String -> JType.Str
        is Boolean -> JType.Bool
        is Json.Num -> if (value.isInteger) {
            JType.Integer(long = value.text.toLongOrNull()?.let { it !in Int.MIN_VALUE..Int.MAX_VALUE } ?: true)
        } else {
            JType.Dbl
        }
        is List<*> -> JType.Arr(value.map { infer(it, singular(name)) }.fold(null as JType?) { acc, t -> if (acc == null) t else merge(acc, t) } ?: JType.AnyT)
        is Map<*, *> -> JType.Obj(
            name,
            value.entries.associate { (k, v) -> k.toString() to infer(v, k.toString()).let { Field(it, it == JType.Null) } },
        )
        else -> JType.AnyT
    }

    fun merge(a: JType, b: JType): JType = when {
        a == b -> a
        a == JType.Null -> b
        b == JType.Null -> a
        a is JType.Integer && b is JType.Integer -> JType.Integer(a.long || b.long)
        a is JType.Integer && b == JType.Dbl || a == JType.Dbl && b is JType.Integer -> JType.Dbl
        a is JType.Arr && b is JType.Arr -> JType.Arr(merge(a.element, b.element))
        a is JType.Obj && b is JType.Obj -> {
            val keys = LinkedHashSet(a.fields.keys + b.fields.keys)
            JType.Obj(a.name, keys.associateWith { k ->
                val fa = a.fields[k]
                val fb = b.fields[k]
                when {
                    fa == null -> fb!!.copy(optional = true)
                    fb == null -> fa.copy(optional = true)
                    else -> Field(merge(fa.type, fb.type), fa.optional || fb.optional || fa.type == JType.Null || fb.type == JType.Null)
                }
            })
        }
        else -> JType.AnyT
    }

    /** `items` → `Item`, `categories` → `Category`. */
    fun singular(name: String): String = when {
        name.endsWith("ies") && name.length > 3 -> name.dropLast(3) + "y"
        name.endsWith("ses") || name.endsWith("xes") -> name.dropLast(2)
        name.endsWith("s") && !name.endsWith("ss") && name.length > 1 -> name.dropLast(1)
        else -> name + "Item"
    }

    /** Alle Objekttypen (Wurzel zuerst), gleiche Namen eindeutig gemacht. */
    fun classes(root: JType): List<JType.Obj> {
        val out = ArrayList<JType.Obj>()
        fun visit(t: JType) {
            when (t) {
                is JType.Obj -> {
                    out += t
                    t.fields.values.forEach { visit(it.type) }
                }
                is JType.Arr -> visit(t.element)
                else -> Unit
            }
        }
        visit(root)
        return out
    }
}

/** Bezeichner: `first_name` → `firstName`, Klassen PascalCase. */
object Names {
    private val KOTLIN_KEYWORDS = setOf("class", "object", "fun", "val", "var", "is", "in", "as", "when", "if", "else", "for", "while",
        "do", "return", "true", "false", "null", "this", "super", "package", "import", "interface", "typealias", "throw", "try")

    fun words(raw: String): List<String> =
        raw.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").split(Regex("[^A-Za-z0-9]+")).filter { it.isNotEmpty() }

    fun camel(raw: String): String {
        val w = words(raw).ifEmpty { listOf("value") }
        val s = w.first().lowercase() + w.drop(1).joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) }
        return if (s.first().isDigit()) "_$s" else s
    }

    fun pascal(raw: String): String {
        val s = words(raw).ifEmpty { listOf("Root") }.joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) }
        return if (s.first().isDigit()) "C$s" else s
    }

    fun kotlinProperty(raw: String): String = camel(raw).let { if (it in KOTLIN_KEYWORDS) "`$it`" else it }
}
