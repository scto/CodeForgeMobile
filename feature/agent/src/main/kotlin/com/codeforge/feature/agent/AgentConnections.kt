/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 */
package com.codeforge.feature.agent

import com.codeforge.libs.mcp.McpServerConfig
import com.codeforge.libs.mcp.McpServerEntry
import com.codeforge.libs.mcp.McpSource
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

/**
 * Konfiguration der MCP-Verbindungen:
 * - **App-Server** (vom Nutzer im Panel angelegt) in `<dir>/mcp.json`,
 * - **Projekt-Server** aus `<projekt>/.mcp.json` (Format von Claude Code/Cursor) – sie bleiben unvertraut, bis der Nutzer
 *   sie freigibt, denn ein geklontes Repository kann beliebige Befehle oder URLs eintragen.
 *
 * Die Freigabe gilt je Name *und* Ziel (URL bzw. Befehl); zeigt ein Eintrag woandershin, ist neu freizugeben.
 */
class AgentConnections(private val dir: File) {
    /** Feste Werkzeugregeln des Nutzers. */
    val toolRules = AgentToolRules(dir)

    /** Einstellungen des automatischen Kontexts. */
    val contextSettings = AgentContextSettingsStore(dir)

    private val appFile get() = File(dir, "mcp.json")
    private val trustFile get() = File(dir, "mcp-trust.json")

    /** Vom Nutzer angelegte Server. */
    fun appServers(): List<McpServerConfig> = appFile.takeIf { it.isFile }?.let { McpServerConfig.parseFile(it.readText()) }.orEmpty()

    /** Ersetzt die App-Server. */
    fun saveAppServers(servers: List<McpServerConfig>) {
        dir.mkdirs()
        val tmp = File(dir, "mcp.json.tmp")
        tmp.writeText(McpServerConfig.toFile(servers))
        if (!tmp.renameTo(appFile)) { appFile.writeText(tmp.readText()); tmp.delete() }
    }

    /** Server aus der `.mcp.json` des Projekts [root]. */
    fun projectServers(root: File): List<McpServerConfig> =
        File(root, ".mcp.json").takeIf { it.isFile }?.let { McpServerConfig.parseFile(it.readText()) }.orEmpty()

    /** MCP-Server aus aktiven Plugins (`contributes.mcpServers`); wie Projekt-Server unvertraut, bis der Nutzer sie freigibt. */
    @Volatile
    var pluginServers: List<McpServerConfig> = emptyList()

    private fun key(c: McpServerConfig) = c.name + "|" + c.identity

    private fun trusted(): Set<String> = trustFile.takeIf { it.isFile }
        ?.let { runCatching { Json.parseToJsonElement(it.readText()).jsonArray.mapNotNull { e -> (e as? JsonPrimitive)?.contentOrNull } }.getOrNull() }
        .orEmpty().toSet()

    /** Gibt den Projekt-Server [config] frei. */
    fun trust(config: McpServerConfig) {
        dir.mkdirs()
        trustFile.writeText(JsonArray((trusted() + key(config)).sorted().map { JsonPrimitive(it) }).toString())
    }

    /** Alle Einträge für das Projekt [root]; App-Server sind immer vertraut, Projekt-Server nur nach Freigabe. */
    fun entries(root: File?): List<McpServerEntry> {
        val ok = trusted()
        val app = appServers().map { McpServerEntry(it, McpSource.APP, trusted = true) }
        val project = root?.let(::projectServers).orEmpty().map { McpServerEntry(it, McpSource.PROJECT, trusted = key(it) in ok) }
        val plugins = pluginServers.map { McpServerEntry(it, McpSource.PROJECT, trusted = key(it) in ok) }
        return app + project + plugins
    }

    private val contextTrustFile get() = File(dir, "context-trust.json")

    private fun contextKey(root: File, fingerprint: String) = runCatching { root.canonicalPath }.getOrDefault(root.path) + "|" + fingerprint

    private fun trustedContexts(): Set<String> = contextTrustFile.takeIf { it.isFile }
        ?.let { runCatching { Json.parseToJsonElement(it.readText()).jsonArray.mapNotNull { e -> (e as? JsonPrimitive)?.contentOrNull } }.getOrNull() }
        .orEmpty().toSet()

    /** `true`, wenn Regeln/Skills mit [fingerprint] im Projekt [root] freigegeben wurden. */
    fun isContextTrusted(root: File, fingerprint: String): Boolean = contextKey(root, fingerprint) in trustedContexts()

    /** Gibt Regeln/Skills mit [fingerprint] im Projekt [root] frei. */
    fun trustContext(root: File, fingerprint: String) {
        dir.mkdirs()
        contextTrustFile.writeText(JsonArray((trustedContexts() + contextKey(root, fingerprint)).sorted().map { JsonPrimitive(it) }).toString())
    }

    /** Datei des Agenten-Gedächtnisses für das Projekt [root] (im privaten App-Speicher, nicht im Projekt). */
    fun memoryFile(root: File): File {
        val id = runCatching { root.canonicalPath }.getOrDefault(root.path)
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        return File(File(dir, "memory"), "$hash.md")
    }

    private val hostFile get() = File(dir, "mcp-host.json")

