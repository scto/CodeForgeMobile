package com.codeforge.plugin.versionlens

/** Paketquelle einer Abhängigkeit. */
enum class Ecosystem { MAVEN, PUB, CRATES, NPM }

/**
 * Abhängigkeit mit Version in einer Zeile: [coordinate] ist `group:artifact` (Maven), sonst der Paketname.
 * [versionStart]/[versionEnd] begrenzen die Versionsangabe im Text (ohne Anführungszeichen, ohne `^`/`~`).
 */
data class Dependency(
    val line: Int,
    val ecosystem: Ecosystem,
    val coordinate: String,
    val version: String,
    val versionStart: Int,
    val versionEnd: Int,
)

/** Findet Abhängigkeiten in Gradle-Katalogen, Gradle-Skripten, pubspec.yaml, Cargo.toml und package.json. */
object Dependencies {
    private val GRADLE_COORD = Regex("""["']([\w.\-]+):([\w.\-]+):([\w.\-+]+)["']""")
    private val TOML_SECTION = Regex("""^\s*\[([\w.\-]+)]\s*$""")
    private val TOML_KEY_VALUE = Regex("""^\s*([\w.\-]+)\s*=\s*(.+?)\s*(#.*)?$""")
    private val QUOTED = Regex("""["']([^"']*)["']""")
    private val VERSION_ONLY = Regex("""^[\^~>=<]*\s*(\d[\w.\-+]*)$""")
    private val YAML_DEP = Regex("""^(\s+)([a-z_][a-z0-9_]*):\s*["']?([\^~>=<]*\s*\d[\w.\-+]*)["']?\s*(#.*)?$""")
    private val JSON_DEP = Regex("""^\s*"(@?[\w.\-/]+)"\s*:\s*"([\^~>=<]*\s*\d[\w.\-+]*)"""")

    /** Abhängigkeiten der Datei [fileName] mit Inhalt [text]. */
    fun parse(fileName: String, text: String): List<Dependency> {
        val name = fileName.substringAfterLast('/').lowercase()
        return when {
            name.endsWith(".versions.toml") -> versionCatalog(text)
            name.endsWith(".gradle") || name.endsWith(".gradle.kts") -> gradle(text)
            name == "pubspec.yaml" -> pubspec(text)
            name == "cargo.toml" -> cargo(text)
            name == "package.json" -> packageJson(text)
            else -> emptyList()
        }
    }

    private fun lines(text: String): List<Pair<Int, String>> {
        val out = ArrayList<Pair<Int, String>>()
        var start = 0
        for (l in text.split('\n')) {
            out += start to l
            start += l.length + 1
        }
        return out
    }

    private fun gradle(text: String): List<Dependency> = lines(text).flatMapIndexed { i, (offset, line) ->
        if (line.trimStart().startsWith("//")) return@flatMapIndexed emptyList()
        GRADLE_COORD.findAll(line).mapNotNull { m ->
            val v = m.groups[3]!!
            if (!v.value.first().isDigit()) return@mapNotNull null
            Dependency(i, Ecosystem.MAVEN, "${m.groupValues[1]}:${m.groupValues[2]}", v.value, offset + v.range.first, offset + v.range.last + 1)
        }.toList()
    }

    /**
     * Gradle-Versionskatalog: Versionen unter `[versions]` (Artefakt über die erste Bibliothek/das erste Plugin mit
     * `version.ref`), feste Versionen in `[libraries]`/`[plugins]` direkt.
     */
    private fun versionCatalog(text: String): List<Dependency> {
        val ls = lines(text)
        var section = ""
        val versionLines = HashMap<String, Triple<Int, Int, String>>() // key -> (zeile, offset des Werts, wert)
        val refs = HashMap<String, String>() // version.ref -> koordinate
        val out = ArrayList<Dependency>()
        ls.forEachIndexed { i, (offset, line) ->
            TOML_SECTION.find(line)?.let { section = it.groupValues[1]; return@forEachIndexed }
            val kv = TOML_KEY_VALUE.find(line) ?: return@forEachIndexed
            val value = kv.groups[2]!!
            when (section) {
                "versions" -> QUOTED.find(value.value)?.let { q ->
                    val v = q.groups[1]!!
                    if (v.value.firstOrNull()?.isDigit() == true) {
                        versionLines[kv.groupValues[1]] = Triple(i, offset + value.range.first + v.range.first, v.value)
                    }
                }
                "libraries", "plugins" -> {
                    val coord = catalogCoordinate(value.value, plugin = section == "plugins") ?: return@forEachIndexed
                    Regex("""version\.ref\s*=\s*["']([\w.\-]+)["']""").find(value.value)?.let { refs.putIfAbsent(it.groupValues[1], coord) }
                    fixedVersion(value.value)?.let { (v, at) ->
                        out += Dependency(i, Ecosystem.MAVEN, coord, v, offset + value.range.first + at, offset + value.range.first + at + v.length)
                    }
                }
            }
        }
        versionLines.forEach { (key, t) ->
            val coord = refs[key] ?: return@forEach
            out += Dependency(t.first, Ecosystem.MAVEN, coord, t.third, t.second, t.second + t.third.length)
        }
        return out.sortedBy { it.line }
    }

    private fun catalogCoordinate(value: String, plugin: Boolean): String? {
        fun attr(name: String) = Regex("""\b$name\s*=\s*["']([^"']+)["']""").find(value)?.groupValues?.get(1)
        if (plugin) {
            val id = attr("id") ?: QUOTED.find(value)?.groupValues?.get(1)?.substringBefore(':') ?: return null
            return "$id:$id.gradle.plugin"
        }
        attr("module")?.let { return it }
        val group = attr("group")
        val name = attr("name")
        if (group != null && name != null) return "$group:$name"
        val plain = QUOTED.find(value)?.groupValues?.get(1) ?: return null
        val parts = plain.split(':')
        return if (parts.size >= 2) "${parts[0]}:${parts[1]}" else null
    }

    // Feste Version samt Position im Wert: `version = "1.0"`, `"g:a:1.0"` oder Plugin `"id:1.0"`.
    private fun fixedVersion(value: String): Pair<String, Int>? {
        Regex("""\bversion\s*=\s*["']([^"']+)["']""").find(value)?.let { m ->
            val v = m.groups[1]!!
            return if (v.value.first().isDigit()) v.value to v.range.first else null
        }
        if (value.trimStart().startsWith("{")) return null
        val q = QUOTED.find(value)?.groups?.get(1) ?: return null
        val parts = q.value.split(':')
        val v = parts.last()
        if (parts.size < 2 || !v.first().isDigit()) return null
        return v to q.range.first + q.value.length - v.length
    }

    private fun pubspec(text: String): List<Dependency> {
        var inDeps = false
        return lines(text).mapIndexedNotNull { i, (offset, line) ->
            if (line.isNotEmpty() && !line[0].isWhitespace()) inDeps = line.trimEnd() in setOf("dependencies:", "dev_dependencies:", "dependency_overrides:")
            if (!inDeps) return@mapIndexedNotNull null
            val m = YAML_DEP.find(line) ?: return@mapIndexedNotNull null
            if (m.groupValues[1].length > 2) return@mapIndexedNotNull null
            versionRange(m.groups[3]!!.value, offset + m.groups[3]!!.range.first)?.let { (v, s) ->
                Dependency(i, Ecosystem.PUB, m.groupValues[2], v, s, s + v.length)
            }
        }
    }

    private fun cargo(text: String): List<Dependency> {
        var section = ""
        return lines(text).mapIndexedNotNull { i, (offset, line) ->
            TOML_SECTION.find(line)?.let { section = it.groupValues[1]; return@mapIndexedNotNull null }
            if (!section.endsWith("dependencies")) return@mapIndexedNotNull null
            val kv = TOML_KEY_VALUE.find(line) ?: return@mapIndexedNotNull null
            val value = kv.groups[2]!!
            val q = Regex("""(?:\bversion\s*=\s*)?["']([^"']+)["']""").let { r ->
                if (value.value.startsWith("{")) Regex("""\bversion\s*=\s*["']([^"']+)["']""").find(value.value) else r.find(value.value)
            }?.groups?.get(1) ?: return@mapIndexedNotNull null
            versionRange(q.value, offset + value.range.first + q.range.first)?.let { (v, s) ->
                Dependency(i, Ecosystem.CRATES, kv.groupValues[1], v, s, s + v.length)
            }
        }
    }

    private fun packageJson(text: String): List<Dependency> {
        var depth = 0
        var inDeps = false
        return lines(text).mapIndexedNotNull { i, (offset, line) ->
            val trimmed = line.trim()
            if (Regex(""""(dependencies|devDependencies|peerDependencies|optionalDependencies)"\s*:\s*\{""").containsMatchIn(trimmed)) {
                inDeps = true
                depth = 0
                return@mapIndexedNotNull null
            }
            if (!inDeps) return@mapIndexedNotNull null
            depth += trimmed.count { it == '{' } - trimmed.count { it == '}' }
            if (depth < 0) {
                inDeps = false
                return@mapIndexedNotNull null
            }
            val m = JSON_DEP.find(line) ?: return@mapIndexedNotNull null
            versionRange(m.groups[2]!!.value, offset + m.groups[2]!!.range.first)?.let { (v, s) ->
                Dependency(i, Ecosystem.NPM, m.groupValues[1], v, s, s + v.length)
            }
        }
    }

    // `^1.2.3` → (1.2.3, Offset hinter dem Präfix); nur einfache Angaben (keine Bereiche wie `>=1 <2`).
    private fun versionRange(spec: String, start: Int): Pair<String, Int>? {
        val m = VERSION_ONLY.find(spec.trim()) ?: return null
        val v = m.groups[1]!!.value
        return v to start + spec.indexOf(v)
    }
}
