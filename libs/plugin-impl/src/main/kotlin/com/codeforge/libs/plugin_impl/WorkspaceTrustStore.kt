// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.workspace.WorkspaceSession
import com.codeforge.core.domain.workspace.WorkspaceTrustPolicy
import com.codeforge.core.domain.workspace.WorkspaceTrustRepository
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Vertrauensliste in `~/.codeforge/trusted-workspaces.json` (vertraut / eingeschränkt je Workspace). */
@Singleton
class WorkspaceTrustStore internal constructor(private val file: File) : WorkspaceTrustRepository {

    private val json = Json { prettyPrint = true }
    private val _revision = MutableStateFlow(0)
    private var stored: Stored = load()

    override val revision: StateFlow<Int> = _revision.asStateFlow()

    @Inject constructor() : this(File(TermuxEnvironment.home, ".codeforge/trusted-workspaces.json"))

    @Synchronized
    override fun isTrusted(session: WorkspaceSession): Boolean = WorkspaceTrustPolicy.keyOf(session) in stored.trusted

    @Synchronized
    override fun isDecided(session: WorkspaceSession): Boolean =
        WorkspaceTrustPolicy.keyOf(session).let { it in stored.trusted || it in stored.restricted }

    @Synchronized
    override fun setTrusted(session: WorkspaceSession, trusted: Boolean) {
        val key = WorkspaceTrustPolicy.keyOf(session)
        stored = if (trusted) {
            stored.copy(trusted = stored.trusted + key, restricted = stored.restricted - key)
        } else {
            stored.copy(trusted = stored.trusted - key, restricted = stored.restricted + key)
        }
        runCatching {
            file.parentFile?.mkdirs()
            val obj = buildJsonObject {
                put(TRUSTED, JsonArray(stored.trusted.sorted().map(::JsonPrimitive)))
                put(RESTRICTED, JsonArray(stored.restricted.sorted().map(::JsonPrimitive)))
            }
            file.writeText(json.encodeToString(JsonObject.serializer(), obj))
        }
        _revision.update { it + 1 }
    }

    private fun load(): Stored = runCatching {
        val obj = json.parseToJsonElement(file.readText()).jsonObject
        fun set(key: String) = (obj[key] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet()
        Stored(set(TRUSTED), set(RESTRICTED))
    }.getOrDefault(Stored())

    private companion object {
        const val TRUSTED = "trusted"
        const val RESTRICTED = "restricted"
    }
}

// Gespeicherte Listen: vertraut / eingeschränkt.
private data class Stored(val trusted: Set<String> = emptySet(), val restricted: Set<String> = emptySet())
