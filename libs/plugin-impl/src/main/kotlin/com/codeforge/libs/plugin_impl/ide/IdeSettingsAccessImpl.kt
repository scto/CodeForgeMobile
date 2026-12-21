// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.datastore.proto.AppSettings
import com.codeforge.core.datastore.proto.ThemeMode
import com.codeforge.core.domain.config.EditorConfigKeys
import com.codeforge.core.domain.config.EditorKeyType
import com.codeforge.core.domain.extension.ide.IdeSettingInfo
import com.codeforge.core.domain.extension.ide.IdeSettingsAccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Freigegebene App-Einstellungen für Plugins (API 5). Bewusst eine feste Tabelle statt Zugriff auf das ganze
 * Protobuf: jeder Schlüssel hat einen geprüften Typ, „…_disabled“-Felder erscheinen positiv (`editor.minimap`).
 */
@Singleton
class IdeSettingsAccessImpl @Inject constructor(private val repository: SettingsRepository) : IdeSettingsAccess {

    /** Eine Einstellung: Lesen aus [AppSettings], Schreiben über das passende `update…` des Repositorys. */
    internal class Setting(
        val info: IdeSettingInfo,
        val read: (AppSettings) -> String,
        val write: suspend (SettingsRepository, String) -> Boolean
    )

    internal val table: Map<String, Setting> = buildTable().associateBy { it.info.key }

    override val changes: Flow<String> = flow {
        var previous: Map<String, String>? = null
        repository.appSettings.collect { settings ->
            val current = table.mapValues { (_, v) -> v.read(settings) }
            previous?.let { p -> current.forEach { (k, v) -> if (p[k] != v) emit(k) } }
            previous = current
        }
    }

    override fun keys(): List<IdeSettingInfo> = table.values.map { it.info }

    override suspend fun get(key: String): String? = table[key]?.read?.invoke(repository.appSettings.first())

    override suspend fun set(key: String, value: String): Boolean = table[key]?.write?.invoke(repository, value.trim()) ?: false

    internal companion object {
        private const val BOOL = "boolean"
        private const val INT = "int"
        private const val TEXT = "string"

        private fun bool(v: String): Boolean? = v.lowercase().toBooleanStrictOrNull()
        private fun int(v: String, range: IntRange): Int? = v.toIntOrNull()?.takeIf { it in range }

        @Suppress("LongMethod")
        fun buildTable(): List<Setting> = baseTable() + editorTable()

        // Editor: alle Schlüssel aus EditorConfigKeys als `editor.<key>` (gleiche Tabelle wie settings.json → editor).
        private fun editorTable(): List<Setting> = EditorConfigKeys.ALL.map { entry ->
            val type = when (entry.type) {
                EditorKeyType.BOOLEAN -> BOOL
                EditorKeyType.NUMBER -> entry.range?.let { "$INT ${it.first}..${it.last}" } ?: INT
                EditorKeyType.CHOICE -> entry.options.joinToString("|")
                EditorKeyType.TEXT -> TEXT
            }
            Setting(IdeSettingInfo("editor.${entry.key}", type, entry.title), { EditorBindings.read(it.editor, entry.key).orEmpty() }) { r, v ->
                var ok = false
                r.updateEditor { cur -> cur.toBuilder().also { ok = EditorBindings.write(it, entry.key, v) }.build() }
                ok
            }
        }

        @Suppress("LongMethod")
        private fun baseTable(): List<Setting> = listOf(
            Setting(IdeSettingInfo("theme.mode", "system|light|dark", "App-Theme"), { it.theme.mode.name.lowercase() }) { r, v ->
                val mode = ThemeMode.values().firstOrNull { it.name.equals(v, true) && it != ThemeMode.UNRECOGNIZED }
                mode?.let { m -> r.updateTheme { it.toBuilder().setMode(m).build() } } != null
            },
            Setting(IdeSettingInfo("theme.colorScheme", TEXT, "Farbschema-ID"), { it.theme.colorSchemeId }) { r, v ->
                r.updateTheme { it.toBuilder().setColorSchemeId(v).build() }; true
            },
            Setting(IdeSettingInfo("theme.dynamicColor", BOOL, "Dynamische Farben (Material You)"), { it.theme.useDynamicColor.toString() }) { r, v ->
                bool(v)?.let { b -> r.updateTheme { it.toBuilder().setUseDynamicColor(b).build() } } != null
            },
            Setting(IdeSettingInfo("theme.iconTheme", TEXT, "Datei-Icon-Theme"), { it.theme.iconThemeId }) { r, v ->
                r.updateTheme { it.toBuilder().setIconThemeId(v).build() }; true
            },
            Setting(IdeSettingInfo("theme.density", "compact|standard", "Darstellungsdichte"), { it.theme.uiDensity.ifEmpty { "compact" } }) { r, v ->
                val density = when (v.lowercase()) {
                    "compact", "" -> ""
                    "standard" -> "standard"
                    else -> null
                }
                density?.let { d -> r.updateTheme { it.toBuilder().setUiDensity(d).build() } } != null
            },
            Setting(IdeSettingInfo("terminal.fontSize", INT, "Terminal-Schriftgröße"), { it.terminal.fontSize.toString() }) { r, v ->
                int(v, 6..48)?.let { n -> r.updateTerminal { it.toBuilder().setFontSize(n).build() } } != null
            },
            Setting(IdeSettingInfo("git.gutterMarkers", BOOL, "Git-Markierungen im Rand"), { (!it.git.gutterMarkersDisabled).toString() }) { r, v ->
                bool(v)?.let { b -> r.updateGit { it.toBuilder().setGutterMarkersDisabled(!b).build() } } != null
            },
            Setting(IdeSettingInfo("fileTree.showHidden", BOOL, "Versteckte Dateien zeigen"), { (!it.fileTree.hideHidden).toString() }) { r, v ->
                bool(v)?.let { b -> r.updateFileTree { it.toBuilder().setHideHidden(!b).build() } } != null
            },
        )
    }
}
