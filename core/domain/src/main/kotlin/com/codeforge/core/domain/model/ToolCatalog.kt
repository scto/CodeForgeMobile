/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Abhängigkeit einer Version (z. B. JDK ≥ 17). */
data class ToolRequirement(val tool: String, val min: String? = null)

/**
 * Eine Version im Werkzeugkatalog (`tool-catalog.json`). [id] ist die Installations-ID von `codeforge-env install`
 * (bei [isPlugin] die Store-ID). Größen in Bytes für die Architektur, für die der Katalog gelesen wurde.
 */
data class ToolRelease(
    val id: String,
    val version: String,
    val label: String,
    val channel: String = "stable",
    val recommended: Boolean = false,
    val distros: List<String> = emptyList(),
    val downloadBytes: Long = 0,
    val installedBytes: Long = 0,
    val notes: String = "",
    val isPlugin: Boolean = false,
    val requires: List<ToolRequirement> = emptyList(),
) {
    /** Älterer Stand, nur für Projekte, die ihn verlangen. */
    val isLegacy: Boolean get() = channel == "legacy"
}

/** Ob die Version in der Umgebung [distro] (`termux`, `ubuntu`) installierbar ist (leer = überall). */
fun ToolRelease.availableIn(distro: String): Boolean = distros.isEmpty() || distro in distros

/** Werkzeug mit seinen Versionen (neueste zuerst). */
data class ToolCatalogEntry(val id: String, val title: String, val releases: List<ToolRelease>)

/**
 * Werkzeugkatalog: was Onboarding und SDK-Manager anbieten, mit Empfehlung, Größe und Hinweisen.
 *
 * @property updated Stand (ISO-Datum) – die neuere von eingebauter und geladener Fassung gilt.
 * @property tools Werkzeuge in Anzeigereihenfolge.
 */
class ToolCatalog(val updated: String = "", val tools: List<ToolCatalogEntry> = emptyList()) {
    private val byId: Map<String, ToolRelease> by lazy { tools.flatMap { it.releases }.associateBy { it.id } }

    /** Ob der Katalog leer ist (nicht lesbar). */
    val isEmpty: Boolean get() = tools.isEmpty()

    /** Version mit der Installations-ID [id]. */
    fun release(id: String): ToolRelease? = byId[id]

    /** Werkzeug [toolId] (`jdk`, `ndk`, `cmake`, …). */
    fun tool(toolId: String): ToolCatalogEntry? = tools.firstOrNull { it.id == toolId }

    /** Empfohlene Version von [toolId] für [distro]. */
    fun recommended(toolId: String, distro: String): ToolRelease? =
        tool(toolId)?.releases?.firstOrNull { it.recommended && it.availableIn(distro) }

    companion object {
        /** Leerer Katalog. */
        val EMPTY = ToolCatalog()

        private val json = Json { ignoreUnknownKeys = true }

        /** Liest `tool-catalog.json` für die Architektur [arch] (`aarch64`, `arm`); unlesbar → [EMPTY]. */
        fun parse(body: String, arch: String = "aarch64"): ToolCatalog = runCatching {
            val root = json.parseToJsonElement(body) as JsonObject
            val tools = (root["tools"] as? JsonArray).orEmpty().mapNotNull { t ->
                val o = t as? JsonObject ?: return@mapNotNull null
                val id = o.str("id") ?: return@mapNotNull null
                ToolCatalogEntry(id, o.str("title") ?: id, (o["releases"] as? JsonArray).orEmpty().mapNotNull { release(it, arch) })
            }
            ToolCatalog(root.str("updated").orEmpty(), tools)
        }.getOrDefault(EMPTY)

        /** Ob [body] ein brauchbarer Katalog ist. */
        fun isValid(body: String): Boolean = !parse(body).isEmpty

        private fun release(e: JsonElement, arch: String): ToolRelease? {
            val o = e as? JsonObject ?: return null
            val id = o.str("id") ?: return null
            val version = o.str("version") ?: id.substringAfter(';')
            return ToolRelease(
                id = id,
                version = version,
                label = o.str("label") ?: version,
                channel = o.str("channel") ?: "stable",
                recommended = (o["recommended"] as? JsonPrimitive)?.booleanOrNull == true,
                distros = (o["distros"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                downloadBytes = o.bytes("downloadBytes", arch),
                installedBytes = o.bytes("installedBytes", arch),
                notes = o.str("notes").orEmpty(),
                isPlugin = o.str("kind") == "plugin",
                requires = (o["requires"] as? JsonArray).orEmpty().mapNotNull { r ->
                    (r as? JsonObject)?.let { ro -> ro.str("tool")?.let { ToolRequirement(it, ro.str("min")) } }
                },
            )
        }

        private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

        // Größe je Architektur ({"aarch64": n, "arm": m}) oder eine Zahl für alle.
        private fun JsonObject.bytes(key: String, arch: String): Long = when (val v = this[key]) {
            is JsonPrimitive -> v.longOrNull ?: 0
            is JsonObject -> ((v[arch] ?: v["aarch64"]) as? JsonPrimitive)?.longOrNull ?: 0
            else -> 0
        }
    }
}
