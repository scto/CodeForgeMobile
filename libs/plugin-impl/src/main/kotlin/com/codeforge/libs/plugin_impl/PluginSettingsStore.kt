/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl

import android.content.Context
import com.codeforge.core.domain.extension.PluginSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import com.codeforge.core.domain.config.IdeConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Speichert die vom Nutzer geänderten Plugin-Einstellungen je Plugin als JSON (`files/plugin-settings/<id>.json`). */
@Singleton
class PluginSettingsStore internal constructor(
    private val dir: File,
    private val config: IdeConfigRepository? = null,
) : PluginSettingsRepository {

    private val flows = ConcurrentHashMap<String, MutableStateFlow<Map<String, String>>>()
    private val merged = ConcurrentHashMap<String, StateFlow<Map<String, String>>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject
    constructor(@ApplicationContext context: Context, config: IdeConfigRepository) :
        this(File(context.filesDir, "plugin-settings"), config)

    private fun fileOf(pluginId: String) = File(dir, "$pluginId.json")

    private fun flowOf(pluginId: String) = flows.getOrPut(pluginId) { MutableStateFlow(read(pluginId)) }

    private fun read(pluginId: String): Map<String, String> = runCatching {
        Json.parseToJsonElement(fileOf(pluginId).readText()).jsonObject.mapValues { (_, v) -> v.jsonPrimitive.content }
    }.getOrDefault(emptyMap())

    /**
     * Gespeicherte Werte, überlagert von settings.json/workspace.json (`plugins.<id>`): Die Dateien haben Vorrang vor
     * der Einstellungsseite.
     */
    override fun observe(pluginId: String): StateFlow<Map<String, String>> {
        val cfg = config ?: return flowOf(pluginId).asStateFlow()
        return merged.getOrPut(pluginId) {
            combine(flowOf(pluginId), cfg.config.map { it.plugins[pluginId].orEmpty() }.distinctUntilChanged()) { a, b -> a + b }
                .stateIn(scope, SharingStarted.Eagerly, flowOf(pluginId).value + cfg.pluginValues(pluginId))
        }
    }

    override suspend fun set(pluginId: String, key: String, value: String?) = withContext(Dispatchers.IO) {
        val flow = flowOf(pluginId)
        synchronized(flow) {
            val updated = if (value == null) flow.value - key else flow.value + (key to value)
            dir.mkdirs()
            fileOf(pluginId).writeText(JsonObject(updated.mapValues { JsonPrimitive(it.value) }).toString())
            flow.value = updated
        }
    }

    override suspend fun clear(pluginId: String) = withContext(Dispatchers.IO) {
        fileOf(pluginId).delete()
        flowOf(pluginId).value = emptyMap()
    }
}