    /** Einstellungen des eigenen MCP-Servers: (aktiv, Token). Legt beim ersten Aufruf einen Token an. */
    fun hostSettings(): Pair<Boolean, String> {
        val obj = hostFile.takeIf { it.isFile }?.let { runCatching { Json.parseToJsonElement(it.readText()) as? kotlinx.serialization.json.JsonObject }.getOrNull() }
        val token = (obj?.get("token") as? JsonPrimitive)?.contentOrNull?.takeIf { it.length >= MIN_TOKEN }
            ?: com.codeforge.libs.agent.LoopbackRedirect.randomToken(TOKEN_BYTES)
        val enabled = (obj?.get("enabled") as? JsonPrimitive)?.contentOrNull == "true"
        if (obj == null || (obj["token"] as? JsonPrimitive)?.contentOrNull != token) saveHost(enabled, token)
        return enabled to token
    }

    /** Speichert die Einstellungen des eigenen MCP-Servers. */
    fun saveHost(enabled: Boolean, token: String) {
        dir.mkdirs()
        hostFile.writeText(kotlinx.serialization.json.buildJsonObject {
            put("enabled", JsonPrimitive(enabled.toString()))
            put("token", JsonPrimitive(token))
        }.toString())
    }

    /** Konstanten. */
    companion object {
        /** Fester Port des eigenen MCP-Servers (Rückfall: frei gewählt). */
        const val HOST_PORT = 8765
        private const val TOKEN_BYTES = 24
        private const val MIN_TOKEN = 16
    }
}

/** Speichert die festen Werkzeugregeln des Nutzers (`tool-rules.json`, Werkzeugname → Regel). */
class AgentToolRules(private val dir: File) {
    private val file get() = File(dir, "tool-rules.json")

    /** Gespeicherte Regeln; unbekannte Einträge werden übergangen. */
    fun load(): Map<String, com.codeforge.libs.agent.ToolRule> {
        val obj = file.takeIf { it.isFile }
            ?.let { runCatching { Json.parseToJsonElement(it.readText()) as? kotlinx.serialization.json.JsonObject }.getOrNull() }
            ?: return emptyMap()
        return obj.mapNotNull { (name, value) ->
            val rule = (value as? JsonPrimitive)?.contentOrNull
                ?.let { v -> com.codeforge.libs.agent.ToolRule.entries.firstOrNull { it.name == v } }
            rule?.let { name to it }
        }.toMap()
    }

    /** Speichert [rules] (atomar über eine temporäre Datei). */
    fun save(rules: Map<String, com.codeforge.libs.agent.ToolRule>) {
        dir.mkdirs()
        val tmp = File(dir, "tool-rules.json.tmp")
        tmp.writeText(kotlinx.serialization.json.buildJsonObject {
            rules.toSortedMap().forEach { (name, rule) -> put(name, JsonPrimitive(rule.name)) }
        }.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}

/** Speichert, was jeder Nachricht automatisch mitgegeben wird (`context.json`). */
class AgentContextSettingsStore(private val dir: File) {
    private val file get() = File(dir, "context.json")

    /** Gespeicherte Einstellungen; fehlende Werte nehmen den Standard. */
    fun load(): com.codeforge.libs.agent.AgentContextSettings {
        val defaults = com.codeforge.libs.agent.AgentContextSettings()
        val obj = file.takeIf { it.isFile }
            ?.let { runCatching { Json.parseToJsonElement(it.readText()) as? kotlinx.serialization.json.JsonObject }.getOrNull() }
            ?: return defaults
        fun flag(key: String, default: Boolean) = (obj[key] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() ?: default
        return com.codeforge.libs.agent.AgentContextSettings(
            currentFile = flag(KEY_CURRENT, defaults.currentFile),
            openTabs = flag(KEY_TABS, defaults.openTabs),
            relatedFiles = flag(KEY_RELATED, defaults.relatedFiles),
            projectFiles = flag(KEY_PROJECT, defaults.projectFiles),
            problems = flag(KEY_PROBLEMS, defaults.problems),
            gitStatus = flag(KEY_GIT, defaults.gitStatus),
        )
    }

    /** Speichert [settings]. */
    fun save(settings: com.codeforge.libs.agent.AgentContextSettings) {
        dir.mkdirs()
        file.writeText(kotlinx.serialization.json.buildJsonObject {
            put(KEY_CURRENT, JsonPrimitive(settings.currentFile))
            put(KEY_TABS, JsonPrimitive(settings.openTabs))
            put(KEY_RELATED, JsonPrimitive(settings.relatedFiles))
            put(KEY_PROJECT, JsonPrimitive(settings.projectFiles))
            put(KEY_PROBLEMS, JsonPrimitive(settings.problems))
            put(KEY_GIT, JsonPrimitive(settings.gitStatus))
        }.toString())
    }

    private companion object {
        const val KEY_CURRENT = "currentFile"
        const val KEY_TABS = "openTabs"
        const val KEY_RELATED = "relatedFiles"
        const val KEY_PROJECT = "projectFiles"
        const val KEY_PROBLEMS = "problems"
        const val KEY_GIT = "gitStatus"
    }
}
