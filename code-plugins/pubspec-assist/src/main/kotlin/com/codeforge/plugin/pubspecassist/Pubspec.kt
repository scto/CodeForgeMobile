/**
 * Modul: :code-plugins:pubspec-assist
 *
 * Abhängigkeit in pubspec.yaml eintragen oder aktualisieren, ohne die übrige Datei anzufassen (PubspecTest),
 * und Antworten der pub.dev-API lesen.
 */
package com.codeforge.plugin.pubspecassist

import org.json.JSONObject

/** Paket aus pub.dev. */
data class PubPackage(
    val name: String,
    val version: String = "",
    val description: String = "",
    val likes: Int = 0,
    val points: Int = 0,
    val downloads: Long = 0,
)

object Pubspec {
    private val NAME = Regex("^[a-z][a-z0-9_]*$")
    private val TOP_KEY = Regex("^[A-Za-z_][\\w-]*:")

    fun validName(name: String) = NAME.matches(name)

    /** Ob das Projekt Flutter nutzt (`sdk: flutter` unter dependencies). */
    fun isFlutter(yaml: String): Boolean = Regex("""(?m)^\s+sdk:\s*flutter\s*$""").containsMatchIn(yaml)

    /**
     * Trägt `name: ^version` unter [section] (`dependencies`/`dev_dependencies`) ein. Vorhandene Einträge werden
     * aktualisiert (einfache Versionszeile) bzw. bleiben unverändert, wenn sie ein Block sind (git/path/sdk).
     */
    fun add(yaml: String, name: String, version: String, section: String = "dependencies"): String {
        val lines = yaml.replace("\r\n", "\n").split('\n').toMutableList()
        val start = lines.indexOfFirst { it.trimEnd() == "$section:" }
        val constraint = if (version.isBlank()) "any" else "^$version"
        if (start < 0) {
            while (lines.isNotEmpty() && lines.last().isBlank()) lines.removeAt(lines.lastIndex)
            lines += listOf("", "$section:", "  $name: $constraint", "")
            return lines.joinToString("\n")
        }
        var end = start + 1
        while (end < lines.size && (lines[end].isBlank() || lines[end].startsWith(" ") || lines[end].startsWith("\t") || lines[end].trimStart().startsWith("#"))) {
            if (TOP_KEY.containsMatchIn(lines[end])) break
            end++
        }
        val block = start + 1 until end
        val indent = block.map { lines[it] }.firstOrNull { it.isNotBlank() && !it.trimStart().startsWith("#") }
            ?.takeWhile { it == ' ' }?.ifEmpty { null } ?: "  "
        val existing = block.firstOrNull { lines[it].startsWith("$indent$name:") }
        if (existing != null) {
            val rest = lines[existing].substringAfter(':').trim()
            if (rest.isNotEmpty() && !rest.startsWith("#")) lines[existing] = "$indent$name: $constraint"
            return lines.joinToString("\n")
        }
        var insertAt = end
        while (insertAt > start + 1 && lines[insertAt - 1].isBlank()) insertAt--
        lines.add(insertAt, "$indent$name: $constraint")
        return lines.joinToString("\n")
    }

    /** Namen aus `GET /api/search?q=…`. */
    fun parseSearch(json: String): List<String> {
        val arr = JSONObject(json).optJSONArray("packages") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("package")?.takeIf(::validName) }
    }

    /** Version und Beschreibung aus `GET /api/packages/<name>`. */
    fun parsePackage(json: String): PubPackage {
        val o = JSONObject(json)
        val latest = o.optJSONObject("latest")
        val pubspec = latest?.optJSONObject("pubspec")
        return PubPackage(
            name = o.optString("name"),
            version = latest?.optString("version").orEmpty(),
            description = pubspec?.optString("description").orEmpty().replace(Regex("\\s+"), " ").trim(),
        )
    }

    /** Likes, Punkte, Downloads aus `GET /api/packages/<name>/score`. */
    fun withScore(p: PubPackage, json: String): PubPackage {
        val o = JSONObject(json)
        return p.copy(likes = o.optInt("likeCount"), points = o.optInt("grantedPoints"), downloads = o.optLong("downloadCount30Days"))
    }
}
