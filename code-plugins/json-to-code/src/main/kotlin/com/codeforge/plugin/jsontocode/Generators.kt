package com.codeforge.plugin.jsontocode

/** Zielsprache und Bibliothek. */
enum class Target(val label: String) {
    KOTLINX("Kotlin · kotlinx.serialization"),
    MOSHI("Kotlin · Moshi"),
    GSON("Kotlin · Gson"),
    KOTLIN_PLAIN("Kotlin · ohne Bibliothek"),
    DART("Dart · fromJson/toJson"),
    DART_SERIALIZABLE("Dart · json_serializable"),
    TYPESCRIPT("TypeScript · Interfaces"),
}

/** Erzeugt Datenklassen aus JSON. */
object Generators {
    /** Code für [json] mit Wurzelklasse [rootName]. Wirft [Json.ParseException] bei ungültigem JSON. */
    fun generate(json: String, rootName: String, target: Target): String {
        val value = Json.parse(json)
        val rootValue = if (value is List<*>) value else value
        val root = Schema.infer(rootValue, Names.pascal(rootName.ifBlank { "Root" }))
        val obj = when (root) {
            is JType.Obj -> root
            is JType.Arr -> (root.element as? JType.Obj) ?: return "// Die Liste enthält keine Objekte"
            else -> return "// JSON enthält kein Objekt"
        }
        val classes = unique(Schema.classes(obj))
        return when (target) {
            Target.KOTLINX, Target.MOSHI, Target.GSON, Target.KOTLIN_PLAIN -> kotlin(classes, target)
            Target.DART, Target.DART_SERIALIZABLE -> dart(classes, target == Target.DART_SERIALIZABLE, rootName)
            Target.TYPESCRIPT -> typescript(classes)
        }
    }

    // Gleich benannte, aber verschiedene Klassen bekommen Ziffern; identische werden zusammengelegt.
    private fun unique(classes: List<JType.Obj>): List<Pair<String, JType.Obj>> {
        val names = LinkedHashMap<JType.Obj, String>()
        val used = HashMap<String, Int>()
        for (c in classes) {
            if (c in names) continue
            val base = Names.pascal(c.name)
            val n = used.merge(base, 1, Int::plus)!!
            names[c] = if (n == 1) base else "$base$n"
        }
        nameOf = { o -> names[o] ?: Names.pascal(o.name) }
        return names.entries.map { it.value to it.key }
    }

    private var nameOf: (JType.Obj) -> String = { Names.pascal(it.name) }

    private fun kotlinType(t: JType): String = when (t) {
        JType.Str -> "String"
        is JType.Integer -> if (t.long) "Long" else "Int"
        JType.Dbl -> "Double"
        JType.Bool -> "Boolean"
        JType.Null, JType.AnyT -> "JsonElement"
        is JType.Arr -> "List<${kotlinType(t.element)}>"
        is JType.Obj -> nameOf(t)
    }

    private fun kotlin(classes: List<Pair<String, JType.Obj>>, target: Target): String = buildString {
        val anyType = when (target) {
            Target.KOTLINX -> "JsonElement"
            else -> "Any"
        }
        when (target) {
            Target.KOTLINX -> appendLine("import kotlinx.serialization.SerialName\nimport kotlinx.serialization.Serializable\nimport kotlinx.serialization.json.JsonElement\n")
            Target.MOSHI -> appendLine("import com.squareup.moshi.Json\nimport com.squareup.moshi.JsonClass\n")
            Target.GSON -> appendLine("import com.google.gson.annotations.SerializedName\n")
            else -> Unit
        }
        classes.forEachIndexed { index, (name, obj) ->
            if (index > 0) appendLine()
            when (target) {
                Target.KOTLINX -> appendLine("@Serializable")
                Target.MOSHI -> appendLine("@JsonClass(generateAdapter = true)")
                else -> Unit
            }
            appendLine("data class $name(")
            obj.fields.forEach { (key, f) ->
                val prop = Names.kotlinProperty(key)
                val renamed = prop.trim('`') != key
                val annotation = if (!renamed) "" else when (target) {
                    Target.KOTLINX -> "@SerialName(\"$key\") "
                    Target.MOSHI -> "@Json(name = \"$key\") "
                    Target.GSON -> "@SerializedName(\"$key\") "
                    else -> ""
                }
                val type = kotlinType(f.type).replace("JsonElement", anyType)
                val nullable = f.optional || f.type == JType.Null || f.type == JType.AnyT
                append("    ").append(annotation).append("val ").append(prop).append(": ").append(type)
                if (nullable) append("? = null")
                appendLine(",")
            }
            appendLine(")")
        }
    }.trimEnd() + "\n"

