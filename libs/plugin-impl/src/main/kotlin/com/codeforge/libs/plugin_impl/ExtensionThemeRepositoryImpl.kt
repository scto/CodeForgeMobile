/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ColorThemeFileParser
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.ExtensionColorTheme
import com.codeforge.core.domain.extension.ExtensionIconTheme
import com.codeforge.core.domain.extension.ExtensionLanguagePack
import com.codeforge.core.domain.extension.ExtensionThemeRepository
import com.codeforge.core.domain.extension.LanguagePackFileParser
import com.codeforge.core.domain.extension.IconThemeFileParser
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.libs.plugin_api.WorkbenchPoints
import com.codeforge.libs.plugin_impl.ide.WorkbenchThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Liest die Farbschema-Dateien der aktivierten Plugins; defekte Dateien werden übersprungen, nie ein Absturz. */
internal object ExtensionThemeLoader {
    /**
     * Liest die Farbschemata aller aktiven Plugin-Beiträge.
     *
     * @param contributions aktuell aktive Beiträge.
     * @return gültige Farbschemata; defekte Dateien werden übersprungen.
     */
    fun load(contributions: ActiveContributions): List<ExtensionColorTheme> =
        contributions.colorThemes.mapNotNull { resolved ->
            val item = resolved.item
            val pluginDir = File(resolved.pluginDir)
            val file = File(pluginDir, item.path)
            if (!file.isFile || !isInside(pluginDir, file)) return@mapNotNull null
            val parsed = ColorThemeFileParser.parse(file.readText()).getOrNull() ?: return@mapNotNull null
            val tm = parsed.textMateTheme?.let { File(pluginDir, it) }
                ?.takeIf { it.isFile && isInside(pluginDir, it) }
            ExtensionColorTheme(
                pluginId = resolved.pluginId,
                themeId = item.id,
                label = item.label,
                isDark = item.isDark,
                colors = parsed.colors,
                textMateThemePath = tm?.absolutePath,
                typography = parsed.typography,
                shapes = parsed.shapes,
            )
        }

    /** Icon-Themes: Theme-Datei lesen, validieren und prüfen, dass alle referenzierten Bilder im Plugin liegen und existieren. */
    fun loadIcons(contributions: ActiveContributions): List<ExtensionIconTheme> =
        contributions.iconThemes.mapNotNull { resolved ->
            val item = resolved.item
            val pluginDir = File(resolved.pluginDir)
            val themeFile = File(pluginDir, item.path)
            if (!themeFile.isFile || !isInside(pluginDir, themeFile)) return@mapNotNull null
            val parsed = IconThemeFileParser.parse(themeFile.readText()).getOrNull() ?: return@mapNotNull null
            val baseDir = themeFile.parentFile ?: return@mapNotNull null
            // Fehlende Bilder machen das Theme nicht ungültig, werden aber nie gezeichnet (Rückfall auf Standardicon).
            if (parsed.allPaths().any { !isInside(pluginDir, File(baseDir, it)) }) return@mapNotNull null
            ExtensionIconTheme(resolved.pluginId, item.id, item.label, baseDir.absolutePath, parsed)
        }

    /**
     * Liest die Sprachpakete aller aktiven Plugin-Beiträge.
     *
     * @param contributions aktuell aktive Beiträge.
     * @return gültige Sprachpakete; defekte Dateien werden übersprungen.
     */
    fun loadLanguagePacks(contributions: ActiveContributions): List<ExtensionLanguagePack> =
        contributions.languagePacks.mapNotNull { resolved ->
            val item = resolved.item
            val pluginDir = File(resolved.pluginDir)
            val file = File(pluginDir, item.path)
            if (!file.isFile || !isInside(pluginDir, file)) return@mapNotNull null
            LanguagePackFileParser.parse(file.readText()).getOrNull()
                ?.let { ExtensionLanguagePack(resolved.pluginId, item.locale, item.label, it) }
        }

    private fun isInside(dir: File, file: File): Boolean =
        file.canonicalPath.startsWith(dir.canonicalPath + File.separator)
}

/** [ExtensionThemeRepository]: stellt Farbschemata und Sprachpakete der aktivierten Plugins als Zustandsströme bereit. */
@Singleton
class ExtensionThemeRepositoryImpl @Inject constructor(
    contributionRepository: ContributionRepository,
    registry: ExtensionRegistry,
) : ExtensionThemeRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Datei-Themes (`contributes.colorThemes`) und Werkbank-Themes (API 9, `WorkbenchPoints.THEME`).
    override val themes: StateFlow<List<ExtensionColorTheme>> = combine(
        contributionRepository.contributions.map { ExtensionThemeLoader.load(it) },
        registry.observe(WorkbenchPoints.THEME),
    ) { files, contributed ->
        val fromCode = contributed.mapNotNull { WorkbenchThemes.toExtension(it.pluginId, it.value) }
        (files + fromCode).distinctBy { it.key }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val iconThemes: StateFlow<List<ExtensionIconTheme>> = contributionRepository.contributions
        .map { ExtensionThemeLoader.loadIcons(it) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val languagePacks: StateFlow<List<ExtensionLanguagePack>> = contributionRepository.contributions
        .map { ExtensionThemeLoader.loadLanguagePacks(it) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())
}
