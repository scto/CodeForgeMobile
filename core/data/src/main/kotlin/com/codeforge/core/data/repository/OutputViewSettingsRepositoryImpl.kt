package com.codeforge.core.data.repository

import android.content.Context
import com.codeforge.core.domain.repository.OutputViewSettingsRepository
import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.domain.runtime.OutputPaneSettings
import com.codeforge.core.domain.runtime.OutputTone
import com.codeforge.core.domain.runtime.OutputViewSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Speichert die Darstellung der Ausgabe-Reiter als JSON-Datei (`output-view-settings.json`) im App-Verzeichnis. */
@Singleton
class OutputViewSettingsRepositoryImpl(private val file: File) : OutputViewSettingsRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val state = MutableStateFlow(load())
    override val settings: StateFlow<OutputViewSettings> = state.asStateFlow()

    @Inject constructor(@ApplicationContext context: Context) : this(File(context.filesDir, "output-view-settings.json"))

    override suspend fun update(change: (OutputViewSettings) -> OutputViewSettings) = withContext(Dispatchers.IO) {
        state.update(change)
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(Dto.serializer(), state.value.toDto()))
        }
        Unit
    }

    private fun load(): OutputViewSettings = runCatching {
        if (!file.isFile) OutputViewSettings() else json.decodeFromString(Dto.serializer(), file.readText()).toModel()
    }.getOrDefault(OutputViewSettings())

    @Serializable
    private data class Dto(val panes: Map<String, PaneDto> = emptyMap(), val toneColors: Map<String, Long> = emptyMap())

    @Serializable
    private data class PaneDto(
        val colors: Boolean = true,
        val lineNumbers: Boolean = false,
        val showTime: Boolean = false,
        val showDate: Boolean = false,
        val coloredTags: Boolean = true,
        val showProcessIds: Boolean = true,
        val wrapLines: Boolean = false,
        val dimGradleDetails: Boolean = true,
    )

    private fun OutputViewSettings.toDto() = Dto(
        panes = panes.mapKeys { it.key.name }.mapValues { (_, p) ->
            PaneDto(p.colors, p.lineNumbers, p.showTime, p.showDate, p.coloredTags, p.showProcessIds, p.wrapLines, p.dimGradleDetails)
        },
        toneColors = toneColors.mapKeys { it.key.name },
    )

    private fun Dto.toModel() = OutputViewSettings(
        panes = panes.mapNotNull { (name, p) ->
            OutputPane.entries.firstOrNull { it.name == name }?.let {
                it to OutputPaneSettings(
                    p.colors, p.lineNumbers, p.showTime, p.showDate, p.coloredTags, p.showProcessIds, p.wrapLines, p.dimGradleDetails,
                )
            }
        }.toMap(),
        toneColors = toneColors.mapNotNull { (name, argb) -> OutputTone.entries.firstOrNull { it.name == name }?.let { it to argb } }.toMap(),
    )
}
