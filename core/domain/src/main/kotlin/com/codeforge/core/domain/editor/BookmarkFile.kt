package com.codeforge.core.domain.editor

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Format von `.codeforge/bookmarks.json`: `{"version":1,"files":{"app/src/Main.kt":[3,10]}}`.
 * Schlüssel sind Pfade relativ zum Projekt mit `/`, Werte sortierte, eindeutige Zeilen (0-basiert).
 */
object BookmarkFile {
    /** Dateiname im Ordner `.codeforge` des Projekts. */
    const val FILE_NAME = "bookmarks.json"

    private const val VERSION = 1
    private val json = Json { prettyPrint = true }

    /** Liest die Datei; Unlesbares ergibt eine leere Ablage statt eines Fehlers. */
    fun parse(text: String): Map<String, List<Int>> {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyMap()
        val files = root["files"] as? JsonObject ?: return emptyMap()
        return files.mapNotNull { (path, value) ->
            val lines = (value as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull?.takeIf { line -> line >= 0 } }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            if (path.isBlank() || lines.isEmpty()) null else path to lines
        }.toMap()
    }

    /** Schreibt die Ablage (Dateien alphabetisch, leere Einträge entfallen). */
    fun render(files: Map<String, List<Int>>): String {
        val entries = files.filterValues { it.isNotEmpty() }.toSortedMap().mapValues { (_, lines) ->
            JsonArray(lines.distinct().sorted().map(::JsonPrimitive))
        }
        val root = JsonObject(mapOf("version" to JsonPrimitive(VERSION), "files" to JsonObject(entries)))
        return json.encodeToString(JsonObject.serializer(), root)
    }

    /** Pfad von [path] relativ zu [projectRoot] mit `/`, oder `null`, wenn die Datei außerhalb liegt. */
    fun relativePath(projectRoot: String, path: String): String? {
        val root = projectRoot.trimEnd('/')
        if (!path.startsWith("$root/")) return null
        return path.removePrefix("$root/").takeIf { it.isNotEmpty() }
    }
}
