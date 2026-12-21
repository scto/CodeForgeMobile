/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.ColorThemeFileParser
import com.codeforge.core.domain.extension.ExtensionColorTheme
import com.codeforge.core.domain.extension.ThemeStyleParser
import com.codeforge.libs.plugin_api.ThemeContribution

/**
 * Plugin-Basis-Plan, Phase 4: Farbschemata aus `WorkbenchPoints.THEME` (API 9) als [ExtensionColorTheme] – dieselbe
 * Form wie `contributes.colorThemes`, damit sie in der Theme-Auswahl erscheinen und wie Datei-Themes wirken.
 */
object WorkbenchThemes {
    private const val ARGB_MASK = 0xFFFFFFFFL

    /** Rollen des CodeForge-Designsystems → Material-3-Rollen. */
    val ALIASES: Map<String, String> = mapOf(
        "brand" to "primary",
        "blueprint" to "tertiary",
        "text" to "onSurface",
        "textSecondary" to "onSurfaceVariant",
        "border" to "outlineVariant",
    )

    /** Farbschema zu [theme]; `null`, wenn keine bekannte Rolle gesetzt ist. */
    fun toExtension(pluginId: String, theme: ThemeContribution): ExtensionColorTheme? {
        val colors = theme.colors.mapNotNull { (role, argb) ->
            (ALIASES[role] ?: role).takeIf { it in ColorThemeFileParser.ROLES }?.let { it to (argb.toLong() and ARGB_MASK) }
        }.toMap()
        if (colors.isEmpty() || theme.id.isBlank()) return null
        return ExtensionColorTheme(
            pluginId,
            theme.id,
            theme.label.ifBlank { theme.id },
            theme.isDark,
            colors,
            typography = theme.typography?.let { ThemeStyleParser.typography(it.fontScale, it.fontFamily, it.headingWeight) },
            shapes = theme.shapes?.let { ThemeStyleParser.shapes(it.extraSmall, it.small, it.medium, it.large, it.extraLarge) },
        )
    }
}