    private fun dartType(t: JType): String = when (t) {
        JType.Str -> "String"
        is JType.Integer -> "int"
        JType.Dbl -> "double"
        JType.Bool -> "bool"
        JType.Null, JType.AnyT -> "dynamic"
        is JType.Arr -> "List<${dartType(t.element)}>"
        is JType.Obj -> nameOf(t)
    }

    private fun dartFrom(t: JType, expr: String, nullable: Boolean): String {
        val q = if (nullable) "?" else ""
        return when (t) {
            is JType.Obj -> if (nullable) "$expr == null ? null : ${nameOf(t)}.fromJson($expr as Map<String, dynamic>)" else "${nameOf(t)}.fromJson($expr as Map<String, dynamic>)"
            is JType.Arr -> "($expr as List<dynamic>$q)$q.map((e) => ${dartFrom(t.element, "e", false)}).toList()"
            JType.Dbl -> "($expr as num$q)$q.toDouble()"
            JType.Null, JType.AnyT -> expr
            else -> "$expr as ${dartType(t)}$q"
        }
    }

    private fun dartTo(t: JType, expr: String, nullable: Boolean): String {
        val q = if (nullable) "?" else ""
        return when (t) {
            is JType.Obj -> "$expr$q.toJson()"
            is JType.Arr -> if (t.element is JType.Obj) "$expr$q.map((e) => e.toJson()).toList()" else expr
            else -> expr
        }
    }

    private fun dart(classes: List<Pair<String, JType.Obj>>, serializable: Boolean, rootName: String): String = buildString {
        if (serializable) {
            appendLine("import 'package:json_annotation/json_annotation.dart';\n")
            appendLine("part '${Names.words(rootName.ifBlank { "root" }).joinToString("_") { it.lowercase() }}.g.dart';\n")
        }
        classes.forEachIndexed { index, (name, obj) ->
            if (index > 0) appendLine()
            if (serializable) appendLine("@JsonSerializable()")
            appendLine("class $name {")
            val fields = obj.fields.map { (key, f) ->
                val nullable = f.optional || f.type == JType.Null || f.type == JType.AnyT
                Triple(key, Names.camel(key), f to nullable)
            }
            fields.forEach { (key, prop, fn) ->
                val (f, nullable) = fn
                if (serializable && prop != key) appendLine("  @JsonKey(name: '$key')")
                appendLine("  final ${dartType(f.type)}${if (nullable && dartType(f.type) != "dynamic") "?" else ""} $prop;")
            }
            appendLine()
            appendLine("  const $name({")
            fields.forEach { (_, prop, fn) -> appendLine("    ${if (fn.second) "" else "required "}this.$prop,") }
            appendLine("  });")
            appendLine()
            if (serializable) {
                appendLine("  factory $name.fromJson(Map<String, dynamic> json) => _\$${name}FromJson(json);")
                appendLine()
                appendLine("  Map<String, dynamic> toJson() => _\$${name}ToJson(this);")
            } else {
                appendLine("  factory $name.fromJson(Map<String, dynamic> json) => $name(")
                fields.forEach { (key, prop, fn) -> appendLine("        $prop: ${dartFrom(fn.first.type, "json['$key']", fn.second)},") }
                appendLine("      );")
                appendLine()
                appendLine("  Map<String, dynamic> toJson() => {")
                fields.forEach { (key, prop, fn) -> appendLine("        '$key': ${dartTo(fn.first.type, prop, fn.second)},") }
                appendLine("      };")
            }
            appendLine("}")
        }
    }

    private fun tsType(t: JType): String = when (t) {
        JType.Str -> "string"
        is JType.Integer, JType.Dbl -> "number"
        JType.Bool -> "boolean"
        JType.Null -> "null"
        JType.AnyT -> "unknown"
        is JType.Arr -> tsType(t.element).let { if (it.contains(' ')) "($it)[]" else "$it[]" }
        is JType.Obj -> nameOf(t)
    }

    private fun typescript(classes: List<Pair<String, JType.Obj>>): String = buildString {
        classes.forEachIndexed { index, (name, obj) ->
            if (index > 0) appendLine()
            appendLine("export interface $name {")
            obj.fields.forEach { (key, f) ->
                val k = if (Regex("^[A-Za-z_$][\\w$]*$").matches(key)) key else "\"$key\""
                val type = if (f.type == JType.Null) "unknown | null" else tsType(f.type)
                appendLine("  $k${if (f.optional && f.type != JType.Null) "?" else ""}: $type;")
            }
            appendLine("}")
        }
    }

    /** Ziel passend zur Datei. */
    fun targetFor(path: String, default: Target): Target = when (path.substringAfterLast('.').lowercase()) {
        "dart" -> if (default == Target.DART_SERIALIZABLE) default else Target.DART
        "ts", "tsx" -> Target.TYPESCRIPT
        "kt", "kts" -> if (default.name.startsWith("DART") || default == Target.TYPESCRIPT) Target.KOTLINX else default
        else -> default
    }
}
